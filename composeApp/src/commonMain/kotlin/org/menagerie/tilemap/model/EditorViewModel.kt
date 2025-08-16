package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.menagerie.tilemap.model.EditorSelection.*
import org.menagerie.tilemap.view.toolbarViews.EditorTool

// Assuming these are your actual default values.
// Please adjust them if they are defined elsewhere or have different values.
const val DEFAULT_TILE_PIXEL_SIZE = 32 // Example default
const val DEFAULT_MAP_WIDTH_TILES = 20 // Example default
const val DEFAULT_MAP_HEIGHT_TILES = 15 // Example default
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16 // Example default
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16 // Example default

open class PlatformViewModel // Placeholder for actual ViewModel class if using a library

data class TileMapEditorUiState(
    val tileMap: TileMap? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.EMPTY_TILE_ID,
    val selectedTileIdInPalette: Int? = null,
    val currentTileSet: TileSet? = null,
    val currentEditorSelection: EditorSelection? = null,
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT,
    val paletteError: String? = null,
    val isRequestingNewTileSetLoad: Boolean = false,
    val canvasSize: IntSize = IntSize.Zero
)

class TileMapEditorViewModel : PlatformViewModel() {



    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

    init {
        createNewTileMap()
    }

    private fun createNewTileMap() {
        val newMap = TileMap.createEmpty(
            width = DEFAULT_MAP_WIDTH_TILES,
            height = DEFAULT_MAP_HEIGHT_TILES,
            tilePixelWidth = DEFAULT_TILE_PIXEL_SIZE,
            tilePixelHeight = DEFAULT_TILE_PIXEL_SIZE,
            tileShape = TileShape.SQUARE // Assuming SQUARE is a sensible default
        )

        _uiState.update {
            it.copy(
                tileMap = newMap, // or mapWithLayer if you added a layer manually
                currentEditorSelection = EditorSelection.MapSelected(newMap),
                currentTileSet = null,
                selectedTileIdInPalette = null,
                currentBrushId = TileMap.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = true
            )
        }
    }

    fun onCanvasReady(canvasActualSize: IntSize) {
        _uiState.update { it.copy(canvasSize = canvasActualSize) }
        if (_uiState.value.tileMap == null) {
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if (canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = (canvasWidthPx / (_uiState.value.tileMap?.tileWidthPx ?: DEFAULT_TILE_PIXEL_SIZE)).coerceAtLeast(1)
                val numTilesY = (canvasHeightPx / (_uiState.value.tileMap?.tileHeightPx ?: DEFAULT_TILE_PIXEL_SIZE)).coerceAtLeast(1)

                val newTileMap = TileMap.createEmpty(
                    width = numTilesX,
                    height = numTilesY,
                    tilePixelWidth = _uiState.value.tileMap?.tileWidthPx ?: DEFAULT_TILE_PIXEL_SIZE,
                    tilePixelHeight = _uiState.value.tileMap?.tileHeightPx ?: DEFAULT_TILE_PIXEL_SIZE,
                    tileShape = _uiState.value.tileMap?.tileShape ?: TileShape.SQUARE
                )
                _uiState.update {
                    it.copy(
                        tileMap = newTileMap,
                        currentEditorSelection = EditorSelection.MapSelected(newTileMap),
                        isRequestingNewTileSetLoad = true
                    )
                }
            }
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(currentTool = tool) }
    }

    fun paintTile(x: Int, y: Int) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return
        val currentTool = currentState.currentTool
        val brushTgId = currentState.currentBrushId
        val layerIndex = 0 // TODO: Make layer selectable, or use a currentLayerIndex from state

        currentMap.layers.getOrNull(layerIndex)?.let { layer ->
            when (currentTool) {
                EditorTool.PENCIL -> {
                    if (brushTgId != TileMap.EMPTY_TILE_ID && layer.getTileId(x, y) != brushTgId) {
                        val updatedMap = currentMap.withTileAt(layerIndex, x, y, brushTgId)
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
                EditorTool.ERASER -> {
                    if (layer.getTileId(x, y) != TileMap.EMPTY_TILE_ID) {
                        val updatedMap = currentMap.withTileAt(layerIndex, x, y, TileMap.EMPTY_TILE_ID)
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
                EditorTool.EYEDROPPER -> {
                    val clickedTgId = layer.getTileId(x, y)
                    if (clickedTgId != null && clickedTgId != TileMap.EMPTY_TILE_ID) {
                        val tsId = extractTileSetId(clickedTgId)
                        val sourceTileSet = currentMap.findTileSet(tsId)
                        if (sourceTileSet != null) {
                            _uiState.update {
                                it.copy(
                                    currentBrushId = clickedTgId,
                                    selectedTileIdInPalette = clickedTgId,
                                    currentTileSet = sourceTileSet,
                                    currentEditorSelection = EditorSelection.TileSetSelected(sourceTileSet),
                                    currentTool = EditorTool.PENCIL,
                                    isRequestingNewTileSetLoad = false,
                                    paletteError = null
                                )
                            }
                        } else {
                            // TODO: Consider setting a paletteError to inform the user
                            println("Error: Eyedropper picked TGID $clickedTgId but TileSet ID $tsId not found.")
                        }
                    }
                }
                EditorTool.BUCKET -> {
                    val targetTileId = layer.getTileId(x, y)
                    val newTileIdForBucket = currentState.currentBrushId

                    if (targetTileId == newTileIdForBucket ||
                        (targetTileId == TileMap.EMPTY_TILE_ID && newTileIdForBucket == TileMap.EMPTY_TILE_ID) ||
                        targetTileId == null
                    ) {
                        return@let
                    }

                    val queue: ArrayDeque<Pair<Int, Int>> = ArrayDeque() // Use ArrayDeque directly
                    val visited = mutableSetOf<Pair<Int, Int>>()
                    // val tilesToChange = mutableListOf<Pair<Int, Int>>() // Not directly needed if using withTilesAt

                    queue.add(Pair(x, y))
                    visited.add(Pair(x, y))

                    val changesForMap = mutableListOf<Triple<Int, Int, Int>>()

                    while (queue.isNotEmpty()) {
                        val (currentX, currentY) = queue.removeFirst()
                        val currentTileValueOnMap = layer.getTileId(currentX, currentY)

                        if (currentTileValueOnMap == targetTileId) {
                            changesForMap.add(Triple(currentX, currentY, newTileIdForBucket))
                            val neighbors = getNeighbors(
                                currentX, currentY,
                                currentMap.mapWidth, currentMap.mapHeight, currentMap.tileShape
                            )
                            for (neighbor in neighbors) {
                                if (!visited.contains(neighbor)) {
                                    val neighborTileId = layer.getTileId(neighbor.first, neighbor.second)
                                    if (neighborTileId == targetTileId) {
                                        visited.add(neighbor)
                                        queue.add(neighbor)
                                    }
                                }
                            }
                        }
                    }

                    if (changesForMap.isNotEmpty()) {
                        val updatedMap = currentMap.withTilesAt(layerIndex, changesForMap)
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
            }
        }
    }

    fun selectPaletteTile(localTileId: Int, selectedTileset: TileSet) {
        val globalTileId = composeGlobalTileId(selectedTileset.id, localTileId)
        _uiState.update { currentState ->
            currentState.copy(
                selectedTileIdInPalette = globalTileId,
                currentBrushId = globalTileId,
                paletteError = null
            )
        }
    }

    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            when (newSelection) {
                is EditorSelection.TileSetSelected -> {
                    if (!currentState.isRequestingNewTileSetLoad) {
                        val firstTileLocalId = newSelection.tileset.tiles.keys.minOrNull() ?: 0
                        val firstTileTgId = composeGlobalTileId(newSelection.tileset.id, firstTileLocalId)
                        updatedState = updatedState.copy(
                            currentTileSet = newSelection.tileset,
                            selectedTileIdInPalette = firstTileTgId,
                            currentBrushId = firstTileTgId,
                            paletteError = null,
                            isRequestingNewTileSetLoad = false
                        )
                    }
                }
                is EditorSelection.MapSelected -> {
                    if (!currentState.isRequestingNewTileSetLoad && currentState.tileMap?.tileSets?.isNotEmpty() == true) {
                        val activeOrFirstTileset = currentState.currentTileSet ?: currentState.tileMap.tileSets.values.firstOrNull()
                        activeOrFirstTileset?.let { ts ->
                            val firstTileLocalId = ts.tiles.keys.minOrNull() ?: 0
                            val firstTileTgId = composeGlobalTileId(ts.id, firstTileLocalId)
                            updatedState = updatedState.copy(
                                currentTileSet = ts,
                                selectedTileIdInPalette = firstTileTgId,
                                currentBrushId = firstTileTgId
                                // isRequestingNewTileSetLoad remains false
                            )
                        }
                    } else if (currentState.tileMap?.tileSets?.isEmpty() == true || currentState.isRequestingNewTileSetLoad) {
                        updatedState = updatedState.copy(
                            currentTileSet = null,
                            isRequestingNewTileSetLoad = true,
                            selectedTileIdInPalette = null, // Clear selection when no tileset active
                            // currentBrushId = TileMap.EMPTY_TILE_ID // Optionally clear brush
                        )
                    }
                }
                else -> { /* No specific handling needed for other selection types here */ }
            }
            updatedState
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            var nextTileMap: TileMap? = currentState.tileMap
            var nextEditorSelection: EditorSelection? = currentState.currentEditorSelection
            var nextCurrentTileSet: TileSet? = currentState.currentTileSet
            var nextPaletteError: String? = currentState.paletteError
            var nextNewTileSetAssumedWidth: Int = currentState.newTileSetAssumedWidth
            var nextNewTileSetAssumedHeight: Int = currentState.newTileSetAssumedHeight
            var nextIsRequestingNewTileSetLoad: Boolean = currentState.isRequestingNewTileSetLoad
            var nextCurrentBrushId: Int = currentState.currentBrushId
            var nextSelectedTileIdInPalette: Int? = currentState.selectedTileIdInPalette

            when (action) {
                is PropertyUpdateAction.UpdateMapSize -> {
                    val currentMap = currentState.tileMap
                    val newTileMap = if (currentMap == null) {
                        TileMap.createEmpty(
                            width = action.newWidth,
                            height = action.newHeight,
                            tilePixelWidth = currentState.tileMap?.tileWidthPx ?: DEFAULT_TILE_PIXEL_SIZE,
                            tilePixelHeight = currentState.tileMap?.tileHeightPx ?: DEFAULT_TILE_PIXEL_SIZE,
                            tileShape = currentState.tileMap?.tileShape ?: TileShape.SQUARE
                        )
                    } else {
                        TileMap.createResized(
                            originalMap = currentMap,
                            newWidth = action.newWidth,
                            newHeight = action.newHeight
                        )
                    }
                    nextTileMap = newTileMap
                    nextEditorSelection = MapSelected(newTileMap)
                }

                is PropertyUpdateAction.UpdateMapTilePixelSize -> {
                    currentState.tileMap?.let { currentMap ->
                        val newTileMap = currentMap.copy(
                            tileWidthPx = action.newTileWidthPx,
                            tileHeightPx = action.newTileHeightPx
                        )
                        nextTileMap = newTileMap
                        if (nextEditorSelection is EditorSelection.MapSelected) {
                            nextEditorSelection = MapSelected(newTileMap)
                        }
                    }
                }

                is PropertyUpdateAction.UpdateTileSetDimensions -> {
                    currentState.tileMap?.let { currentMapInstance ->
                        val targetTsId = action.tileSetId
                        val newTileW = action.newTileWidth
                        val newTileH = action.newTileHeight
                        val newShape = action.newShape

                        currentMapInstance.tileSets[targetTsId]?.let { originalTileSet ->
                            originalTileSet.sourceImage?.let { img ->
                                if (newTileW <= 0 || newTileH <= 0) {
                                    nextPaletteError = "Tile dimensions must be positive."
                                } else if (img.width % newTileW == 0 && img.height % newTileH == 0) {
                                    val newCols = img.width / newTileW
                                    val newRows = img.height / newTileH
                                    val newTotalTiles = newCols * newRows

                                    val newTilesMap = (0 until newTotalTiles).associateWith { localId ->
                                        Tile(
                                            localId = localId,
                                            properties = originalTileSet.tiles[localId]?.properties ?: emptyMap(),
                                            image = null
                                        )
                                    }

                                    val updatedTsInstance = originalTileSet.copy(
                                        tileSize = IntSize(newTileW, newTileH),
                                        tiles = newTilesMap,
                                        columns = newCols,
                                        rows = newRows,
                                        tileShape = newShape
                                    )

                                    val newTileSetsMapForMap = currentMapInstance.tileSets.toMutableMap()
                                    newTileSetsMapForMap[targetTsId] = updatedTsInstance
                                    var tempUpdatedMap = currentMapInstance.copy(tileSets = newTileSetsMapForMap)

                                    val updatedLayers = tempUpdatedMap.layers.map { layer ->
                                        val newLayerData = layer.data.copyOf()
                                        var layerDataChanged = false
                                        for (i in newLayerData.indices) {
                                            val tgIdOnMap = newLayerData[i]
                                            if (tgIdOnMap != TileMap.EMPTY_TILE_ID) {
                                                if (extractTileSetId(tgIdOnMap) == targetTsId) {
                                                    if (extractLocalTileId(tgIdOnMap) >= newTotalTiles) {
                                                        newLayerData[i] = TileMap.EMPTY_TILE_ID
                                                        layerDataChanged = true
                                                    }
                                                }
                                            }
                                        }
                                        if (layerDataChanged) layer.copy(data = newLayerData) else layer
                                    }
                                    nextTileMap = tempUpdatedMap.copy(layers = updatedLayers)

                                    if (nextCurrentTileSet?.id == targetTsId) {
                                        nextCurrentTileSet = updatedTsInstance
                                    }
                                    if (nextEditorSelection is EditorSelection.TileSetSelected && (nextEditorSelection as EditorSelection.TileSetSelected).tileset.id == targetTsId) {
                                        nextEditorSelection = TileSetSelected(updatedTsInstance)
                                    }

                                    if (extractTileSetId(currentState.currentBrushId) == targetTsId) {
                                        if (extractLocalTileId(currentState.currentBrushId) >= newTotalTiles) {
                                            nextCurrentBrushId = TileMap.EMPTY_TILE_ID
                                            nextSelectedTileIdInPalette = null
                                        }
                                    }
                                    currentState.selectedTileIdInPalette?.let { selectedTgId ->
                                        if (extractTileSetId(selectedTgId) == targetTsId &&
                                            extractLocalTileId(selectedTgId) >= newTotalTiles) {
                                            nextSelectedTileIdInPalette = null
                                        }
                                    }
                                    nextNewTileSetAssumedWidth = newTileW
                                    nextNewTileSetAssumedHeight = newTileH
                                    nextPaletteError = null
                                    nextIsRequestingNewTileSetLoad = false // Successfully updated
                                } else {
                                    nextPaletteError = "Image (${img.width}x${img.height}) not divisible by ${newTileW}x$newTileH."
                                    nextIsRequestingNewTileSetLoad = true // Keep drop area open for fix
                                }
                            } ?: run {
                                nextPaletteError = "Source image missing for Tileset ID $targetTsId. Cannot resize."
                                nextIsRequestingNewTileSetLoad = true
                            }
                        } ?: run {
                            nextPaletteError = "Tileset with ID $targetTsId not found."
                            nextIsRequestingNewTileSetLoad = true
                        }
                    } ?: run {
                        nextPaletteError = "No map loaded to update a tileset for."
                        nextIsRequestingNewTileSetLoad = true
                    }
                }
                is PropertyUpdateAction.UpdateTileSetName -> {
                    currentState.tileMap?.let { currentMapInstance ->
                        currentMapInstance.tileSets[action.tileSetId]?.let { originalTileSet ->
                            // Ensure the new name is not blank, provide a fallback if it is.
                            val validatedNewName = action.newName.ifBlank { "Tileset_${action.tileSetId}" }

                            val updatedTileSet = originalTileSet.copy(name = validatedNewName)

                            val newTileSetsMap = currentMapInstance.tileSets.toMutableMap()
                            newTileSetsMap[action.tileSetId] = updatedTileSet
                            nextTileMap = currentMapInstance.copy(tileSets = newTileSetsMap)

                            // If the updated tileset is the currently active one in the palette/selection
                            if (nextCurrentTileSet?.id == action.tileSetId) {
                                nextCurrentTileSet = updatedTileSet
                            }
                            if (nextEditorSelection is EditorSelection.TileSetSelected &&
                                (nextEditorSelection as TileSetSelected).tileset.id == action.tileSetId
                            ) {
                                nextEditorSelection = EditorSelection.TileSetSelected(updatedTileSet)
                            }
                            nextPaletteError = null // Clear any potential previous error
                        } ?: run {
                            // Tileset ID not found, should ideally not happen if UI is correct
                            nextPaletteError = "Error: Tileset with ID ${action.tileSetId} not found for name update."
                            println("Error: Tileset with ID ${action.tileSetId} not found for name update.")
                        }
                    } ?: run {
                        // No map loaded
                        nextPaletteError = "No map loaded to update tileset name."
                        println("Error: No map loaded to update tileset name.")
                    }
                }
            }

            currentState.copy(
                tileMap = nextTileMap,
                currentEditorSelection = nextEditorSelection,
                currentTileSet = nextCurrentTileSet,
                paletteError = nextPaletteError,
                newTileSetAssumedWidth = nextNewTileSetAssumedWidth,
                newTileSetAssumedHeight = nextNewTileSetAssumedHeight,
                isRequestingNewTileSetLoad = nextIsRequestingNewTileSetLoad,
                currentBrushId = nextCurrentBrushId,
                selectedTileIdInPalette = nextSelectedTileIdInPalette
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, name: String) {
        _uiState.update { currentState ->
            val assumedWidth = currentState.newTileSetAssumedWidth
            val assumedHeight = currentState.newTileSetAssumedHeight
            var newPaletteError: String? = null
            var newCurrentTileSetInState: TileSet? = null
            var newSelectedTgIdInPalette: Int? = null
            var newBrushTgId: Int = currentState.currentBrushId
            var updatedMapInstance = currentState.tileMap
            var newEditorSelection: EditorSelection? = currentState.currentEditorSelection // Preserve current selection unless tileset is loaded
            var newIsRequestingNewTileSetLoad = true // Default to true, set to false on success

            try {
                if (assumedWidth <= 0 || assumedHeight <= 0) {
                    newPaletteError = "Assumed tile dimensions must be positive."
                } else if (imageBitmap.width % assumedWidth == 0 && imageBitmap.height % assumedHeight == 0) {
                    val cols = imageBitmap.width / assumedWidth
                    val rows = imageBitmap.height / assumedHeight
                    val tilesForNewSet = (0 until (cols * rows)).associateWith { localId ->
                        Tile(localId = localId, image = null, properties = emptyMap())
                    }

                    val newTsId = updatedMapInstance?.nextTileSetIdCounter ?: 0
                    val newTileSetName = name
                    val newTileSetShape = if (assumedWidth == assumedHeight) TileShape.SQUARE else TileShape.RECTANGLE

                    val newTileSet = TileSet(
                        id = newTsId,
                        name = newTileSetName,
                        tileSize = IntSize(assumedWidth, assumedHeight),
                        tiles = tilesForNewSet,
                        sourceImage = imageBitmap,
                        columns = cols,
                        rows = rows,
                        tileShape = newTileSetShape
                    )

                    newCurrentTileSetInState = newTileSet
                    if (newTileSet.totalTiles > 0) {
                        val firstTgIdInNewSet = composeGlobalTileId(newTsId, 0) // First tile localID is 0
                        newSelectedTgIdInPalette = firstTgIdInNewSet
                        newBrushTgId = firstTgIdInNewSet
                    } else {
                        newSelectedTgIdInPalette = null
                        // newBrushTgId = TileMap.EMPTY_TILE_ID; // Or keep current brush
                    }

                    val baseMap = updatedMapInstance ?: TileMap.createEmpty(
                        width = DEFAULT_MAP_WIDTH_TILES, // Sensible default map size
                        height = DEFAULT_MAP_HEIGHT_TILES,
                        tilePixelWidth = assumedWidth, // Use new tileset's dimensions for a new map
                        tilePixelHeight = assumedHeight,
                        tileShape = newTileSetShape
                    )

                    updatedMapInstance = baseMap.copy(
                        tileSets = baseMap.tileSets + (newTsId to newTileSet),
                        nextTileSetIdCounter = newTsId + 1
                    )

                    newEditorSelection = EditorSelection.TileSetSelected(newTileSet)
                    newPaletteError = null
                    newIsRequestingNewTileSetLoad = false // Success!

                } else {
                    newPaletteError = "Image dimensions (${imageBitmap.width}x${imageBitmap.height}) " +
                            "not divisible by assumed size (${assumedWidth}x$assumedHeight)."
                }
            } catch (e: Exception) {
                newPaletteError = "Error processing image: ${e.message}"
                e.printStackTrace()
            }

            currentState.copy(
                paletteError = newPaletteError,
                currentTileSet = newCurrentTileSetInState ?: currentState.currentTileSet,
                selectedTileIdInPalette = newSelectedTgIdInPalette,
                currentBrushId = newBrushTgId,
                tileMap = updatedMapInstance,
                currentEditorSelection = newEditorSelection,
                isRequestingNewTileSetLoad = newIsRequestingNewTileSetLoad
            )
        }
    }

    fun setActivePaletteTileSet(tileSet: TileSet) {
        _uiState.update {
            val firstTileLocalId = tileSet.tiles.keys.minOrNull() ?: 0
            val firstTileTgId = composeGlobalTileId(tileSet.id, firstTileLocalId)
            it.copy(
                currentTileSet = tileSet,
                currentEditorSelection = EditorSelection.TileSetSelected(tileSet),
                isRequestingNewTileSetLoad = false,
                paletteError = null,
                selectedTileIdInPalette = firstTileTgId,
                currentBrushId = firstTileTgId
            )
        }
    }

    fun requestNewTileSetLoad() {
        _uiState.update {
            it.copy(
                isRequestingNewTileSetLoad = true,
                currentTileSet = null,
                paletteError = null,
                selectedTileIdInPalette = null, // Clear palette selection
                // currentBrushId = TileMap.EMPTY_TILE_ID // Optionally clear brush
                // currentEditorSelection = it.tileMap?.let { map -> EditorSelection.MapSelected(map) } ?: it.currentEditorSelection // Or select map
            )
        }
    }

    fun setPaletteError(message: String?) {
        // When setting an error, usually implies the user needs to retry loading a tileset
        _uiState.update { it.copy(paletteError = message, isRequestingNewTileSetLoad = true) }
    }

    fun updateNewTileSetAssumedDimensions(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            _uiState.update { it.copy(newTileSetAssumedWidth = width, newTileSetAssumedHeight = height) }
        }
    }
}

private fun getNeighbors(
    x: Int, y: Int,
    gridWidth: Int, gridHeight: Int,
    orientation: TileShape
): List<Pair<Int, Int>> {
    val neighbors = mutableListOf<Pair<Int, Int>>()
    when (orientation) {
        TileShape.SQUARE, TileShape.RECTANGLE -> {
            if (x + 1 < gridWidth) neighbors.add(Pair(x + 1, y))
            if (x - 1 >= 0) neighbors.add(Pair(x - 1, y))
            if (y + 1 < gridHeight) neighbors.add(Pair(x, y + 1))
            if (y - 1 >= 0) neighbors.add(Pair(x, y - 1))
        }
        // TODO: Add Hexagon logic if supporting other shapes
    }
    return neighbors
}

