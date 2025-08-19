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
import androidx.compose.material3.ScrollableTabRow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.*
import org.menagerie.tilemap.util.ImageDropArea
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import org.menagerie.tilemap.view.toolbarViews.EditorActionToolbar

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
        paletteError = uiState.paletteError,
        transientPaletteSuccessMessage = uiState.transientPaletteSuccessMessage,
        currentActiveTileSetForPalette = uiState.currentTileSet,
        currentBrushId = uiState.currentBrushId,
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
            viewModel.paintTile(layerId, x, y)
        },
        onCanvasReadyInit = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
        onImageReceivedInDropArea = { imageBitmap, name ->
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
        onAddNewLayer = { viewModel.addNewLayer() },
        onSelectLayer = { layerId -> viewModel.selectLayer(layerId) }
    )
}

@Composable
private fun EditorScreenLayout(
    tileMap: TileMap?,
    currentTool: EditorTool,
    paletteError: String?,
    transientPaletteSuccessMessage: String?,
    currentActiveTileSetForPalette: TileSet?,
    currentBrushId: Int?,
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
    onImageReceivedInDropArea: (imageBitmap: ImageBitmap, fileName: String) -> Unit,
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
        EditorActionToolbar(
            currentTool = currentTool,
            onToolSelected = onToolSelected,
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = onToggleActionToolbar,
            modifier = (if (isActionToolbarExpanded) Modifier else Modifier.width(ACTION_TOOLBAR_COLLAPSED_WIDTH))
                .padding(end = 4.dp)
        )

        LayerManagementView(
            modifier = Modifier
                .fillMaxHeight()
                .width(LAYER_MANAGEMENT_VIEW_WIDTH)
                .padding(end = 4.dp),
            layers = tileMap?.layers ?: emptyList(),
            activeLayerId = tileMap?.activeLayerId,
            onAddNewLayer = onAddNewLayer,
            onSelectLayer = onSelectLayer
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
                interactionMode = inputMode,
            )

            PaletteOrDropArea(
                modifier = Modifier
                    .weight(0.3f)
                    .fillMaxWidth(),
                allTileSetsInMap = tileMap?.tileSets,
                currentActiveTileSet = currentActiveTileSetForPalette,
                selectedTileIdInPalette = currentBrushId,
                initialNewTileSetAssumedWidth = newTileSetAssumedWidth,
                initialNewTileSetAssumedHeight = newTileSetAssumedHeight,
                paletteError = paletteError,
                onImageReceived = onImageReceivedInDropArea,
                onDropAreaError = onDropAreaError,
                onPaletteTileSelected = onPaletteTileSelected,
                onPaletteTabSelected = onPaletteTabSelected,
                onAddNewTileSetRequested = onAddNewTileSetRequested,
                showImageDropAreaAsContent = showImageDropAreaInPalette,
                transientPaletteSuccessMessage = transientPaletteSuccessMessage,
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
fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    allTileSetsInMap: Map<Int, TileSet>?,
    currentActiveTileSet: TileSet?,
    selectedTileIdInPalette: Int?, // TGID
    initialNewTileSetAssumedWidth: Int,
    initialNewTileSetAssumedHeight: Int,
    paletteError: String?,
    transientPaletteSuccessMessage: String?,
    onImageReceived: (imageBitmap: ImageBitmap, fileName: String) -> Unit,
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
        // If showImageDropAreaAsContent is true, and we intend to show the "+" tab,
        // its index will be after all existing tileset tabs.
        if (showImageDropAreaAsContent && orderedTileSets.isNotEmpty()) { // Condition for "+" tab being selected
            orderedTileSets.size
        } else {
            currentActiveTileSet?.let { activeTs ->
                orderedTileSets.indexOfFirst { it.id == activeTs.id }
            } ?: -1 // No specific tileset tab selected, or "+" tab not forced and no tilesets.
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Condition for showing the TabRow at all:
        // Show if there are tilesets OR if the drop area is explicitly requested (which might imply the "+" tab).
        // However, the "+" tab itself will now have its own condition.
        val shouldShowAnyTabs = orderedTileSets.isNotEmpty()

        if (shouldShowAnyTabs) { // Only show TabRow if there are tilesets to display or to add to
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                contentAlignment = Alignment.TopStart
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedPaletteTabIndex.coerceIn(
                        0,
                        // The max index depends on whether the "+" tab is present
                        if (orderedTileSets.isNotEmpty()) orderedTileSets.size else 0 // size for existing, size + 1 if "+" is shown
                    ),
                    edgePadding = 0.dp
                ) {
                    orderedTileSets.forEachIndexed { index, ts ->
                        Tab(
                            selected = index == selectedPaletteTabIndex && !showImageDropAreaAsContent,
                            onClick = { onPaletteTabSelected(ts) },
                            text = { Text(ts.name, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    // --- MODIFICATION START ---
                    // Only show the "+" tab if there is at least one tileset already.
                    if (orderedTileSets.isNotEmpty()) {
                        Tab(
                            selected = showImageDropAreaAsContent, // This tab is selected if we are in "add new" mode
                            onClick = { onAddNewTileSetRequested() },
                            modifier = Modifier.widthIn(min = 48.dp, max = 64.dp),
                            text = { Text("+", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    // --- MODIFICATION END ---
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Logic for showing ImageDropArea or TilePalette
        if (showImageDropAreaAsContent || (orderedTileSets.isEmpty() && currentActiveTileSet == null) ) {
            ImageDropArea(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp),
                onImageReceived = onImageReceived,
                onError = onDropAreaError,
                content = {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            var messageDisplayed = false

                            transientPaletteSuccessMessage?.let { successMsg ->
                                Text(
                                    text = successMsg,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    textAlign = TextAlign.Center
                                )
                                messageDisplayed = true
                            }

                            paletteError?.let { errorMsg ->
                                Text(
                                    text = errorMsg,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    textAlign = TextAlign.Center
                                )
                                messageDisplayed = true
                            }

                            val instructionColor = if (paletteError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            if (!messageDisplayed) {
                                Text(
                                    "Load New Tileset",
                                    color = instructionColor,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }

                            Text(
                                when (getCurrentPlatform()) {
                                    Platform.Desktop -> if (!messageDisplayed) "Drop PNG file or Click" else "Using assumed size below:"
                                    Platform.Android -> if (!messageDisplayed) "Tap to Select PNG Image" else "Using assumed size below:"
                                    Platform.Web -> if (!messageDisplayed) "Click to Select PNG Image" else "Using assumed size below:"
                                    Platform.Unknown -> if (!messageDisplayed) "Load Tileset (PNG)" else "Using assumed size below:"
                                },
                                color = instructionColor,
                                style = if (!messageDisplayed) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Text(
                                "Assumed Tile Size: ${displayAssumedWidth}x${displayAssumedHeight}px",
                                style = MaterialTheme.typography.bodySmall,
                                color = instructionColor,
                                modifier = Modifier.padding(top = 4.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            )
        } else if (currentActiveTileSet != null) {
            TilePalette(
                currentTileSet = currentActiveTileSet,
                currentBrushId = selectedTileIdInPalette, // Changed from currentBrushId
                onTileSelected = onPaletteTileSelected,
                modifier = Modifier.weight(1f).padding(8.dp)
            )
        } else { // This case implies orderedTileSets is not empty, but no specific tileset is active, and not showing drop area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                // Message when tilesets exist but none are selected and drop area isn't forced.
                Text(
                    "Select a tileset tab to view its tiles.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}



enum class InputMode { Mouse, Touch }
