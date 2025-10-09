package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.DEFAULT_PROJECT_NAME
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.model.viewModel.TileMapEditorViewModel
import org.menagerie.tilemap.view.toolbarViews.EditorActionToolbar
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbarActions
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbarState

private val TOOLBAR_COLLAPSED_WIDTH = 50.dp
// EditorActionToolbar
private val ACTION_TOOLBAR_DEFAULT_WIDTH = 100.dp
val ACTION_TOOLBAR_MIN_WIDTH = 50.dp
private val ACTION_TOOLBAR_MAX_WIDTH = 150.dp

// LayerManagementView
private val LAYER_MANAGEMENT_VIEW_DEFAULT_WIDTH = 150.dp
val LAYER_MANAGEMENT_VIEW_MIN_WIDTH = 50.dp // Referenced by LayerManager.kt
private val LAYER_MANAGEMENT_VIEW_MAX_WIDTH = 300.dp

// PaletteOrDropArea
private val PALETTE_DEFAULT_HEIGHT = 400.dp
val PALETTE_MIN_HEIGHT = 50.dp
private val PALETTE_MAX_HEIGHT = 600.dp

// PropertiesToolbar
private val PROPERTIES_TOOLBAR_DEFAULT_WIDTH = 300.dp
val PROPERTIES_TOOLBAR_MIN_WIDTH = 150.dp
private val PROPERTIES_TOOLBAR_MAX_WIDTH = 450.dp


enum class InputMode { Mouse, Touch }

data class FileMenuActions(
    val onNewProject: () -> Unit,
    val onLoadProject: () -> Unit,
    val onSaveProject: (saveAs: Boolean) -> Unit
)


@Composable
fun TileMapEditorView(
    viewModel: TileMapEditorViewModel = remember { TileMapEditorViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val platform = getCurrentPlatform()
    val currentInputMode = remember {
        if (platform == Platform.Android) InputMode.Touch else InputMode.Mouse
    }

    if (platform == Platform.Android) {
        AndroidProjectFilePicker(viewModel = viewModel)
    }

    var showWebRenameDialog by remember { mutableStateOf(false) }

    var showProjectSettingsDialog by remember { mutableStateOf(false) }
    var projectSettingsApplied by remember {mutableStateOf(false)}
    var deferredSaveAsArgument: Boolean? by remember { mutableStateOf(null) }


    val fileMenuActions = remember(viewModel) {
        FileMenuActions(
            onNewProject = {
                viewModel.createNewProject()
                projectSettingsApplied = false
                showProjectSettingsDialog = true
            },
            onLoadProject = {
                if (platform == Platform.Android) {
                    viewModel.triggerOpenFilePickerForProject()
                } else {
                    viewModel.initiateLoadProject("")
                }
                projectSettingsApplied = true //assume a loaded project has already been through setup
            },
            onSaveProject = { saveAs ->
                if (!projectSettingsApplied) {
                    deferredSaveAsArgument = saveAs // Store the original 'saveAs' intent
                    showProjectSettingsDialog = true
                } else {
                    // Existing save logic for when settings have already been applied
                    if (platform == Platform.Android) {
                        if (saveAs) {
                            viewModel.triggerSaveAsFilePicker(suggestedFileName = uiState.currentProject?.projectName.plus(".mapany"))
                        } else {
                            if (uiState.currentProjectUri != null) {
                                viewModel.saveProjectToUri(uiState.currentProjectUri!!)
                            } else {
                                viewModel.triggerSaveAsFilePicker(suggestedFileName = uiState.currentProject?.projectName.plus(".mapany"))
                            }
                        }
                    } else if (platform == Platform.Web && (uiState.currentProject?.projectName == DEFAULT_PROJECT_NAME || saveAs)) {
                        showWebRenameDialog = true
                    } else {
                        println(uiState.currentProject?.projectName)
                        viewModel.saveCurrentProject(
                            suggestedFileName = uiState.currentProject?.projectName.plus(".mapany")
                        )
                    }
                    deferredSaveAsArgument = null // Clear if we're proceeding directly
                }
            },

            )
    }


    var isActionToolbarExpanded by remember { mutableStateOf(true) }
    var isPropertiesToolbarExpanded by remember { mutableStateOf(true) }
    var isLayerManagementViewExpanded by remember { mutableStateOf(true) }
    var isPaletteOrDropAreaExpanded by remember { mutableStateOf(true) }

    var actionToolbarWidth by remember { mutableStateOf(ACTION_TOOLBAR_DEFAULT_WIDTH) }
    var layerManagementViewWidth by remember { mutableStateOf(LAYER_MANAGEMENT_VIEW_DEFAULT_WIDTH) }
    var paletteHeight by remember { mutableStateOf(PALETTE_DEFAULT_HEIGHT) }
    var propertiesToolbarWidth by remember { mutableStateOf(PROPERTIES_TOOLBAR_DEFAULT_WIDTH) }

    val showImageDropAreaInPalette = uiState.isRequestingNewTileSetLoad || uiState.tileMap?.tileSets?.isEmpty() == true
    val newTerrainRequestState = uiState.newTerrainRequest

    if(newTerrainRequestState != null){
        val tileSetsToShow = uiState.tileMap?.tileSets?.values?.toList() ?: emptyList()
        BaseTileSetSelectionDialog(
            availableTileSets = tileSetsToShow,
            initialTerrainName = newTerrainRequestState.initialName,
            onTileSetSelected = { selectedTileSetId ->
                viewModel.confirmNewTerrainWithSelectedTileSet(selectedTileSetId)
            },
            onCancel = {
                viewModel.cancelNewTerrainRequest()
            }
        )
    }

    if (showProjectSettingsDialog && uiState.currentProject != null) {
        ProjectSettingsDialog(
            currentProject = uiState.currentProject!!,
            onDismissRequest = { showProjectSettingsDialog = false },
            onConfirm = { updatedProject ->
                viewModel.updateProject(updatedProject)
                projectSettingsApplied = true
                showProjectSettingsDialog = false

                deferredSaveAsArgument?.let { originalSaveAs ->
                    // Now that settings are applied, call onSaveProject again with the original intent
                    fileMenuActions.onSaveProject(originalSaveAs)
                    deferredSaveAsArgument = null // Reset the deferred save argument
                }
            },
            isInitialSetupMode = !projectSettingsApplied // Show "Continue" if settings haven't been applied yet
        )
    }


    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            FileMenuBar(
                actions = fileMenuActions,
            )

            IconButton(
                onClick = { showProjectSettingsDialog = true }
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Project Settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.weight(.75f))

            Text(
                modifier = Modifier.weight(.5f),
                text = uiState.currentProject?.projectName ?: "Untitled Project",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.weight(.5f))
        }

        Row(modifier = Modifier.fillMaxSize()) {

            EditorActionToolbar(
                currentTool = uiState.currentTool,
                onToolSelected = { viewModel.selectTool(it) },
                isExpanded = isActionToolbarExpanded,
                onToggleExpanded = { isActionToolbarExpanded = !isActionToolbarExpanded },
                onResize = { delta ->
                    actionToolbarWidth = (actionToolbarWidth + delta).coerceIn(
                        ACTION_TOOLBAR_MIN_WIDTH,
                        ACTION_TOOLBAR_MAX_WIDTH
                    )
                },
                modifier = (if (isActionToolbarExpanded) Modifier.width(actionToolbarWidth) else Modifier.width(
                    TOOLBAR_COLLAPSED_WIDTH
                )),
                currentWidth = if (isActionToolbarExpanded) actionToolbarWidth else TOOLBAR_COLLAPSED_WIDTH
            )

            //----------HIERARCHY----------//
            val layerManagementActions = remember(viewModel) {
                LayerManagementViewActions(
                    onAddNewLayer = { viewModel.addNewLayer() },
                    onSelectItem = { itemId, itemType ->
                        viewModel.selectHierarchyItem(itemId, itemType)
                    },
                    onToggleLayerVisibility = { layerId ->
                        viewModel.toggleLayerVisibility(layerId)
                    },
                    onReorderLayer = { draggedIdString, targetIdString ->
                        viewModel.reorderLayer(draggedIdString, targetIdString)
                    },
                    onAddTerrainToLayer = { layerId ->
                        // For now, let's assume a default or prompt for baseTileSetId and name
                        // This might need a dialog in the future.
                        // For simplicity, we might pick the first available tileset if any.
                        val firstTileSetId = uiState.tileMap?.tileSets?.values?.firstOrNull()?.id
                        if (firstTileSetId != null) {
                            viewModel.addTerrainToLayer(layerId, "New Terrain")
                        } else {
                            viewModel.setPaletteError("Cannot create terrain: No tilesets available in map.")
                        }
                    },
                    onDeleteLayer = { layerId ->
                        viewModel.deleteLayer(layerId)
                    },
                    onDeleteTerrain = { layerId, terrainId -> // layerId might be redundant if terrainId is global
                        viewModel.deleteTerrain(terrainId) // Assuming global terrain ID
                    },
                    onToggleItemExpansion = { itemId ->
                        viewModel.toggleHierarchyItemExpansion(itemId)
                    },
                    onOptimizeMap = {
                        uiState.tileMap?.let {
                            val optimizedMap = viewModel.optimizeSingleMap(it)
                            viewModel.updateMap(optimizedMap)
                        }
                    },
                    onOptimizeLayer = { layerId ->
                        uiState.tileMap?.getLayerById(layerId)?.let { layer ->
                            val optimizedLayer = viewModel.optimizeSingleLayer(layer)
                            viewModel.updateLayer(optimizedLayer)
                        }
                    },
                )
            }

            HierarchyView(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (isLayerManagementViewExpanded) layerManagementViewWidth else TOOLBAR_COLLAPSED_WIDTH),
                mapName = uiState.tileMap?.mapName ?: "Map",
                layers = uiState.tileMap?.layers ?: emptyList(),
                allTerrains = uiState.tileMap?.terrains ?: emptyMap(), // Added this line
                activeItemId = uiState.activeHierarchyItemId,
                expandedItemIds = uiState.expandedHierarchyItemIds,
                actions = layerManagementActions,
                isExpanded = isLayerManagementViewExpanded,
                onToggleExpanded = {
                    isLayerManagementViewExpanded = !isLayerManagementViewExpanded
                },
                onResize = { delta ->
                    layerManagementViewWidth = (layerManagementViewWidth + delta).coerceIn(
                        LAYER_MANAGEMENT_VIEW_MIN_WIDTH,
                        LAYER_MANAGEMENT_VIEW_MAX_WIDTH
                    )
                },
                currentWidth = if (isLayerManagementViewExpanded) layerManagementViewWidth else TOOLBAR_COLLAPSED_WIDTH
            )
            //----------END HIERARCHY----------//

            //----------CANVAS & PALETTE/TERRAIN EDITOR----------//
            Column(
                Modifier
                    .fillMaxHeight()
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                MapCanvas(
                    tileMap = uiState.tileMap,
                    modifier = Modifier
                        .weight(0.7f) // Keep canvas taking up most of the vertical space
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceDim),
                    onTileTool = { layerId, x, y, previousGid ->
                        viewModel.paintTile(layerId, x, y)
                    },
                    onDragLayerTool = { updatedLayer ->
                        viewModel.moveLayer(updatedLayer)
                    },
                    onCanvasReady = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
                    backgroundColor = MaterialTheme.colorScheme.background,
                    gridColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    interactionMode = currentInputMode,
                    currentTool = uiState.currentTool,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isPaletteOrDropAreaExpanded) paletteHeight else TOOLBAR_COLLAPSED_WIDTH) // This is the single collapsible area
                ) {
                    // Control bar at the top of this panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)), // Visual for control bar
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween // Pushes buttons to opposite ends
                    ) {
                        // Palette/Terrain Mode Toggle Button
                        IconButton(onClick = { viewModel.toggleBottomPanelFocus() }) {
                            Icon(
                                imageVector = if (uiState.isTerrainEditorFocused) Icons.Filled.Landscape else Icons.Filled.Apps,
                                contentDescription = if (uiState.isTerrainEditorFocused) "Switch to Palette" else "Switch to Terrain Editor"
                            )
                        }

                        // Expand/Collapse Button for this panel
                        IconButton(onClick = {
                            isPaletteOrDropAreaExpanded = !isPaletteOrDropAreaExpanded
                        }) {
                            Icon(
                                imageVector = if (isPaletteOrDropAreaExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                contentDescription = "Toggle Panel Expansion"
                            )
                        }
                    }

                    // Content area, only composed and visible if expanded
                    if (isPaletteOrDropAreaExpanded) {
                        Box( // Use a Box to fill the remaining space when expanded
                            modifier = Modifier
                                .fillMaxSize() // Fills the parent Column's remaining space
                                .background(MaterialTheme.colorScheme.surfaceContainer) // Background for the content area
                        ) {
                            if (uiState.isTerrainEditorFocused) {
                                // Terrain Editor Content
                                var selectedTabIndex by remember { mutableStateOf(0) }
                                val tabTitles = listOf("Terrain Properties", "Autotile Rules")

                                Column(modifier = Modifier.fillMaxSize()) {
                                    TabRow(selectedTabIndex = selectedTabIndex) {
                                        tabTitles.forEachIndexed { index, title ->
                                            Tab(
                                                selected = selectedTabIndex == index,
                                                onClick = { selectedTabIndex = index },
                                                text = { Text(title) }
                                            )
                                        }
                                    }
                                    val currentTerrain = uiState.currentTerrain
                                    val currentTileMap = uiState.tileMap

                                    if (currentTerrain != null && currentTileMap != null) {
                                        val baseTs =
                                            currentTileMap.tileSets[currentTerrain.baseTileSetId]
                                        if (baseTs != null) {
                                            when (selectedTabIndex) {
                                                0 -> {
                                                    TerrainEditorPanel(
                                                        modifier = Modifier.fillMaxSize(),
                                                        terrain = currentTerrain,
                                                        baseTileSet = baseTs,
                                                        onToggleTileActive = { localTileId ->
                                                            viewModel.toggleTerrainTileActive(
                                                                currentTerrain.id,
                                                                localTileId
                                                            )
                                                        },
                                                        onApplyPresetToTerrain = { preset ->
                                                            viewModel.applyPresetToTerrain(
                                                                currentTerrain,
                                                                preset
                                                            )
                                                        },
                                                        onRequestChangeBaseTileSet = {
                                                            viewModel.requestChangeTerrainBaseTileSet(
                                                                currentTerrain.id
                                                            )
                                                        },
                                                    )
                                                }

                                                1 -> {
                                                    TerrainLayoutPanel(
                                                        modifier = Modifier.fillMaxSize(),
                                                        terrain = currentTerrain,
                                                        baseTileSet = baseTs,
                                                        onToggleAutotileRule = { localTileId, ruleX, ruleY ->
                                                            viewModel.toggleAutotileRule(
                                                                localTileId,
                                                                ruleX,
                                                                ruleY
                                                            )
                                                        },
                                                        onUpdateTileTieBreaker = { localTileId, newWeight ->
                                                            viewModel.updateTerrainTileTieBreaker(
                                                                currentTerrain.id,
                                                                localTileId,
                                                                newWeight
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                "Error: Base tileset for terrain '${currentTerrain.name}' not found.",
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                                    .padding(16.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            "No Terrain Selected or TileMap not available. Select a terrain from the hierarchy or create one.",
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                                .padding(16.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                // PaletteOrDropArea Content
                                val paletteActions = remember(viewModel) {
                                    PaletteActions(
                                        onImageReceived = { imageBitmap, name ->
                                            viewModel.loadImageForNewTileSet(imageBitmap, name)
                                        },
                                        onDropAreaError = { message ->
                                            viewModel.setPaletteError(message)
                                        },
                                        onPaletteTileSelected = { globalTileId ->
                                            viewModel.selectPaletteTile(globalTileId)
                                        },
                                        onPaletteTabSelected = { tileSet ->
                                            viewModel.setActivePaletteTileSet(tileSet)
                                        },
                                        onAddNewTileSetRequested = {
                                            viewModel.requestNewTileSetLoad()
                                        },
                                    )
                                }
                                val currentPaletteState =
                                    remember(uiState, showImageDropAreaInPalette) {
                                        PaletteState(
                                            allTileSetsInMap = uiState.tileMap?.tileSets,
                                            currentActiveTileSet = uiState.currentTileSet,
                                            selectedTileIdInPalette = uiState.currentBrushId,
                                            initialNewTileSetAssumedWidth = uiState.newTileSetAssumedWidth,
                                            initialNewTileSetAssumedHeight = uiState.newTileSetAssumedHeight,
                                            paletteError = uiState.paletteError,
                                            transientPaletteSuccessMessage = uiState.transientPaletteSuccessMessage,
                                            showImageDropAreaAsContent = showImageDropAreaInPalette
                                        )
                                    }
                                PaletteOrDropArea(
                                    modifier = Modifier.fillMaxSize(), // Palette fills the Box
                                    paletteError = uiState.paletteError,
                                    actions = paletteActions,
                                    isExpanded = isPaletteOrDropAreaExpanded, // Pass the panel's expanded state
                                    currentHeight = paletteHeight, // The current expanded height
                                    paletteState = currentPaletteState,
                                    onResize = { delta ->
                                        paletteHeight =
                                            (paletteHeight + delta).coerceIn(
                                                PALETTE_MIN_HEIGHT,
                                                PALETTE_MAX_HEIGHT
                                            )
                                    }
                                )
                            }
                        }
                    }
                }
            }
            //----------END CANVAS & PALETTE/TERRAIN EDITOR----------//

            //----------PROPERTIES----------//

            val propertiesToolbarActions = remember(viewModel) {
                PropertiesToolbarActions(
                    onSelectionChange = { newSelection ->
                        viewModel.handleToolbarSelectionChange(newSelection)
                    },
                    onSelectionPropertyChanged = { action ->
                        viewModel.updateProperty(action)
                    }
                )
            }

            val propertiesToolbarState = remember(
                uiState.tileMap,
                uiState.currentEditorSelection,
                uiState.newTileSetAssumedWidth,
                uiState.newTileSetAssumedHeight
            ) {
                PropertiesToolbarState(
                    tileMapInstance = uiState.tileMap,
                    currentSelection = uiState.currentEditorSelection,
                    defaultNewTileSetWidth = uiState.newTileSetAssumedWidth,
                    defaultNewTileSetHeight = uiState.newTileSetAssumedHeight,
                )
            }

            PropertiesToolbar(
                isExpanded = isPropertiesToolbarExpanded,
                onToggleExpanded = { isPropertiesToolbarExpanded = !isPropertiesToolbarExpanded },
                modifier = if (isPropertiesToolbarExpanded) {
                    Modifier.width(propertiesToolbarWidth).padding(start = 4.dp)
                } else {
                    Modifier.width(TOOLBAR_COLLAPSED_WIDTH).padding(start = 4.dp)
                },
                onResize = { delta ->
                    propertiesToolbarWidth = (propertiesToolbarWidth + delta).coerceIn(
                        PROPERTIES_TOOLBAR_MIN_WIDTH,
                        PROPERTIES_TOOLBAR_MAX_WIDTH
                    )
                },
                currentWidth = if (isPropertiesToolbarExpanded) propertiesToolbarWidth else TOOLBAR_COLLAPSED_WIDTH,
                state = propertiesToolbarState,
                actions = propertiesToolbarActions,
            )
            //----------END PROPERTIES----------//
        }
    }


    if (showWebRenameDialog) {
        WebProjectRenameDialog(
            initialProjectName = uiState.currentProject?.projectName ?: DEFAULT_PROJECT_NAME,
            onDismissRequest = { showWebRenameDialog = false },
            onSaveProject = { newName ->
                // 2. Trigger the actual save/download operation
                viewModel.saveCurrentProject(suggestedFileName = newName.plus(".mapany"))
                showWebRenameDialog = false
            }
        )
    }

}



@Composable
fun FileMenuBar(
    actions: FileMenuActions,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { showMenu = !showMenu }) {
            Icon(
                Icons.Default.FileOpen,
                contentDescription = "File",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("New Project") },
                onClick = {
                    actions.onNewProject()
                    showMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Load Project") },
                onClick = {
                    actions.onLoadProject()
                    showMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Save Project") },
                onClick = {
                    actions.onSaveProject(false)
                    showMenu = false
                }
            )
            if(getCurrentPlatform() == Platform.Android || getCurrentPlatform() == Platform.Web)
            {
                DropdownMenuItem(
                    text = { Text("Save Project As") },
                    onClick = {
                        actions.onSaveProject(true)
                        showMenu = false
                    }
                )
            }
        }
    }
}

@Composable
internal expect fun AndroidProjectFilePicker(
    viewModel: TileMapEditorViewModel
)