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
    onAddNewLayer: () -> Unit,
    onSelectLayer: (layerId: Int) -> Unit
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

        PropertiesToolbar(
            tileMapInstance = tileMap,
            currentSelection = currentEditorSelection,
            // --- MODIFICATION START ---
            defaultNewTileSetWidth = newTileSetAssumedWidth,
            defaultNewTileSetHeight = newTileSetAssumedHeight,
            // --- MODIFICATION END ---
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