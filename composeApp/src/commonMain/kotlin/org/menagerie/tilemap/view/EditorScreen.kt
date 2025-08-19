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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileMapEditorViewModel
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.view.toolbarViews.EditorActionToolbar
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar

private val TOOLBAR_COLLAPSED_WIDTH = 50.dp

private val LAYER_MANAGEMENT_VIEW_WIDTH = 200.dp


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
    var isLayerManagementViewExpanded by remember {mutableStateOf(true)}
    var isPaletteOrDropAreaExpanded by remember {mutableStateOf(true)}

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
        isLayerManagementViewExpanded = isLayerManagementViewExpanded,
        onToggleLayerManagementView = { isLayerManagementViewExpanded = !isLayerManagementViewExpanded },
        isPaletteOrDropAreaExpanded = isPaletteOrDropAreaExpanded,
        onTogglePaletteOrDropArea = {isPaletteOrDropAreaExpanded = !isPaletteOrDropAreaExpanded},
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
    isLayerManagementViewExpanded: Boolean,
    onToggleLayerManagementView: () -> Unit,
    isPaletteOrDropAreaExpanded: Boolean,
    onTogglePaletteOrDropArea: () -> Unit,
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
    onAddNewLayer: () -> Unit,
    onSelectLayer: (layerId: Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize()) {
        EditorActionToolbar(
            currentTool = currentTool,
            onToolSelected = onToolSelected,
            isExpanded = isActionToolbarExpanded,
            onToggleExpanded = onToggleActionToolbar,
            modifier = (if (isActionToolbarExpanded) Modifier else Modifier.width(TOOLBAR_COLLAPSED_WIDTH))
                .padding(end = 4.dp)
        )

        LayerManagementView(
            modifier = Modifier
                .fillMaxHeight()
                .width(if(isLayerManagementViewExpanded) LAYER_MANAGEMENT_VIEW_WIDTH else TOOLBAR_COLLAPSED_WIDTH)
                .padding(end = 4.dp),
            layers = tileMap?.layers ?: emptyList(),
            activeLayerId = tileMap?.activeLayerId,
            onAddNewLayer = onAddNewLayer,
            onSelectLayer = onSelectLayer,
            isExpanded = isLayerManagementViewExpanded,
            onToggleExpanded = onToggleLayerManagementView,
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
                modifier = if(isPaletteOrDropAreaExpanded){Modifier
                    .weight(0.3f)
                    .fillMaxWidth()} else {
                    Modifier.height(TOOLBAR_COLLAPSED_WIDTH)},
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
                isExpanded = isPaletteOrDropAreaExpanded,
                onToggleExpanded = onTogglePaletteOrDropArea
            )
        }

        PropertiesToolbar(
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            defaultNewTileSetWidth = newTileSetAssumedWidth,
            defaultNewTileSetHeight = newTileSetAssumedHeight,
            onSelectionChange = onSelectionChangeInToolbar,
            onSelectionPropertyChanged = onPropertyUpdate,
            isExpanded = isPropertiesToolbarExpanded,
            onToggleExpanded = onTogglePropertiesToolbar,
            modifier = if (isPropertiesToolbarExpanded) {
                Modifier.width(250.dp).padding(start = 4.dp)
            } else {
                Modifier.width(TOOLBAR_COLLAPSED_WIDTH).padding(start = 4.dp)
            }
        )
    }
}