package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp // Added for fixed width when collapsed
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.*
import org.menagerie.tilemap.util.ImageDropArea
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import org.menagerie.tilemap.view.toolbarViews.EditorActionToolbar


// Constants remain the same
const val DEFAULT_TILE_PIXEL_SIZE = 32
const val DEFAULT_MAP_WIDTH_TILES = 20
const val DEFAULT_MAP_HEIGHT_TILES = 15
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16

// Define collapsed widths - adjust these to fit your collapsed toolbar content
private val ACTION_TOOLBAR_COLLAPSED_WIDTH = 56.dp // Example: Enough for a vertical icon button and padding
private val PROPERTIES_TOOLBAR_COLLAPSED_WIDTH = 64.dp // Example: Enough for a vertical icon button and minimal text/padding


@Composable
fun TileMapEditorView(
    viewModel: TileMapEditorViewModel = remember { TileMapEditorViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()

    val currentInputMode = remember {
        if (getCurrentPlatform() == Platform.Android) InputMode.Touch else InputMode.Mouse
    }

    // State for toolbar expansion
    var isActionToolbarExpanded by remember { mutableStateOf(true) }
    var isPropertiesToolbarExpanded by remember { mutableStateOf(true) }

    EditorScreenLayout(
        tileMap = uiState.tileMap,
        currentTool = uiState.currentTool,
        currentBrushId = uiState.currentBrushId,
        paletteError = uiState.paletteError,
        currentTileSet = uiState.currentTileSet,
        selectedTileIdInPalette = uiState.selectedTileIdInPalette,
        currentEditorSelection = uiState.currentEditorSelection,
        newTileSetAssumedWidth = uiState.newTileSetAssumedWidth,
        newTileSetAssumedHeight = uiState.newTileSetAssumedHeight,
        inputMode = currentInputMode,
        // Pass state and toggles for toolbars
        isActionToolbarExpanded = isActionToolbarExpanded,
        onToggleActionToolbar = { isActionToolbarExpanded = !isActionToolbarExpanded },
        isPropertiesToolbarExpanded = isPropertiesToolbarExpanded,
        onTogglePropertiesToolbar = { isPropertiesToolbarExpanded = !isPropertiesToolbarExpanded },
        onToolSelected = { viewModel.selectTool(it) },
        onTilePaint = { x, y -> viewModel.paintTile(x, y) },
        onCanvasReadyInit = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
        onImageReceivedInDropArea = { imageBitmap, byteArray ->
            viewModel.loadImageForNewTileSet(imageBitmap, byteArray)
        },
        onDropAreaError = { message ->
            // TODO: Handle or log this error appropriately
        },
        onPaletteTileSelected = { tileId, selectedTileset ->
            viewModel.selectPaletteTile(tileId, selectedTileset)
        },
        onSelectionChangeInToolbar = { newSelection ->
            viewModel.handleToolbarSelectionChange(newSelection)
        },
        onPropertyUpdate = { action ->
            viewModel.updateProperty(action)
        }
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
    // New parameters for toolbar state
    isActionToolbarExpanded: Boolean,
    onToggleActionToolbar: () -> Unit,
    isPropertiesToolbarExpanded: Boolean,
    onTogglePropertiesToolbar: () -> Unit,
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
            onToolSelected = onToolSelected,
            // Pass expanded state and toggle callback
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = onToggleActionToolbar,
            modifier = if (isActionToolbarExpanded) {
                Modifier // Uses intrinsic width defined within EditorActionToolbar when expanded
            } else {
                Modifier.width(ACTION_TOOLBAR_COLLAPSED_WIDTH) // Fixed width when collapsed
            }
        )

        Column(
            Modifier
                .fillMaxHeight() // Make sure central column can use full height
                .weight(1f) // This column will take up the available space
                .padding(horizontal = 4.dp)
        ) {
            MapCanvas(
                tileMap = tileMap,
                modifier = Modifier
                    .weight(0.7f) // Takes 70% of the central column's height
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
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            PaletteOrDropArea(
                modifier = Modifier
                    .weight(0.3f) // Takes 30% of the central column's height
                    .fillMaxWidth(),
                currentTileSet = currentTileSet,
                selectedTileIdInPalette = selectedTileIdInPalette,
                initialNewTileSetAssumedWidth = newTileSetAssumedWidth,
                initialNewTileSetAssumedHeight = newTileSetAssumedHeight,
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
            // Pass expanded state and toggle callback
            isExpanded = isPropertiesToolbarExpanded,
            onToggleExpanded = onTogglePropertiesToolbar,
            modifier = if (isPropertiesToolbarExpanded) {
                Modifier
                    .width(250.dp) // Explicit width when expanded
                    .padding(start = 4.dp) // Original padding
            } else {
                Modifier
                    .width(PROPERTIES_TOOLBAR_COLLAPSED_WIDTH) // Fixed width when collapsed
                    .padding(start = 4.dp) // Keep padding for consistency
            }
        )
    }
}

@Composable
private fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    currentTileSet: TileSet?,
    selectedTileIdInPalette: Int?,
    initialNewTileSetAssumedWidth: Int,
    initialNewTileSetAssumedHeight: Int,
    paletteError: String?,
    onImageReceived: (imageBitmap: ImageBitmap, byteArray: ByteArray) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (tileId: Int, selectedTileset: TileSet) -> Unit,
    currentEditorSelection: EditorSelection?,
    tileMapHasNoTileSets: Boolean

) {
    val displayAssumedWidth = initialNewTileSetAssumedWidth
    val displayAssumedHeight = initialNewTileSetAssumedHeight


    val showImageDropArea = currentTileSet == null || currentTileSet.sourceImage == null ||
            (currentEditorSelection is EditorSelection.MapSelected && tileMapHasNoTileSets)

    if (showImageDropArea) {
        ImageDropArea(
            modifier = modifier // Use the modifier passed from parent
                .background(Color.DarkGray) // This background might be overridden by modifier if it also has one
                .padding(8.dp),
            onImageReceived = { img, bytes ->
                onImageReceived(img, bytes)
            },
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
                        "Assumed Tile Size: ${displayAssumedWidth}x${displayAssumedHeight}px",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    } else {
        // currentTileSet should not be null here if showImageDropArea is false and currentTileSet.sourceImage is not null
        currentTileSet.let { ts -> // Added null check for robustness, though logically should be non-null
            TilePalette(
                currentTileSet = ts,
                selectedTileId = selectedTileIdInPalette,
                onTileSelected = { tileId -> onPaletteTileSelected(tileId, ts) },
                modifier = modifier.padding(8.dp) // Use the modifier passed from parent, then add padding
            )
        }
    }
}
