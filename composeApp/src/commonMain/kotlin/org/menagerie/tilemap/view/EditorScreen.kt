package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.*
import org.menagerie.tilemap.util.ImageDropArea
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import org.menagerie.tilemap.view.toolbarViews.EditorActionToolbar

// TODO: Make these default values configurable, potentially via a settings screen or configuration file.
const val DEFAULT_TILE_PIXEL_SIZE = 32
const val DEFAULT_MAP_WIDTH_TILES = 20
const val DEFAULT_MAP_HEIGHT_TILES = 15
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16

@Composable
fun TileMapEditorView() {
    var currentTileSet by remember { mutableStateOf<TileSet?>(null) }
    var paletteError by remember { mutableStateOf<String?>(null) }
    var selectedTileIdInPalette by remember { mutableStateOf<Int?>(null) }

    var currentTool by remember { mutableStateOf(EditorTool.PENCIL) }
    var currentBrushId by remember { mutableStateOf(TileMap.EMPTY_TILE_ID) }

    var tileMap by remember { mutableStateOf<TileMap?>(null) }
    var mapInitialised by remember { mutableStateOf(false) }

    var currentEditorSelection by remember { mutableStateOf<EditorSelection?>(null) }

    var newTileSetAssumedWidth by remember { mutableStateOf(DEFAULT_NEW_TILESET_TILE_WIDTH) }
    var newTileSetAssumedHeight by remember { mutableStateOf(DEFAULT_NEW_TILESET_TILE_HEIGHT) }

    val currentInputMode = remember {
        if (getCurrentPlatform() == Platform.Android) InputMode.Touch else InputMode.Mouse
    }

    LaunchedEffect(tileMap) {
        if (tileMap != null) {
            if (currentEditorSelection == null || currentEditorSelection is EditorSelection.MapSelected) {
                currentEditorSelection = EditorSelection.MapSelected(tileMap!!)
            }
        } else {
            currentEditorSelection = null
            currentTileSet = null
            mapInitialised = false
        }
    }

    LaunchedEffect(currentTileSet) {
        currentTileSet?.let { ts ->
            if (ts.sourceImage != null) {
                currentEditorSelection = EditorSelection.TileSetSelected(ts)
            }
        }
    }

    val onCanvasReadyInit: (canvasSize: IntSize) -> Unit = { canvasActualSize ->
        if (!mapInitialised && tileMap == null) {
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if (canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = (canvasWidthPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)
                val numTilesY = (canvasHeightPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)

                tileMap = TileMap.createEmpty(
                    width = numTilesX,
                    height = numTilesY,
                    tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                )
                mapInitialised = true
            }
        }
    }

    val handleSelectionChangeInToolbar: (EditorSelection) -> Unit = { newSelection ->
        currentEditorSelection = newSelection
        if (newSelection is EditorSelection.TileSetSelected) {
            if (currentTileSet?.name != newSelection.tileset.name) {
                currentTileSet = newSelection.tileset
                selectedTileIdInPalette = newSelection.tileset.tiles.keys.minOrNull()
                currentBrushId = selectedTileIdInPalette ?: TileMap.EMPTY_TILE_ID
                paletteError = null
            }
        }
    }

    val handlePropertyUpdate: (action: PropertyUpdateAction) -> Unit = { receivedAction ->
        when (receivedAction) {
            is PropertyUpdateAction.UpdateMapSize -> {
                val currentMap = tileMap
                tileMap = if (currentMap == null) {
                    TileMap.createEmpty(
                        width = receivedAction.newWidth,
                        height = receivedAction.newHeight,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    )
                } else {
                    TileMap.createResized(
                        originalMap = currentMap,
                        newWidth = receivedAction.newWidth,
                        newHeight = receivedAction.newHeight
                    )
                }
                mapInitialised = true
            }

            is PropertyUpdateAction.UpdateTileSetDimensions -> {
                paletteError = null
                val targetName = receivedAction.tileSetId
                val newTileW = receivedAction.newTileWidth
                val newTileH = receivedAction.newTileHeight

                var affectedTsInstance: TileSet? = null
                val updatedTileSets = tileMap?.tileSets?.map { ts ->
                    if (ts.name == targetName) {
                        ts.sourceImage?.let { img ->
                            if (newTileW <= 0 || newTileH <= 0) {
                                paletteError = "Tile dimensions must be positive."
                                return@map ts
                            }
                            if (img.width % newTileW == 0 && img.height % newTileH == 0) {
                                val cols = img.width / newTileW
                                val rows = img.height / newTileH
                                val baseId = tileMap?.tileSets?.takeWhile { it.name != ts.name }
                                    ?.sumOf { it.totalTiles } ?: 0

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
                                affectedTsInstance
                            } else {
                                paletteError = "Image (${img.width}x${img.height}) not divisible by ${newTileW}x$newTileH."
                                ts
                            }
                        } ?: ts
                    } else {
                        ts
                    }
                }

                if (updatedTileSets != null) {
                    tileMap = tileMap?.copy(tileSets = updatedTileSets)

                    affectedTsInstance?.let { updatedTs ->
                        if (currentTileSet?.name == targetName) {
                            currentTileSet = updatedTs
                        }
                        (currentEditorSelection as? EditorSelection.TileSetSelected)?.let {
                            if (it.tileset.name == targetName) {
                                currentEditorSelection = EditorSelection.TileSetSelected(updatedTs)
                            }
                        }
                    }
                }

                if (paletteError == null && affectedTsInstance != null) {
                    newTileSetAssumedWidth = newTileW
                    newTileSetAssumedHeight = newTileH
                }
            }
        }
    }

    val onImageReceivedInDropAreaCallback = { imageBitmap: ImageBitmap, byteArray: ByteArray ->
        paletteError = null
        try {
            // Use the component-local assumed dimensions for this new load (already available in this scope)
            if (newTileSetAssumedWidth <= 0 || newTileSetAssumedHeight <= 0) {
                paletteError = "Assumed tile dimensions must be positive."
                // Return from this lambda, not the composable
            } else if (imageBitmap.width % newTileSetAssumedWidth == 0 &&
                imageBitmap.height % newTileSetAssumedHeight == 0
            ) {
                val cols = imageBitmap.width / newTileSetAssumedWidth
                val rows = imageBitmap.height / newTileSetAssumedHeight

                val tilesForNewSet = mutableMapOf<Int, Tile>()
                var nextTileIdOffset = 0
                tileMap?.tileSets?.forEach { existingTS ->
                    nextTileIdOffset += existingTS.totalTiles
                }

                for (r_idx in 0 until rows) {
                    for (c_idx in 0 until cols) {
                        val localTileIdInImage = r_idx * cols + c_idx
                        val globalTileId = nextTileIdOffset + localTileIdInImage
                        tilesForNewSet[globalTileId] = Tile(id = globalTileId, image = null, properties = emptyMap())
                    }
                }

                val newTileSetName = "Tileset_${tileMap?.tileSets?.size ?: 0}"
                val newTileSet = TileSet(
                    name = newTileSetName,
                    tileSize = IntSize(newTileSetAssumedWidth, newTileSetAssumedHeight),
                    tiles = tilesForNewSet.toMap(),
                    sourceImage = imageBitmap,
                    columns = cols,
                    rows = rows
                )

                currentTileSet = newTileSet

                val firstGlobalIdInNewSet = tilesForNewSet.keys.minOrNull()
                selectedTileIdInPalette = firstGlobalIdInNewSet
                currentBrushId = firstGlobalIdInNewSet ?: TileMap.EMPTY_TILE_ID

                if (tileMap == null) {
                    tileMap = TileMap.createEmpty(
                        width = DEFAULT_MAP_WIDTH_TILES,
                        height = DEFAULT_MAP_HEIGHT_TILES,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    ).copy(tileSets = listOf(newTileSet))
                    mapInitialised = true
                } else {
                    tileMap = tileMap?.copy(
                        tileSets = tileMap!!.tileSets + newTileSet
                    )
                }
            } else {
                paletteError = "Image dimensions (${imageBitmap.width}x${imageBitmap.height}) " +
                        "not divisible by assumed size (${newTileSetAssumedWidth}x$newTileSetAssumedHeight)."
            }
        } catch (e: Exception) {
            paletteError = "Error processing image: ${e.message}"
            e.printStackTrace()
        }
    }

    EditorScreenLayout(
        tileMap = tileMap,
        currentTool = currentTool,
        currentBrushId = currentBrushId,
        paletteError = paletteError,
        currentTileSet = currentTileSet,
        selectedTileIdInPalette = selectedTileIdInPalette,
        currentEditorSelection = currentEditorSelection,
        newTileSetAssumedWidth = newTileSetAssumedWidth,
        newTileSetAssumedHeight = newTileSetAssumedHeight,
        inputMode = currentInputMode,
        onToolSelected = { currentTool = it },
        onTilePaint = { x, y ->
            tileMap?.let { currentMap ->
                if (currentTool == EditorTool.PENCIL && currentBrushId != TileMap.EMPTY_TILE_ID) {
                    val layerIndex = 0 // TODO: Make layer selectable
                    currentMap.layers.getOrNull(layerIndex)?.let { layer ->
                        if (layer.getTileId(x, y) != currentBrushId) {
                            tileMap = currentMap.withTileAt(layerIndex, x, y, currentBrushId)
                        }
                    }
                }
            }
        },
        onCanvasReadyInit = onCanvasReadyInit,
        onImageReceivedInDropArea = onImageReceivedInDropAreaCallback,
        onDropAreaError = { paletteError = it },
        onPaletteTileSelected = { tileId, selectedTileset ->
            selectedTileIdInPalette = tileId
            currentBrushId = tileId
            if (currentEditorSelection !is EditorSelection.TileSetSelected ||
                (currentEditorSelection as EditorSelection.TileSetSelected).tileset.name != selectedTileset.name) {
                currentEditorSelection = EditorSelection.TileSetSelected(selectedTileset)
            }
        },
        onSelectionChangeInToolbar = handleSelectionChangeInToolbar,
        onPropertyUpdate = handlePropertyUpdate
    )
}

@Composable
private fun EditorScreenLayout(
    tileMap: TileMap?,
    currentTool: EditorTool,
    currentBrushId: Int,
    paletteError: String?,
    currentTileSet: TileSet?,
    selectedTileIdInPalette: Int?,
    currentEditorSelection: EditorSelection?,
    newTileSetAssumedWidth: Int,
    newTileSetAssumedHeight: Int,
    inputMode: InputMode,
    onToolSelected: (EditorTool) -> Unit,
    onTilePaint: (x: Int, y: Int) -> Unit,
    onCanvasReadyInit: (canvasSize: IntSize) -> Unit,
    onImageReceivedInDropArea: (imageBitmap: ImageBitmap, byteArray: ByteArray) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (tileId: Int, selectedTileset: TileSet) -> Unit,
    onSelectionChangeInToolbar: (EditorSelection) -> Unit,
    onPropertyUpdate: (PropertyUpdateAction) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize()) {
        EditorActionToolbar(
            currentTool = currentTool,
            onToolSelected = onToolSelected
        )

        Column(Modifier.fillMaxSize().weight(1f).padding(horizontal = 4.dp)) {
            MapCanvas(
                tileMap = tileMap,
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceDim),
                onTilePaint = onTilePaint,
                onCanvasReady = onCanvasReadyInit,
                backgroundColor = MaterialTheme.colorScheme.background,
                gridColor = MaterialTheme.colorScheme.onSurfaceVariant,
                inputMode = inputMode,
            )

            paletteError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            PaletteOrDropArea(
                modifier = Modifier.weight(0.3f).fillMaxWidth(),
                currentTileSet = currentTileSet,
                selectedTileIdInPalette = selectedTileIdInPalette,
                newTileSetAssumedWidth = newTileSetAssumedWidth,
                newTileSetAssumedHeight = newTileSetAssumedHeight,
                paletteError = paletteError,
                onImageReceived = onImageReceivedInDropArea,
                onDropAreaError = onDropAreaError,
                onPaletteTileSelected = onPaletteTileSelected,
                currentEditorSelection = currentEditorSelection,
                tileMapHasNoTileSets = tileMap?.tileSets?.isEmpty() == true
            )
        }

        PropertiesToolbar(
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            onSelectionChange = onSelectionChangeInToolbar,
            onSelectionPropertyChanged = onPropertyUpdate,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    currentTileSet: TileSet?,
    selectedTileIdInPalette: Int?,
    newTileSetAssumedWidth: Int,
    newTileSetAssumedHeight: Int,
    paletteError: String?,
    onImageReceived: (imageBitmap: ImageBitmap, byteArray: ByteArray) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (tileId: Int, selectedTileset: TileSet) -> Unit,
    currentEditorSelection: EditorSelection?,
    tileMapHasNoTileSets: Boolean
) {
    val showImageDropArea = currentTileSet == null || currentTileSet.sourceImage == null ||
            (currentEditorSelection is EditorSelection.MapSelected && tileMapHasNoTileSets)

    if (showImageDropArea) {
        ImageDropArea(
            modifier = modifier
                .background(Color.DarkGray)
                .padding(8.dp),
            onImageReceived = onImageReceived,
            onError = onDropAreaError
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val textColor = if (paletteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(
                        text = "Load New Tileset",
                        color = textColor,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when (getCurrentPlatform()) {
                            Platform.Desktop -> "Drop Image (PNG) or Click"
                            Platform.Android -> "Tap to Select Image (PNG)"
                            Platform.Web -> "Click to Select Image (PNG)"
                            Platform.Unknown -> "Load Tileset (PNG)"
                        },
                        color = textColor
                    )
                    Text(
                        "Assumed Tile Size: ${newTileSetAssumedWidth}x${newTileSetAssumedHeight}px",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    } else {
        currentTileSet.let { ts ->
            TilePalette(
                currentTileSet = ts,
                selectedTileId = selectedTileIdInPalette,
                onTileSelected = { tileId -> onPaletteTileSelected(tileId, ts) },
                modifier = modifier.padding(8.dp)
            )
        }
    }
}


