package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.* // Import all from model
import org.menagerie.tilemap.util.ImageDropArea
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import kotlin.collections.minOrNull
// import kotlin.collections.toMap // Not directly used here anymore, but good to have if needed


// Default values - consider making these configurable or part of settings
const val DEFAULT_TILE_PIXEL_SIZE = 32
const val DEFAULT_MAP_WIDTH_TILES = 20
const val DEFAULT_MAP_HEIGHT_TILES = 15
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16

@Composable
fun TileMapEditorView() {
    var currentTileSet by remember { mutableStateOf<TileSet?>(null) } // The tileset whose palette might be showing
    var paletteError by remember { mutableStateOf<String?>(null) }
    var selectedTileIdInPalette by remember { mutableStateOf<Int?>(null) }

    var currentTool by remember { mutableStateOf(EditorTool.PENCIL) }
    var currentBrushId by remember { mutableStateOf(TileMap.EMPTY_TILE_ID) }

    var tileMap by remember { mutableStateOf<TileMap?>(null) }
    var mapInitialised by remember { mutableStateOf(false) }

    // This is the source of truth for what the PropertiesToolbar should be showing
    var currentEditorSelection by remember { mutableStateOf<EditorSelection?>(null) }

    // State for TileSet properties, used when loading a new image
    var newTileSetAssumedWidth by remember { mutableStateOf(DEFAULT_NEW_TILESET_TILE_WIDTH) }
    var newTileSetAssumedHeight by remember { mutableStateOf(DEFAULT_NEW_TILESET_TILE_HEIGHT) }

    // --- Effects to manage currentEditorSelection ---

    // 1. When the map is first created/loaded, or if it becomes null
    LaunchedEffect(tileMap) {
        if (tileMap != null) {
            if (currentEditorSelection == null || currentEditorSelection is EditorSelection.MapSelected) {
                // If nothing is selected, or map was already selected (e.g. resized), re-affirm map selection
                currentEditorSelection = EditorSelection.MapSelected(tileMap!!)
            }
            // If a tileset was selected, and the map changes, the PropertiesToolbar will update its tabs.
            // The existing tileset selection can remain if that tileset is still part of the new map.
            // The LaunchedEffect in PropertiesToolbar will handle tab re-syncing.
        } else {
            currentEditorSelection = null // No map, no selection
            currentTileSet = null // No map, no current tileset for palette
            mapInitialised = false
        }
    }

    // 2. When currentTileSet (for palette/new load) changes, make it the active selection for properties
    LaunchedEffect(currentTileSet) {
        currentTileSet?.let { ts ->
            // Check if it's a "loaded" tileset (e.g., has an image)
            // This ensures that merely setting currentTileSet doesn't switch focus unless it's a full tileset
            if (ts.sourceImage != null) {
                currentEditorSelection = EditorSelection.TileSetSelected(ts)
            }
        }
    }

    // --- Callbacks ---

    val onCanvasReadyInit: (canvasSize: IntSize) -> Unit = { canvasActualSize ->
        if (!mapInitialised && tileMap == null) {
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if (canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = (canvasWidthPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)
                val numTilesY = (canvasHeightPx / DEFAULT_TILE_PIXEL_SIZE).coerceAtLeast(1)

                val newEmptyMap = TileMap.createEmpty(
                    width = numTilesX,
                    height = numTilesY,
                    tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                )
                tileMap = newEmptyMap // This will trigger LaunchedEffect(tileMap)
                mapInitialised = true
            }
        }
    }

    val handleSelectionChangeInToolbar: (EditorSelection) -> Unit = { newSelection ->
        currentEditorSelection = newSelection
        // If a TileSet was selected via the toolbar tab, also update currentTileSet for the palette
        if (newSelection is EditorSelection.TileSetSelected) {
            if (currentTileSet?.name != newSelection.tileset.name) {
                currentTileSet = newSelection.tileset
                // Clear palette-specific states if the tileset changes
                selectedTileIdInPalette = newSelection.tileset.tiles.keys.minOrNull()
                currentBrushId = selectedTileIdInPalette ?: TileMap.EMPTY_TILE_ID
                paletteError = null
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
                    tileMap = TileMap.createResized(
                        originalMap = currentMapInstance,
                        newWidth = receivedAction.newWidth,
                        newHeight = receivedAction.newHeight
                    )
                }
                mapInitialised = true // Map exists or was created (triggers LaunchedEffect(tileMap))
            }

            is PropertyUpdateAction.UpdateTileSetDimensions -> {
                paletteError = null // Clear previous errors
                val targetTileSetName = receivedAction.tileSetId
                val newWidth = receivedAction.newTileWidth
                val newHeight = receivedAction.newTileHeight

                var affectedTileSetInstance: TileSet? = null
                val updatedTileSets = tileMap?.tileSets?.map { ts ->
                    if (ts.name == targetTileSetName) {
                        ts.sourceImage?.let { imageBitmap ->
                            if (newWidth <= 0 || newHeight <= 0) {
                                paletteError = "Tile dimensions must be positive."
                                return@map ts // Return original on error
                            }

                            if (imageBitmap.width % newWidth == 0 && imageBitmap.height % newHeight == 0) {
                                val cols = imageBitmap.width / newWidth
                                val rows = imageBitmap.height / newHeight

                                var baseIdForThisTileset = 0
                                tileMap?.tileSets?.takeWhile { it.name != ts.name }?.forEach { prevTs ->
                                    baseIdForThisTileset += prevTs.totalTiles
                                }
                                val newTiles = mutableMapOf<Int, Tile>()
                                for (r_idx in 0 until rows) {
                                    for (c_idx in 0 until cols) {
                                        val localTileId = r_idx * cols + c_idx
                                        val globalTileId = baseIdForThisTileset + localTileId
                                        val oldTileToCopyPropertiesFrom = ts.tiles.values.find {
                                            // Super naive property preservation attempt
                                            // This needs a much better mapping if local IDs change structure
                                            (it.id - baseIdForThisTileset) == localTileId
                                        }
                                        newTiles[globalTileId] = Tile(
                                            id = globalTileId,
                                            image = null,
                                            properties = oldTileToCopyPropertiesFrom?.properties ?: emptyMap()
                                        )
                                    }
                                }
                                affectedTileSetInstance = ts.copy(
                                    tileSize = IntSize(newWidth, newHeight),
                                    tiles = newTiles.toMap(),
                                    columns = cols,
                                    rows = rows
                                )
                                affectedTileSetInstance!!
                            } else {
                                paletteError = "Image (${imageBitmap.width}x${imageBitmap.height}) not divisible by ${newWidth}x$newHeight."
                                ts
                            }
                        } ?: ts
                    } else {
                        ts
                    }
                }

                if (updatedTileSets != null) {
                    tileMap = tileMap?.copy(tileSets = updatedTileSets) // Triggers LaunchedEffect(tileMap)

                    // If the currently selected/active TileSet was the one modified, update its instance
                    // in currentTileSet (for palette) and currentEditorSelection (for properties tab)
                    if (affectedTileSetInstance != null && currentTileSet?.name == targetTileSetName) {
                        currentTileSet = affectedTileSetInstance // Triggers LaunchedEffect(currentTileSet)
                    }
                    if (affectedTileSetInstance != null &&
                        currentEditorSelection is EditorSelection.TileSetSelected &&
                        (currentEditorSelection as EditorSelection.TileSetSelected).tileset.name == targetTileSetName
                    ) {
                        currentEditorSelection = EditorSelection.TileSetSelected(affectedTileSetInstance!!)
                    }

                }

                if (paletteError == null && affectedTileSetInstance != null) {
                    newTileSetAssumedWidth = newWidth
                    newTileSetAssumedHeight = newHeight
                }
            }
        }
    }

    // --- UI Layout ---

    Row(modifier = Modifier.fillMaxSize()) {
        EditorToolbar(
            currentTool = currentTool,
            onToolSelected = { tool -> currentTool = tool }
        )

        Column(Modifier.fillMaxSize().weight(1f).padding(start = 4.dp, end = 4.dp)) { // Added padding
            MapCanvas(
                tileMap = tileMap,
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp) // Adjusted padding
                    .background(MaterialTheme.colorScheme.surfaceDim),
                onTilePaint = { x, y ->
                    tileMap?.let { currentMap ->
                        if (currentTool == EditorTool.PENCIL) {
                            if (currentBrushId != TileMap.EMPTY_TILE_ID) {
                                val layer = currentMap.layers.firstOrNull()
                                if (layer?.getTileId(x, y) != currentBrushId) {
                                    tileMap = currentMap.withTileAt(
                                        layerIndex = 0, // TODO: Make layer selectable
                                        x = x,
                                        y = y,
                                        newTileId = currentBrushId
                                    )
                                    // Note: tileMap instance changes, will trigger recompositions.
                                    // currentEditorSelection for MapSelected will get updated via LaunchedEffect.
                                }
                            }
                        }
                    }
                },
                onCanvasReady = onCanvasReadyInit,
                backgroundColor = MaterialTheme.colorScheme.background,
                gridColor = MaterialTheme.colorScheme.onSurfaceVariant, // Better contrast
                inputMode = if (getCurrentPlatform() == Platform.Android) InputMode.Touch else InputMode.Mouse,
            )

            paletteError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Area for loading new TileSet or displaying current TilePalette
            val showImageDropArea = currentTileSet == null || currentTileSet?.sourceImage == null ||
                    (currentEditorSelection is EditorSelection.MapSelected && tileMap?.tileSets?.isEmpty() == true)


            if (showImageDropArea) {
                ImageDropArea(
                    modifier = Modifier
                        .weight(0.3f)
                        .fillMaxWidth()
                        .background(Color.DarkGray) // Consider MaterialTheme color
                        .padding(8.dp),
                    onImageReceived = { imageBitmap, _ ->
                        paletteError = null
                        try {
                            // Use the component-local assumed dimensions for this new load
                            val currentAssumedTileWidth = newTileSetAssumedWidth
                            val currentAssumedTileHeight = newTileSetAssumedHeight

                            if (currentAssumedTileWidth <= 0 || currentAssumedTileHeight <= 0) {
                                paletteError = "Assumed tile dimensions must be positive."
                                return@ImageDropArea
                            }

                            if (imageBitmap.width % currentAssumedTileWidth == 0 &&
                                imageBitmap.height % currentAssumedTileHeight == 0
                            ) {
                                val cols = imageBitmap.width / currentAssumedTileWidth
                                val rows = imageBitmap.height / currentAssumedTileHeight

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
                                    tileSize = IntSize(currentAssumedTileWidth, currentAssumedTileHeight),
                                    tiles = tilesForNewSet.toMap(),
                                    sourceImage = imageBitmap,
                                    columns = cols,
                                    rows = rows
                                )

                                currentTileSet = newTileSet // Triggers LaunchedEffect to select it in properties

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
                                        "not divisible by assumed size (${currentAssumedTileWidth}x$currentAssumedTileHeight)."
                            }
                        } catch (e: Exception) {
                            paletteError = "Error processing image: ${e.message}"
                            // Consider logging e to console for debugging
                        }
                    },
                    onError = { message -> paletteError = message }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Load New Tileset", // Simpler text
                                color = if (paletteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                color = if (paletteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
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
                currentTileSet?.let { ts ->
                    TilePalette(
                        currentTileSet = ts,
                        selectedTileId = selectedTileIdInPalette,
                        onTileSelected = { tileId ->
                            selectedTileIdInPalette = tileId
                            currentBrushId = tileId
                            // Optional: If clicking a tile in palette should also select the tileset in Properties
                            if (currentEditorSelection !is EditorSelection.TileSetSelected ||
                                (currentEditorSelection as EditorSelection.TileSetSelected).tileset.name != ts.name) {
                                currentEditorSelection = EditorSelection.TileSetSelected(ts)
                            }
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
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            onSelectionChange = handleSelectionChangeInToolbar, // Critical for tab clicks
            onSelectionPropertyChanged = handlePropertyUpdate,
            modifier = Modifier.padding(start = 4.dp) // Give it some space
        )
    }
}

@Composable
fun EditorToolbar(
    currentTool: EditorTool,
    onToolSelected: (EditorTool) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)) // Elevated look
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .width(IntrinsicSize.Min), // Shrink to fit content
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Tools",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        IconButton(onClick = { onToolSelected(EditorTool.PENCIL) }) {
            Icon(
                imageVector = Icons.Filled.Create,
                contentDescription = "Pencil Tool",
                tint = if (currentTool == EditorTool.PENCIL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // Add other tools here (e.g., Eraser, Select)
    }
}

// Dummy getCurrentPlatform() - replace with your actual implementation
enum class Platform { Desktop, Android, Web, Unknown }
@Composable fun getCurrentPlatform(): Platform { return Platform.Desktop }

