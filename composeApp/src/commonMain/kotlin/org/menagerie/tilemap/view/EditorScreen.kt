package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.TileMapEditorViewModel
import org.menagerie.tilemap.model.getCurrentPlatform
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
private val PROPERTIES_TOOLBAR_DEFAULT_WIDTH = 250.dp
val PROPERTIES_TOOLBAR_MIN_WIDTH = 150.dp
private val PROPERTIES_TOOLBAR_MAX_WIDTH = 400.dp


enum class InputMode { Mouse, Touch }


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
    var isLayerManagementViewExpanded by remember { mutableStateOf(true) }
    var isPaletteOrDropAreaExpanded by remember { mutableStateOf(true) }

    var actionToolbarWidth by remember { mutableStateOf(ACTION_TOOLBAR_DEFAULT_WIDTH) }
    var layerManagementViewWidth by remember { mutableStateOf(LAYER_MANAGEMENT_VIEW_DEFAULT_WIDTH) }
    var paletteHeight by remember { mutableStateOf(PALETTE_DEFAULT_HEIGHT) }
    var propertiesToolbarWidth by remember { mutableStateOf(PROPERTIES_TOOLBAR_DEFAULT_WIDTH) }

    val showImageDropAreaInPalette = uiState.isRequestingNewTileSetLoad || uiState.tileMap?.tileSets?.isEmpty() == true
    val showTerrainEditor = uiState.currentTerrain != null // Determine if terrain editor should be shown

    Row(modifier = Modifier.fillMaxSize()) {

        EditorActionToolbar(
            currentTool = uiState.currentTool,
            onToolSelected = { viewModel.selectTool(it) },
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = { isActionToolbarExpanded = !isActionToolbarExpanded },
            onResize = { delta ->
                actionToolbarWidth = (actionToolbarWidth + delta).coerceIn(ACTION_TOOLBAR_MIN_WIDTH, ACTION_TOOLBAR_MAX_WIDTH)
            },
            modifier = (if (isActionToolbarExpanded) Modifier.width(actionToolbarWidth) else Modifier.width(TOOLBAR_COLLAPSED_WIDTH)),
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
                        viewModel.addTerrainToLayer(layerId, firstTileSetId, "New Terrain")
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
                }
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
            onToggleExpanded = { isLayerManagementViewExpanded = !isLayerManagementViewExpanded },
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
                    .weight(0.7f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceDim),
                onTilePaint = { layerId, x, y, previousGid ->
                    viewModel.paintTile(layerId, x, y)
                },
                onCanvasReady = { canvasSize -> viewModel.onCanvasReady(canvasSize) },
                backgroundColor = MaterialTheme.colorScheme.background,
                gridColor = MaterialTheme.colorScheme.onSurfaceVariant,
                interactionMode = currentInputMode,
            )

            // Conditional display of Palette or Terrain Editor
            if (showTerrainEditor && uiState.currentTerrain != null) {
                // Placeholder for TerrainEditor Composable
                // TerrainEditor(
                //     modifier = if (isPaletteOrDropAreaExpanded) { /* ... */ } else { /* ... */ },
                //     currentTerrain = uiState.currentTerrain!!,
                //     baseTileSet = uiState.tileMap?.findTileSet(uiState.currentTerrain!!.baseTileSetId),
                //     actions = remember(viewModel) { /* TerrainEditorActions */ },
                //     isExpanded = isPaletteOrDropAreaExpanded,
                //     onToggleExpanded = { isPaletteOrDropAreaExpanded = !isPaletteOrDropAreaExpanded },
                //     onResize = { delta -> /* paletteHeight resize logic */ },
                //     currentHeight = if (isPaletteOrDropAreaExpanded) paletteHeight else TOOLBAR_COLLAPSED_WIDTH,
                // )
                Text(
                    "Terrain Editor Placeholder for: ${uiState.currentTerrain?.name}",
                    modifier = if (isPaletteOrDropAreaExpanded) {
                        Modifier
                            .height(paletteHeight)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(8.dp)
                    } else {
                        Modifier
                            .height(TOOLBAR_COLLAPSED_WIDTH)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(8.dp)
                    }
                )
            } else {
                // Existing PaletteOrDropArea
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

                val currentPaletteState = remember(uiState, showImageDropAreaInPalette) {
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
                    modifier = if (isPaletteOrDropAreaExpanded) {
                        Modifier
                            .height(paletteHeight)
                            .fillMaxWidth()
                    } else {
                        Modifier
                            .height(TOOLBAR_COLLAPSED_WIDTH)
                            .fillMaxWidth()
                    },
                    paletteError = uiState.paletteError,
                    actions = paletteActions,
                    isExpanded = isPaletteOrDropAreaExpanded,
                    onToggleExpanded = { isPaletteOrDropAreaExpanded = !isPaletteOrDropAreaExpanded },
                    onResize = { delta ->
                        paletteHeight =
                            (paletteHeight + delta).coerceIn(PALETTE_MIN_HEIGHT, PALETTE_MAX_HEIGHT)
                    },
                    currentHeight = if (isPaletteOrDropAreaExpanded) paletteHeight else TOOLBAR_COLLAPSED_WIDTH,
                    paletteState = currentPaletteState,
                )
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

        val propertiesToolbarState = remember(uiState.tileMap, uiState.currentEditorSelection, uiState.newTileSetAssumedWidth, uiState.newTileSetAssumedHeight) {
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
