package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.menagerie.tilemap.model.EditorSelection.*
import org.menagerie.tilemap.view.toolbarViews.EditorTool // Assuming this path


// ViewModel specific defaults
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 32
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 32
const val INITIAL_CANVAS_WIDTH_PX = 2056
const val INITIAL_CANVAS_HEIGHT_PX = 2056

open class PlatformViewModel // Placeholder for potential platform-specific ViewModel base

data class TileMapEditorUiState(
    val tileMap: TileMap? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.EMPTY_TILE_ID, // Source for the active brush AND selection highlight in palette
    val currentTileSet: TileSet? = null, // The TileSet currently active/displayed in the palette view
    val currentEditorSelection: EditorSelection? = null, // From EditorSelection.kt
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT,
    val paletteError: String? = null,
    val isRequestingNewTileSetLoad: Boolean = false,
    val editorCanvasActualSize: IntSize = IntSize.Zero, // Actual size of the composable drawing area
    val transientPaletteSuccessMessage: String? = null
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
                currentEditorSelection = MapSelected(newMap),
                currentTileSet = null,
                currentBrushId = TileMap.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset,
                paletteError = null,
                transientPaletteSuccessMessage = null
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
                        currentEditorSelection = if (it.currentEditorSelection is MapSelected || it.currentEditorSelection == null) {
                            MapSelected(updatedMap)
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

    fun paintTile(layerIdFromCanvas: Int, xInLayerGrid: Int, yInLayerGrid: Int) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return
        val activeLayerIdFromMap = currentMap.activeLayerId

        if (activeLayerIdFromMap == null || layerIdFromCanvas != activeLayerIdFromMap) {
            if (currentState.currentTool != EditorTool.EYEDROPPER) {
                return
            }
        }

        val activeLayer = currentMap.getLayerById(activeLayerIdFromMap ?: layerIdFromCanvas) ?: return

        if (!activeLayer.isVisible && currentState.currentTool != EditorTool.EYEDROPPER) {
            return
        }
        if (currentState.currentTool == EditorTool.EYEDROPPER && !activeLayer.isVisible) {
            return
        }

        when (currentState.currentTool) {
            EditorTool.PENCIL -> {
                val brushTgId = currentState.currentBrushId
                if (brushTgId != TileMap.EMPTY_TILE_ID) {
                    val updatedMap = currentMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, brushTgId)
                    if (updatedMap !== currentMap) {
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
            }
            EditorTool.ERASER -> {
                val updatedMap = currentMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, TileMap.EMPTY_TILE_ID)
                if (updatedMap !== currentMap) {
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
            EditorTool.EYEDROPPER -> {
                val layerToPickFrom = currentMap.getLayerById(layerIdFromCanvas)
                if (layerToPickFrom == null || !layerToPickFrom.isVisible) return

                val clickedTgId = layerToPickFrom.getTileId(xInLayerGrid, yInLayerGrid)

                if (clickedTgId != TileMap.EMPTY_TILE_ID) {
                    val tsId = extractTileSetId(clickedTgId)
                    val sourceTileSet = currentMap.findTileSet(tsId)
                    if (sourceTileSet != null) {
                        _uiState.update {
                            it.copy(
                                currentBrushId = clickedTgId,
                                currentTileSet = sourceTileSet, // Eyedropper should switch the visible palette
                                currentEditorSelection = TileSetSelected(sourceTileSet),
                                currentTool = EditorTool.PENCIL, // Switch to pencil after picking
                                paletteError = null,
                                isRequestingNewTileSetLoad = false
                            )
                        }
                    } else {
                        _uiState.update { it.copy(paletteError = "Eyedropper: TileSet ID $tsId not found for tile $clickedTgId.") }
                    }
                }
            }
            EditorTool.BUCKET -> {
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
                    if (activeLayer.getTileId(cx, cy) == targetTileIdOnLayer) {
                        changes.add(Triple(cx, cy, brushTgId))
                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                if (activeLayer.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
                                    visited.add(neighbor)
                                    queue.add(neighbor)
                                }
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    val updatedMap = currentMap.withTilesAt(activeLayer.id, changes)
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
        }
    }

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
        val tileSetOfSelectedTile = currentMap?.findTileSet(tsId)

        if (tileSetOfSelectedTile != null && tileSetOfSelectedTile.getTileByLocalId(localId) != null) {
            _uiState.update {
                it.copy(
                    currentBrushId = globalTileId, // This is the primary action: set the brush
                    paletteError = null,
                    // IMPORTANT: When a tile is selected from a palette,
                    // that palette's tileset should become the `currentTileSet` for display.
                    currentTileSet = tileSetOfSelectedTile
                )
            }
        } else if (globalTileId == TileMap.EMPTY_TILE_ID) { // Allow selecting "empty" as a brush
            _uiState.update {
                it.copy(
                    currentBrushId = TileMap.EMPTY_TILE_ID,
                    paletteError = null
                    // currentTileSet remains unchanged when selecting empty tile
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
            val currentMap = currentState.tileMap ?: return@update updatedState

            when (newSelection) {
                is TileSetSelected -> {
                    val ts = newSelection.tileset // The TileSet selected in the toolbar
                    var updatedBrushTgId = currentState.currentBrushId // Start with the existing brush
                    val currentBrushTsId = if (updatedBrushTgId != TileMap.EMPTY_TILE_ID) extractTileSetId(updatedBrushTgId) else -1

                    // Determine if the brush *must* be changed:
                    // 1. If no brush is currently selected.
                    // 2. If the current brush's tileset is no longer valid/found in the map.
                    val forceBrushChange = updatedBrushTgId == TileMap.EMPTY_TILE_ID ||
                            (currentBrushTsId != -1 && currentMap.findTileSet(currentBrushTsId) == null)

                    if (forceBrushChange) {
                        if (ts.totalTiles > 0 && ts.id != TileMap.EMPTY_TILE_ID) {
                            // If we must change the brush, and the new tileset has tiles, pick its first one.
                            val firstTileLocalId = ts.tiles.keys.minOrNull() ?: 0
                            updatedBrushTgId = composeGlobalTileId(ts.id, firstTileLocalId)
                        } else {
                            // If we must change the brush, but the new tileset is empty, set brush to empty.
                            updatedBrushTgId = TileMap.EMPTY_TILE_ID
                        }
                    }
                    // If forceBrushChange is false, updatedBrushTgId remains the same as currentState.currentBrushId.

                    updatedState = updatedState.copy(
                        currentTileSet = ts, // Always update the displayed tileset
                        currentBrushId = updatedBrushTgId, // Update brush only if forced
                        paletteError = null,
                        transientPaletteSuccessMessage = null,
                        isRequestingNewTileSetLoad = false
                    )
                }
                is MapSelected -> {
                    if (currentMap.activeLayerId == null && currentMap.layers.isNotEmpty()) {
                        val firstLayerId = currentMap.layers.first().id
                        val mapWithActiveLayer = currentMap.withActiveLayer(firstLayerId)
                        updatedState = updatedState.copy(
                            tileMap = mapWithActiveLayer,
                            currentEditorSelection = MapSelected(mapWithActiveLayer)
                        )
                    }
                    if (updatedState.tileMap?.tileSets?.isEmpty() == true) {
                        updatedState = updatedState.copy(
                            isRequestingNewTileSetLoad = true,
                            currentTileSet = null,
                            currentBrushId = TileMap.EMPTY_TILE_ID,
                            paletteError = null,
                            transientPaletteSuccessMessage = null,
                        )
                    } else if (updatedState.currentTileSet == null && updatedState.tileMap?.tileSets?.isNotEmpty() == true) {
                        updatedState.tileMap.tileSets.values.firstOrNull()?.let { ts ->
                            var newBrushTgId = TileMap.EMPTY_TILE_ID
                            if (ts.totalTiles > 0) {
                                val firstLocalId = ts.tiles.keys.minOrNull() ?: 0
                                newBrushTgId = composeGlobalTileId(ts.id, firstLocalId)
                            }
                            updatedState = updatedState.copy(
                                currentTileSet = ts,
                                currentBrushId = newBrushTgId,
                                isRequestingNewTileSetLoad = false
                            )
                        }
                    }
                }
                is LayerSelected -> {
                    if (currentMap.activeLayerId != newSelection.layer.layerId) {
                        if (currentMap.layers.any { l -> l.id == newSelection.layer.layerId }) {
                            val mapWithActiveLayer = currentMap.withActiveLayer(newSelection.layer.layerId)
                            updatedState = updatedState.copy(tileMap = mapWithActiveLayer)
                        } else {
                            val currentActiveLayer = currentMap.getActiveLayer()
                            updatedState = if (currentActiveLayer != null) {
                                updatedState.copy(currentEditorSelection = LayerSelected(
                                    LayerProperties(currentActiveLayer.name, currentActiveLayer.isVisible, currentActiveLayer.id)
                                ))
                            } else {
                                updatedState.copy(currentEditorSelection = MapSelected(currentMap))
                            }
                        }
                    }
                }
                is TileInstanceSelected -> {
                    // Placeholder for future logic
                }
            }
            updatedState
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            // Early exit if no map is loaded for most actions, except for updating map size (which can create a map)
            // or updating default new tileset dimensions (which is a global setting).
            if (currentMap == null &&
                action !is PropertyUpdateAction.UpdateMapSize &&
                action !is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions // Allow this action even if map is null
            ) {
                return@update currentState
            }

            var nextTileMap: TileMap? = currentMap
            var nextEditorSelection: EditorSelection? = currentState.currentEditorSelection
            var nextCurrentTileSet: TileSet? = currentState.currentTileSet
            var nextPaletteError: String? = currentState.paletteError // Preserve existing error unless overwritten
            var nextIsRequestingNewTileSetLoad = currentState.isRequestingNewTileSetLoad
            var nextCurrentBrushId = currentState.currentBrushId
            // --- MODIFICATION START ---
            // Declare these to be updated by the new action
            var nextNewTileSetAssumedWidth = currentState.newTileSetAssumedWidth
            var nextNewTileSetAssumedHeight = currentState.newTileSetAssumedHeight
            // --- MODIFICATION END ---


            when (action) {
                is PropertyUpdateAction.UpdateMapSize -> {
                    val updatedMap = (nextTileMap ?: TileMap.createEmpty(
                        canvasPixelWidth = action.newWidth,
                        canvasPixelHeight = action.newHeight
                    )
                            ).withCanvasSize(action.newWidth, action.newHeight)
                    nextTileMap = updatedMap
                    nextEditorSelection = MapSelected(updatedMap)
                    // If this is the first map creation, and it has no tilesets, request one.
                    if (updatedMap.tileSets.isEmpty()) {
                        nextIsRequestingNewTileSetLoad = true
                        // newTileSetAssumedWidth/Height will use current values (or defaults if never changed)
                    }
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
                            nextTileMap = currentMap?.withTileSet(updatedTs)

                            if (nextCurrentTileSet?.id == action.tileSetId) nextCurrentTileSet = updatedTs
                            if (nextEditorSelection is TileSetSelected && nextEditorSelection.tileset.id == action.tileSetId) {
                                nextEditorSelection = TileSetSelected(updatedTs)
                            }

                            if (extractTileSetId(nextCurrentBrushId) == action.tileSetId && extractLocalTileId(nextCurrentBrushId) >= updatedTs.totalTiles) {
                                nextCurrentBrushId = TileMap.EMPTY_TILE_ID
                            }

                            // This part was updating the *global default* assumed dimensions when a *specific* tileset's dimensions were updated.
                            // This seems like a side-effect we might not want.
                            // The global defaults should only be changed by the specific UpdateDefaultNewTileSetDimensions action.
                            // I'm commenting it out based on our current goal.
                            /*
                            _uiState.value = _uiState.value.copy(
                                newTileSetAssumedWidth = action.newTileWidth,
                                newTileSetAssumedHeight = action.newTileHeight
                            )
                            */
                            nextIsRequestingNewTileSetLoad = false // Successfully updated/loaded a tileset (implicitly)
                            nextPaletteError = null
                        } else {
                            nextPaletteError = "Image (${sourceImg.width}x${sourceImg.height}) not divisible by new tile size (${action.newTileWidth}x${action.newTileHeight})."
                        }
                    }
                }
                is PropertyUpdateAction.UpdateLayerTilePixelSize -> {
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
                            if (nextEditorSelection is LayerSelected && nextEditorSelection.layer.layerId == action.layerId) {
                                nextEditorSelection = LayerSelected(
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
                        if (nextEditorSelection is TileSetSelected && (nextEditorSelection as TileSetSelected).tileset.id == action.tileSetId) {
                            nextEditorSelection = TileSetSelected(updatedTs)
                        }
                    } ?: run { nextPaletteError = "Tileset ${action.tileSetId} not found for name update." }
                }
                is PropertyUpdateAction.UpdateLayerName -> {
                    nextTileMap = currentMap?.withUpdatedLayerProperties(
                        layerId = action.layerId,
                        newName = action.newName.ifBlank { "Layer ${action.layerId}" }
                    )
                    nextTileMap?.getLayerById(action.layerId)?.let { updatedLayer ->
                        if (nextEditorSelection is LayerSelected && (nextEditorSelection as LayerSelected).layer.layerId == action.layerId) {
                            nextEditorSelection = LayerSelected(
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
                        if (nextEditorSelection is LayerSelected && (nextEditorSelection as LayerSelected).layer.layerId == action.layerId) {
                            nextEditorSelection = LayerSelected(
                                LayerProperties(updatedLayer.name, updatedLayer.isVisible, updatedLayer.id)
                            )
                        }
                    }
                }
                is PropertyUpdateAction.UpdateLayerGridSize -> {
                    if (currentMap?.getLayerById(action.layerId) == null) {
                        nextPaletteError = "Layer ${action.layerId} not found to update grid size for."
                    } else if (action.newGridWidth <= 0 || action.newGridHeight <= 0) {
                        nextPaletteError = "Layer grid dimensions must be positive numbers."
                    } else {
                        nextTileMap = currentMap.withUpdatedLayerProperties(
                            layerId = action.layerId,
                            newLayerGridWidth = action.newGridWidth,
                            newLayerGridHeight = action.newGridHeight
                        )
                        nextTileMap?.getLayerById(action.layerId)?.let { updatedLayer ->
                            if (nextEditorSelection is LayerSelected &&
                                (nextEditorSelection as LayerSelected).layer.layerId == action.layerId) {
                                nextEditorSelection = LayerSelected(
                                    LayerProperties(updatedLayer.name, updatedLayer.isVisible, updatedLayer.id)
                                )
                            }
                        }
                    }
                }
                // --- MODIFICATION START ---
                is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions -> {
                    if (action.newDefaultWidth > 0 && action.newDefaultHeight > 0) {
                        nextNewTileSetAssumedWidth = action.newDefaultWidth
                        nextNewTileSetAssumedHeight = action.newDefaultHeight
                        nextPaletteError = null // Clear any previous error if dimensions are valid
                    } else {
                        nextPaletteError = "Default tile dimensions must be positive."
                    }
                    // This action does not directly change the map, selection, or current tileset
                }
                // --- MODIFICATION END ---
            }

            currentState.copy(
                tileMap = nextTileMap,
                currentEditorSelection = nextEditorSelection,
                currentTileSet = nextCurrentTileSet,
                paletteError = nextPaletteError,
                isRequestingNewTileSetLoad = nextIsRequestingNewTileSetLoad,
                currentBrushId = nextCurrentBrushId,
                // --- MODIFICATION START ---
                newTileSetAssumedWidth = nextNewTileSetAssumedWidth,
                newTileSetAssumedHeight = nextNewTileSetAssumedHeight
                // --- MODIFICATION END ---
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, nameSuggestion: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            val assumedWidth = currentState.newTileSetAssumedWidth
            val assumedHeight = currentState.newTileSetAssumedHeight

            var newPaletteError: String? = null
            var newSuccessMessage: String? = null
            var newCurrentTileSetInState: TileSet? = null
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
                        newBrushTgId = firstTgId
                        newSuccessMessage = "Tileset '${newTileSet.name}' loaded successfully!"
                        newPaletteError = null
                        newIsRequestingLoad = false
                    } else {
                        newPaletteError = "Tileset '${newTileSet.name}' created, but it has no tiles. Adjust dimensions."
                        newBrushTgId = TileMap.EMPTY_TILE_ID
                        newIsRequestingLoad = true
                    }

                    val baseMap = updatedMapInstance ?: TileMap.createEmpty(
                        canvasPixelWidth = currentState.editorCanvasActualSize.width.coerceAtLeast(INITIAL_CANVAS_WIDTH_PX),
                        canvasPixelHeight = currentState.editorCanvasActualSize.height.coerceAtLeast(INITIAL_CANVAS_HEIGHT_PX)
                    )
                    updatedMapInstance = baseMap.withTileSet(newTileSet)
                    newEditorSelection = EditorSelection.TileSetSelected(newTileSet)

                } else {
                    newPaletteError = "Image (${imageBitmap.width}x${imageBitmap.height}) not perfectly divisible by assumed tile size (${assumedWidth}x${assumedHeight})."
                    newIsRequestingLoad = true
                }
            } catch (e: Exception) {
                newPaletteError = "Error loading image for new tileset: ${e.message?.take(150) ?: "Unknown error"}"
                newIsRequestingLoad = true
                e.printStackTrace()
            }

            currentState.copy(
                paletteError = newPaletteError,
                transientPaletteSuccessMessage = newSuccessMessage,
                currentTileSet = newCurrentTileSetInState ?: currentState.currentTileSet,
                currentBrushId = newBrushTgId,
                tileMap = updatedMapInstance,
                currentEditorSelection = newEditorSelection,
                isRequestingNewTileSetLoad = newIsRequestingLoad
            )
        }
    }


    fun setActivePaletteTileSet(tileSet: TileSet) {
        _uiState.update {
            it.copy(
                currentTileSet = tileSet,
                currentEditorSelection = TileSetSelected(tileSet),
                isRequestingNewTileSetLoad = false,
                paletteError = null,
                transientPaletteSuccessMessage = null
                // currentBrushId is NOT changed here.
            )
        }
    }

    fun updateNewTileSetAssumedDimensions(width: Int, height: Int) {
        _uiState.update {
            it.copy(
                newTileSetAssumedWidth = width.coerceAtLeast(1),
                newTileSetAssumedHeight = height.coerceAtLeast(1),
                paletteError = null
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
                transientPaletteSuccessMessage = null,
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
            // val defaultTileShape = currentMap.layers.firstOrNull()?.tileShape // This was in your snippet, but not used in the next lines.
            //    ?: TileShape.SQUARE

            val layerGridWidth = currentMap.baseGridLogicalWidth
                ?: (currentMap.canvasPixelWidth / defaultTilePixelWidth).coerceAtLeast(1) // Added coerceAtLeast(1)
            val layerGridHeight = currentMap.baseGridLogicalHeight
                ?: (currentMap.canvasPixelHeight / defaultTilePixelHeight).coerceAtLeast(1) // Added coerceAtLeast(1)

            val updatedMap = currentMap.withNewLayer(
                name = newLayerName,
                layerGridWidth = layerGridWidth,
                layerGridHeight = layerGridHeight,
                tilePixelWidth = defaultTilePixelWidth, // Assuming new layers should also get these
                tilePixelHeight = defaultTilePixelHeight // Assuming new layers should also get these
            )

            val newLayer = updatedMap.getLayerById(newLayerTentativeId) // Get the newly created layer
            val newSelection = if (newLayer != null) {
                LayerSelected(LayerProperties(newLayer.name, newLayer.isVisible, newLayer.id))
            } else {
                currentState.currentEditorSelection // fallback, though should not happen
            }

            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = newSelection // Select the new layer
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

}
