package org.menagerie.tilemap.model.viewModel


import androidx.compose.animation.core.copy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.menagerie.tilemap.model.AutotileRulePreset
import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.DEFAULT_LAYER_GRID_HEIGHT
import org.menagerie.tilemap.model.DEFAULT_LAYER_GRID_WIDTH
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.EditorSelection.*
import org.menagerie.tilemap.model.LayerProperties
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.MapProject
import org.menagerie.tilemap.model.PROJECT_VERSION
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.view.toolbarViews.Tool
import org.menagerie.tilemap.view.HierarchyItemType
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.util.loadProject
import org.menagerie.tilemap.util.saveProject
import org.menagerie.tilemap.view.toolbarViews.TileTool


// ViewModel specific defaults
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 32
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 32

open class PlatformViewModel // Placeholder for potential platform-specific ViewModel base

// Define the new data class for managing the state of a new terrain request
data class NewTerrainRequestState(
    val isRequesting: Boolean = false, // True when we need to show the selection dialog
    val targetLayerId: Int? = null,
    val initialName: String? = null
)

// Add this new data class for managing base tileset change requests
data class TerrainBaseTileSetChangeRequestState(
    val isRequesting: Boolean = false,
    val targetTerrainId: Int? = null
)

data class TileMapEditorUiState(
    val currentProject: MapProject? = null,
    val tileMap: TileMap? = null,
    val currentTool: Tool = TileTool.PENCIL,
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
    val currentProjectUri: String? = null,
    val expandedHierarchyItemIds: Set<String> = setOf("map_root"),
    val isTerrainEditorFocused: Boolean = false,
    val newTerrainRequest: NewTerrainRequestState? = null, // Replaces individual properties
    val selectedTerrainTileForDetailedEditing: Int? = null, // For future detailed autotile editor
    val terrainBaseTileSetChangeRequest: TerrainBaseTileSetChangeRequestState? = null,
)

class TileMapEditorViewModel : PlatformViewModel() {

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()
    private var lastPaintedAutotileCoords: Pair<Int, Int>? = null

    private val imageDropViewModel = ImageDropViewModel()
    private val paletteViewModel = PaletteViewModel()
    private val terrainViewModel = TerrainViewModel()
    private val hierarchyViewModel = HierarchyViewModel()
    private val propertiesViewModel = PropertiesViewModel()
    private val canvasViewModel = CanvasViewModel()

    private val _saveAsFilePickerRequest =
        MutableSharedFlow<String?>() // String for suggestedFileName
    val saveAsFilePickerRequest: SharedFlow<String?> = _saveAsFilePickerRequest.asSharedFlow()


    init {
        createNewProject()
    }

    fun createNewProject(
        initialDefaultLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
        initialDefaultLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT
    ) {
        lastPaintedAutotileCoords = null // Reset this, similar to createNewTileMap

        // 1. Create the first TileMap for the project
        val firstMap = TileMap.Companion.createEmpty(
            id = 0,
            mapName = "Untitled Map",
            initialDefaultNewLayerGridWidth = initialDefaultLayerGridWidth,
            initialDefaultNewLayerGridHeight = initialDefaultLayerGridHeight
        )

        // 2. Create the MapProject
        val newProject = MapProject(
            projectVersion = PROJECT_VERSION, // Placeholder version
            nextMapIdCounter = 1,
            maps = listOf(firstMap)
        )

        // 3. Update the UI State
        val mapRootId =
            "map_root" // Consistent with what createNewTileMap used for activeHierarchyItemId
        _uiState.update {
            val needsTileset = firstMap.tileSets.isEmpty() && firstMap.terrains.isEmpty()
            it.copy(
                currentProject = newProject,       // Set the new project
                tileMap = firstMap,                // Set the first map as the active tileMap
                currentEditorSelection = MapSelected(firstMap), // Update selection
                activeHierarchyItemId = mapRootId,
                currentTileSet = null,
                currentTerrain = null,
                currentBrushId = TileMap.Companion.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset, // Logic from createNewTileMap
                paletteError = null,
                transientPaletteSuccessMessage = null,
                isTerrainEditorFocused = false,
                newTerrainRequest = null,
                currentProjectUri = null
            )
        }
    }


    private fun createNewTileMap(
        initialDefaultLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
        initialDefaultLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT
    ) {
        lastPaintedAutotileCoords = null // Reset as before

        _uiState.update { currentState ->
            val projectBeforeNewMap = currentState.currentProject
            if (projectBeforeNewMap == null) {
                // It's generally better to update the state with an error than just print and return early from update.
                // However, if this function is only called when a project must exist, current logic is okay.
                // For robustness, one might set an error string in the UI state.
                println("Error: Attempted to create a new TileMap but no project exists in UI state.")
                return@update currentState // Return current state if no project
            }

            val mapBeingDeselected = currentState.tileMap

            // 1. Synchronize the map that is about to be deselected (if any)
            val projectAfterSync = synchronizeMapInProject(projectBeforeNewMap, mapBeingDeselected)
                ?: projectBeforeNewMap // Fallback if sync returns null (should not happen if projectBeforeNewMap is not null)

            // 2. Determine ID for the new map
            val newMapId = projectAfterSync.nextMapIdCounter

            // 3. Create the new TileMap
            val newMap = TileMap.Companion.createEmpty(
                id = newMapId,
                mapName = "Untitled Map", // TODO: Consider unique map names, e.g., "Untitled Map ${projectAfterSync.maps.size + 1}"
                initialDefaultNewLayerGridWidth = initialDefaultLayerGridWidth,
                initialDefaultNewLayerGridHeight = initialDefaultLayerGridHeight
            )

            // 4. Add the new map to the project and update the counter
            val projectWithNewMapAdded = projectAfterSync.copy(
                maps = projectAfterSync.maps + newMap,
                nextMapIdCounter = newMapId + 1
            )

            // 5. Prepare other UI state parts
            val needsTileset = newMap.tileSets.isEmpty() && newMap.terrains.isEmpty()
            // Consider if activeHierarchyItemId should change, e.g., to an ID specific to the new map.
            val activeItemId = "map_root" // Or derive from newMap.id, e.g., "map_${newMap.id}"

            currentState.copy(
                currentProject = projectWithNewMapAdded,
                tileMap = newMap,
                currentEditorSelection = MapSelected(newMap),
                activeHierarchyItemId = activeItemId,
                currentTileSet = null,
                currentTerrain = null,
                currentBrushId = TileMap.Companion.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset,
                paletteError = null,
                transientPaletteSuccessMessage = null, // Clear any previous success/error messages
                isTerrainEditorFocused = false,
                newTerrainRequest = null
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

    fun selectTool(tool: Tool) {
        lastPaintedAutotileCoords = null
        _uiState.update { it.copy(currentTool = tool) }
    }


    fun paintTile(layerIdFromCanvas: Int, xInLayerGrid: Int, yInLayerGrid: Int) {
        val currentState = _uiState.value
        val initialMap = currentState.tileMap ?: return

        val currentTool = currentState.currentTool
        val currentCoords = Pair(xInLayerGrid, yInLayerGrid)
        val previousCoordsToUpdate = if (currentTool == TileTool.AUTOTILE_BRUSH) {
            lastPaintedAutotileCoords
        } else {
            null
        }

        // --- Determine stroke continuation for the CURRENT tile ---
        val isContinuingCurrentStroke =
            currentTool == TileTool.AUTOTILE_BRUSH && previousCoordsToUpdate != null && previousCoordsToUpdate != currentCoords
        val strokeDirectionForCurrentTile: StrokeDirection? = if (isContinuingCurrentStroke) {
            // previousCoordsToUpdate is guaranteed non-null here by isContinuingCurrentStroke logic
            val prevX = previousCoordsToUpdate.first
            val prevY = previousCoordsToUpdate.second
            val currX = currentCoords.first
            val currY = currentCoords.second

            when {
                // Diagonal checks (more specific)
                prevX < currX && prevY < currY -> StrokeDirection.FROM_TOP_LEFT
                prevX > currX && prevY < currY -> StrokeDirection.FROM_TOP_RIGHT
                prevX < currX && prevY > currY -> StrokeDirection.FROM_BOTTOM_LEFT
                prevX > currX && prevY > currY -> StrokeDirection.FROM_BOTTOM_RIGHT
                // Straight checks
                prevX < currX -> StrokeDirection.FROM_LEFT
                prevX > currX -> StrokeDirection.FROM_RIGHT
                prevY < currY -> StrokeDirection.FROM_TOP
                prevY > currY -> StrokeDirection.FROM_BOTTOM
                else -> null // Should not happen if previousCoordsToUpdate != currentCoords
            }
        } else {
            null
        }

        // --- 1. Paint Current Tile ---
        val activeLayerIdForPainting = initialMap.activeLayerId
        val firstPaintResult = canvasViewModel.paintTile(
            tileMap = initialMap,
            activeLayerIdFromMap = activeLayerIdForPainting,
            layerIdFromCanvas = layerIdFromCanvas,
            xInLayerGrid = xInLayerGrid,
            yInLayerGrid = yInLayerGrid,
            currentTool = currentTool as TileTool,
            currentBrushId = currentState.currentBrushId,
            isTerrainEditorFocused = currentState.isTerrainEditorFocused,
            currentTerrain = currentState.currentTerrain,
            // Pass stroke information for the current tile
            isContinuingStroke = isContinuingCurrentStroke,
            strokeComesFrom = strokeDirectionForCurrentTile
        )

        var mapAfterFirstPaint = firstPaintResult.updatedTileMap ?: initialMap
        var overallError = firstPaintResult.error
        var mapForUi = mapAfterFirstPaint

        // --- 2. Conditionally Paint Previous Tile (AUTOTILE_BRUSH only) ---
        if (currentTool == TileTool.AUTOTILE_BRUSH &&
            previousCoordsToUpdate != null &&
            previousCoordsToUpdate != currentCoords
        ) {
            val (prevX, prevY) = previousCoordsToUpdate
            val secondPaintResult = canvasViewModel.paintTile(
                tileMap = mapAfterFirstPaint,
                activeLayerIdFromMap = mapAfterFirstPaint.activeLayerId,
                layerIdFromCanvas = layerIdFromCanvas, // Use the same layerId as the current paint
                xInLayerGrid = prevX,
                yInLayerGrid = prevY,
                currentTool = TileTool.AUTOTILE_BRUSH,
                currentBrushId = currentState.currentBrushId,
                isTerrainEditorFocused = currentState.isTerrainEditorFocused,
                currentTerrain = currentState.currentTerrain,
                // Previous tile update is NOT a stroke continuation itself
                isContinuingStroke = false,
                strokeComesFrom = null
            )
            mapForUi = secondPaintResult.updatedTileMap ?: mapAfterFirstPaint
            if (overallError == null) {
                overallError = secondPaintResult.error
            }
        }

        // --- 3. Update lastPaintedAutotileCoords for AUTOTILE_BRUSH ---
        if (currentTool == TileTool.AUTOTILE_BRUSH) {
            lastPaintedAutotileCoords = currentCoords
        } else {
            lastPaintedAutotileCoords = null
        }

        // --- 4. Update UI State ---
        // ... (rest of your UI update logic remains the same)
        _uiState.update { existingUiState ->
            var newUiState = existingUiState.copy(tileMap = mapForUi)

            if (overallError != null) {
                newUiState = newUiState.copy(paletteError = overallError)
            } else if (firstPaintResult.error == null && currentTool != TileTool.EYEDROPPER) {
                newUiState = newUiState.copy(paletteError = null)
            }

            if (currentTool == TileTool.EYEDROPPER) {
                if (firstPaintResult.newBrushIdForEyedropper != null && firstPaintResult.newTileSetForEyedropper != null) {
                    val paletteResult = paletteViewModel.handlePaletteTileSelected(
                        firstPaintResult.newBrushIdForEyedropper,
                        mapForUi
                    )
                    newUiState = newUiState.copy(
                        currentBrushId = paletteResult.newBrushId,
                        currentTileSet = paletteResult.selectedTileSet ?: newUiState.currentTileSet,
                        currentTerrain = if (paletteResult.selectedTileSet != null) null else newUiState.currentTerrain,
                        currentEditorSelection = paletteResult.selectedTileSet?.let { ts ->
                            EditorSelection.TileSetSelected(
                                ts
                            )
                        } ?: newUiState.currentEditorSelection,
                        currentTool = TileTool.PENCIL,
                        paletteError = paletteResult.error ?: overallError,
                        isRequestingNewTileSetLoad = false,
                        isTerrainEditorFocused = false
                    )
                } else if (firstPaintResult.error != null) {
                    newUiState = newUiState.copy(paletteError = firstPaintResult.error)
                }
            }
            newUiState
        }
    }

    fun moveLayer(layer: MapLayer) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState

            val mapWithMovedLayer = currentMap.withUpdatedLayerProperties(
                layerId = layer.id,
                newOffsetX = layer.offsetX,
                newOffsetY = layer.offsetY,
            )

            currentState.copy(tileMap = mapWithMovedLayer)
        }
    }



    fun selectPaletteTile(globalTileId: Int) {
        val currentMap = _uiState.value.tileMap
        val result = paletteViewModel.handlePaletteTileSelected(globalTileId, currentMap)
        lastPaintedAutotileCoords = null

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
        lastPaintedAutotileCoords = null
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            val currentMap = currentState.tileMap ?: return@update updatedState
            var newActiveHierarchyItemId = currentState.activeHierarchyItemId
            var tileMapUpdate = currentMap
            var newIsTerrainEditorFocused = currentState.isTerrainEditorFocused

            when (newSelection) {
                is TileSetSelected -> {
                    val paletteResult =
                        paletteViewModel.handlePaletteTabSelected(newSelection.tileset)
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
                            if (currentTerrain != null && !mapLayer.terrainIds.contains(
                                    currentTerrain.id
                                )
                            ) {
                                updatedState =
                                    updatedState.copy(currentTerrain = null) // Terrain not on this layer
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
                        val fallbackSelection = parentLayer?.let {
                            LayerSelected(
                                LayerProperties(
                                    it.name,
                                    it.isVisible,
                                    it.id
                                )
                            )
                        } ?: MapSelected(currentMap)
                        newActiveHierarchyItemId =
                            parentLayer?.let { "layer_${it.id}" } ?: "map_root"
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
                activeHierarchyItemId = newActiveHierarchyItemId,
                newTerrainRequest = null // Clear any pending terrain request on general selection change
                // isTerrainEditorFocused is updated within the when branches
            )
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            val tileMap = currentState.tileMap ?: return@update currentState

            when (action) {
                is PropertyUpdateAction.OptimizeMap -> {
                    val optimizedMap = optimizeSingleMap(tileMap)
                    currentState.copy(tileMap = optimizedMap)
                }

                is PropertyUpdateAction.OptimizeLayer -> {
                    val layerToOptimize = tileMap.getActiveLayer()
                        ?: return@update currentState

                    val optimizedLayer = optimizeSingleLayer(layerToOptimize)

                    val updatedLayers = tileMap.layers.map {
                        if (it.id == optimizedLayer.id) optimizedLayer else it
                    }

                    // After optimizing a layer, the map's overall canvas size might change.
                    val newMapWidth = updatedLayers.filter { it.isVisible }
                        .maxOfOrNull { it.layerPixelWidth + it.offsetX }?.coerceAtLeast(1) ?: 1
                    val newMapHeight = updatedLayers.filter { it.isVisible }
                        .maxOfOrNull { it.layerPixelHeight + it.offsetY }?.coerceAtLeast(1) ?: 1

                    val updatedMap = tileMap.copy(
                        layers = updatedLayers,
                        mapWidth = newMapWidth,
                        mapHeight = newMapHeight
                    )

                    currentState.copy(tileMap = updatedMap)
                }

                is PropertyUpdateAction.ResizeMap -> {

                    val resizedMap = tileMap.copy(
                        mapWidth = action.width,
                        mapHeight = action.height
                    )

                    val updatedMap = resizedMap.cullOutOfBoundsTiles()

                    // If the map was selected, the selection object itself needs to be updated
                    // to hold the new version of the map, otherwise a future property edit could
                    // revert the change.
                    val newSelection = if (currentState.currentEditorSelection is MapSelected) {
                        MapSelected(updatedMap)
                    } else {
                        currentState.currentEditorSelection
                    }

                    currentState.copy(
                        tileMap = updatedMap,
                        currentEditorSelection = newSelection
                    )
                }


                else -> {

                    val result = propertiesViewModel.handlePropertyUpdate(
                        currentMap = tileMap,
                        action = action,
                        currentEditorSelection = currentState.currentEditorSelection,
                        currentActiveHierarchyItemId = currentState.activeHierarchyItemId,
                        currentTileSetForState = currentState.currentTileSet,
                        currentTerrainForState = currentState.currentTerrain
                    )

                    println(result.updatedTileMap)

                    currentState.copy(
                        tileMap = result.updatedTileMap,
                        currentEditorSelection = result.updatedEditorSelection
                            ?: currentState.currentEditorSelection,
                        activeHierarchyItemId = result.updatedActiveHierarchyItemId
                            ?: currentState.activeHierarchyItemId,
                        currentTileSet = result.updatedCurrentTileSet
                            ?: currentState.currentTileSet,
                        currentTerrain = result.updatedCurrentTerrain
                            ?: currentState.currentTerrain,
                        newTileSetAssumedWidth = result.newTileSetAssumedWidth
                            ?: currentState.newTileSetAssumedWidth,
                        newTileSetAssumedHeight = result.newTileSetAssumedHeight
                            ?: currentState.newTileSetAssumedHeight,
                        isTerrainEditorFocused = when (action) {
                            is PropertyUpdateAction.UpdateTileSetName, is PropertyUpdateAction.UpdateTileSetDimensions -> false
                            is PropertyUpdateAction.UpdateTerrainName -> true
                            else -> currentState.isTerrainEditorFocused // Default to no change
                        },
                        newTerrainRequest = null // Property updates likely mean any pending request is now stale
                    )
                }
            }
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
                activeHierarchyItemId = "layer_${newLayerId}",
                newTerrainRequest = null // Clear pending request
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
            } else if (updatedMap.layers.isNotEmpty()) {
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
                    val activeL =
                        updatedMap.getActiveLayer()!! // Should not be null if activeLayerId is not null
                    newSelection = LayerSelected(
                        LayerProperties(
                            name = activeL.name,
                            isVisible = activeL.isVisible,
                            layerId = activeL.id
                        )
                    )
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
                currentBrushId = finalCurrentBrushId,
                newTerrainRequest = if (currentState.newTerrainRequest?.targetLayerId == layerId) null else currentState.newTerrainRequest // Clear request if it was for the deleted layer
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
                    nextTileSetId = currentMap.nextTileSetIdCounter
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
                    isTerrainEditorFocused = false, // New tileset means palette focus
                    newTerrainRequest = null // Clear pending terrain request
                )
            } catch (e: IllegalArgumentException) {
                currentState.copy(
                    paletteError = e.message ?: "Failed to process image for TileSet."
                )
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
                isTerrainEditorFocused = false, // Activating a tileset tab means palette focus
                newTerrainRequest = null // Clear pending terrain request
            )
        }
    }

    fun requestNewTileSetLoad() {
        _uiState.update {
            it.copy(
                isRequestingNewTileSetLoad = true,
                paletteError = null,
                transientPaletteSuccessMessage = null,
                isTerrainEditorFocused = false,
                newTerrainRequest = null
            )
        }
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
            var newIsTerrainEditorFocused =
                currentState.isTerrainEditorFocused // Preserve by default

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
                    newCurrentTerrain =
                        currentMap.terrains[hierarchyResult.newEditorSelection.terrainId]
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
                            newIsTerrainEditorFocused =
                                false // Switch to palette if terrain became invalid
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

                is TileInstanceSelected -> {
                    TODO()
                }

                null -> { /* No change to selection, likely an error reported by hierarchyResult.error */
                }

            }

            // Final fallback: if nothing is selected to draw with, and not in terrain mode, pick first tileset
            if (!newIsTerrainEditorFocused && newCurrentTileSet == null && newCurrentTerrain == null && currentMap.tileSets.isNotEmpty()) {
                val firstTileSet = currentMap.tileSets.values.first()
                val paletteResult = paletteViewModel.handlePaletteTabSelected(firstTileSet)
                newCurrentTileSet = paletteResult.activeTileSet
                newCurrentBrushId = paletteResult.newBrushId
            }


            currentState.copy(
                tileMap = hierarchyResult.updatedTileMap
                    ?: currentMap, // Use updated map if hierarchy changed it
                activeHierarchyItemId = hierarchyResult.newActiveHierarchyItemId,
                currentEditorSelection = hierarchyResult.newEditorSelection
                    ?: currentState.currentEditorSelection,
                currentTerrain = newCurrentTerrain,
                currentTileSet = newCurrentTileSet,
                currentBrushId = newCurrentBrushId,
                paletteError = hierarchyResult.error ?: currentState.paletteError,
                isTerrainEditorFocused = newIsTerrainEditorFocused,
                newTerrainRequest = null // Clear pending terrain request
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

    fun addTerrainToLayer(layerId: Int, terrainName: String) { // Removed baseTileSetId from params
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState.copy(
                paletteError = "Cannot add terrain: TileMap not loaded.",
                newTerrainRequest = null
            )

            when {
                currentMap.tileSets.isEmpty() -> {
                    // No tilesets available to base a terrain on
                    currentState.copy(
                        paletteError = "Cannot create terrain: No TileSets available in the map.",
                        newTerrainRequest = null // Ensure any pending request is cleared
                    )
                }

                currentMap.tileSets.size == 1 -> {
                    // Only one tileset, use it directly
                    val baseTileSetId = currentMap.tileSets.values.first().id
                    val result = terrainViewModel.handleNewTerrainRequest(
                        currentMap = currentMap,
                        layerId = layerId,
                        baseTileSetId = baseTileSetId,
                        terrainName = terrainName
                    )

                    if (result.error != null) {
                        return@update currentState.copy(
                            paletteError = result.error,
                            newTerrainRequest = null
                        )
                    }

                    val layerNodeId = "layer_${layerId}"
                    var finalExpandedIds = currentState.expandedHierarchyItemIds
                    if (!finalExpandedIds.contains(layerNodeId)) {
                        finalExpandedIds =
                            hierarchyViewModel.handleToggleExpansion(finalExpandedIds, layerNodeId)
                    }

                    currentState.copy(
                        tileMap = result.updatedMap,
                        currentTerrain = result.newTerrain,
                        currentEditorSelection = TerrainSelected(result.newTerrain.id, layerId),
                        activeHierarchyItemId = "layer_${layerId}_terrain_${result.newTerrain.id}",
                        expandedHierarchyItemIds = finalExpandedIds,
                        paletteError = null,
                        isTerrainEditorFocused = true,
                        newTerrainRequest = null // Clear request as it's handled
                    )
                }

                else -> {
                    // Multiple tilesets, request user selection
                    currentState.copy(
                        newTerrainRequest = NewTerrainRequestState(
                            isRequesting = true,
                            targetLayerId = layerId,
                            initialName = terrainName
                        ),
                        paletteError = null // Clear any previous error
                    )
                }
            }
        }
    }


    fun deleteTerrain(terrainId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val layerIdOfDeletedTerrain =
                currentState.tileMap?.layers?.find { it.terrainIds.contains(terrainId) }?.id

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

                val parentLayer =
                    layerIdOfDeletedTerrain?.let { result.updatedMap.getLayerById(it) }
                if (parentLayer != null) {
                    newSelection = LayerSelected(
                        LayerProperties(
                            parentLayer.name,
                            parentLayer.isVisible,
                            parentLayer.id
                        )
                    )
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
                currentBrushId = newCurrentBrushId,
                newTerrainRequest = null // Clear pending request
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
                finalExpandedIds =
                    hierarchyViewModel.handleToggleExpansion(finalExpandedIds, layerNodeId)
            }


            currentState.copy(
                tileMap = result.updatedMap,
                currentTerrain = result.newTerrain,
                currentEditorSelection = TerrainSelected(result.newTerrain.id, targetLayerId),
                activeHierarchyItemId = "layer_${targetLayerId}_terrain_${result.newTerrain.id}",
                expandedHierarchyItemIds = finalExpandedIds,
                // currentTileSet and currentBrushId are preserved
                paletteError = null,
                isTerrainEditorFocused = true, // Copying a terrain focuses the terrain editor on the new copy
                newTerrainRequest = null // Clear pending request
            )
        }
    }

    fun updateTerrainTileAutotile(
        terrainId: Int,
        localTileId: Int,
        newAutotileRules: AutotileRules
    ) {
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

    fun toggleTerrainTileActive(terrainId: Int, localTileId: Int) { // Signature reverted
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrainToUpdate = currentMap.terrains[terrainId] ?: return@update currentState

            val updatedTerrain =
                terrainViewModel.toggleTerrainTileActive( // Direct call to TerrainViewModel's toggle
                    terrainToUpdate = terrainToUpdate,
                    localTileId = localTileId
                )

            if (updatedTerrain === terrainToUpdate) { // Check if an actual change occurred
                return@update currentState // No change, no need to update map or state
            }

            val updatedMap = currentMap.withTerrain(updatedTerrain)

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainId) updatedTerrain else currentState.currentTerrain
                // isTerrainEditorFocused should already be true if this is being called
            )
        }
    }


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
                currentBrushId = newCurrentBrushId,
                newTerrainRequest = null // Clear pending terrain request when toggling panel
            )
        }
    }

    fun confirmNewTerrainWithSelectedTileSet(selectedTileSetId: Int) {
        _uiState.update update@{ currentState ->
            val currentMap = currentState.tileMap

            val newTerrainRequestDetails = currentState.newTerrainRequest

            if (currentMap == null || newTerrainRequestDetails == null || !newTerrainRequestDetails.isRequesting) {
                return@update currentState.copy(
                    paletteError = "Cannot Confirm Terrain: invalid state or no active/valid request.",
                    newTerrainRequest = null
                )
            }
            val targetLayerId = newTerrainRequestDetails.targetLayerId
            if (targetLayerId == null) {
                return@update currentState.copy(
                    paletteError = "Cannot confirm terrain: Target layer ID is missing from request.",
                    newTerrainRequest = null // Clear request
                )
            }

            val terrainName = newTerrainRequestDetails.initialName
                ?: "New Terrain ${currentMap.nextTerrainIdCounter}"

            val result = terrainViewModel.handleNewTerrainRequest(
                currentMap = currentMap,
                layerId = targetLayerId, // Use the retrieved targetLayerId
                baseTileSetId = selectedTileSetId, // Use the ID passed to this function
                terrainName = terrainName // Use the determined terrainName
            )

            if (result.error != null) {
                return@update currentState.copy(
                    paletteError = result.error, // Show error from TerrainViewModel
                    newTerrainRequest = null // Clear the request as the operation failed
                )
            }

            val layerNodeId = "layer_${targetLayerId}"
            var finalExpandedIds = currentState.expandedHierarchyItemIds
            if (!finalExpandedIds.contains(layerNodeId)) {
                finalExpandedIds =
                    hierarchyViewModel.handleToggleExpansion(finalExpandedIds, layerNodeId)
            }

            currentState.copy(
                tileMap = result.updatedMap,
                currentTerrain = result.newTerrain, // The newly created terrain
                currentEditorSelection = TerrainSelected(result.newTerrain.id, targetLayerId),
                activeHierarchyItemId = "layer_${targetLayerId}_terrain_${result.newTerrain.id}",
                expandedHierarchyItemIds = finalExpandedIds,
                paletteError = null, // Clear any previous errors
                isTerrainEditorFocused = true, // Focus the terrain editor on the new terrain
                newTerrainRequest = null // CRITICAL: Clear the request as it's now handled
            )
        }
    }

    fun cancelNewTerrainRequest() {
        _uiState.update { currentState ->
            currentState.copy(
                newTerrainRequest = null,
                paletteError = null,
            )
        }
    }

    fun selectTerrainTileForDetailedEditing(terrainId: Int, localTileId: Int?) {
        _uiState.update { currentState ->
            if (currentState.currentTerrain?.id == terrainId && currentState.isTerrainEditorFocused) {
                currentState.copy(
                    selectedTerrainTileForDetailedEditing = localTileId
                )
            } else {
                currentState
            }
        }
    }

    fun requestChangeTerrainBaseTileSet(terrainId: Int) {
        _uiState.update { currentState ->
            if (currentState.currentTerrain?.id == terrainId && currentState.isTerrainEditorFocused) {
                currentState.copy(
                    terrainBaseTileSetChangeRequest = TerrainBaseTileSetChangeRequestState(
                        isRequesting = true,
                        targetTerrainId = terrainId
                    ),
                    newTerrainRequest = null,
                    isRequestingNewTileSetLoad = false,
                    paletteError = null, // Clear errors that might be related to other flows
                    transientPaletteSuccessMessage = null
                )
            } else {
                currentState.copy(
                    paletteError = "Cannot change base tileset."
                )
            }
        }
    }

    fun applyPresetToTerrain(
        terrainToUpdate: Terrain,
        preset: AutotileRulePreset,
    ) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrainToUpdate =
                currentMap.terrains[terrainToUpdate.id] ?: return@update currentState

            // Corrected: Ensure baseTileSet is available if needed by terrainViewModel,
            // though your current TerrainViewModel.applyPresetToTerrain doesn't use it.
            // val baseTileSet = currentMap.tileSets[terrainToUpdate.baseTileSetId]
            //    ?: return@update currentState.copy(paletteError = "Base tileset for terrain not found.")

            // Call the TerrainViewModel's method
            val updatedTerrain = terrainViewModel.applyPresetToTerrain(
                terrainToUpdate = terrainToUpdate,
                preset = preset,
            )

            if (updatedTerrain === terrainToUpdate) { // If the VM returned the same instance, no change
                return@update currentState
            }

            val updatedMap = currentMap.withTerrain(updatedTerrain) // Get new TileMap

            if (updatedMap === currentMap && updatedTerrain.autoTileStrategy == terrainToUpdate.autoTileStrategy) {
                // Defensive check: if map didn't change and strategy is same, bail.
                return@update currentState
            }

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainToUpdate.id) updatedTerrain else currentState.currentTerrain,
                paletteError = null // Clear any previous error
            )
        }
    }


    fun confirmChangeTerrainBaseTileSet(terrainId: Int, newBaseTileSetId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap
            val changeRequest = currentState.terrainBaseTileSetChangeRequest

            if (currentMap == null || changeRequest == null || !changeRequest.isRequesting || changeRequest.targetTerrainId != terrainId) {
                return@update currentState.copy(
                    paletteError = "Cannot change base tileset: Invalid state or request mismatch.",
                    terrainBaseTileSetChangeRequest = null // Clear invalid request
                )
            }

            // Call a new method in TerrainViewModel to handle the logic
            // This method will need to be created.
            // It should handle updating the terrain's baseTileSetId and potentially
            // re-evaluating/clearing/re-initializing its terrainTiles based on the new TileSet.
            val result = terrainViewModel.handleChangeTerrainBaseTileSet(
                currentMap = currentMap, // Pass currentMap as TerrainViewModel might need to access other TileSets
                terrainId = terrainId,
                newBaseTileSetId = newBaseTileSetId
            )

            // The result from handleChangeTerrainBaseTileSet should ideally be something like
            // NewTerrainResult or a similar structure indicating the updated map, the (potentially) updated terrain, and any error.
            // For now, assuming result is NewTerrainResult:
            if (result.error != null) {
                currentState.copy(
                    paletteError = result.error,
                    terrainBaseTileSetChangeRequest = null // Clear request on error
                )
            } else {
                // Success
                currentState.copy(
                    tileMap = result.updatedMap,
                    currentTerrain = if (currentState.currentTerrain?.id == result.newTerrain.id) result.newTerrain else currentState.currentTerrain,
                    currentEditorSelection = if (currentState.currentEditorSelection is EditorSelection.TerrainSelected && currentState.currentEditorSelection.terrainId == result.newTerrain.id) {
                        EditorSelection.TerrainSelected(
                            result.newTerrain.id,
                            currentState.currentEditorSelection.layerId
                        ) // Update selection if it was the target
                    } else {
                        currentState.currentEditorSelection
                    },
                    paletteError = null,
                    terrainBaseTileSetChangeRequest = null // Clear the request
                )
            }
        }
    }

    fun toggleAutotileRule(localTileId: Int, ruleX: Int, ruleY: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val currentTerrain = currentState.currentTerrain ?: return@update currentState

            // Call the method in TerrainViewModel
            val updatedTerrain = terrainViewModel.handleToggleAutotileRule(
                terrainToUpdate = currentTerrain,
                localTileId = localTileId,
                ruleX = ruleX,
                ruleY = ruleY
            )

            // If the terrain object itself hasn't changed (e.g., rule was already set/unset, or tile not found)
            // handleToggleAutotileRule returns the original object, so '===' works.
            if (updatedTerrain === currentTerrain) {
                return@update currentState // No actual change in terrain data
            }

            // Update the TileMap with the modified Terrain
            val updatedMap = currentMap.withTerrain(updatedTerrain)

            // Update the UI state
            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = updatedTerrain // Also update the currentTerrain in the UI state
            )
        }
    }


    // I/O
    @OptIn(DelicateCoroutinesApi::class) // Required for GlobalScope.launch
    fun triggerSaveAsFilePicker(suggestedFileName: String?) {
        GlobalScope.launch {
            _saveAsFilePickerRequest.emit(suggestedFileName)
        }
    }

    @OptIn(DelicateCoroutinesApi::class) // For GlobalScope.launch, if not already present class-wide
    fun saveProjectToUri(uriString: String) {
        GlobalScope.launch { // Or an appropriate CoroutineScope if you have one configured
            val activeMapFromState = _uiState.value.tileMap
            var projectToActuallySave =
                synchronizeMapInProject(_uiState.value.currentProject, activeMapFromState)

            if (projectToActuallySave?.optimizeOnExport ?: false) {
                projectToActuallySave = applyMapOptimization(projectToActuallySave)
            }

            if (projectToActuallySave == null) {
                // Handle error: No project to save (either initially or after sync attempt)
                _uiState.update { it.copy(paletteError = "No project to save or project became invalid.") }
                return@launch
            }

            val savedPathOrUri = saveProject(
                currentFilePath = uriString,
                project = projectToActuallySave, // Use the synchronized project
                forceDialog = false
            )


            if (savedPathOrUri != null) {
                _uiState.update {
                    it.copy(
                        currentProjectUri = savedPathOrUri,
                        paletteError = null, // Clear any previous error
                        transientPaletteSuccessMessage = "Project saved successfully."
                    )
                }
                // Clear success message after a delay if desired
                // kotlinx.coroutines.delay(3000)
                // _uiState.update { it.copy(transientPaletteSuccessMessage = null) }
            } else {
                _uiState.update {
                    it.copy(paletteError = "Failed to save project to the selected location.")
                }
            }
        }
    }

    fun saveCurrentProject(suggestedFileName: String) {
        // val activeTileMap = _uiState.value.tileMap // This line is fine, or use activeMapFromState directly

        // Get the project and active map from the current state
        val currentProjectFromState = _uiState.value.currentProject
        val activeMapFromState = _uiState.value.tileMap

        // Ensure the active map's latest state is reflected in the project object we intend to save
        var projectToSave = synchronizeMapInProject(currentProjectFromState, activeMapFromState)

        if (projectToSave?.optimizeOnExport ?: false) {
            projectToSave = applyMapOptimization(projectToSave)
        }

        // ---- START DETAILED DIAGNOSTIC LOGGING ----
        println("[EditorViewModel.saveCurrentProject] Attempting to save project.")
        if (projectToSave == null) {
            println("[EditorViewModel.saveCurrentProject] projectToSave is NULL after synchronization. Nothing to save.")
            // TODO: Handle case where there is no project to save (e.g., show a message)
            println("No project to save.")
            return // Return early if nothing to save
        } else {
            // ... (existing diagnostic logging using projectToSave) ...
        }
        // ---- END DETAILED DIAGNOSTIC LOGGING ----

        // Original println for the object about to be passed to the expect function
        println(projectToSave)

        // The rest of the function remains the same, using the 'projectToSave' obtained from synchronizeMapInProject
        // if (projectToSave != null) { // This check is already handled above by the early return
        val savedFilePath: String? = saveProject(
            currentFilePath = suggestedFileName,
            project = projectToSave, // This projectToSave is now the result of synchronization
            forceDialog = getCurrentPlatform() != Platform.Android
        )

        if (savedFilePath != null) {
            println("Project saved successfully to $savedFilePath")
        } else {
            println("Error saving project or save was cancelled. Suggested name was $suggestedFileName")
        }
    }


    fun initiateLoadProject(suggestedFilePath: String) { // filePath can be an empty string if not strictly used by all platforms for dialogs
        loadProject(
            filePath = suggestedFilePath,
            onProjectLoaded = { loadedProject ->
                // ---- START DIAGNOSTIC LOGGING ----
                println("[EditorViewModel] Project loaded: ${loadedProject.projectVersion}, Maps count: ${loadedProject.maps.size}")
                val firstMap = loadedProject.maps.firstOrNull()
                if (firstMap == null) {
                    println("[EditorViewModel] No maps found in the loaded project. 'firstMap' is null.")
                } else {
                    println("[EditorViewModel] First map found: '${firstMap}', TileSets count: ${firstMap.tileSets.size}, Layers count: ${firstMap.layers.size}, Terrains count: ${firstMap.terrains.size}")
                }
                // ---- END DIAGNOSTIC LOGGING ----

                // viewModelScope.launch { // Example if you need to ensure Main dispatcher
                _uiState.update { currentState ->
                    var newCurrentTerrain: Terrain? = null
                    var newIsTerrainEditorFocused = false
                    var newCurrentTileSet: TileSet? = null
                    var newCurrentBrushId: Int = TileMap.Companion.EMPTY_TILE_ID
                    var newEditorSelection: EditorSelection? = null
                    var newActiveHierarchyItemId: String? = currentState.activeHierarchyItemId
                    val newExpandedHierarchyItemIds = mutableSetOf("map_root")

                    val firstMap = loadedProject.maps.firstOrNull()

                    if (firstMap != null) {
                        // Attempt to find and select the first terrain
                        var foundFirstTerrain = false
                        for (layer in firstMap.layers) {
                            if (layer.terrainIds.isNotEmpty()) {
                                val firstTerrainIdInLayer = layer.terrainIds.first()
                                val terrainCandidate = firstMap.terrains[firstTerrainIdInLayer]
                                if (terrainCandidate != null) {
                                    newCurrentTerrain = terrainCandidate
                                    newIsTerrainEditorFocused = true
                                    newEditorSelection = EditorSelection.TerrainSelected(
                                        terrainCandidate.id,
                                        layer.id
                                    )
                                    newActiveHierarchyItemId =
                                        "layer_${layer.id}_terrain_${terrainCandidate.id}"
                                    newExpandedHierarchyItemIds.add("layer_${layer.id}") // Expand parent layer
                                    // When a terrain is auto-selected, typically the palette (tileset/brush) is not active
                                    newCurrentTileSet = null
                                    newCurrentBrushId = TileMap.Companion.EMPTY_TILE_ID
                                    foundFirstTerrain = true
                                    break // Found the first terrain, stop searching
                                }
                            }
                        }

                        // If no terrain was found and auto-selected, fall back to tileset selection logic
                        if (!foundFirstTerrain) {
                            if (firstMap.tileSets.isNotEmpty()) {
                                val firstTileSet = firstMap.tileSets.values.first()
                                newCurrentTileSet = firstTileSet
                                newCurrentBrushId =
                                    TileMap.Companion.EMPTY_TILE_ID // Or first tile of tileset
                                newEditorSelection = TileSetSelected(firstTileSet)
                                newActiveHierarchyItemId = "tileset_${firstTileSet.id}"
                            } else {
                                // No terrains and no tilesets, select the map itself
                                newEditorSelection = MapSelected(firstMap)
                                newActiveHierarchyItemId = "map_root"
                            }
                        }

                        // Ensure all layers with terrains are generally expanded if not already handled by specific selection
                        firstMap.layers.forEach { layer ->
                            if (layer.terrainIds.isNotEmpty()) {
                                newExpandedHierarchyItemIds.add("layer_${layer.id}")
                            }
                        }

                    } else { // No firstMap
                        newEditorSelection = null
                        newActiveHierarchyItemId = null
                    }

                    val needsTileset =
                        (firstMap?.tileSets?.isEmpty() == true || newCurrentTileSet == null) &&
                                (firstMap?.terrains?.isEmpty() == true || newCurrentTerrain == null) && !newIsTerrainEditorFocused


                    currentState.copy(
                        currentProject = loadedProject,
                        currentProjectUri = suggestedFilePath, // This is the fileUriString passed from Android
                        tileMap = firstMap,
                        currentEditorSelection = newEditorSelection,
                        activeHierarchyItemId = newActiveHierarchyItemId,
                        currentTileSet = newCurrentTileSet,
                        currentTerrain = newCurrentTerrain,
                        currentBrushId = newCurrentBrushId,
                        isRequestingNewTileSetLoad = needsTileset,
                        paletteError = null,
                        transientPaletteSuccessMessage = "Project '${loadedProject.projectVersion}' loaded.",
                        isTerrainEditorFocused = newIsTerrainEditorFocused,
                        newTerrainRequest = null,
                        expandedHierarchyItemIds = newExpandedHierarchyItemIds
                    )
                }


                // } // End of viewModelScope.launch if used
            }
        )
    }

    private val _openFilePickerRequest = MutableSharedFlow<Unit>() // For Android to observe
    val openFilePickerRequest: SharedFlow<Unit> = _openFilePickerRequest.asSharedFlow()

    /**
     * Call this function from the UI (e.g., a button click) to request
     * that the platform (specifically Android in this case) opens a file picker.
     */
    @OptIn(DelicateCoroutinesApi::class)
    fun triggerOpenFilePickerForProject() {
        // Replace GlobalScope.launch with your ViewModel's actual CoroutineScope
        GlobalScope.launch { // YOU MUST REPLACE GlobalScope.launch WITH YOUR VIEWMODEL'S SCOPE
            _openFilePickerRequest.emit(Unit)
        }
    }

    /**
     * This function should be called from the Android UI after the user has selected
     * a file URI from the Storage Access Framework.
     *
     * @param fileUriString The URI of the picked file, as a String.
     */
    fun processPickedProjectFile(fileUriString: String) {
        // The existing loadProject expect fun takes a filePath.
        // On Android, this filePath will now be the UriString.
        // The actual loadProject for Android was updated to log and expect a UriString.
        // It will need further platform-specific work in FileLoader.android.kt
        // to actually read from the content URI using a ContentResolver.
        initiateLoadProject(fileUriString)
    }

    fun updateProjectName(newName: String) {
        _uiState.update { currentState ->
            val currentProject = currentState.currentProject
            if (currentProject != null) {
                val updatedProject = currentProject.copy(projectName = newName)
                currentState.copy(currentProject = updatedProject)
            } else {
                // Optionally, handle the case where there's no current project,
                // though in the context of saving, there should usually be one.
                // For now, return the state unchanged if no project exists.
                currentState
            }
        }
    }

    fun updateProject(updatedProject: MapProject) {
        _uiState.update { currentState ->
            currentState.copy(
                currentProject = updatedProject
            )
        }
    }


    private fun synchronizeMapInProject(
        project: MapProject?,
        mapToSync: TileMap?
    ): MapProject? {
        if (project == null) {
            println("[EditorViewModel.synchronizeMapInProject] Project is null. Cannot synchronize.")
            return null
        }
        if (mapToSync == null) {
            // If there's no map to sync, return the project as is.
            println("[EditorViewModel.synchronizeMapInProject] mapToSync is null. Returning project as is.")
            return project
        }

        val mapIndex = project.maps.indexOfFirst { it.id == mapToSync.id }

        if (mapIndex != -1) {
            // The map to sync was found in the project's list. Replace it.
            val updatedMaps = project.maps.toMutableList().apply {
                this[mapIndex] = mapToSync
            }
            println("[EditorViewModel.synchronizeMapInProject] Synchronized map with ID ${mapToSync.id} in project's map list.")
            return project.copy(maps = updatedMaps.toList())
        } else {
            // The mapToSync (by ID) was not found in the project's current list of maps.
            // This could be problematic. For now, logging a warning and returning the project as is.
            // If this map *should* have been in the project, this indicates a potential logic error elsewhere.
            println("[EditorViewModel.synchronizeMapInProject] WARNING: Map with ID ${mapToSync.id} not found in project's map list. Project returned without synchronizing this map.")
            return project
        }
    }

    fun applyMapOptimization(project: MapProject): MapProject {
        println("[EditorViewModel.applyMapOptimization] Optimizing project...")
        val optimizedMaps = project.maps.map { map -> optimizeSingleMap(map) }
        return project.copy(maps = optimizedMaps)
    }

    fun optimizeSingleMap(map: TileMap): TileMap {
        // First pass: Optimize each layer individually based on its own content.
        val initiallyOptimizedLayers = map.layers.map { layer ->
            optimizeSingleLayer(layer)
        }

        // --- START NEW LOGIC ---
        // Second pass: Find the new global top-left corner (origin) of the entire map content.
        // This is necessary because individual layer offsets are still relative to the old 0,0.
        val minContentX = initiallyOptimizedLayers.filter { it.isVisible }.minOfOrNull { it.offsetX } ?: 0
        val minContentY = initiallyOptimizedLayers.filter { it.isVisible }.minOfOrNull { it.offsetY } ?: 0

        println("[EditorViewModel.optimizeSingleMap] Found new map content origin (X,Y): ${minContentX}px, ${minContentY}px")

        // Adjust each layer's offset to be relative to the new global origin.
        val finalOptimizedLayers = initiallyOptimizedLayers.map { layer ->
            layer.copy(
                offsetX = layer.offsetX - minContentX,
                offsetY = layer.offsetY - minContentY
            )
        }
        // --- END NEW LOGIC ---

        // After adjusting layer offsets, recalculate the map's overall canvas size.
        // The max value will now also be the final width/height because the origin is (0,0).
        val newMapWidth = finalOptimizedLayers.filter { it.isVisible }
            .maxOfOrNull { it.layerPixelWidth + it.offsetX }?.coerceAtLeast(1) ?: 1
        val newMapHeight = finalOptimizedLayers.filter { it.isVisible }
            .maxOfOrNull { it.layerPixelHeight + it.offsetY }?.coerceAtLeast(1) ?: 1

        println("[EditorViewModel.optimizeSingleMap] Calculated new map dimensions (WxH): ${newMapWidth}px x ${newMapHeight}px")

        return map.copy(
            layers = finalOptimizedLayers, // Use the final, offset-adjusted layers
            mapWidth = newMapWidth,
            mapHeight = newMapHeight
        )
    }


    fun optimizeSingleLayer(layer: MapLayer): MapLayer {
        var minX = layer.layerGridWidth
        var minY = layer.layerGridHeight
        var maxX = -1
        var maxY = -1

        for (y in 0 until layer.layerGridHeight) {
            for (x in 0 until layer.layerGridWidth) {
                if (layer.getTileId(x, y) != TileMap.EMPTY_TILE_ID) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX == -1) { // Layer is empty
            return layer // Return as is
        }

        val newWidth = maxX - minX + 1
        val newHeight = maxY - minY + 1
        val newData = IntArray(newWidth * newHeight)

        for (y in 0 until newHeight) {
            for (x in 0 until newWidth) {
                newData[y * newWidth + x] = layer.getTileId(minX + x, minY + y)
            }
        }

        return layer.copy(
            layerGridWidth = newWidth,
            layerGridHeight = newHeight,
            data = newData,
            offsetX = layer.offsetX + minX * layer.tilePixelWidth,
            offsetY = layer.offsetY + minY * layer.tilePixelHeight
        )
    }

    fun updateMap(optimizedMap: TileMap) {
        _uiState.update { currentState ->
            println("[EditorViewModel.updateMap] Updating UI state with map. Dimensions (WxH): ${optimizedMap.mapWidth}px x ${optimizedMap.mapHeight}px")
            currentState.copy(tileMap = optimizedMap)
        }
    }

    fun updateLayer(optimizedLayer: MapLayer) {
        _uiState.update { currentState ->
            currentState.tileMap?.let { currentMap ->
                val layerIndex = currentMap.layers.indexOfFirst { it.id == optimizedLayer.id }
                if (layerIndex != -1) {
                    val updatedLayers = currentMap.layers.toMutableList().apply {
                        this[layerIndex] = optimizedLayer
                    }

                    // --- START NEW LOGIC ---
                    // Find the new global top-left corner (origin) of the entire map content.
                    val minContentX = updatedLayers.filter { it.isVisible }.minOfOrNull { it.offsetX } ?: 0
                    val minContentY = updatedLayers.filter { it.isVisible }.minOfOrNull { it.offsetY } ?: 0

                    // Adjust each layer's offset to be relative to the new global origin.
                    val finalLayers = updatedLayers.map {
                        it.copy(
                            offsetX = it.offsetX - minContentX,
                            offsetY = it.offsetY - minContentY
                        )
                    }

                    // After adjusting layer offsets, recalculate the map's overall canvas size.
                    val newMapWidth = finalLayers.filter { it.isVisible }
                        .maxOfOrNull { it.layerPixelWidth + it.offsetX }?.coerceAtLeast(1) ?: 1
                    val newMapHeight = finalLayers.filter { it.isVisible }
                        .maxOfOrNull { it.layerPixelHeight + it.offsetY }?.coerceAtLeast(1) ?: 1
                    // --- END NEW LOGIC ---

                    println("[EditorViewModel.updateLayer] Recalculated map dimensions (WxH): ${newMapWidth}px x ${newMapHeight}px")

                    currentState.copy(
                        tileMap = currentMap.copy(
                            layers = finalLayers, // Use the final, offset-adjusted layers
                            mapWidth = newMapWidth,
                            mapHeight = newMapHeight
                        )
                    )
                } else {
                    currentState // Layer not found, return state unchanged
                }
            } ?: currentState // tileMap is null, return state unchanged
        }
    }

    fun updateTerrainTileTieBreaker(terrainId: Int, localTileId: Int, newWeight: Float) {
        _uiState.update { currentState ->
            val tileMap = currentState.tileMap ?: return@update currentState

            val updatedTerrains = tileMap.terrains.mapValues { (id, terrain) ->
                if (id == terrainId) {
                    val existingTile = terrain.terrainTiles[localTileId] ?: return@mapValues terrain

                    val updatedTile = existingTile.copy(
                        autotileRules = existingTile.autotileRules.copy(tieBreaker = newWeight)
                    )

                    terrain.copy(
                        terrainTiles = terrain.terrainTiles + (localTileId to updatedTile)
                    )
                } else {
                    // Not the target terrain, return it unchanged
                    terrain
                }

            }

            val updatedTileMap = tileMap.copy(terrains = updatedTerrains)
            val updatedCurrentTerrain = updatedTerrains[terrainId]

            currentState.copy(
                tileMap = updatedTileMap,
                currentTerrain = updatedCurrentTerrain ?: currentState.currentTerrain
            )
        }
    }
}