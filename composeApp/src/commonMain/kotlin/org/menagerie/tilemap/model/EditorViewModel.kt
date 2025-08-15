package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.menagerie.tilemap.model.*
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
    // mapInitialised can be derived from tileMap != null
    val currentEditorSelection: EditorSelection? = null,
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT
)

class TileMapEditorViewModel : PlatformViewModel() { // Extend your KMP ViewModel base if you have one

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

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
                // Add other tools here in the future if needed
            }
        }
    }

    fun selectPaletteTile(tileId: Int, selectedTileset: TileSet) {
        _uiState.update {
            it.copy(
                selectedTileIdInPalette = tileId,
                currentBrushId = tileId,
                // Ensure the selected tileset is also reflected in currentEditorSelection if not already
                currentEditorSelection = EditorSelection.TileSetSelected(selectedTileset),
                currentTileSet = selectedTileset // Also update currentTileSet if it's different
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
        when (action) {
            is PropertyUpdateAction.UpdateMapSize -> {
                val currentMap = _uiState.value.tileMap
                val newTileMap = if (currentMap == null) {
                    TileMap.createEmpty(
                        width = action.newWidth,
                        height = action.newHeight,
                        tilePixelSize = _uiState.value.tileMap?.tileWidthPx ?: DEFAULT_TILE_PIXEL_SIZE
                    )
                } else {
                    TileMap.createResized(
                        originalMap = currentMap,
                        newWidth = action.newWidth,
                        newHeight = action.newHeight
                    )
                }
                _uiState.update {
                    val selection = EditorSelection.MapSelected(newTileMap)
                    it.copy(
                        tileMap = newTileMap,
                        currentEditorSelection = selection
                        // Potentially reset currentTileSet if map is drastically changed, or ensure consistency
                    )
                }
            }
            is PropertyUpdateAction.UpdateTileSetDimensions -> {
                var newPaletteError: String? = null
                val targetName = action.tileSetId
                val newTileW = action.newTileWidth
                val newTileH = action.newTileHeight
                var affectedTsInstance: TileSet? = null

                val currentMap = _uiState.value.tileMap ?: return // Should not happen if a tileset exists
                val updatedTileSets = currentMap.tileSets.map { ts ->
                    if (ts.name == targetName) {
                        ts.sourceImage?.let { img ->
                            if (newTileW <= 0 || newTileH <= 0) {
                                newPaletteError = "Tile dimensions must be positive."
                                return@map ts
                            }
                            if (img.width % newTileW == 0 && img.height % newTileH == 0) {
                                val cols = img.width / newTileW
                                val rows = img.height / newTileH
                                val baseId = currentMap.tileSets.takeWhile { it.name != ts.name }
                                    .sumOf { it.totalTiles } // Assuming TileSet model has totalTiles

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
                                    rows = rows
                                )
                                affectedTsInstance!!
                            } else {
                                newPaletteError = "Image (${img.width}x${img.height}) not divisible by ${newTileW}x$newTileH."
                                ts
                            }
                        } ?: ts // No image, return as is
                    } else {
                        ts
                    }
                }

                _uiState.update { currentState ->
                    var newMap = currentState.tileMap?.copy(tileSets = updatedTileSets)
                    var newCurrentTs = currentState.currentTileSet
                    var newEditorSelection = currentState.currentEditorSelection
                    var newAssumedW = currentState.newTileSetAssumedWidth
                    var newAssumedH = currentState.newTileSetAssumedHeight

                    affectedTsInstance?.let { updatedTs ->
                        if (newCurrentTs?.name == targetName) {
                            newCurrentTs = updatedTs
                        }
                        (newEditorSelection as? EditorSelection.TileSetSelected)?.let {
                            if (it.tileset.name == targetName) {
                                newEditorSelection = EditorSelection.TileSetSelected(updatedTs)
                            }
                        }
                    }
                    if (newPaletteError == null && affectedTsInstance != null) {
                        newAssumedW = newTileW
                        newAssumedH = newTileH
                    }

                    currentState.copy(
                        tileMap = newMap,
                        paletteError = newPaletteError,
                        currentTileSet = newCurrentTs,
                        currentEditorSelection = newEditorSelection,
                        newTileSetAssumedWidth = newAssumedW,
                        newTileSetAssumedHeight = newAssumedH
                    )
                }
            }
        }
    }


    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, byteArray: ByteArray) {
        val assumedWidth = _uiState.value.newTileSetAssumedWidth
        val assumedHeight = _uiState.value.newTileSetAssumedHeight
        var newPaletteError: String? = null
        var newCurrentTileSet: TileSet? = null
        var newSelectedTileId: Int? = null
        var newBrushId: Int = _uiState.value.currentBrushId
        var updatedMap: TileMap? = _uiState.value.tileMap

        try {
            if (assumedWidth <= 0 || assumedHeight <= 0) {
                newPaletteError = "Assumed tile dimensions must be positive."
            } else if (imageBitmap.width % assumedWidth == 0 && imageBitmap.height % assumedHeight == 0) {
                val cols = imageBitmap.width / assumedWidth
                val rows = imageBitmap.height / assumedHeight
                val tilesForNewSet = mutableMapOf<Int, Tile>()
                var nextTileIdOffset = updatedMap?.tileSets?.sumOf { it.totalTiles } ?: 0

                for (r_idx in 0 until rows) {
                    for (c_idx in 0 until cols) {
                        val localTileIdInImage = r_idx * cols + c_idx
                        val globalTileId = nextTileIdOffset + localTileIdInImage
                        tilesForNewSet[globalTileId] = Tile(id = globalTileId, image = null, properties = emptyMap())
                    }
                }

                val newTileSetName = "Tileset_${updatedMap?.tileSets?.size ?: 0}"
                val tileSet = TileSet(
                    name = newTileSetName,
                    tileSize = IntSize(assumedWidth, assumedHeight),
                    tiles = tilesForNewSet.toMap(),
                    sourceImage = imageBitmap,
                    columns = cols,
                    rows = rows
                )

                newCurrentTileSet = tileSet
                val firstGlobalIdInNewSet = tilesForNewSet.keys.minOrNull()
                newSelectedTileId = firstGlobalIdInNewSet
                newBrushId = firstGlobalIdInNewSet ?: TileMap.EMPTY_TILE_ID

                updatedMap = if (updatedMap == null) {
                    TileMap.createEmpty(
                        width = DEFAULT_MAP_WIDTH_TILES,
                        height = DEFAULT_MAP_HEIGHT_TILES,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    ).copy(tileSets = listOf(tileSet))
                } else {
                    updatedMap.copy(tileSets = updatedMap.tileSets + tileSet)
                }
            } else {
                newPaletteError = "Image dimensions (${imageBitmap.width}x${imageBitmap.height}) " +
                        "not divisible by assumed size (${assumedWidth}x$assumedHeight)."
            }
        } catch (e: Exception) {
            newPaletteError = "Error processing image: ${e.message}"
            // Consider logging e.printStackTrace() if you have a KMP logging setup
        }

        _uiState.update {
            it.copy(
                paletteError = newPaletteError,
                currentTileSet = newCurrentTileSet ?: it.currentTileSet, // Keep old if new is null
                selectedTileIdInPalette = newSelectedTileId ?: it.selectedTileIdInPalette,
                currentBrushId = newBrushId,
                tileMap = updatedMap,
                currentEditorSelection = newCurrentTileSet?.let { ts -> EditorSelection.TileSetSelected(ts) } ?: it.currentEditorSelection
            )
        }
    }

    fun clearPaletteError() {
        _uiState.update { it.copy(paletteError = null) }
    }

    fun updateNewTileSetAssumedDimensions(width: Int, height: Int) {
        // This might be better handled directly in the UI if it's purely for the drop area's input fields,
        // or if it needs to be persisted/validated through ViewModel, then:
        if (width > 0 && height > 0) {
            _uiState.update { it.copy(newTileSetAssumedWidth = width, newTileSetAssumedHeight = height) }
        } else {
            // Optionally set an error or ignore
        }
    }
}
