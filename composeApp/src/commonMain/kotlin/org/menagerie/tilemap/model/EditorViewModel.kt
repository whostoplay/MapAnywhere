package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.menagerie.tilemap.view.toolbarViews.EditorTool // Assuming this path


// ViewModel specific defaults
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16
const val INITIAL_CANVAS_WIDTH_PX = 640
const val INITIAL_CANVAS_HEIGHT_PX = 480

open class PlatformViewModel // Placeholder for potential platform-specific ViewModel base

data class TileMapEditorUiState(
    val tileMap: TileMap? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.EMPTY_TILE_ID, // Use constant from TileMap
    val selectedTileIdInPalette: Int? = null, // This is a GlobalTileID (TGID)
    val currentTileSet: TileSet? = null, // The TileSet currently active in the palette
    val currentEditorSelection: EditorSelection? = null, // From EditorSelection.kt
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT,
    val paletteError: String? = null,
    val isRequestingNewTileSetLoad: Boolean = false,
    val editorCanvasActualSize: IntSize = IntSize.Zero // Actual size of the composable drawing area
)

class TileMapEditorViewModel : PlatformViewModel() {

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

    init {
        // Create an initial empty map when the ViewModel is initialized.
        createNewTileMap()
    }

    private fun createNewTileMap(
        canvasWidth: Int = INITIAL_CANVAS_WIDTH_PX,
        canvasHeight: Int = INITIAL_CANVAS_HEIGHT_PX
    ) {
        val newMap = TileMap.createEmpty(
            canvasPixelWidth = canvasWidth,
            canvasPixelHeight = canvasHeight
        )
        _uiState.update {
            val needsTileset = newMap.tileSets.isEmpty()
            it.copy(
                tileMap = newMap,
                currentEditorSelection = EditorSelection.MapSelected(newMap),
                currentTileSet = null,
                selectedTileIdInPalette = null,
                currentBrushId = TileMap.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset,
                paletteError = null
            )
        }
    }

    fun onCanvasReady(canvasActualSize: IntSize) {
        _uiState.update { it.copy(editorCanvasActualSize = canvasActualSize) }
        val currentMap = _uiState.value.tileMap

        if (currentMap == null) {
            createNewTileMap(canvasActualSize.width, canvasActualSize.height)
        } else {
            if (currentMap.canvasPixelWidth != canvasActualSize.width ||
                currentMap.canvasPixelHeight != canvasActualSize.height
            ) {
                val updatedMap = currentMap.withCanvasSize(canvasActualSize.width, canvasActualSize.height)
                _uiState.update {
                    it.copy(
                        tileMap = updatedMap,
                        currentEditorSelection = if (it.currentEditorSelection is EditorSelection.MapSelected || it.currentEditorSelection == null) {
                            EditorSelection.MapSelected(updatedMap)
                        } else {
                            it.currentEditorSelection
                        }
                    )
                }
            }
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(currentTool = tool) }
    }

    fun paintTile(xInLayerGrid: Int, yInLayerGrid: Int) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return
        val activeLayerId = currentMap.activeLayerId ?: return

        when (currentState.currentTool) {
            EditorTool.PENCIL -> {
                val brushTgId = currentState.currentBrushId
                if (brushTgId != TileMap.EMPTY_TILE_ID) {
                    val updatedMap = currentMap.withTileAt(activeLayerId, xInLayerGrid, yInLayerGrid, brushTgId)
                    if (updatedMap !== currentMap) { // Check if a change actually occurred
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
            }
            EditorTool.ERASER -> {
                val updatedMap = currentMap.withTileAt(activeLayerId, xInLayerGrid, yInLayerGrid, TileMap.EMPTY_TILE_ID)
                if (updatedMap !== currentMap) {
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
            EditorTool.EYEDROPPER -> {
                val activeLayer = currentMap.getActiveLayer() ?: return
                val clickedTgId = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)

                if (clickedTgId != TileMap.EMPTY_TILE_ID) {
                    val tsId = extractTileSetId(clickedTgId)
                    val sourceTileSet = currentMap.findTileSet(tsId)
                    if (sourceTileSet != null) {
                        _uiState.update {
                            it.copy(
                                currentBrushId = clickedTgId,
                                selectedTileIdInPalette = clickedTgId,
                                currentTileSet = sourceTileSet,
                                currentEditorSelection = EditorSelection.TileSetSelected(sourceTileSet), // Update property panel
                                currentTool = EditorTool.PENCIL, // Switch to pencil after picking
                                paletteError = null,
                                isRequestingNewTileSetLoad = false // A tileset is now active
                            )
                        }
                    } else {
                        _uiState.update { it.copy(paletteError = "Eyedropper: TileSet ID $tsId not found for tile $clickedTgId.") }
                    }
                }
            }
            EditorTool.BUCKET -> {
                val activeLayer = currentMap.getActiveLayer() ?: return
                val brushTgId = currentState.currentBrushId
                val targetTileIdOnLayer = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)

                if (brushTgId == TileMap.EMPTY_TILE_ID || targetTileIdOnLayer == brushTgId) return

                val queue = ArrayDeque<Pair<Int, Int>>()
                val visited = mutableSetOf<Pair<Int, Int>>()
                val changes = mutableListOf<Triple<Int, Int, Int>>() // x, y, newTgId

                queue.add(Pair(xInLayerGrid, yInLayerGrid))
                visited.add(Pair(xInLayerGrid, yInLayerGrid))

                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    // Check original tile ID from the layer, not from potentially modified changes list
                    if (activeLayer.getTileId(cx, cy) == targetTileIdOnLayer) {
                        changes.add(Triple(cx, cy, brushTgId))
                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                // Check original tile ID before adding to queue
                                if (activeLayer.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
                                    visited.add(neighbor)
                                    queue.add(neighbor)
                                }
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    val updatedMap = currentMap.withTilesAt(activeLayerId, changes)
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
        }
    }

    // Placeholder - actual neighbor logic depends on tile shape (square, hex, iso)
    private fun getNeighbors(x: Int, y: Int, gridWidth: Int, gridHeight: Int, shape: TileShape): List<Pair<Int, Int>> {
        val neighbors = mutableListOf<Pair<Int, Int>>()
        // For square/rectangle, basic 4-connectivity
        if (shape == TileShape.SQUARE || shape == TileShape.RECTANGLE) {
            if (x > 0) neighbors.add(Pair(x - 1, y))
            if (x < gridWidth - 1) neighbors.add(Pair(x + 1, y))
            if (y > 0) neighbors.add(Pair(x, y - 1))
            if (y < gridHeight - 1) neighbors.add(Pair(x, y + 1))
        }
        // TODO: Implement for other shapes if needed (hexagonal, isometric)
        return neighbors
    }


    fun selectPaletteTile(globalTileId: Int) { // Parameter is TGID
        val currentMap = _uiState.value.tileMap
        val tsId = extractTileSetId(globalTileId)
        val localId = extractLocalTileId(globalTileId)
        val tileSet = currentMap?.findTileSet(tsId)

        if (tileSet != null && tileSet.getTileByLocalId(localId) != null) {
            _uiState.update {
                it.copy(
                    selectedTileIdInPalette = globalTileId,
                    currentBrushId = globalTileId,
                    paletteError = null,
                    // If the selected tile belongs to a different TileSet than current, switch currentTileSet
                    currentTileSet = if (it.currentTileSet?.id != tsId) tileSet else it.currentTileSet
                )
            }
        } else if (globalTileId == TileMap.EMPTY_TILE_ID) { // Allow selecting "empty" as a brush
            _uiState.update {
                it.copy(
                    selectedTileIdInPalette = null, // Or globalTileId if you want to show "empty" selected
                    currentBrushId = TileMap.EMPTY_TILE_ID,
                    paletteError = null
                )
            }
        } else {
            // TGID is invalid or refers to a non-existent tile/tileset
            _uiState.update {
                it.copy(paletteError = "Selected tile (TGID: $globalTileId) not found in any loaded TileSet.")
            }
        }
    }

    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            val currentMap = currentState.tileMap ?: return@update updatedState // Should have a map if selection changes

            when (newSelection) {
                is EditorSelection.TileSetSelected -> {
                    val ts = newSelection.tileset
                    // Auto-select the first tile of this tileset if it's valid
                    val firstTileLocalId = ts.tiles.keys.minOrNull() ?: 0 // Default to 0
                    val firstTileTgId = if (ts.totalTiles > 0 && ts.id != TileMap.EMPTY_TILE_ID) {
                        composeGlobalTileId(ts.id, firstTileLocalId)
                    } else TileMap.EMPTY_TILE_ID

                    updatedState = updatedState.copy(
                        currentTileSet = ts,
                        selectedTileIdInPalette = if (firstTileTgId != TileMap.EMPTY_TILE_ID) firstTileTgId else null,
                        currentBrushId = firstTileTgId,
                        paletteError = null,
                        isRequestingNewTileSetLoad = false
                    )
                }
                is EditorSelection.MapSelected -> {
                    // If map is selected:
                    // 1. Ensure an active layer exists if layers are present.
                    if (currentMap.activeLayerId == null && currentMap.layers.isNotEmpty()) {
                        val firstLayerId = currentMap.layers.first().id
                        val mapWithActiveLayer = currentMap.withActiveLayer(firstLayerId)
                        updatedState = updatedState.copy(
                            tileMap = mapWithActiveLayer,
                            currentEditorSelection = EditorSelection.MapSelected(mapWithActiveLayer)
                        )
                    }
                    // 2. If no tilesets, prompt for one.
                    if (currentMap.tileSets.isEmpty()) {
                        updatedState = updatedState.copy(
                            isRequestingNewTileSetLoad = true,
                            currentTileSet = null,
                            currentBrushId = TileMap.EMPTY_TILE_ID,
                            selectedTileIdInPalette = null
                        )
                    } else if (updatedState.currentTileSet == null && currentMap.tileSets.isNotEmpty()) {
                        // 3. If tilesets exist but none is active in palette, activate the first one.
                        currentMap.tileSets.values.firstOrNull()?.let { ts ->
                            val firstLocalId = ts.tiles.keys.minOrNull() ?: 0
                            val firstTgId = composeGlobalTileId(ts.id, firstLocalId)
                            updatedState = updatedState.copy(
                                currentTileSet = ts,
                                selectedTileIdInPalette = firstTgId,
                                currentBrushId = firstTgId,
                                isRequestingNewTileSetLoad = false
                            )
                        }
                    }
                }
                is EditorSelection.LayerSelected -> {
                    // When a layer is selected in the toolbar, make it the active layer in the TileMap.
                    if (currentMap.activeLayerId != newSelection.layer.layerId) {
                        if (currentMap.layers.any { l -> l.id == newSelection.layer.layerId }) {
                            val mapWithActiveLayer = currentMap.withActiveLayer(newSelection.layer.layerId)
                            updatedState = updatedState.copy(tileMap = mapWithActiveLayer)
                        } else {
                            // Layer ID from selection not found in current map (e.g., deleted)
                            // Revert selection to the map itself or the current active layer.
                            val currentActiveLayer = currentMap.getActiveLayer()
                            updatedState = if (currentActiveLayer != null) {
                                updatedState.copy(currentEditorSelection = EditorSelection.LayerSelected(
                                    LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                                ))
                            } else {
                                updatedState.copy(currentEditorSelection = EditorSelection.MapSelected(currentMap))
                            }
                        }
                    }
                }
                is EditorSelection.TileInstanceSelected -> {
                    // This selection provides info about a tile on the map.
                    // For now, just updates the selection for the properties panel.
                    // Could also use it to highlight the tile or auto-select it in palette.
                }
            }
            updatedState
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            // Most actions need a map, UpdateMapSize can create one if currentMap is null.
            if (currentMap == null && action !is PropertyUpdateAction.UpdateMapSize) {
                return@update currentState
            }

            var nextTileMap: TileMap? = currentMap
            var nextEditorSelection: EditorSelection? = currentState.currentEditorSelection
            var nextCurrentTileSet: TileSet? = currentState.currentTileSet
            var nextPaletteError: String? = null // Default to clearing error
            var nextIsRequestingNewTileSetLoad = currentState.isRequestingNewTileSetLoad
            var nextCurrentBrushId = currentState.currentBrushId
            var nextSelectedTileIdInPalette = currentState.selectedTileIdInPalette

            when (action) {
                is PropertyUpdateAction.UpdateMapSize -> {
                    val updatedMap = (nextTileMap ?: TileMap.createEmpty(
                        canvasPixelWidth = action.newWidth,
                        canvasPixelHeight = action.newHeight)
                            ).withCanvasSize(action.newWidth, action.newHeight)
                    nextTileMap = updatedMap
                    nextEditorSelection = EditorSelection.MapSelected(updatedMap)
                }
                is PropertyUpdateAction.UpdateTileSetDimensions -> {
                    val tileSetToUpdate = currentMap?.findTileSet(action.tileSetId)
                    if (tileSetToUpdate == null) {
                        nextPaletteError = "Tileset ${action.tileSetId} not found for dimension update."
                    } else {
                        val sourceImg = tileSetToUpdate.sourceImage
                        if (sourceImg == null) {
                            nextPaletteError = "Source image missing for Tileset ${action.tileSetId}."
                        } else if (action.newTileWidth <= 0 || action.newTileHeight <= 0) {
                            nextPaletteError = "Tile dimensions must be positive."
                        } else if (sourceImg.width % action.newTileWidth == 0 && sourceImg.height % action.newTileHeight == 0) {
                            val newColumns = sourceImg.width / action.newTileWidth
                            val newRows = sourceImg.height / action.newTileHeight
                            val newTotalTiles = newColumns * newRows
                            val newTiles = (0 until newTotalTiles).associateWith { localId -> Tile(localId = localId) }

                            val updatedTs = tileSetToUpdate.copy(
                                tileSize = IntSize(action.newTileWidth, action.newTileHeight),
                                tileShape = action.newShape,
                                columns = newColumns,
                                rows = newRows,
                                tiles = newTiles
                            )
                            nextTileMap = currentMap?.withTileSet(updatedTs) // currentMap must not be null here

                            if (nextCurrentTileSet?.id == action.tileSetId) nextCurrentTileSet = updatedTs
                            if (nextEditorSelection is EditorSelection.TileSetSelected && nextEditorSelection.tileset.id == action.tileSetId) {
                                nextEditorSelection = EditorSelection.TileSetSelected(updatedTs)
                            }

                            if (extractTileSetId(nextCurrentBrushId) == action.tileSetId && extractLocalTileId(nextCurrentBrushId) >= updatedTs.totalTiles) {
                                nextCurrentBrushId = TileMap.EMPTY_TILE_ID
                                nextSelectedTileIdInPalette = null
                            }
                            nextSelectedTileIdInPalette?.let {
                                if (extractTileSetId(it) == action.tileSetId && extractLocalTileId(it) >= updatedTs.totalTiles) {
                                    nextSelectedTileIdInPalette = null
                                }
                            }
                            _uiState.value = _uiState.value.copy( // Persist assumed values immediately
                                newTileSetAssumedWidth = action.newTileWidth,
                                newTileSetAssumedHeight = action.newTileHeight
                            )
                            nextIsRequestingNewTileSetLoad = false // Successfully updated dimensions
                            nextPaletteError = null
                        } else {
                            nextPaletteError = "Image (${sourceImg.width}x${sourceImg.height}) not divisible by new tile size (${action.newTileWidth}x${action.newTileHeight})."
                        }
                    }
                }
                is PropertyUpdateAction.UpdateLayerTilePixelSize -> { // Uses layerId from action
                    if (currentMap?.getLayerById(action.layerId) == null) {
                        nextPaletteError = "Layer ${action.layerId} not found to update tile pixel size for."
                    } else {
                        nextTileMap = currentMap.withUpdatedLayerProperties(
                            layerId = action.layerId,
                            newTilePixelWidth = action.newTileWidthPx,
                            newTilePixelHeight = action.newTileHeightPx,
                            newTileShape = action.intendedShape
                        )
                        nextTileMap?.getLayerById(action.layerId)?.let { updatedLayer ->
                            if (nextEditorSelection is EditorSelection.LayerSelected && nextEditorSelection.layer.layerId == action.layerId) {
                                nextEditorSelection = EditorSelection.LayerSelected(
                                    LayerProperties(updatedLayer.name, updatedLayer.isVisible, updatedLayer.id)
                                )
                            }
                        }
                    }
                }
                is PropertyUpdateAction.UpdateTileSetName -> {
                    currentMap?.findTileSet(action.tileSetId)?.let { tsToUpdate ->
                        val updatedTs = tsToUpdate.copy(name = action.newName.ifBlank { "Tileset_${action.tileSetId}" })
                        nextTileMap = currentMap.withTileSet(updatedTs)
                        if (nextCurrentTileSet?.id == action.tileSetId) nextCurrentTileSet = updatedTs
                        if (nextEditorSelection is EditorSelection.TileSetSelected && (nextEditorSelection as EditorSelection.TileSetSelected).tileset.id == action.tileSetId) {
                            nextEditorSelection = EditorSelection.TileSetSelected(updatedTs)
                        }
                    } ?: run { nextPaletteError = "Tileset ${action.tileSetId} not found for name update." }
                }
                is PropertyUpdateAction.UpdateLayerName -> {
                    nextTileMap = currentMap?.withUpdatedLayerProperties(
                        layerId = action.layerId,
                        newName = action.newName.ifBlank { "Layer ${action.layerId}" }
                    )
                    nextTileMap?.getLayerById(action.layerId)?.let { updatedLayer ->
                        if (nextEditorSelection is EditorSelection.LayerSelected && (nextEditorSelection as EditorSelection.LayerSelected).layer.layerId == action.layerId) {
                            nextEditorSelection = EditorSelection.LayerSelected(
                                LayerProperties(updatedLayer.name, updatedLayer.isVisible, updatedLayer.id)
                            )
                        }
                    }
                }
                is PropertyUpdateAction.UpdateLayerVisibility -> {
                    nextTileMap = currentMap?.withUpdatedLayerProperties(
                        layerId = action.layerId,
                        newIsVisible = action.isVisible
                    )
                    nextTileMap?.getLayerById(action.layerId)?.let { updatedLayer ->
                        if (nextEditorSelection is EditorSelection.LayerSelected && (nextEditorSelection as EditorSelection.LayerSelected).layer.layerId == action.layerId) {
                            nextEditorSelection = EditorSelection.LayerSelected(
                                LayerProperties(updatedLayer.name, updatedLayer.isVisible, updatedLayer.id)
                            )
                        }
                    }
                }
            }

            currentState.copy(
                tileMap = nextTileMap,
                currentEditorSelection = nextEditorSelection,
                currentTileSet = nextCurrentTileSet,
                paletteError = nextPaletteError,
                isRequestingNewTileSetLoad = nextIsRequestingNewTileSetLoad,
                currentBrushId = nextCurrentBrushId,
                selectedTileIdInPalette = nextSelectedTileIdInPalette
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, nameSuggestion: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            val assumedWidth = currentState.newTileSetAssumedWidth
            val assumedHeight = currentState.newTileSetAssumedHeight
            var newPaletteError: String? = null
            var newCurrentTileSetInState: TileSet? = null
            var newSelectedTgIdInPalette: Int? = null
            var newBrushTgId: Int = currentState.currentBrushId
            var updatedMapInstance = currentMap
            var newEditorSelection: EditorSelection? = currentState.currentEditorSelection
            var newIsRequestingLoad = false

            try {
                if (assumedWidth <= 0 || assumedHeight <= 0) {
                    newPaletteError = "Assumed tile dimensions must be positive."
                    newIsRequestingLoad = true
                } else if (imageBitmap.width % assumedWidth == 0 && imageBitmap.height % assumedHeight == 0) {
                    val newTsId = currentMap?.nextTileSetIdCounter ?: 0
                    val newTileSetName = nameSuggestion.ifBlank { "Tileset $newTsId" }
                    val newColumns = imageBitmap.width / assumedWidth
                    val newRows = imageBitmap.height / assumedHeight
                    val newTotalTiles = newColumns * newRows
                    val newShape = if (assumedWidth == assumedHeight) TileShape.SQUARE else TileShape.RECTANGLE
                    val newTiles = (0 until newTotalTiles).associateWith { localId -> Tile(localId = localId) }

                    val newTileSet = TileSet(
                        id = newTsId, name = newTileSetName, tileSize = IntSize(assumedWidth, assumedHeight),
                        tiles = newTiles, sourceImage = imageBitmap, tileShape = newShape,
                        columns = newColumns, rows = newRows
                    )

                    newCurrentTileSetInState = newTileSet
                    if (newTileSet.totalTiles > 0) {
                        val firstTgId = composeGlobalTileId(newTsId, 0)
                        newSelectedTgIdInPalette = firstTgId
                        newBrushTgId = firstTgId
                    } else {
                        newSelectedTgIdInPalette = null
                        newPaletteError = "Tileset created, but it has no tiles based on current dimensions."
                    }

                    val baseMap = updatedMapInstance ?: TileMap.createEmpty(
                        canvasPixelWidth = currentState.editorCanvasActualSize.width.coerceAtLeast(INITIAL_CANVAS_WIDTH_PX),
                        canvasPixelHeight = currentState.editorCanvasActualSize.height.coerceAtLeast(INITIAL_CANVAS_HEIGHT_PX)
                    )
                    updatedMapInstance = baseMap.withTileSet(newTileSet)
                    newEditorSelection = EditorSelection.TileSetSelected(newTileSet)
                    newIsRequestingLoad = false
                    newPaletteError = null

                } else {
                    newPaletteError = "Image (${imageBitmap.width}x${imageBitmap.height}) not perfectly divisible by assumed tile size (${assumedWidth}x${assumedHeight})."
                    newIsRequestingLoad = true
                }
            } catch (e: Exception) {
                newPaletteError = "Error loading image for new tileset: ${e.message}"
                newIsRequestingLoad = true
                e.printStackTrace() // Good for debugging
            }

            currentState.copy(
                paletteError = newPaletteError,
                currentTileSet = newCurrentTileSetInState ?: currentState.currentTileSet,
                selectedTileIdInPalette = newSelectedTgIdInPalette,
                currentBrushId = newBrushTgId,
                tileMap = updatedMapInstance,
                currentEditorSelection = newEditorSelection,
                isRequestingNewTileSetLoad = newIsRequestingLoad
            )
        }
    }

    fun setActivePaletteTileSet(tileSet: TileSet) {
        _uiState.update {
            val firstTileLocalId = tileSet.tiles.keys.minOrNull() ?: 0
            val firstTileTgId = if (tileSet.totalTiles > 0 && tileSet.id != TileMap.EMPTY_TILE_ID) {
                composeGlobalTileId(tileSet.id, firstTileLocalId)
            } else TileMap.EMPTY_TILE_ID

            it.copy(
                currentTileSet = tileSet,
                currentEditorSelection = EditorSelection.TileSetSelected(tileSet),
                isRequestingNewTileSetLoad = false,
                paletteError = null,
                selectedTileIdInPalette = if (firstTileTgId != TileMap.EMPTY_TILE_ID) firstTileTgId else null,
                currentBrushId = firstTileTgId
            )
        }
    }

    fun updateNewTileSetAssumedDimensions(width: Int, height: Int) {
        _uiState.update {
            it.copy(
                newTileSetAssumedWidth = width.coerceAtLeast(1),
                newTileSetAssumedHeight = height.coerceAtLeast(1),
                paletteError = null // Clear errors when user is trying to fix dimensions
            )
        }
    }

    fun setPaletteError(message: String?) {
        _uiState.update { it.copy(paletteError = message) }
    }

    fun requestNewTileSetLoad() {
        _uiState.update {
            it.copy(
                isRequestingNewTileSetLoad = true,
                paletteError = null,
                newTileSetAssumedWidth = DEFAULT_NEW_TILESET_TILE_WIDTH,
                newTileSetAssumedHeight = DEFAULT_NEW_TILESET_TILE_HEIGHT
            )
        }
    }

    fun addNewLayer() {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState

            val newLayerTentativeId = currentMap.nextLayerIdCounter
            val existingLayerNames = currentMap.layers.map { it.name }.toSet()
            var newLayerName = "Layer $newLayerTentativeId"
            var suffix = 1
            while (existingLayerNames.contains(newLayerName)) {
                newLayerName = "Layer ${newLayerTentativeId}_${suffix++}"
            }

            val defaultTilePixelWidth = currentMap.layers.firstOrNull()?.tilePixelWidth
                ?: DEFAULT_TILE_PIXEL_WIDTH
            val defaultTilePixelHeight = currentMap.layers.firstOrNull()?.tilePixelHeight
                ?: DEFAULT_TILE_PIXEL_HEIGHT
            val defaultTileShape = currentMap.layers.firstOrNull()?.tileShape
                ?: TileShape.SQUARE

            val layerGridWidth = currentMap.baseGridLogicalWidth
                ?: (currentMap.canvasPixelWidth / defaultTilePixelWidth)
            val layerGridHeight = currentMap.baseGridLogicalHeight
                ?: (currentMap.canvasPixelHeight / defaultTilePixelHeight)

            val updatedMap = currentMap.withNewLayer(
                name = newLayerName,
                layerGridWidth = layerGridWidth.coerceAtLeast(1),
                layerGridHeight = layerGridHeight.coerceAtLeast(1),
                tilePixelWidth = defaultTilePixelWidth,
                tilePixelHeight = defaultTilePixelHeight,
                tileShape = defaultTileShape,
                isVisible = true,
                makeActive = true
            )

            val newActiveLayerId = updatedMap.activeLayerId
            val newActiveLayerFromMap = newActiveLayerId?.let { updatedMap.getLayerById(it) }

            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = if (newActiveLayerFromMap != null) {
                    EditorSelection.LayerSelected(
                        LayerProperties(
                            layerId = newActiveLayerFromMap.id,
                            name = newActiveLayerFromMap.name,
                            isVisible = newActiveLayerFromMap.isVisible
                        )
                    )
                } else {
                    EditorSelection.MapSelected(updatedMap) // Fallback
                },
                paletteError = null
            )
        }
    }

    fun selectLayer(layerId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val targetLayer = currentMap.getLayerById(layerId)
            if (targetLayer == null) {
                return@update currentState.copy(paletteError = "Layer ID $layerId not found.")
            }

            val mapToUpdate = if (currentMap.activeLayerId != layerId) {
                currentMap.withActiveLayer(layerId)
            } else {
                currentMap
            }

            currentState.copy(
                tileMap = mapToUpdate,
                currentEditorSelection = EditorSelection.LayerSelected(
                    LayerProperties(
                        layerId = targetLayer.id,
                        name = targetLayer.name,
                        isVisible = targetLayer.isVisible
                    )
                )
            )
        }
    }

    fun removeLayer(layerId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            if (currentMap.layers.none { it.id == layerId }) {
                return@update currentState.copy(paletteError = "Layer $layerId not found for removal.")
            }
            if (currentMap.layers.size <= 1) {
                return@update currentState.copy(paletteError = "Cannot remove the last layer.")
            }

            val updatedMap = currentMap.withoutLayer(layerId) // TileMap.withoutLayer handles active layer change
            val newSelection = if (updatedMap.activeLayerId != null) {
                updatedMap.getActiveLayer()?.let { activeLayer ->
                    EditorSelection.LayerSelected(
                        LayerProperties(activeLayer.name, activeLayer.isVisible, activeLayer.id)
                    )
                } ?: EditorSelection.MapSelected(updatedMap) // Should find active layer
            } else {
                EditorSelection.MapSelected(updatedMap) // No layers left or activeLayerId became null
            }

            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = newSelection,
                paletteError = null
            )
        }
    }

    // Helper functions for TGID manipulation (assuming they are defined elsewhere or should be here)
    // These might be part of a utility class or companion object in TileMap
    private fun composeGlobalTileId(tileSetId: Int, localTileId: Int): Int {
        // Example implementation, adjust if your TGID scheme is different
        return (tileSetId shl 16) or (localTileId and 0xFFFF)
    }

    private fun extractTileSetId(globalTileId: Int): Int {
        // Example implementation
        return (globalTileId shr 16) and 0xFFFF
    }

    private fun extractLocalTileId(globalTileId: Int): Int {
        // Example implementation
        return globalTileId and 0xFFFF
    }
}
