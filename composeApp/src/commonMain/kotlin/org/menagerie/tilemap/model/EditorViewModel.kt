package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import org.menagerie.tilemap.view.DEFAULT_MAP_HEIGHT_TILES
import org.menagerie.tilemap.view.DEFAULT_MAP_WIDTH_TILES
import org.menagerie.tilemap.view.DEFAULT_NEW_TILESET_TILE_HEIGHT
import org.menagerie.tilemap.view.DEFAULT_NEW_TILESET_TILE_WIDTH
import org.menagerie.tilemap.view.DEFAULT_TILE_PIXEL_SIZE
import org.menagerie.tilemap.view.toolbarViews.EditorTool


open class PlatformViewModel // Placeholder for actual ViewModel class if using a library

data class TileMapEditorUiState(
    val currentTileSet: TileSet? = null,
    val paletteError: String? = null,
    val selectedTileIdInPalette: Int? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.EMPTY_TILE_ID,
    val tileMap: TileMap? = null,
    val currentEditorSelection: EditorSelection? = null,
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT
)

class TileMapEditorViewModel : PlatformViewModel() {

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

    // ... (onCanvasReady, selectTool, paintTile, selectPaletteTile, handleToolbarSelectionChange - keep these as they are) ...

    fun onCanvasReady(canvasActualSize: IntSize) {
        if (_uiState.value.tileMap == null) { // Check if map is not already initialized
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if (canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = (canvasWidthPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)
                val numTilesY = (canvasHeightPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)

                val newTileMap = TileMap.createEmpty(
                    width = numTilesX,
                    height = numTilesY,
                    tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                )
                _uiState.update {
                    it.copy(
                        tileMap = newTileMap,
                        currentEditorSelection = EditorSelection.MapSelected(newTileMap)
                    )
                }
            }
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(currentTool = tool) }
    }

    fun paintTile(x: Int, y: Int) {
        val currentMap = _uiState.value.tileMap ?: return
        val currentTool = _uiState.value.currentTool
        val brushId = _uiState.value.currentBrushId // Current brush/tile selected in palette
        val layerIndex = 0 // TODO: Make layer selectable
        val newTileId = _uiState.value.currentBrushId

        currentMap.layers.getOrNull(layerIndex)?.let { layer ->
            when (currentTool) {
                EditorTool.PENCIL -> {
                    // Only paint if a valid brush is selected and different from the current tile
                    if (brushId != TileMap.EMPTY_TILE_ID && layer.getTileId(x, y) != brushId) {
                        val updatedMap = currentMap.withTileAt(layerIndex, x, y, brushId)
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
                EditorTool.ERASER -> {
                    // Only erase if the tile is not already empty
                    if (layer.getTileId(x, y) != TileMap.EMPTY_TILE_ID) {
                        val updatedMap = currentMap.withTileAt(layerIndex, x, y, TileMap.EMPTY_TILE_ID)
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
                EditorTool.EYEDROPPER -> {
                    currentMap.layers.getOrNull(layerIndex)?.let { layer ->
                        val clickedTileId = layer.getTileId(x, y) // Get the ID of the tile at (x,y)
                        if (clickedTileId != null && clickedTileId != TileMap.EMPTY_TILE_ID) {
                            // Find the tileset this tile belongs to, if necessary for UI state
                            val sourceTileSet = currentMap.getTile(layerIndex, x, y)

                            _uiState.update {
                                it.copy(
                                    currentBrushId = clickedTileId,
                                    selectedTileIdInPalette = clickedTileId,
                                    currentTool = EditorTool.PENCIL
                                )
                            }
                        }
                    }
                }

                EditorTool.BUCKET -> {
                    currentMap.layers.getOrNull(layerIndex)?.let { layer ->
                        val startGridX = x
                        val startGridY = y
                        val targetTileId = layer.getTileId(startGridX, startGridY) // ID of the tile clicked

                        // Can't fill with the same tile or fill an empty area with empty
                        if (targetTileId == newTileId || (targetTileId == TileMap.EMPTY_TILE_ID && newTileId == TileMap.EMPTY_TILE_ID)) {
                            return@let // Or provide feedback
                        }
                        // Don't fill if target is null (out of bounds, though getTileIdAtGrid should handle this)
                        if (targetTileId == null) {
                            return@let
                        }


                        // --- Flood Fill Algorithm (BFS) ---
                        val queue: MutableList<Pair<Int, Int>> = ArrayDeque()
                        val visited = mutableSetOf<Pair<Int, Int>>()
                        val tilesToChange = mutableListOf<Pair<Int, Int>>() // Store coordinates to change

                        queue.add(Pair(startGridX, startGridY))
                        visited.add(Pair(startGridX, startGridY))

                        while (queue.isNotEmpty()) {
                            val (currentX, currentY) = queue.removeFirst()

                            // Check if current tile matches the target ID
                            // Need to re-fetch in case a previous operation in a batch modified it,
                            // though for simple BFS this layer.getTileIdAtGrid is fine.
                            val currentTileValue = layer.getTileId(currentX, currentY)

                            if (currentTileValue == targetTileId) {
                                tilesToChange.add(Pair(currentX, currentY))

                                // Get neighbors (adapt for hexagonal later if needed)
                                // For now, 4-way for square/rect grids
                                val neighbors = getNeighbors(currentX, currentY, currentMap.mapWidth, currentMap.mapHeight, currentMap.tileShape)

                                for (neighbor in neighbors) {
                                    if (!visited.contains(neighbor) &&
                                        neighbor.first >= 0 && neighbor.first < currentMap.mapWidth &&
                                        neighbor.second >= 0 && neighbor.second < currentMap.mapHeight) {

                                        // Check if neighbor also matches the targetTileId BEFORE adding to queue
                                        val neighborTileId = layer.getTileId(neighbor.first, neighbor.second)
                                        if (neighborTileId == targetTileId) {
                                            visited.add(neighbor)
                                            queue.add(neighbor)
                                        }
                                    }
                                }
                            }
                        }

                        if (tilesToChange.isNotEmpty()) {
                            val changesForMap = tilesToChange.map { (tileX, tileY) ->
                                Triple(tileX, tileY, newTileId)
                            }
                            val updatedMap = currentMap.withTilesAt(layerIndex, changesForMap)
                            _uiState.update { it.copy(tileMap = updatedMap) }
                        }
                    }
                }
            }
        }
    }

    fun selectPaletteTile(tileId: Int, selectedTileset: TileSet) {
        _uiState.update {
            it.copy(
                selectedTileIdInPalette = tileId,
                currentBrushId = tileId,
                currentEditorSelection = EditorSelection.TileSetSelected(selectedTileset),
                currentTileSet = selectedTileset
            )
        }
    }

    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            if (newSelection is EditorSelection.TileSetSelected) {
                if (currentState.currentTileSet?.name != newSelection.tileset.name) {
                    val firstTileId = newSelection.tileset.tiles.keys.minOrNull()
                    updatedState = updatedState.copy(
                        currentTileSet = newSelection.tileset,
                        selectedTileIdInPalette = firstTileId,
                        currentBrushId = firstTileId ?: TileMap.EMPTY_TILE_ID,
                        paletteError = null
                    )
                }
            }
            updatedState
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            var updatedMap = currentState.tileMap
            var updatedSelection = currentState.currentEditorSelection
            var updatedCurrentTileSet = currentState.currentTileSet
            var updatedPaletteError = currentState.paletteError
            var updatedNewTileSetAssumedWidth = currentState.newTileSetAssumedWidth
            var updatedNewTileSetAssumedHeight = currentState.newTileSetAssumedHeight


            when (action) {
                is PropertyUpdateAction.UpdateMapSize -> {
                    val currentMap = currentState.tileMap
                    val newTileMap = if (currentMap == null) {
                        TileMap.createEmpty(
                            width = action.newWidth,
                            height = action.newHeight,
                            tilePixelSize = currentState.tileMap?.tileWidthPx ?: DEFAULT_TILE_PIXEL_SIZE
                        )
                    } else {
                        TileMap.createResized(
                            originalMap = currentMap,
                            newWidth = action.newWidth,
                            newHeight = action.newHeight
                        )
                    }
                    updatedMap = newTileMap
                    updatedSelection = EditorSelection.MapSelected(newTileMap)
                }
                is PropertyUpdateAction.UpdateTileSetDimensions -> {
                    var newPaletteErrorForTileSet: String? = null // Renamed to avoid conflict
                    val targetName = action.tileSetId
                    val newTileW = action.newTileWidth
                    val newTileH = action.newTileHeight
                    var affectedTsInstance: TileSet? = null

                    val currentMapInstance = currentState.tileMap
                    if (currentMapInstance != null) {
                        val updatedTileSets = currentMapInstance.tileSets.map { ts ->
                            if (ts.name == targetName) {
                                ts.sourceImage?.let { img ->
                                    if (newTileW <= 0 || newTileH <= 0) {
                                        newPaletteErrorForTileSet = "Tile dimensions must be positive."
                                        return@map ts
                                    }
                                    if (img.width % newTileW == 0 && img.height % newTileH == 0) {
                                        val cols = img.width / newTileW
                                        val rows = img.height / newTileH
                                        val baseId = currentMapInstance.tileSets.takeWhile { it.name != ts.name }
                                            .sumOf { it.totalTiles }

                                        val newTiles = (0 until rows).flatMap { rIdx ->
                                            (0 until cols).map { cIdx ->
                                                val localId = rIdx * cols + cIdx
                                                val globalId = baseId + localId
                                                val oldTileProps = ts.tiles.values
                                                    .find { (it.id - baseId) == localId }?.properties
                                                globalId to Tile(id = globalId, properties = oldTileProps ?: emptyMap())
                                            }
                                        }.toMap()

                                        affectedTsInstance = ts.copy(
                                            tileSize = IntSize(newTileW, newTileH),
                                            tiles = newTiles,
                                            columns = cols,
                                            rows = rows,
                                            tileShape = action.newShape // Make sure TileSet has tileShape
                                        )
                                        affectedTsInstance!!
                                    } else {
                                        newPaletteErrorForTileSet = "Image (${img.width}x${img.height}) not divisible by ${newTileW}x$newTileH."
                                        ts
                                    }
                                } ?: ts
                            } else {
                                ts
                            }
                        }
                        updatedMap = currentMapInstance.copy(tileSets = updatedTileSets)

                        affectedTsInstance?.let { updatedTs ->
                            if (updatedCurrentTileSet?.name == targetName) {
                                updatedCurrentTileSet = updatedTs
                            }
                            (updatedSelection as? EditorSelection.TileSetSelected)?.let {
                                if (it.tileset.name == targetName) {
                                    updatedSelection = EditorSelection.TileSetSelected(updatedTs)
                                }
                            }
                        }
                        if (newPaletteErrorForTileSet == null && affectedTsInstance != null) {
                            updatedNewTileSetAssumedWidth = newTileW
                            updatedNewTileSetAssumedHeight = newTileH
                        }
                        updatedPaletteError = newPaletteErrorForTileSet
                    }
                }
                // --- ADDED CASE ---
                is PropertyUpdateAction.UpdateMapTilePixelSize -> {
                    val currentMap = currentState.tileMap
                    if (currentMap != null) {
                        val newTileMap = currentMap.copy(
                            tileWidthPx = action.newTileWidthPx,
                            tileHeightPx = action.newTileHeightPx
                            // The `action.intendedShape` is used by the UI.
                            // The TileMap itself now reflects the new pixel dimensions.
                            // If TileMap had a `tileShape` field, you'd update it here too.
                        )
                        updatedMap = newTileMap
                        // Ensure the selection still points to the updated map instance
                        if (updatedSelection is EditorSelection.MapSelected) {
                            updatedSelection = EditorSelection.MapSelected(newTileMap)
                        }
                    }
                }
            }

            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = updatedSelection,
                currentTileSet = updatedCurrentTileSet,
                paletteError = updatedPaletteError,
                newTileSetAssumedWidth = updatedNewTileSetAssumedWidth,
                newTileSetAssumedHeight = updatedNewTileSetAssumedHeight
            )
        }
    }


    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, byteArray: ByteArray) {
        val assumedWidth = _uiState.value.newTileSetAssumedWidth
        val assumedHeight = _uiState.value.newTileSetAssumedHeight
        var newPaletteError: String? = null
        var newCurrentTileSet: TileSet? = null
        var newSelectedTileId: Int? = null
        var newBrushId: Int = _uiState.value.currentBrushId
        var currentMapState = _uiState.value.tileMap // Capture initial map state

        try {
            if (assumedWidth <= 0 || assumedHeight <= 0) {
                newPaletteError = "Assumed tile dimensions must be positive."
            } else if (imageBitmap.width % assumedWidth == 0 && imageBitmap.height % assumedHeight == 0) {
                val cols = imageBitmap.width / assumedWidth
                val rows = imageBitmap.height / assumedHeight
                val tilesForNewSet = mutableMapOf<Int, Tile>()
                var nextTileIdOffset = currentMapState?.tileSets?.sumOf { it.totalTiles } ?: 0

                for (r_idx in 0 until rows) {
                    for (c_idx in 0 until cols) {
                        val localTileIdInImage = r_idx * cols + c_idx
                        val globalTileId = nextTileIdOffset + localTileIdInImage
                        tilesForNewSet[globalTileId] = Tile(id = globalTileId, image = null, properties = emptyMap())
                    }
                }

                val newTileSetName = "Tileset_${currentMapState?.tileSets?.size ?: 0}"
                // Determine shape based on assumedWidth and assumedHeight for the new TileSet
                val newTileSetShape = if (assumedWidth == assumedHeight) TileShape.SQUARE else TileShape.RECTANGLE
                val tileSet = TileSet(
                    name = newTileSetName,
                    tileSize = IntSize(assumedWidth, assumedHeight),
                    tiles = tilesForNewSet.toMap(),
                    sourceImage = imageBitmap,
                    columns = cols,
                    rows = rows,
                    tileShape = newTileSetShape // Assign the determined shape
                )

                newCurrentTileSet = tileSet
                val firstGlobalIdInNewSet = tilesForNewSet.keys.minOrNull()
                newSelectedTileId = firstGlobalIdInNewSet
                newBrushId = firstGlobalIdInNewSet ?: TileMap.EMPTY_TILE_ID

                currentMapState = if (currentMapState == null) {
                    TileMap.createEmpty(
                        width = DEFAULT_MAP_WIDTH_TILES,
                        height = DEFAULT_MAP_HEIGHT_TILES,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE // Use a default, or derive from new tileset?
                    ).copy(tileSets = listOf(tileSet))
                } else {
                    currentMapState.copy(tileSets = currentMapState.tileSets + tileSet)
                }
            } else {
                newPaletteError = "Image dimensions (${imageBitmap.width}x${imageBitmap.height}) " +
                        "not divisible by assumed size (${assumedWidth}x$assumedHeight)."
            }
        } catch (e: Exception) {
            newPaletteError = "Error processing image: ${e.message}"
        }

        _uiState.update {
            it.copy(
                paletteError = newPaletteError,
                currentTileSet = newCurrentTileSet ?: it.currentTileSet,
                selectedTileIdInPalette = newSelectedTileId ?: it.selectedTileIdInPalette,
                currentBrushId = newBrushId,
                tileMap = currentMapState, // Use the locally updated map state
                currentEditorSelection = newCurrentTileSet?.let { ts -> EditorSelection.TileSetSelected(ts) } ?: it.currentEditorSelection
            )
        }
    }

    fun clearPaletteError() {
        _uiState.update { it.copy(paletteError = null) }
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
    orientation: TileShape // Needed for future hex support
): List<Pair<Int, Int>> {
    val neighbors = mutableListOf<Pair<Int, Int>>()

    // Basic 4-way for Square/Rect
    // TODO: Adapt for Hexagonal grids (6 neighbors, different offsets)
    when (orientation) {
        TileShape.SQUARE, TileShape.RECTANGLE -> {
            neighbors.add(Pair(x + 1, y)) // Right
            neighbors.add(Pair(x - 1, y)) // Left
            neighbors.add(Pair(x, y + 1)) // Down
            neighbors.add(Pair(x, y - 1)) // Up
        }
    }

    // Filter out-of-bounds, though the BFS loop also checks
    return neighbors.filter { (nx, ny) ->
        nx >= 0 && nx < gridWidth && ny >= 0 && ny < gridHeight
    }
}