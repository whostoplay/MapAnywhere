package org.menagerie.tilemap.model.viewModel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.DEFAULT_LAYER_GRID_HEIGHT
import org.menagerie.tilemap.model.DEFAULT_LAYER_GRID_WIDTH
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.EditorSelection.*
import org.menagerie.tilemap.model.LayerProperties
import org.menagerie.tilemap.view.toolbarViews.EditorTool // Assuming this path
import org.menagerie.tilemap.view.HierarchyItemType
// Import the PropertyUpdateAction defined by the user
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.TileShape


// ViewModel specific defaults
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 32
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 32

open class PlatformViewModel // Placeholder for potential platform-specific ViewModel base

data class TileMapEditorUiState(
    val tileMap: TileMap? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.Companion.EMPTY_TILE_ID,
    val currentTileSet: TileSet? = null,
    val currentTerrain: Terrain? = null,
    val currentEditorSelection: EditorSelection? = null,
    val activeHierarchyItemId: String? = null,
    val newTileSetAssumedWidth: Int = DEFAULT_NEW_TILESET_TILE_WIDTH,
    val newTileSetAssumedHeight: Int = DEFAULT_NEW_TILESET_TILE_HEIGHT,
    val paletteError: String? = null,
    val isRequestingNewTileSetLoad: Boolean = false,
    val editorCanvasActualSize: IntSize = IntSize.Zero,
    val transientPaletteSuccessMessage: String? = null,
    val expandedHierarchyItemIds: Set<String> = setOf("map_root"),
    val isTerrainEditorFocused: Boolean = false
)

class TileMapEditorViewModel : PlatformViewModel() {

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

    private val imageDropViewModel = ImageDropViewModel()
    private val paletteViewModel = PaletteViewModel()
    private val terrainViewModel = TerrainViewModel()
    private val hierarchyViewModel = HierarchyViewModel()
    private val propertiesViewModel = PropertiesViewModel()
    private val canvasViewModel = CanvasViewModel()
    

    init {
        createNewTileMap()
    }

    private fun createNewTileMap(
        initialDefaultLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
        initialDefaultLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT
    ) {
        val newMap = TileMap.Companion.createEmpty(
            mapName = "Untitled Map",
            initialDefaultNewLayerGridWidth = initialDefaultLayerGridWidth,
            initialDefaultNewLayerGridHeight = initialDefaultLayerGridHeight
        )
        val mapRootId = "map_root"
        _uiState.update {
            val needsTileset = newMap.tileSets.isEmpty() && newMap.terrains.isEmpty()
            it.copy(
                tileMap = newMap,
                currentEditorSelection = MapSelected(newMap),
                activeHierarchyItemId = mapRootId,
                currentTileSet = null,
                currentTerrain = null, 
                currentBrushId = TileMap.Companion.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset,
                paletteError = null,
                transientPaletteSuccessMessage = null,
                isTerrainEditorFocused = false
            )
        }
    }

// In TileMapEditorViewModel.kt

    fun onCanvasReady(canvasActualSize: IntSize) {
        // The responsibility of CanvasViewModel.onCanvasReady is primarily to acknowledge.
        // Map creation if null is still managed by EditorViewModel.
        // canvasViewModel.onCanvasReady(canvasActualSize, _uiState.value.tileMap) // Call if it had significant logic

        _uiState.update { it.copy(editorCanvasActualSize = canvasActualSize) }
        val currentMap = _uiState.value.tileMap
        if (currentMap == null) {
            createNewTileMap() // This responsibility remains here for now
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(currentTool = tool) }
    }

    fun paintTile(layerIdFromCanvas: Int, xInLayerGrid: Int, yInLayerGrid: Int) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return

        // Active layer ID for painting is typically the map's active layer,
        // but eyedropper might pick from any layer.
        // The CanvasViewModel's paintTile will handle this distinction.
        val activeLayerIdForPainting = currentMap.activeLayerId

        val result = canvasViewModel.paintTile(
            tileMap = currentMap,
            activeLayerIdFromMap = activeLayerIdForPainting,
            layerIdFromCanvas = layerIdFromCanvas, // Specifically for eyedropper context
            xInLayerGrid = xInLayerGrid,
            yInLayerGrid = yInLayerGrid,
            currentTool = currentState.currentTool,
            currentBrushId = currentState.currentBrushId,
            isTerrainEditorFocused = currentState.isTerrainEditorFocused,
            currentTerrain = currentState.currentTerrain // For future terrain painting logic
        )

        result.updatedTileMap?.let { updatedMap ->
            _uiState.update {
                var newUiState = it.copy(tileMap = updatedMap)
                if (result.error != null) {
                    newUiState = newUiState.copy(paletteError = result.error)
                }

                // Handle eyedropper results
                if (currentState.currentTool == EditorTool.EYEDROPPER) {
                    if (result.newBrushIdForEyedropper != null && result.newTileSetForEyedropper != null) {
                        // Eyedropper successfully picked a tile
                        val paletteResult = paletteViewModel.handlePaletteTileSelected(
                            result.newBrushIdForEyedropper,
                            updatedMap // Use the potentially updated map
                        )
                        newUiState = newUiState.copy(
                            currentBrushId = paletteResult.newBrushId,
                            currentTileSet = paletteResult.selectedTileSet ?: newUiState.currentTileSet,
                            currentTerrain = if (paletteResult.selectedTileSet != null) null else newUiState.currentTerrain,
                            currentEditorSelection = paletteResult.selectedTileSet?.let { ts -> TileSetSelected(ts) } ?: newUiState.currentEditorSelection,
                            currentTool = EditorTool.PENCIL, // Switch to pencil after eyedropper
                            paletteError = paletteResult.error ?: result.error, // Prioritize palette error
                            isRequestingNewTileSetLoad = false,
                            isTerrainEditorFocused = false // Focus palette after eyedropper
                        )
                    } else if (result.error != null) {
                        // Eyedropper had an error from CanvasViewModel
                        newUiState = newUiState.copy(paletteError = result.error)
                    }
                }
                newUiState
            }
        } ?: if (result.error != null) {
            // If updatedTileMap is null but there's an error (e.g., trying to paint on invisible layer)
            _uiState.update { it.copy(paletteError = result.error) }
        } else {

        }
    }

    fun selectPaletteTile(globalTileId: Int) {
        val currentMap = _uiState.value.tileMap
        val result = paletteViewModel.handlePaletteTileSelected(globalTileId, currentMap)

        _uiState.update {
            it.copy(
                currentBrushId = result.newBrushId,
                currentTileSet = result.selectedTileSet ?: it.currentTileSet, 
                currentTerrain = if (result.selectedTileSet != null) null else it.currentTerrain, 
                paletteError = result.error,
                isTerrainEditorFocused = if (result.selectedTileSet != null) false else it.isTerrainEditorFocused // Selecting a tile means palette focus
            )
        }
    }


    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            val currentMap = currentState.tileMap ?: return@update updatedState
            var newActiveHierarchyItemId = currentState.activeHierarchyItemId
            var tileMapUpdate = currentMap 
            var newIsTerrainEditorFocused = currentState.isTerrainEditorFocused

            when (newSelection) {
                is TileSetSelected -> {
                    val paletteResult = paletteViewModel.handlePaletteTabSelected(newSelection.tileset)
                    newActiveHierarchyItemId = "tileset_${paletteResult.activeTileSet.id}"
                    updatedState = updatedState.copy(
                        currentTileSet = paletteResult.activeTileSet,
                        currentTerrain = null, 
                        currentBrushId = paletteResult.newBrushId,
                        paletteError = null,
                        isRequestingNewTileSetLoad = false,
                        activeHierarchyItemId = newActiveHierarchyItemId,
                        isTerrainEditorFocused = false // Explicitly selecting a tileset focuses palette
                    )
                }
                is LayerSelected -> {
                    val layerProperties = newSelection.layer
                    newActiveHierarchyItemId = "layer_${layerProperties.layerId}"
                    val mapLayer = currentMap.getLayerById(layerProperties.layerId)

                    if (mapLayer == null) {
                        newActiveHierarchyItemId = "map_root"
                        updatedState = updatedState.copy(
                            currentEditorSelection = MapSelected(currentMap),
                            activeHierarchyItemId = newActiveHierarchyItemId
                            // isTerrainEditorFocused remains as is
                        )
                    } else {
                        if (currentMap.activeLayerId != mapLayer.id) {
                            tileMapUpdate = currentMap.withActiveLayer(mapLayer.id)
                        }
                        // If terrain editor was focused, check if currentTerrain is valid for this new layer
                        if (newIsTerrainEditorFocused) {
                            val currentTerrain = updatedState.currentTerrain
                            if (currentTerrain != null && !mapLayer.terrainIds.contains(currentTerrain.id)) {
                                updatedState = updatedState.copy(currentTerrain = null) // Terrain not on this layer
                                // Keep terrain editor focused? Or switch to palette? For now, keep. User must pick another terrain or toggle.
                            }
                        }
                    }
                }
                is MapSelected -> {
                    newActiveHierarchyItemId = "map_root"
                    // If terrain editor was focused, clear currentTerrain as it's layer-specific
                    if (newIsTerrainEditorFocused) {
                        updatedState = updatedState.copy(currentTerrain = null)
                        // Keep terrain editor focused? Or switch to palette? For now, keep.
                    }
                }
                is TileInstanceSelected -> {
                    // Placeholder for future logic
                }
                is TerrainSelected -> {
                    val terrain = currentMap.terrains[newSelection.terrainId]
                    val parentLayer = currentMap.getLayerById(newSelection.layerId)
                    if (terrain != null && parentLayer != null) {
                        newActiveHierarchyItemId = "layer_${parentLayer.id}_terrain_${terrain.id}"
                        updatedState = updatedState.copy(
                            currentTerrain = terrain,
                            // currentTileSet & currentBrushId are preserved but not active for drawing
                            paletteError = null,
                            isTerrainEditorFocused = true // Selecting a terrain focuses the terrain editor
                        )
                         if (tileMapUpdate.activeLayerId != parentLayer.id) {
                            tileMapUpdate = tileMapUpdate.withActiveLayer(parentLayer.id)
                        }
                    } else { 
                        val fallbackSelection = parentLayer?.let { LayerSelected(
                            LayerProperties(
                                it.name,
                                it.isVisible,
                                it.id
                            )
                        ) } ?: MapSelected(currentMap)
                        newActiveHierarchyItemId = parentLayer?.let { "layer_${it.id}" } ?: "map_root"
                        updatedState = updatedState.copy(
                            currentEditorSelection = fallbackSelection,
                            currentTerrain = null, // Fallback, clear terrain
                            paletteError = "Selected terrain or its parent layer not found.",
                            isTerrainEditorFocused = false // Fallback, switch to palette
                        )
                    }
                }
            }
            updatedState.copy(
                tileMap = tileMapUpdate,
                activeHierarchyItemId = newActiveHierarchyItemId
                // isTerrainEditorFocused is updated within the when branches
            )
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return

        val result = propertiesViewModel.handlePropertyUpdate(
            currentMap = currentMap,
            action = action,
            currentEditorSelection = currentState.currentEditorSelection,
            currentActiveHierarchyItemId = currentState.activeHierarchyItemId,
            currentTileSetForState = currentState.currentTileSet,
            currentTerrainForState = currentState.currentTerrain
        )

        _uiState.update {
            it.copy(
                tileMap = result.updatedTileMap,
                currentEditorSelection = result.updatedEditorSelection ?: it.currentEditorSelection,
                activeHierarchyItemId = result.updatedActiveHierarchyItemId ?: it.activeHierarchyItemId,
                currentTileSet = result.updatedCurrentTileSet ?: it.currentTileSet,
                currentTerrain = result.updatedCurrentTerrain ?: it.currentTerrain,
                newTileSetAssumedWidth = result.newTileSetAssumedWidth ?: it.newTileSetAssumedWidth,
                newTileSetAssumedHeight = result.newTileSetAssumedHeight ?: it.newTileSetAssumedHeight,
                isTerrainEditorFocused = when (action) {
                    is PropertyUpdateAction.UpdateTileSetName, is PropertyUpdateAction.UpdateTileSetDimensions -> false
                    is PropertyUpdateAction.UpdateTerrainName -> true
                    else -> it.isTerrainEditorFocused // Default to no change
                }
            )
        }
    }


    fun addNewLayer(name: String = "New Layer") {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val updatedMap = currentMap.withNewLayer(
                name = name,
                makeActive = true
            )
            val newLayer = updatedMap.layers.last() 
            val newLayerId = newLayer.id
            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = LayerSelected(
                    LayerProperties(
                        name = newLayer.name,
                        isVisible = newLayer.isVisible,
                        layerId = newLayerId
                    )
                ),
                activeHierarchyItemId = "layer_${newLayerId}"
                // isTerrainEditorFocused remains as is, layer creation shouldn't switch focus from terrain editor if it was active
            )
        }
    }

    fun deleteLayer(layerId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val layerToDelete = currentMap.getLayerById(layerId) ?: return@update currentState

            var updatedMap = currentMap.withoutLayer(layerId)
            var newSelection: EditorSelection = MapSelected(updatedMap)
            var newActiveHierarchyItemId: String? = "map_root"
            var newCurrentTerrain = currentState.currentTerrain
            var newIsTerrainEditorFocused = currentState.isTerrainEditorFocused

            val terrainsToDelete = layerToDelete.terrainIds.toSet()
            if (terrainsToDelete.isNotEmpty()) {
                updatedMap = updatedMap.withoutTerrains(terrainsToDelete)
                 if (newCurrentTerrain != null && terrainsToDelete.contains(newCurrentTerrain.id)) {
                    newCurrentTerrain = null
                    // If the active terrain was deleted, switch focus to palette
                    newIsTerrainEditorFocused = false 
                }
            }
            
            val newlyActiveLayer = updatedMap.getActiveLayer()
            if (newlyActiveLayer != null) {
                newSelection = LayerSelected(
                    LayerProperties(
                        name = newlyActiveLayer.name,
                        isVisible = newlyActiveLayer.isVisible,
                        layerId = newlyActiveLayer.id
                    )
                )
                newActiveHierarchyItemId = "layer_${newlyActiveLayer.id}"
            } else if (updatedMap.layers.isNotEmpty()){ 
                val firstLayer = updatedMap.layers.first()
                updatedMap = updatedMap.withActiveLayer(firstLayer.id)
                newSelection = LayerSelected(
                    LayerProperties(
                        name = firstLayer.name,
                        isVisible = firstLayer.isVisible,
                        layerId = firstLayer.id
                    )
                )
                newActiveHierarchyItemId = "layer_${firstLayer.id}"
            }


            // If the deleted layer contained the focused terrain, clear terrain focus
            if (newCurrentTerrain == null && currentState.currentTerrain != null && (currentState.currentEditorSelection as? TerrainSelected)?.layerId == layerId) {
                 if (updatedMap.activeLayerId != null) {
                    val activeL = updatedMap.getActiveLayer()!! // Should not be null if activeLayerId is not null
                    newSelection = LayerSelected(LayerProperties(name = activeL.name, isVisible = activeL.isVisible, layerId = activeL.id))
                    newActiveHierarchyItemId = "layer_${activeL.id}"
                } else {
                    newSelection = MapSelected(updatedMap)
                    newActiveHierarchyItemId = "map_root"
                }
                newIsTerrainEditorFocused = false // Terrain was associated with deleted layer
            }


            // If no terrain is focused and editor was focused on terrain, switch to palette.
            // Also, if no terrains exist in the map at all, switch to palette.
            if (newIsTerrainEditorFocused && (newCurrentTerrain == null || updatedMap.terrains.isEmpty())) {
                newIsTerrainEditorFocused = false
            }


            // Default to first tileset if palette is now focused and no tileset is selected
            var finalCurrentTileSet = currentState.currentTileSet
            var finalCurrentBrushId = currentState.currentBrushId
            if (!newIsTerrainEditorFocused && finalCurrentTileSet == null && updatedMap.tileSets.isNotEmpty()) {
                val firstTileSet = updatedMap.tileSets.values.first()
                val paletteRes = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                finalCurrentTileSet = paletteRes.activeTileSet
                finalCurrentBrushId = paletteRes.newBrushId
            }


            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = newSelection,
                activeHierarchyItemId = newActiveHierarchyItemId,
                currentTerrain = newCurrentTerrain,
                paletteError = null,
                isTerrainEditorFocused = newIsTerrainEditorFocused,
                currentTileSet = finalCurrentTileSet,
                currentBrushId = finalCurrentBrushId
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, name: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState

            try {
                val newTileSet = imageDropViewModel.processAndCreateTileSet(
                    imageBitmap = imageBitmap,
                    name = name,
                    assumedTileWidth = currentState.newTileSetAssumedWidth.coerceAtLeast(1),
                    assumedTileHeight = currentState.newTileSetAssumedHeight.coerceAtLeast(1),
                    nextTileSetId =  currentMap.nextTileSetIdCounter
                )

                val updatedMap = currentMap.withTileSet(newTileSet)
                // When a new tileset is loaded, it should become the active one, and focus should be on the palette
                val paletteResult = paletteViewModel.handlePaletteTabSelected(newTileSet)

                currentState.copy(
                    tileMap = updatedMap,
                    currentTileSet = paletteResult.activeTileSet,
                    currentBrushId = paletteResult.newBrushId,
                    currentTerrain = null, // New tileset load clears terrain focus
                    currentEditorSelection = TileSetSelected(newTileSet),
                    activeHierarchyItemId = "tileset_${newTileSet.id}",
                    isRequestingNewTileSetLoad = false,
                    paletteError = null,
                    transientPaletteSuccessMessage = "TileSet '${newTileSet.name}' loaded.",
                    isTerrainEditorFocused = false // New tileset means palette focus
                )
            } catch (e: IllegalArgumentException) {
                currentState.copy(paletteError = e.message ?: "Failed to process image for TileSet.")
            }
        }
    }

    fun setActivePaletteTileSet(tileSet: TileSet) {
        val result = paletteViewModel.handlePaletteTabSelected(tileSet)
        _uiState.update {
            it.copy(
                currentTileSet = result.activeTileSet,
                currentTerrain = null, 
                currentBrushId = result.newBrushId,
                currentEditorSelection = TileSetSelected(result.activeTileSet), 
                activeHierarchyItemId = "tileset_${result.activeTileSet.id}", 
                paletteError = null, 
                isRequestingNewTileSetLoad = false,
                isTerrainEditorFocused = false // Activating a tileset tab means palette focus
            )
        }
    }

    fun requestNewTileSetLoad() {
        _uiState.update { it.copy(isRequestingNewTileSetLoad = true, paletteError = null, transientPaletteSuccessMessage = null, isTerrainEditorFocused = false) }
    }

    fun setPaletteError(message: String?) {
        _uiState.update { it.copy(paletteError = message) }
    }

    // --- Hierarchy Related Functions --- 
    fun selectHierarchyItem(itemId: String, itemType: HierarchyItemType) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            if (currentMap == null) {
                return@update currentState.copy(paletteError = "Operation failed: TileMap not loaded.")
            }

            val hierarchyResult = hierarchyViewModel.handleItemSelection(
                itemId = itemId,
                itemType = itemType,
                currentMap = currentMap
            )

            var newCurrentTileSet = currentState.currentTileSet
            var newCurrentBrushId = currentState.currentBrushId
            var newCurrentTerrain = currentState.currentTerrain // Preserve by default
            var newIsTerrainEditorFocused = currentState.isTerrainEditorFocused // Preserve by default

            when (hierarchyResult.newEditorSelection) {
                is TileSetSelected -> {
                    val selectedTileSet = hierarchyResult.newEditorSelection.tileset
                    val paletteResult = paletteViewModel.handlePaletteTabSelected(selectedTileSet)
                    newCurrentTileSet = paletteResult.activeTileSet
                    newCurrentBrushId = paletteResult.newBrushId
                    newCurrentTerrain = null
                    newIsTerrainEditorFocused = false
                }
                is TerrainSelected -> {
                    newCurrentTerrain = currentMap.terrains[hierarchyResult.newEditorSelection.terrainId]
                    // currentTileSet and currentBrushId are preserved for when user switches back
                    newIsTerrainEditorFocused = true
                }
                is LayerSelected -> {
                    val selectedLayerId = hierarchyResult.newEditorSelection.layer.layerId
                    val selectedLayer = currentMap.getLayerById(selectedLayerId)

                    if (newIsTerrainEditorFocused && newCurrentTerrain != null && selectedLayer != null) {
                        // If terrain editor was active, check if the currentTerrain belongs to the newly selected layer
                        if (!selectedLayer.terrainIds.contains(newCurrentTerrain.id)) {
                            newCurrentTerrain = null // Terrain is not on this layer
                            // If terrain was deselected because it's not on the layer, and no tileset is active, pick default.
                            if (newCurrentTileSet == null && currentMap.tileSets.isNotEmpty()) {
                                val firstTileSet = currentMap.tileSets.values.first()
                                val pr = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                                newCurrentTileSet = pr.activeTileSet
                                newCurrentBrushId = pr.newBrushId
                            }
                             newIsTerrainEditorFocused = false // Switch to palette if terrain became invalid
                        }
                        // Else, terrain is still valid for this layer, so keep terrain editor focus
                    } else if (newIsTerrainEditorFocused && newCurrentTerrain == null) {
                        // Terrain editor was focused, but no terrain is actually selected (e.g., after map selection cleared it)
                        // Do nothing here to keep terrain editor focused, user needs to pick a terrain or toggle focus
                    }
                    // If not in terrain editor focus, newCurrentTileSet & newCurrentBrushId are preserved from currentState.
                }
                is MapSelected -> {
                    if (newIsTerrainEditorFocused) {
                        newCurrentTerrain = null // Terrains are layer-specific for editing focus
                        // Keep terrain editor focused? Or switch to palette?
                        // Let's keep it focused. User can toggle or select a terrain.
                        // If no tileset was active, pick default if terrain focus is implicitly lost by map selection.
                        if (newCurrentTileSet == null && currentMap.tileSets.isNotEmpty()) {
                             val firstTileSet = currentMap.tileSets.values.first()
                             val pr = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                             newCurrentTileSet = pr.activeTileSet
                             newCurrentBrushId = pr.newBrushId
                        }
                    }
                    // If not in terrain editor focus, newCurrentTileSet & newCurrentBrushId are preserved.
                }
                is TileInstanceSelected -> {TODO()}
                null -> { /* No change to selection, likely an error reported by hierarchyResult.error */ }

            }
            
            // Final fallback: if nothing is selected to draw with, and not in terrain mode, pick first tileset
            if (!newIsTerrainEditorFocused && newCurrentTileSet == null && newCurrentTerrain == null && currentMap.tileSets.isNotEmpty()) {
                val firstTileSet = currentMap.tileSets.values.first()
                val paletteResult = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                newCurrentTileSet = paletteResult.activeTileSet
                newCurrentBrushId = paletteResult.newBrushId
            }


            currentState.copy(
                tileMap = hierarchyResult.updatedTileMap ?: currentMap, // Use updated map if hierarchy changed it
                activeHierarchyItemId = hierarchyResult.newActiveHierarchyItemId,
                currentEditorSelection = hierarchyResult.newEditorSelection ?: currentState.currentEditorSelection,
                currentTerrain = newCurrentTerrain,
                currentTileSet = newCurrentTileSet,
                currentBrushId = newCurrentBrushId,
                paletteError = hierarchyResult.error ?: currentState.paletteError,
                isTerrainEditorFocused = newIsTerrainEditorFocused
            )
        }
    }

    fun toggleLayerVisibility(layerId: Int) {
        val layer = _uiState.value.tileMap?.getLayerById(layerId) ?: return
        updateProperty(PropertyUpdateAction.UpdateLayerVisibility(layerId, !layer.isVisible))
    }

    fun reorderLayer(draggedLayerId: Int, targetLayerId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            
            val result = hierarchyViewModel.handleReorderLayer(
                currentMap = currentMap,
                draggedLayerId = draggedLayerId,
                targetLayerId = targetLayerId
            )

            if (result.error != null) {
                return@update currentState.copy(paletteError = result.error) 
            }
            
            if (result.updatedMap !== currentMap) { 
                currentState.copy(tileMap = result.updatedMap)
            } else {
                currentState 
            }
        }
    }
    
    fun toggleHierarchyItemExpansion(itemId: String) {
        _uiState.update { currentState ->
            val newExpandedIds = hierarchyViewModel.handleToggleExpansion(
                currentExpandedIds = currentState.expandedHierarchyItemIds,
                itemIdToToggle = itemId
            )
            currentState.copy(expandedHierarchyItemIds = newExpandedIds)
        }
    }

    // --- Terrain Specific Functions ---

    fun addTerrainToLayer(layerId: Int, baseTileSetId: Int, terrainName: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            
            val result = terrainViewModel.handleNewTerrainRequest(
                currentMap = currentMap,
                layerId = layerId,
                baseTileSetId = baseTileSetId,
                terrainName = terrainName
            )

            if (result.error != null) {
                return@update currentState.copy(paletteError = result.error)
            }
            
            val layerNodeId = "layer_${layerId}"
            var finalExpandedIds = currentState.expandedHierarchyItemIds
            if (!finalExpandedIds.contains(layerNodeId)) { 
                 finalExpandedIds = hierarchyViewModel.handleToggleExpansion(finalExpandedIds, layerNodeId)
            }
            

            currentState.copy(
                tileMap = result.updatedMap,
                currentTerrain = result.newTerrain,
                currentEditorSelection = TerrainSelected(result.newTerrain.id, layerId),
                activeHierarchyItemId = "layer_${layerId}_terrain_${result.newTerrain.id}",
                expandedHierarchyItemIds = finalExpandedIds, 
                // currentTileSet and currentBrushId are preserved but not active for drawing
                paletteError = null,
                isTerrainEditorFocused = true // Adding a terrain focuses the terrain editor
            )
        }
    }

    fun deleteTerrain(terrainId: Int) { 
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val layerIdOfDeletedTerrain = currentState.tileMap?.layers?.find { it.terrainIds.contains(terrainId) }?.id
            
            val result = terrainViewModel.handleDeleteTerrainRequest(currentMap, terrainId)

            if (result.error != null) {
                return@update currentState.copy(paletteError = result.error)
            }
            
            var newSelection = currentState.currentEditorSelection
            var newActiveItemId = currentState.activeHierarchyItemId
            var newCurrentTerrain = currentState.currentTerrain
            var newIsTerrainEditorFocused = currentState.isTerrainEditorFocused
            var newCurrentTileSet = currentState.currentTileSet
            var newCurrentBrushId = currentState.currentBrushId


            if (currentState.currentTerrain?.id == terrainId) {
                newCurrentTerrain = null
                newIsTerrainEditorFocused = false // Terrain was deleted, switch to palette

                val parentLayer = layerIdOfDeletedTerrain?.let { result.updatedMap.getLayerById(it) }
                if (parentLayer != null) {
                    newSelection = LayerSelected(LayerProperties(parentLayer.name, parentLayer.isVisible, parentLayer.id))
                    newActiveItemId = "layer_${parentLayer.id}"
                } else {
                    newSelection = MapSelected(result.updatedMap)
                    newActiveItemId = "map_root"
                }

                // Default to first tileset if palette is now focused and no tileset is selected
                if (newCurrentTileSet == null && result.updatedMap.tileSets.isNotEmpty()) {
                    val firstTileSet = result.updatedMap.tileSets.values.first()
                    val paletteRes = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                    newCurrentTileSet = paletteRes.activeTileSet
                    newCurrentBrushId = paletteRes.newBrushId
                } else if (result.updatedMap.tileSets.isEmpty()) {
                    newCurrentTileSet = null
                    newCurrentBrushId = TileMap.Companion.EMPTY_TILE_ID
                }
            }
            
            currentState.copy(
                tileMap = result.updatedMap,
                currentTerrain = newCurrentTerrain,
                currentEditorSelection = newSelection,
                activeHierarchyItemId = newActiveItemId,
                paletteError = null,
                isTerrainEditorFocused = newIsTerrainEditorFocused,
                currentTileSet = newCurrentTileSet,
                currentBrushId = newCurrentBrushId
            )
        }
    }
    
    fun copyTerrainToLayer(targetLayerId: Int, terrainToCopyId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            
            val result = terrainViewModel.handleCopyTerrainRequest(
                currentMap = currentMap,
                targetLayerId = targetLayerId,
                terrainToCopyId = terrainToCopyId
            )

            if (result.error != null) {
                return@update currentState.copy(paletteError = result.error)
            }
            
            val layerNodeId = "layer_${targetLayerId}"
            var finalExpandedIds = currentState.expandedHierarchyItemIds
            if (!finalExpandedIds.contains(layerNodeId)) { 
                 finalExpandedIds = hierarchyViewModel.handleToggleExpansion(finalExpandedIds, layerNodeId)
            }


            currentState.copy(
                tileMap = result.updatedMap,
                currentTerrain = result.newTerrain, 
                currentEditorSelection = TerrainSelected(result.newTerrain.id, targetLayerId),
                activeHierarchyItemId = "layer_${targetLayerId}_terrain_${result.newTerrain.id}",
                expandedHierarchyItemIds = finalExpandedIds,
                // currentTileSet and currentBrushId are preserved
                paletteError = null,
                isTerrainEditorFocused = true // Copying a terrain focuses the terrain editor on the new copy
            )
        }
    }

    fun updateTerrainTileAutotile(terrainId: Int, localTileId: Int, newAutotileRules: AutotileRules) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrainToUpdate = currentMap.terrains[terrainId] ?: return@update currentState
            
            val updatedTerrain = terrainViewModel.updateTerrainTileAutotile(
                terrainToUpdate = terrainToUpdate,
                localTileId = localTileId,
                newAutotileRules = newAutotileRules
            )

            if (updatedTerrain === terrainToUpdate) { 
                return@update currentState
            }

            val updatedMap = currentMap.withTerrain(updatedTerrain)

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainId) updatedTerrain else currentState.currentTerrain
                // isTerrainEditorFocused should already be true if this is called, so no change needed.
            )
        }
    }

    fun toggleTerrainTileActive(terrainId: Int, localTileId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrainToUpdate = currentMap.terrains[terrainId] ?: return@update currentState

            val updatedTerrain = terrainViewModel.toggleTerrainTileActive(
                terrainToUpdate = terrainToUpdate,
                localTileId = localTileId
            )

            if (updatedTerrain === terrainToUpdate) { 
                return@update currentState
            }
            
            val updatedMap = currentMap.withTerrain(updatedTerrain)

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainId) updatedTerrain else currentState.currentTerrain
                // isTerrainEditorFocused should already be true
            )
        }
    }

    // New function to toggle the focus of the bottom panel
    fun toggleBottomPanelFocus() {
        _uiState.update { currentState ->
            val newFocusState = !currentState.isTerrainEditorFocused
            var newCurrentTerrain = currentState.currentTerrain
            var newCurrentTileSet = currentState.currentTileSet
            var newCurrentBrushId = currentState.currentBrushId

            if (newFocusState) { // Switching TO Terrain Editor
            } else { // Switching TO Palette
                // If no tileset is active, select the first one if available
                if (newCurrentTileSet == null && currentState.tileMap != null && currentState.tileMap.tileSets.isNotEmpty()) {
                    val firstTileSet = currentState.tileMap.tileSets.values.first()
                    val paletteResult = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                    newCurrentTileSet = paletteResult.activeTileSet
                    newCurrentBrushId = paletteResult.newBrushId
                } else if (currentState.tileMap == null || currentState.tileMap.tileSets.isEmpty()) {
                    newCurrentTileSet = null
                    newCurrentBrushId = TileMap.Companion.EMPTY_TILE_ID
                }
                // currentTerrain is preserved but not the focus for the panel.
            }
            currentState.copy(
                isTerrainEditorFocused = newFocusState,
                currentTerrain = newCurrentTerrain, // May have been refined above if logic was added
                currentTileSet = newCurrentTileSet,
                currentBrushId = newCurrentBrushId
            )
        }
    }
}