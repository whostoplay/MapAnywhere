package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.Tile
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.util.ImageDropArea
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import kotlin.collections.minOrNull
import kotlin.collections.toMap

const val DEFAULT_TILE_PIXEL_SIZE = 32

@Composable
fun TileMapEditorView() {
    // State for the loaded TileSet (replaces loadedPaletteImage)
    var currentTileSet by remember { mutableStateOf<TileSet?>(null) }
    var paletteError by remember { mutableStateOf<String?>(null) }
    var selectedTileIdInPalette by remember { mutableStateOf<Int?>(null) }

    var currentTool by remember { mutableStateOf(EditorTool.PENCIL) }
    var currentBrushId by remember { mutableStateOf(0) }

    var tileMap by remember { mutableStateOf<TileMap?>(null) }
    var mapInitialised by remember { mutableStateOf(false) }

    var currentEditorSelection by remember { mutableStateOf<EditorSelection?>(null) }

    LaunchedEffect(tileMap) {
        tileMap?.let {
            currentEditorSelection = EditorSelection.MapSelected(it)
        }
    }

    val onCanvasReadyInit: (canvasSize: IntSize) -> Unit = { canvasActualSize ->
        if (!mapInitialised) {
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if (canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = canvasWidthPx / DEFAULT_TILE_PIXEL_SIZE
                val numTilesY = canvasHeightPx / DEFAULT_TILE_PIXEL_SIZE

                if (numTilesY > 0 && numTilesX > 0) {
                    tileMap = TileMap.createEmpty(
                        width = numTilesX,
                        height = numTilesY,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    )
                    mapInitialised = true
                }
            }
        }
    }

    val handlePropertyUpdate: (action: PropertyUpdateAction) -> Unit = { receivedAction ->
        when (receivedAction) {
            is PropertyUpdateAction.UpdateMapSize -> {
                val currentMapInstance = tileMap
                if (currentMapInstance == null) {
                    tileMap = TileMap.createEmpty(
                        width = receivedAction.newWidth,
                        height = receivedAction.newHeight,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    )
                } else {
                    val newResizedMap = TileMap.createResized(
                        originalMap = currentMapInstance,
                        newWidth = receivedAction.newWidth,
                        newHeight = receivedAction.newHeight
                    )
                    tileMap = newResizedMap
                }
                mapInitialised = true
            }

        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        EditorToolbar(
            currentTool = currentTool,
            onToolSelected = { tool -> currentTool = tool }
        )
        Column(Modifier.fillMaxSize().weight(1f)) {
            MapCanvas(
                tileMap = tileMap,
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxWidth()
                    .padding(all = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceDim),
                onTilePaint = { x, y ->
                    tileMap?.let { currentMap ->
                        if (currentTool == EditorTool.PENCIL) {
                            if (currentMap.layers.firstOrNull()
                                    ?.getTileId(x, y) != currentBrushId
                            ) {
                                tileMap = currentMap.withTileAt(
                                    layerIndex = 0,
                                    x = x,
                                    y = y,
                                    newTileId = currentBrushId
                                )
                            }
                        }
                    }
                },
                onCanvasReady = onCanvasReadyInit,
                backgroundColor =  MaterialTheme.colorScheme.background,
                gridColor = MaterialTheme.colorScheme.onBackground,
                inputMode = if(getCurrentPlatform() == Platform.Android) InputMode.Touch else InputMode.Mouse,
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (currentTileSet == null || currentTileSet?.isLoaded == false) {
                ImageDropArea(
                    modifier = Modifier
                        .weight(0.3f)
                        .fillMaxWidth()
                        .background(Color.DarkGray)
                        .padding(8.dp),
                    onImageReceived = { imageBitmap, _ ->
                        paletteError = null
                        try {
                            val assumedTilePixelWidth = 64
                            val assumedTilePixelHeight = 64
                            val cols = imageBitmap.width / assumedTilePixelWidth
                            val rows = imageBitmap.height / assumedTilePixelHeight

                            if (cols > 0 && rows > 0 &&
                                imageBitmap.width % assumedTilePixelWidth == 0 &&
                                imageBitmap.height % assumedTilePixelHeight == 0
                            ) {
                                val tilesForNewSet = mutableMapOf<Int, Tile>()
                                var nextTileIdOffset = 0


                                val existingTileSetsInMap = tileMap?.tileSets ?: emptyList()
                                existingTileSetsInMap.forEach { existingTS ->
                                    nextTileIdOffset += existingTS.totalTiles
                                }
                                for (r_idx in 0 until rows) {
                                    for (c_idx in 0 until cols) {
                                        val localTileIdInImage = r_idx * cols + c_idx
                                        val globalTileId = nextTileIdOffset + localTileIdInImage // Make it global
                                        tilesForNewSet[globalTileId] = Tile(
                                            id = globalTileId, // Store the global ID
                                            image = null,
                                            properties = emptyMap()
                                        )
                                    }
                                }

                                val newTileSet = TileSet(
                                    name = "Tileset_${existingTileSetsInMap.size}",
                                    tileSize = IntSize(assumedTilePixelWidth, assumedTilePixelHeight),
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
                                        width = 20,
                                        height = 15,
                                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                                    ).copy(tileSets = listOf(newTileSet))
                                    mapInitialised = true
                                } else {
                                    tileMap = tileMap?.copy(
                                        tileSets = tileMap!!.tileSets + newTileSet
                                    )
                                }
                            } else {
                                currentTileSet = null

                            }
                        } catch (e: Exception) {
                            currentTileSet = null
                        }
                    },
                    onError = { message ->
                        paletteError = message
                        currentTileSet = null
                        println("ERROR: ImageDropArea: $message")
                    }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text =
                            when(getCurrentPlatform()) {
                                Platform.Desktop -> ""
                                Platform.Android -> "Tap to Select File (PNG)"
                                Platform.Web -> "Click to Select File (PNG)"
                                Platform.Unknown -> "WHATT???? (PNG)"
                            },
                            color = if (paletteError != null) MaterialTheme.colorScheme.error else Color.White
                        )
                    }
                }
            } else {
                currentTileSet?.let { ts ->
                    TilePalette(
                        currentTileSet = ts,
                        selectedTileId = selectedTileIdInPalette,
                        onTileSelected = { tileId ->
                            selectedTileIdInPalette = tileId
                            currentBrushId = tileId
                        },
                        modifier = Modifier
                            .weight(0.3f)
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
            }
        }

        PropertiesToolbar(
            currentSelection = currentEditorSelection,
            onSelectionPropertyChanged = handlePropertyUpdate
        )
    } // End Main Row
}

@Composable
fun EditorToolbar(
    currentTool: EditorTool,
    onToolSelected: (EditorTool) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant) // Slightly different background
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Tools",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        IconButton(onClick = { onToolSelected(EditorTool.PENCIL) }) {
            Icon(
                imageVector = Icons.Filled.Create,
                contentDescription = "Pencil Tool",
                tint = if (currentTool == EditorTool.PENCIL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
