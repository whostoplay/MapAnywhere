package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add // Already here, good
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

// Constants (no changes here)
const val DEFAULT_TILE_PIXEL_SIZE = 32
const val DEFAULT_MAP_WIDTH_TILES = 20
const val DEFAULT_MAP_HEIGHT_TILES = 15
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 16
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 16

private val ACTION_TOOLBAR_COLLAPSED_WIDTH = 56.dp
private val PROPERTIES_TOOLBAR_COLLAPSED_WIDTH = 64.dp
private val LAYER_MANAGEMENT_VIEW_WIDTH = 200.dp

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
        onTilePaint = { layerId, x, y, previousGid ->
            viewModel.paintTile(x, y)
        },
        onCanvasReadyInit = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
        onImageReceivedInDropArea = { imageBitmap, _, name ->
            viewModel.loadImageForNewTileSet(imageBitmap, name)
        },
        onDropAreaError = { message ->
            viewModel.setPaletteError(message)
        },
        onPaletteTileSelected = { globalTileId ->
            viewModel.selectPaletteTile(globalTileId)
        },
        onSelectionChangeInToolbar = { newSelection ->
            viewModel.handleToolbarSelectionChange(newSelection)
        },
        onPropertyUpdate = { action ->
            viewModel.updateProperty(action)
        },
        onPaletteTabSelected = { tileSet ->
            viewModel.setActivePaletteTileSet(tileSet)
        },
        onAddNewTileSetRequested = {
            viewModel.requestNewTileSetLoad()
        },
        showImageDropAreaInPalette = showImageDropAreaInPalette,
        // Layer Management Callbacks
        onAddNewLayer = { viewModel.addNewLayer() }, // Pass this down
        onSelectLayer = { layerId -> viewModel.selectLayer(layerId) } // Pass this down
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
    onTilePaint: (layerId: Int, x: Int, y: Int, previousGlobalTileId: Int) -> Unit,
    onCanvasReadyInit: (canvasSize: IntSize) -> Unit,
    onImageReceivedInDropArea: (imageBitmap: ImageBitmap, byteArray: ByteArray, fileName: String) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (globalTileId: Int) -> Unit,
    onSelectionChangeInToolbar: (EditorSelection) -> Unit,
    onPropertyUpdate: (PropertyUpdateAction) -> Unit,
    onPaletteTabSelected: (tileSet: TileSet) -> Unit,
    onAddNewTileSetRequested: () -> Unit,
    showImageDropAreaInPalette: Boolean,
    // Layer Management Callbacks
    onAddNewLayer: () -> Unit, // Receive the callback
    onSelectLayer: (layerId: Int) -> Unit // Receive the callback
) {
    Row(modifier = Modifier.fillMaxSize()) {
        // 1. Editor Action Toolbar (Moved to the far left)
        EditorActionToolbar(
            currentTool = currentTool,
            onToolSelected = onToolSelected,
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = onToggleActionToolbar,
            modifier = (if (isActionToolbarExpanded) Modifier else Modifier.width(ACTION_TOOLBAR_COLLAPSED_WIDTH))
                .padding(end = 4.dp) // Add some padding if next to another element
        )

        // 2. Layer Management View (Stays to the right of the action toolbar)
        LayerManagementView(
            modifier = Modifier
                .fillMaxHeight()
                .width(LAYER_MANAGEMENT_VIEW_WIDTH)
                .padding(end = 4.dp), // Padding before the central area
            layers = tileMap?.layers ?: emptyList(),
            activeLayerId = tileMap?.activeLayerId,
            onAddNewLayer = onAddNewLayer, // Pass the callback here
            onSelectLayer = onSelectLayer
        )

        // 3. Central Area (Map Canvas and Palette)
        Column(
            Modifier
                .fillMaxHeight()
                .weight(1f) // Takes up remaining space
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
                interactionMode = inputMode,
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

        // 4. Properties Toolbar (Remains on the far right)
        PropertiesToolbar(
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            onSelectionChange = onSelectionChangeInToolbar,
            onSelectionPropertyChanged = onPropertyUpdate,
            isExpanded = isPropertiesToolbarExpanded,
            onToggleExpanded = onTogglePropertiesToolbar,
            modifier = if (isPropertiesToolbarExpanded) {
                Modifier.width(250.dp).padding(start = 4.dp) // Only start padding now
            } else {
                Modifier.width(PROPERTIES_TOOLBAR_COLLAPSED_WIDTH).padding(start = 4.dp) // Only start padding
            }
        )
    }
}

@Composable
private fun LayerManagementView(
    modifier: Modifier = Modifier,
    layers: List<MapLayer>,
    activeLayerId: Int?,
    onAddNewLayer: () -> Unit, // Receive the callback
    onSelectLayer: (layerId: Int) -> Unit
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(8.dp)
    ) {
        // --- START: Added Row for Title and Add Button ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Layers", style = MaterialTheme.typography.titleSmall, color = Color.White)
            IconButton(onClick = onAddNewLayer) { // Use the passed callback
                Icon(Icons.Filled.Add, contentDescription = "Add New Layer", tint = Color.White)
            }
        }
        Spacer(Modifier.height(8.dp)) // Add some space after the header
        // --- END: Added Row for Title and Add Button ---

        if (layers.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No layers yet. Click '+' to add.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) { // Ensure LazyColumn takes available space
                items(layers, key = { it.id }) { layer ->
                    LayerItem(
                        layer = layer,
                        isActive = layer.id == activeLayerId,
                        onClick = { onSelectLayer(layer.id) }
                    )
                }
            }
        }
        // TODO: Add controls for reordering, deleting, toggling visibility, etc. later
    }
}

@Composable
private fun LayerItem( // No changes to LayerItem itself needed for the "+" button
    layer: MapLayer,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent // Or MaterialTheme.colorScheme.surfaceContainerLowest for consistency
            )
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Text(
            text = layer.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
        // TODO: Add visibility toggle icon, delete icon, drag handle for reordering later
    }
}


@Composable
private fun PaletteOrDropArea( /* ...No changes in this function's signature or body based on requests... */
                               modifier: Modifier = Modifier,
                               allTileSetsInMap: Map<Int, TileSet>?,
                               currentActiveTileSet: TileSet?,
                               selectedTileIdInPalette: Int?, // TGID
                               initialNewTileSetAssumedWidth: Int,
                               initialNewTileSetAssumedHeight: Int,
                               paletteError: String?,
                               onImageReceived: (imageBitmap: ImageBitmap, byteArray: ByteArray, fileName: String) -> Unit,
                               onDropAreaError: (message: String) -> Unit,
                               onPaletteTileSelected: (globalTileId: Int) -> Unit,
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
            orderedTileSets.size // The "Add New" tab
        } else {
            currentActiveTileSet?.let { activeTs ->
                orderedTileSets.indexOfFirst { it.id == activeTs.id }
            } ?: -1 // No specific tileset tab selected
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        val shouldShowTabRow = orderedTileSets.isNotEmpty() || showImageDropAreaAsContent

        if (shouldShowTabRow) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                contentAlignment = Alignment.TopStart
            ) {
                Row(
                    modifier = Modifier.wrapContentWidth(),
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

        if (showImageDropAreaAsContent || (orderedTileSets.isEmpty() && currentActiveTileSet == null) ) {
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
                onTileSelected = onPaletteTileSelected,
                modifier = Modifier.weight(1f).padding(8.dp)
            )
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                if (orderedTileSets.isNotEmpty()) {
                    Text("Select a tileset tab or '+' to load.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("No tilesets loaded. Click '+' to add one.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}


enum class InputMode { Mouse, Touch }
