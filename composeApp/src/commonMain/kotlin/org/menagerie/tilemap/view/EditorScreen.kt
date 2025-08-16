package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

// Constants
const val DEFAULT_TILE_PIXEL_SIZE = 32
const val DEFAULT_MAP_WIDTH_TILES = 20
const val DEFAULT_MAP_HEIGHT_TILES = 15
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16

private val ACTION_TOOLBAR_COLLAPSED_WIDTH = 56.dp
private val PROPERTIES_TOOLBAR_COLLAPSED_WIDTH = 64.dp

@Composable
fun TileMapEditorView(
    viewModel: TileMapEditorViewModel = remember { TileMapEditorViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentInputMode = remember {
        if (getCurrentPlatform() == Platform.Android) InputMode.Touch else InputMode.Mouse
    }

    var isActionToolbarExpanded by remember { mutableStateOf(true) }
    var isPropertiesToolbarExpanded by remember { mutableStateOf(true) }

    // Corrected: Simplified logic for when the image drop area should be the primary content of the palette area
    val showImageDropAreaInPalette = uiState.isRequestingNewTileSetLoad || uiState.tileMap?.tileSets?.isEmpty() == true

    EditorScreenLayout(
        tileMap = uiState.tileMap,
        currentTool = uiState.currentTool,
        currentBrushId = uiState.currentBrushId,
        paletteError = uiState.paletteError,
        currentActiveTileSetForPalette = uiState.currentTileSet,
        selectedTileIdInPalette = uiState.selectedTileIdInPalette,
        currentEditorSelection = uiState.currentEditorSelection,
        newTileSetAssumedWidth = uiState.newTileSetAssumedWidth,
        newTileSetAssumedHeight = uiState.newTileSetAssumedHeight,
        inputMode = currentInputMode,
        isActionToolbarExpanded = isActionToolbarExpanded,
        onToggleActionToolbar = { isActionToolbarExpanded = !isActionToolbarExpanded },
        isPropertiesToolbarExpanded = isPropertiesToolbarExpanded,
        onTogglePropertiesToolbar = { isPropertiesToolbarExpanded = !isPropertiesToolbarExpanded },
        onToolSelected = { viewModel.selectTool(it) },
        onTilePaint = { x, y -> viewModel.paintTile(x, y) },
        onCanvasReadyInit = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
        onImageReceivedInDropArea = { imageBitmap, byteArray, name ->
            viewModel.loadImageForNewTileSet(imageBitmap, name)
        },
        onDropAreaError = { message ->
            viewModel.setPaletteError(message)
        },
        onPaletteTileSelected = { localTileId, selectedTileset ->
            viewModel.selectPaletteTile(localTileId, selectedTileset)
        },
        onSelectionChangeInToolbar = { newSelection ->
            viewModel.handleToolbarSelectionChange(newSelection)
        },
        onPropertyUpdate = { action ->
            viewModel.updateProperty(action)
        },
        onPaletteTabSelected = { tileSet ->
            // When a tileset tab is clicked, we are no longer "requesting a new tileset load"
            // and should update the active palette.
            viewModel.setActivePaletteTileSet(tileSet) // This will also clear isRequestingNewTileSetLoad
        },
        onAddNewTileSetRequested = {
            viewModel.requestNewTileSetLoad()
        },
        showImageDropAreaInPalette = showImageDropAreaInPalette
    )
}

@Composable
private fun EditorScreenLayout(
    tileMap: TileMap?,
    currentTool: EditorTool,
    currentBrushId: Int,
    paletteError: String?,
    currentActiveTileSetForPalette: TileSet?,
    selectedTileIdInPalette: Int?,
    currentEditorSelection: EditorSelection?,
    newTileSetAssumedWidth: Int,
    newTileSetAssumedHeight: Int,
    inputMode: InputMode,
    isActionToolbarExpanded: Boolean,
    onToggleActionToolbar: () -> Unit,
    isPropertiesToolbarExpanded: Boolean,
    onTogglePropertiesToolbar: () -> Unit,
    onToolSelected: (EditorTool) -> Unit,
    onTilePaint: (x: Int, y: Int) -> Unit,
    onCanvasReadyInit: (canvasSize: IntSize) -> Unit,
    onImageReceivedInDropArea: (imageBitmap: ImageBitmap, byteArray: ByteArray, fileName: String,) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (localTileId: Int, selectedTileset: TileSet) -> Unit,
    onSelectionChangeInToolbar: (EditorSelection) -> Unit,
    onPropertyUpdate: (PropertyUpdateAction) -> Unit,
    onPaletteTabSelected: (tileSet: TileSet) -> Unit,
    onAddNewTileSetRequested: () -> Unit,
    showImageDropAreaInPalette: Boolean
) {
    Row(modifier = Modifier.fillMaxSize()) {
        EditorActionToolbar(
            currentTool = currentTool,
            onToolSelected = onToolSelected,
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = onToggleActionToolbar,
            modifier = if (isActionToolbarExpanded) Modifier else Modifier.width(ACTION_TOOLBAR_COLLAPSED_WIDTH)
        )

        Column(
            Modifier
                .fillMaxHeight()
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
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

            PaletteOrDropArea(
                modifier = Modifier
                    .weight(0.3f)
                    .fillMaxWidth(),
                allTileSetsInMap = tileMap?.tileSets,
                currentActiveTileSet = currentActiveTileSetForPalette,
                selectedTileIdInPalette = selectedTileIdInPalette,
                initialNewTileSetAssumedWidth = newTileSetAssumedWidth,
                initialNewTileSetAssumedHeight = newTileSetAssumedHeight,
                paletteError = paletteError,
                onImageReceived = onImageReceivedInDropArea,
                onDropAreaError = onDropAreaError,
                onPaletteTileSelected = onPaletteTileSelected,
                onPaletteTabSelected = onPaletteTabSelected,
                onAddNewTileSetRequested = onAddNewTileSetRequested,
                showImageDropAreaAsContent = showImageDropAreaInPalette
            )
        }

        PropertiesToolbar(
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            onSelectionChange = onSelectionChangeInToolbar,
            onSelectionPropertyChanged = onPropertyUpdate,
            isExpanded = isPropertiesToolbarExpanded,
            onToggleExpanded = onTogglePropertiesToolbar,
            modifier = if (isPropertiesToolbarExpanded) {
                Modifier.width(250.dp).padding(start = 4.dp)
            } else {
                Modifier.width(PROPERTIES_TOOLBAR_COLLAPSED_WIDTH).padding(start = 4.dp)
            }
        )
    }
}

@Composable
private fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    allTileSetsInMap: Map<Int, TileSet>?,
    currentActiveTileSet: TileSet?,
    selectedTileIdInPalette: Int?, // TGID
    initialNewTileSetAssumedWidth: Int,
    initialNewTileSetAssumedHeight: Int,
    paletteError: String?,
    onImageReceived: (imageBitmap: ImageBitmap, byteArray: ByteArray, fileName: String,) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (localTileId: Int, selectedTileset: TileSet) -> Unit,
    onPaletteTabSelected: (tileSet: TileSet) -> Unit,
    onAddNewTileSetRequested: () -> Unit,
    showImageDropAreaAsContent: Boolean
) {
    val displayAssumedWidth = initialNewTileSetAssumedWidth
    val displayAssumedHeight = initialNewTileSetAssumedHeight

    val orderedTileSets = remember(allTileSetsInMap) {
        allTileSetsInMap?.values?.sortedBy { it.id } ?: emptyList()
    }

    val selectedPaletteTabIndex = remember(currentActiveTileSet, orderedTileSets, showImageDropAreaAsContent) {
        if (showImageDropAreaAsContent && orderedTileSets.isNotEmpty()) {
            orderedTileSets.size
        } else {
            currentActiveTileSet?.let { activeTs ->
                orderedTileSets.indexOfFirst { it.id == activeTs.id }
            } ?: -1
        }
    }

    // The main Column for PaletteOrDropArea
    Column(modifier = modifier.fillMaxSize()) {
        val shouldShowTabRow = orderedTileSets.isNotEmpty()

        if (shouldShowTabRow) {
            // New Box wrapper for the TabRow section
            Box(
                modifier = Modifier
                    .fillMaxWidth() // Box takes full width to allow alignment of its content
                    .wrapContentHeight(), // Box is only as tall as its content (the Row with TabRow)
                contentAlignment = Alignment.TopStart // Align the Row with TabRow to the TopStart within this Box
            ) {
                Row(
                    modifier = Modifier.wrapContentWidth(), // Row shrinks to fit TabRow
                    // horizontalArrangement = Arrangement.Start (not strictly needed if Box aligns to Start)
                ) {
                    TabRow(
                        selectedTabIndex = selectedPaletteTabIndex.coerceIn(0, orderedTileSets.size)
                    ) {
                        orderedTileSets.forEachIndexed { index, ts ->
                            Tab(
                                selected = index == selectedPaletteTabIndex && !showImageDropAreaAsContent,
                                onClick = { onPaletteTabSelected(ts) },
                                text = { Text(ts.name, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        Tab(
                            selected = showImageDropAreaAsContent,
                            onClick = { onAddNewTileSetRequested() },
                            modifier = Modifier.widthIn(min = 48.dp, max = 64.dp),
                            text = { Text("+", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Content display logic
        if (showImageDropAreaAsContent || orderedTileSets.isEmpty()) {
            ImageDropArea(
                modifier = Modifier.weight(1f).background(Color.DarkGray).padding(8.dp),
                onImageReceived = onImageReceived,
                onError = onDropAreaError
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val textColor = if (paletteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        Text("Load New Tileset", color = textColor, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when (getCurrentPlatform()) {
                                Platform.Desktop -> "Drop Image (PNG) or Click"
                                Platform.Android -> "Tap to Select Image (PNG)"
                                Platform.Web -> "Click to Select Image (PNG)"
                                Platform.Unknown -> "Load Tileset (PNG)"
                            },
                            color = textColor
                        )
                        Text(
                            "Assumed Tile Size: ${displayAssumedWidth}x${displayAssumedHeight}px",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        paletteError?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        } else if (currentActiveTileSet != null) {
            TilePalette(
                currentTileSet = currentActiveTileSet,
                selectedTileId = selectedTileIdInPalette,
                onTileSelected = { localTileId -> onPaletteTileSelected(localTileId, currentActiveTileSet) },
                modifier = Modifier.weight(1f).padding(8.dp)
            )
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("Error: Palette content could not be determined.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
