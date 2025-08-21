package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.menagerie.tilemap.model.EditorSelection.*
import org.menagerie.tilemap.view.toolbarViews.EditorTool // Assuming this path
import org.menagerie.tilemap.view.HierarchyItemType
// Import the PropertyUpdateAction defined by the user
import org.menagerie.tilemap.model.PropertyUpdateAction


// ViewModel specific defaults
const val DEFAULT_NEW_TILESET_TILE_WIDTH = 32
const val DEFAULT_NEW_TILESET_TILE_HEIGHT = 32

open class PlatformViewModel // Placeholder for potential platform-specific ViewModel base

data class TileMapEditorUiState(
    val tileMap: TileMap? = null,
    val currentTool: EditorTool = EditorTool.PENCIL,
    val currentBrushId: Int = TileMap.EMPTY_TILE_ID,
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
)

class TileMapEditorViewModel : PlatformViewModel() {

    private val _uiState = MutableStateFlow(TileMapEditorUiState())
    val uiState: StateFlow<TileMapEditorUiState> = _uiState.asStateFlow()

    init {
        createNewTileMap()
    }

    private fun createNewTileMap(
        initialDefaultLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
        initialDefaultLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT
    ) {
        val newMap = TileMap.createEmpty(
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
                currentBrushId = TileMap.EMPTY_TILE_ID,
                isRequestingNewTileSetLoad = needsTileset,
                paletteError = null,
                transientPaletteSuccessMessage = null
            )
        }
    }

    fun onCanvasReady(canvasActualSize: IntSize) {
        _uiState.update { it.copy(editorCanvasActualSize = canvasActualSize) }
        val currentMap = _uiState.value.tileMap
        if (currentMap == null) {
            createNewTileMap()
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(currentTool = tool) }
    }

    fun paintTile(layerIdFromCanvas: Int, xInLayerGrid: Int, yInLayerGrid: Int) {
        val currentState = _uiState.value
        val currentMap = currentState.tileMap ?: return
        val activeLayerIdFromMap = currentMap.activeLayerId

        if (currentState.currentTerrain != null) {
            _uiState.update { it.copy(paletteError = "Painting disabled while a Terrain is selected for editing.") }
            return
        }

        if (activeLayerIdFromMap == null || layerIdFromCanvas != activeLayerIdFromMap) {
            if (currentState.currentTool != EditorTool.EYEDROPPER) {
                return
            }
        }

        val activeLayer = currentMap.getLayerById(activeLayerIdFromMap ?: layerIdFromCanvas) ?: return

        if (!activeLayer.isVisible && currentState.currentTool != EditorTool.EYEDROPPER) {
            return
        }
        if (currentState.currentTool == EditorTool.EYEDROPPER && !activeLayer.isVisible) {
            return
        }

        when (currentState.currentTool) {
            EditorTool.PENCIL -> {
                val brushTgId = currentState.currentBrushId
                if (brushTgId != TileMap.EMPTY_TILE_ID) {
                    val updatedMap = currentMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, brushTgId)
                    if (updatedMap !== currentMap) {
                        _uiState.update { it.copy(tileMap = updatedMap) }
                    }
                }
            }
            EditorTool.ERASER -> {
                val updatedMap = currentMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, TileMap.EMPTY_TILE_ID)
                if (updatedMap !== currentMap) {
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
            EditorTool.EYEDROPPER -> {
                val layerToPickFrom = currentMap.getLayerById(layerIdFromCanvas)
                if (layerToPickFrom == null || !layerToPickFrom.isVisible) return

                val clickedTgId = layerToPickFrom.getTileId(xInLayerGrid, yInLayerGrid)

                if (clickedTgId != TileMap.EMPTY_TILE_ID) {
                    val tsId = extractTileSetId(clickedTgId)
                    val sourceTileSet = currentMap.findTileSet(tsId)
                    if (sourceTileSet != null) {
                        _uiState.update {
                            it.copy(
                                currentBrushId = clickedTgId,
                                currentTileSet = sourceTileSet,
                                currentTerrain = null, 
                                currentEditorSelection = TileSetSelected(sourceTileSet),
                                currentTool = EditorTool.PENCIL,
                                paletteError = null,
                                isRequestingNewTileSetLoad = false
                            )
                        }
                    } else {
                        _uiState.update { it.copy(paletteError = "Eyedropper: TileSet ID $tsId not found for tile $clickedTgId.") }
                    }
                }
            }
            EditorTool.BUCKET -> {
                val brushTgId = currentState.currentBrushId
                val targetTileIdOnLayer = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)

                if (brushTgId == TileMap.EMPTY_TILE_ID || targetTileIdOnLayer == brushTgId) return

                val queue = ArrayDeque<Pair<Int, Int>>()
                val visited = mutableSetOf<Pair<Int, Int>>()
                val changes = mutableListOf<Triple<Int, Int, Int>>()

                queue.add(Pair(xInLayerGrid, yInLayerGrid))
                visited.add(Pair(xInLayerGrid, yInLayerGrid))

                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    if (currentMap.getLayerById(activeLayer.id)?.getTileId(cx, cy) == targetTileIdOnLayer) {
                        changes.add(Triple(cx, cy, brushTgId))
                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                if (currentMap.getLayerById(activeLayer.id)?.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
                                    visited.add(neighbor)
                                    queue.add(neighbor)
                                }
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    val updatedMap = currentMap.withTilesAt(activeLayer.id, changes)
                    _uiState.update { it.copy(tileMap = updatedMap) }
                }
            }
        }
    }

    private fun getNeighbors(x: Int, y: Int, gridWidth: Int, gridHeight: Int, shape: TileShape): List<Pair<Int, Int>> {
        val neighbors = mutableListOf<Pair<Int, Int>>()
        if (shape == TileShape.SQUARE || shape == TileShape.RECTANGLE) {
            if (x > 0) neighbors.add(Pair(x - 1, y))
            if (x < gridWidth - 1) neighbors.add(Pair(x + 1, y))
            if (y > 0) neighbors.add(Pair(x, y - 1))
            if (y < gridHeight - 1) neighbors.add(Pair(x, y + 1))
        }
        return neighbors
    }

    fun selectPaletteTile(globalTileId: Int) {
        val currentMap = _uiState.value.tileMap
        val tsId = extractTileSetId(globalTileId)
        val localId = extractLocalTileId(globalTileId)
        val tileSetOfSelectedTile = currentMap?.findTileSet(tsId)

        if (tileSetOfSelectedTile != null && localId >= 0 && localId < tileSetOfSelectedTile.totalTiles) {
            _uiState.update {
                it.copy(
                    currentBrushId = globalTileId,
                    paletteError = null,
                    currentTileSet = tileSetOfSelectedTile,
                    currentTerrain = null 
                )
            }
        } else if (globalTileId == TileMap.EMPTY_TILE_ID) {
            _uiState.update {
                it.copy(
                    currentBrushId = TileMap.EMPTY_TILE_ID,
                    paletteError = null
                )
            }
        } else {
            _uiState.update {
                it.copy(paletteError = "Selected tile (TGID: $globalTileId) not found or invalid for TileSet ${tileSetOfSelectedTile?.name ?: "ID $tsId"}.")
            }
        }
    }


    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
         println("ViewModel.handleToolbarSelectionChange: Received new selection: $newSelection, currentTerrain before update: ${uiState.value.currentTerrain?.name}") // Debug Line
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            val currentMap = currentState.tileMap ?: return@update updatedState
            var newActiveHierarchyItemId = currentState.activeHierarchyItemId
            var tileMapUpdate = currentMap 

            when (newSelection) {
                is TileSetSelected -> {
                    val ts = newSelection.tileset
                    var updatedBrushTgId = currentState.currentBrushId
                    val currentBrushTsId = if (updatedBrushTgId != TileMap.EMPTY_TILE_ID) extractTileSetId(updatedBrushTgId) else -1
                    val forceBrushChange = updatedBrushTgId == TileMap.EMPTY_TILE_ID ||
                            (currentBrushTsId != -1 && currentMap.findTileSet(currentBrushTsId) == null) ||
                            (currentBrushTsId != ts.id) 

                    if (forceBrushChange) {
                        if (ts.totalTiles > 0 && ts.id != TileMap.EMPTY_TILE_ID) {
                            val firstTileLocalId = ts.tiles.keys.minOrNull() ?: 0
                            updatedBrushTgId = composeGlobalTileId(ts.id, firstTileLocalId)
                        } else {
                            updatedBrushTgId = TileMap.EMPTY_TILE_ID
                        }
                    }
                    newActiveHierarchyItemId = "tileset_${ts.id}"
                    updatedState = updatedState.copy(
                        currentTileSet = ts,
                        currentTerrain = null, 
                        currentBrushId = updatedBrushTgId,
                        paletteError = null,
                        isRequestingNewTileSetLoad = false,
                        activeHierarchyItemId = newActiveHierarchyItemId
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
                        )
                    } else {
                        if (currentMap.activeLayerId != mapLayer.id) {
                            tileMapUpdate = currentMap.withActiveLayer(mapLayer.id)
                        }
                    }
                }
                is MapSelected -> {
                    newActiveHierarchyItemId = "map_root"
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
                            currentTileSet = null, // Clear tileset palette
                            currentBrushId = TileMap.EMPTY_TILE_ID, // Clear brush
                            paletteError = null
                        )
                         if (tileMapUpdate.activeLayerId != parentLayer.id) {
                            tileMapUpdate = tileMapUpdate.withActiveLayer(parentLayer.id)
                        }
                    } else { // Terrain or layer not found, revert to map or layer selection
                        val fallbackSelection = parentLayer?.let { LayerSelected(LayerProperties(it.name, it.isVisible, it.id)) } ?: MapSelected(currentMap)
                        newActiveHierarchyItemId = parentLayer?.let { "layer_${it.id}" } ?: "map_root"
                        updatedState = updatedState.copy(
                            currentEditorSelection = fallbackSelection,
                            currentTerrain = null,
                            paletteError = "Selected terrain or its parent layer not found."
                        )
                    }
                }
            }
            updatedState.copy(
                tileMap = tileMapUpdate,
                activeHierarchyItemId = newActiveHierarchyItemId
            )
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            var updatedMap = currentMap
            var updatedSelection = currentState.currentEditorSelection
            var updatedActiveHierarchyItemId = currentState.activeHierarchyItemId
            var updatedCurrentTileSet = currentState.currentTileSet
            var updatedCurrentTerrain = currentState.currentTerrain

            when (action) {
                is PropertyUpdateAction.UpdateLayerName -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newName = action.newName)
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else { // Should not happen if ID was valid
                        updatedSelection = MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateLayerVisibility -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newIsVisible = action.isVisible)
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateTileSetName -> {
                    val tileSet = currentMap.findTileSet(action.tileSetId) ?: return@update currentState
                    val updatedTileSet = tileSet.copy(name = action.newName)
                    updatedMap = currentMap.withTileSet(updatedTileSet)
                    updatedSelection = TileSetSelected(updatedTileSet)
                    if (updatedCurrentTileSet?.id == action.tileSetId) {
                        updatedCurrentTileSet = updatedTileSet
                    }
                }
                 is PropertyUpdateAction.UpdateTerrainName -> {
                    val terrain = currentMap.terrains[action.terrainId] ?: return@update currentState
                    val updatedTerrain = terrain.copy(name = action.newName)
                    updatedMap = currentMap.withTerrain(updatedTerrain) // Assumes withTerrain in TileMap
                    if (updatedCurrentTerrain?.id == action.terrainId) {
                        updatedCurrentTerrain = updatedTerrain
                        // Keep current EditorSelection.TerrainSelected, but its internal terrain might be stale if not careful.
                        // For safety, could re-create it:
                        // val parentLayerId = (currentState.currentEditorSelection as? TerrainSelected)?.layerId
                        // if(parentLayerId != null) updatedSelection = TerrainSelected(updatedTerrain.id, parentLayerId)
                    }
                }
                is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions -> {
                    return@update currentState.copy(
                        newTileSetAssumedWidth = action.newDefaultWidth,
                        newTileSetAssumedHeight = action.newDefaultHeight
                    )
                }
                is PropertyUpdateAction.UpdateDefaultNewLayerGridDimensions -> {
                    updatedMap = updatedMap.copy( // Directly update map here as it's a map property
                        defaultNewLayerGridWidth = action.newDefaultGridWidth,
                        defaultNewLayerGridHeight = action.newDefaultGridHeight
                    )
                    // No change to selection typically
                }
                is PropertyUpdateAction.UpdateLayerTilePixelSize -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(
                        layerId = action.layerId,
                        newTilePixelWidth = action.newTileWidthPx,
                        newTilePixelHeight = action.newTileHeightPx,
                        newTileShape = action.intendedShape
                    )
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateLayerGridSize -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(
                        layerId = action.layerId,
                        newLayerGridWidth = action.newGridWidth,
                        newLayerGridHeight = action.newGridHeight
                    )
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateTileSetDimensions -> {
                    val tileSet = currentMap.findTileSet(action.tileSetId) ?: return@update currentState
                    val newTileSize = IntSize(width = action.newTileWidth, height = action.newTileHeight)
                    val newColumns = if (tileSet.sourceImage != null && action.newTileWidth > 0) {
                        tileSet.sourceImage.width / action.newTileWidth
                    } else tileSet.columns
                    val newRows = if (tileSet.sourceImage != null && action.newTileHeight > 0) {
                        tileSet.sourceImage.height / action.newTileHeight
                    } else tileSet.rows

                    // Re-slicing logic or tile regeneration would happen here or in TileSet.copy
                    // For now, just updating metadata. If tiles are pre-sliced, they might become invalid.
                    val updatedTileSetMeta = tileSet.copy(
                        tileSize = newTileSize,
                        tileShape = action.newShape,
                        columns = newColumns,
                        rows = newRows
                        // tiles = ... // potentially re-slice or clear if dimensions change drastically
                    )
                    updatedMap = currentMap.withTileSet(updatedTileSetMeta)
                    updatedSelection = TileSetSelected(updatedTileSetMeta)
                    if (updatedCurrentTileSet?.id == action.tileSetId) {
                        updatedCurrentTileSet = updatedTileSetMeta
                    }
                }
            }
            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = updatedSelection,
                activeHierarchyItemId = updatedActiveHierarchyItemId,
                currentTileSet = updatedCurrentTileSet,
                currentTerrain = updatedCurrentTerrain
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
            val newLayer = updatedMap.layers.last() // Assumes withNewLayer adds to end and returns updated map
            val newLayerId = newLayer.id
            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = LayerSelected(LayerProperties(name = newLayer.name, isVisible = newLayer.isVisible, layerId = newLayerId)),
                activeHierarchyItemId = "layer_${newLayerId}"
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

            // Also remove terrains associated with this layer
            val terrainsToDelete = layerToDelete.terrainIds.toSet()
            if (terrainsToDelete.isNotEmpty()) {
                updatedMap = updatedMap.withoutTerrains(terrainsToDelete)
                 if (newCurrentTerrain != null && terrainsToDelete.contains(newCurrentTerrain.id)) {
                    newCurrentTerrain = null
                }
            }
            
            val newlyActiveLayer = updatedMap.getActiveLayer()
            if (newlyActiveLayer != null) {
                newSelection = LayerSelected(LayerProperties(name = newlyActiveLayer.name, isVisible = newlyActiveLayer.isVisible, layerId = newlyActiveLayer.id))
                newActiveHierarchyItemId = "layer_${newlyActiveLayer.id}"
            } else if (updatedMap.layers.isNotEmpty()){ // Select first available layer if active is gone
                val firstLayer = updatedMap.layers.first()
                updatedMap = updatedMap.withActiveLayer(firstLayer.id)
                newSelection = LayerSelected(LayerProperties(name = firstLayer.name, isVisible = firstLayer.isVisible, layerId = firstLayer.id))
                newActiveHierarchyItemId = "layer_${firstLayer.id}"
            }


            if (newCurrentTerrain == null && currentState.currentTerrain != null) {
                 // If current terrain was deleted, fall back to selecting the (new) active layer or map
                if (updatedMap.activeLayerId != null) {
                    val activeL = updatedMap.getActiveLayer()!!
                    newSelection = LayerSelected(LayerProperties(name = activeL.name, isVisible = activeL.isVisible, layerId = activeL.id))
                    newActiveHierarchyItemId = "layer_${activeL.id}"
                } else {
                    newSelection = MapSelected(updatedMap)
                    newActiveHierarchyItemId = "map_root"
                }
            }


            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = newSelection,
                activeHierarchyItemId = newActiveHierarchyItemId,
                currentTerrain = newCurrentTerrain,
                paletteError = null 
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, name: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val tileSetId = currentMap.nextTileSetIdCounter
            
            val newTileWidth = currentState.newTileSetAssumedWidth.coerceAtLeast(1)
            val newTileHeight = currentState.newTileSetAssumedHeight.coerceAtLeast(1)

            val newTileSet = TileSet(
                id = tileSetId,
                name = name.ifBlank { "TileSet $tileSetId" },
                tileSize = IntSize(newTileWidth, newTileHeight),
                tiles = emptyMap(), // Actual tiles should be sliced based on image and dimensions
                sourceImage = imageBitmap,
                tileShape = TileShape.SQUARE, // Default, can be changed later
                columns = imageBitmap.width / newTileWidth,
                rows = imageBitmap.height / newTileHeight
            )
            // TODO: Slice tiles for newTileSet.tiles based on columns and rows

            val updatedMap = currentMap.withTileSet(newTileSet)
            currentState.copy(
                tileMap = updatedMap,
                currentTileSet = newTileSet,
                currentTerrain = null,
                currentEditorSelection = TileSetSelected(newTileSet),
                activeHierarchyItemId = "tileset_${newTileSet.id}",
                isRequestingNewTileSetLoad = false,
                paletteError = null,
                transientPaletteSuccessMessage = "TileSet '${newTileSet.name}' loaded."
            )
        }
    }

    fun setActivePaletteTileSet(tileSet: TileSet) {
        _uiState.update {
            val firstTileLocalId = tileSet.tiles.keys.minOrNull() ?: 0
            val newBrushId = if (tileSet.totalTiles > 0 && tileSet.id != TileMap.EMPTY_TILE_ID) {
                composeGlobalTileId(tileSet.id, firstTileLocalId)
            } else {
                TileMap.EMPTY_TILE_ID
            }
            it.copy(
                currentTileSet = tileSet,
                currentTerrain = null,
                currentBrushId = newBrushId,
                currentEditorSelection = TileSetSelected(tileSet),
                activeHierarchyItemId = "tileset_${tileSet.id}",
                paletteError = null,
                isRequestingNewTileSetLoad = false
            )
        }
    }

    fun requestNewTileSetLoad() {
        _uiState.update { it.copy(isRequestingNewTileSetLoad = true, paletteError = null, transientPaletteSuccessMessage = null) }
    }

    fun setPaletteError(message: String?) {
        _uiState.update { it.copy(paletteError = message) }
    }

    // In TileMapEditorViewModel class (EditorViewModel.kt)
    fun selectHierarchyItem(itemId: String, itemType: HierarchyItemType) {
        _uiState.update { currentState ->
            var newSelection = currentState.currentEditorSelection
            val currentMapRef = currentState.tileMap // Use a consistent reference to the map from the current state
            if (currentMapRef == null) {
                // Optionally set an error if map is null
                return@update currentState.copy(paletteError = "Operation failed: TileMap not loaded.")
            }

            var finalActiveHierarchyItemId = itemId
            var tileMapUpdate = currentMapRef // Initialize tileMapUpdate with the current map
            var newCurrentTerrain = currentState.currentTerrain
            var newCurrentTileSet = currentState.currentTileSet
            var newCurrentBrushId = currentState.currentBrushId
            var newPaletteError: String? = null

            when (itemType) {
                HierarchyItemType.MAP -> {
                    newSelection = MapSelected(currentMapRef)
                    newCurrentTerrain = null
                    newCurrentTileSet = null
                    newCurrentBrushId = TileMap.EMPTY_TILE_ID
                }
                HierarchyItemType.LAYER -> {
                    val layerId = itemId.removePrefix("layer_").toIntOrNull()
                    val layer = layerId?.let { currentMapRef.getLayerById(it) }
                    if (layer != null) {
                        newSelection = LayerSelected(LayerProperties(name = layer.name, isVisible = layer.isVisible, layerId = layer.id))
                        if (currentMapRef.activeLayerId != layer.id) {
                            tileMapUpdate = currentMapRef.withActiveLayer(layer.id)
                        }
                        newCurrentTerrain = null
                    } else {
                        newSelection = MapSelected(currentMapRef)
                        finalActiveHierarchyItemId = "map_root"
                        newPaletteError = "Layer (ID from $itemId) not found."
                    }
                }
                HierarchyItemType.TILESET -> {
                    val tilesetId = itemId.removePrefix("tileset_").toIntOrNull()
                    val tileset = tilesetId?.let { currentMapRef.tileSets[it] }
                    if (tileset != null) {
                        val brushIdForTileset = if (tileset.totalTiles > 0) composeGlobalTileId(tileset.id, tileset.tiles.keys.minOrNull() ?: 0) else TileMap.EMPTY_TILE_ID
                        return@update currentState.copy(
                            tileMap = tileMapUpdate, // Use the initially captured currentMapRef if no change
                            activeHierarchyItemId = itemId,
                            currentEditorSelection = TileSetSelected(tileset),
                            currentTileSet = tileset,
                            currentTerrain = null,
                            currentBrushId = brushIdForTileset,
                            paletteError = null
                        )
                    } else {
                        newSelection = MapSelected(currentMapRef)
                        finalActiveHierarchyItemId = "map_root"
                        newPaletteError = "Tileset (ID from $itemId) not found."
                    }
                }
                HierarchyItemType.TERRAIN -> {
                     println("TERRAIN case: itemId = $itemId") // Debug
                    val ids = itemId.removePrefix("layer_").split("_terrain_")
                    val layerIdStr = ids.getOrNull(0)
                    val terrainIdStr = ids.getOrNull(1)
                    val layerId = layerIdStr?.toIntOrNull()
                    val terrainId = terrainIdStr?.toIntOrNull()

                     println("TERRAIN case: Parsed layerId: $layerId, Parsed terrainId: $terrainId") // Debug

                    val resolvedLayer = layerId?.let { currentMapRef.getLayerById(it) }
                    val resolvedTerrain = terrainId?.let { currentMapRef.terrains[it] }

                     println("TERRAIN case: resolvedLayer = ${resolvedLayer?.name}, resolvedTerrain = ${resolvedTerrain?.name}") // Debug

                    var terrainFoundInLayer = false
                    if (resolvedLayer != null && resolvedTerrain != null) {
                        terrainFoundInLayer = resolvedLayer.terrainIds.contains(resolvedTerrain.id)
                         println("TERRAIN case: resolvedLayer.terrainIds = ${resolvedLayer.terrainIds}, resolvedTerrain.id = ${resolvedTerrain.id}, contains = $terrainFoundInLayer") // Debug
                    } else {
                         println("TERRAIN case: Layer or Terrain resolution failed. Layer null? ${resolvedLayer == null}, Terrain null? ${resolvedTerrain == null}") // Debug
                    }

                    if (resolvedTerrain != null && resolvedLayer != null && terrainFoundInLayer) {
                         println("TERRAIN case: SUCCESS - Selecting terrain ${resolvedTerrain.name}") // Debug
                        newSelection = TerrainSelected(resolvedTerrain.id, resolvedLayer.id)
                        newCurrentTerrain = resolvedTerrain
                        newCurrentTileSet = null
                        newCurrentBrushId = TileMap.EMPTY_TILE_ID
                        if (currentMapRef.activeLayerId != resolvedLayer.id) {
                            tileMapUpdate = currentMapRef.withActiveLayer(resolvedLayer.id)
                        }
                        // finalActiveHierarchyItemId is already itemId, which is correct
                    } else {
                         println("TERRAIN case: FALLBACK - Condition failed.") // Debug
                        val foundLayerMsg = resolvedLayer?.let { "Layer ${it.id} ('${it.name}') found. " } ?: "Layer (parsed ID $layerId from $itemId) not found. "
                        val foundTerrainMsg = resolvedTerrain?.let { "Terrain ${it.id} ('${it.name}') found. " } ?: "Terrain (parsed ID $terrainId from $itemId) not found. "
                        val consistencyMsg = if (resolvedLayer != null && resolvedTerrain != null && !terrainFoundInLayer) {
                            "Layer ${resolvedLayer.id} ('${resolvedLayer.name}') terrainIds ${resolvedLayer.terrainIds} does not contain Terrain ${resolvedTerrain.id}. "
                        } else if (resolvedLayer == null || resolvedTerrain == null) {
                            "Could not check consistency due to missing layer or terrain. "
                        }
                        else "" // Should be covered by the main 'if' failing
                        newPaletteError = "Terrain selection failed: $foundLayerMsg$foundTerrainMsg$consistencyMsg Falling back."
                         println("TERRAIN case: Fallback Error: $newPaletteError") // Debug

                        newSelection = resolvedLayer?.let { LayerSelected(LayerProperties(it.name, it.isVisible, it.id)) } ?: MapSelected(currentMapRef)
                        finalActiveHierarchyItemId = resolvedLayer?.let { "layer_${it.id}" } ?: "map_root"
                        newCurrentTerrain = null
                    }
                }
            }
            currentState.copy(
                tileMap = tileMapUpdate,
                activeHierarchyItemId = finalActiveHierarchyItemId,
                currentEditorSelection = newSelection,
                currentTerrain = newCurrentTerrain,
                currentTileSet = newCurrentTileSet,
                currentBrushId = newCurrentBrushId,
                paletteError = newPaletteError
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
            val currentLayers = currentMap.layers.map { it.id }
            if (!currentLayers.contains(draggedLayerId) || (!currentLayers.contains(targetLayerId) && targetLayerId != -1)) {
                 return@update currentState // Invalid IDs
            }

            val mutableLayerIds = currentLayers.toMutableList()
            val itemToMove = draggedLayerId
            mutableLayerIds.remove(itemToMove)

            val targetIndex = if (targetLayerId == -1) mutableLayerIds.size else mutableLayerIds.indexOf(targetLayerId)
            if (targetIndex == -1 && targetLayerId != -1) return@update currentState // Target not found after removing dragged

            if (targetLayerId == -1) { // Drop at the end
                mutableLayerIds.add(itemToMove)
            } else { // Drop before the target
                 mutableLayerIds.add(targetIndex, itemToMove)
            }
            
            if (mutableLayerIds == currentLayers) return@update currentState // No change in order

            val updatedMap = currentMap.withReorderedLayers(mutableLayerIds)
            currentState.copy(tileMap = updatedMap)
        }
    }
    
    fun toggleHierarchyItemExpansion(itemId: String) {
        _uiState.update { currentState ->
            val newExpandedIds = currentState.expandedHierarchyItemIds.toMutableSet()
            if (newExpandedIds.contains(itemId)) {
                newExpandedIds.remove(itemId)
            } else {
                newExpandedIds.add(itemId)
            }
            currentState.copy(expandedHierarchyItemIds = newExpandedIds)
        }
    }

    // --- Terrain Specific Functions ---

    fun addTerrainToLayer(layerId: Int, baseTileSetId: Int, terrainName: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val layer = currentMap.getLayerById(layerId) ?: return@update currentState // Layer must exist
            val baseTileSet = currentMap.tileSets[baseTileSetId] ?: return@update currentState // Base TileSet must exist

            val newTerrainId = currentMap.nextTerrainIdCounter

            // Initialize terrain tiles based on the base tileset
            val terrainTiles = baseTileSet.tiles.map { (localId, _) ->
                // Default to all tiles from base tileset being part of terrain, but inactive
                TerrainTile(localId = localId, isActive = false, autotileRules = AutotileRules.NON_CORE_TILE)
            }.associateBy { it.localId }

            val newTerrain = Terrain(
                id = newTerrainId,
                name = terrainName.ifBlank { "Terrain $newTerrainId" },
                baseTileSetId = baseTileSetId,
                terrainTiles = terrainTiles
            )

            val updatedMap = currentMap.withTerrainAddedToLayer(layerId, newTerrain)

            // --- MODIFICATION START ---
            // Ensure the parent layer is expanded to show the new terrain
            val layerNodeId = "layer_${layer.id}"
            val newExpandedIds = currentState.expandedHierarchyItemIds.toMutableSet().apply {
                add(layerNodeId)
            }
            // --- MODIFICATION END ---

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = newTerrain,
                currentEditorSelection = TerrainSelected(newTerrain.id, layer.id),
                activeHierarchyItemId = "layer_${layer.id}_terrain_${newTerrain.id}",
                expandedHierarchyItemIds = newExpandedIds, // Use the updated set
                currentTileSet = null,
                currentBrushId = TileMap.EMPTY_TILE_ID,
                paletteError = null
            )
        }
    }

    fun deleteTerrain(terrainId: Int) { // Layer context is implicit via current selection or by finding it
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            if (!currentMap.terrains.containsKey(terrainId)) return@update currentState // Terrain doesn't exist

            val updatedMap = currentMap.withoutTerrain(terrainId) // Assumes TileMap.withoutTerrain globally and from layers

            var newSelection = currentState.currentEditorSelection
            var newActiveItemId = currentState.activeHierarchyItemId
            var newCurrentTerrain = currentState.currentTerrain

            if (currentState.currentTerrain?.id == terrainId) {
                newCurrentTerrain = null
                // Fallback selection to parent layer or map
                val layerIdOfDeletedTerrain = (currentState.currentEditorSelection as? TerrainSelected)?.layerId
                val parentLayer = layerIdOfDeletedTerrain?.let { updatedMap.getLayerById(it) }
                if (parentLayer != null) {
                    newSelection = LayerSelected(LayerProperties(parentLayer.name, parentLayer.isVisible, parentLayer.id))
                    newActiveItemId = "layer_${parentLayer.id}"
                } else {
                    newSelection = MapSelected(updatedMap)
                    newActiveItemId = "map_root"
                }
            }
            
            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = newCurrentTerrain,
                currentEditorSelection = newSelection,
                activeHierarchyItemId = newActiveItemId,
                paletteError = null
            )
        }
    }
    
    fun copyTerrainToLayer(targetLayerId: Int, terrainToCopyId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val targetLayer = currentMap.getLayerById(targetLayerId) ?: return@update currentState
            val terrainToCopy = currentMap.terrains[terrainToCopyId] ?: return@update currentState

            // Create a new terrain instance, but with a new ID, copying properties
            val newTerrainId = currentMap.nextTerrainIdCounter
            val newCopiedTerrain = terrainToCopy.copy(
                id = newTerrainId, 
                name = "${terrainToCopy.name} (Copy)" 
                // tiles map should be a deep copy if TerrainTile is mutable, but it's a data class so fine.
            )
            
            val updatedMap = currentMap.withTerrainAddedToLayer(targetLayerId, newCopiedTerrain)

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = newCopiedTerrain, // Select the new copy
                currentEditorSelection = TerrainSelected(newCopiedTerrain.id, targetLayer.id),
                activeHierarchyItemId = "layer_${targetLayer.id}_terrain_${newCopiedTerrain.id}",
                currentTileSet = null,
                currentBrushId = TileMap.EMPTY_TILE_ID,
                paletteError = null
            )
        }
    }


    fun updateTerrainTileAutotile(terrainId: Int, localTileId: Int, newAutotileRules: AutotileRules) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrain = currentMap.terrains[terrainId] ?: return@update currentState
            val tileToUpdate = terrain.terrainTiles[localTileId] ?: return@update currentState

            val updatedTile = tileToUpdate.copy(autotileRules = newAutotileRules)
            val updatedTiles = terrain.terrainTiles + (localTileId to updatedTile)
            val updatedTerrain = terrain.copy(terrainTiles = updatedTiles)
            val updatedMap = currentMap.withTerrain(updatedTerrain) // Assumes TileMap.withTerrain for updates

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainId) updatedTerrain else currentState.currentTerrain
            )
        }
    }

    fun toggleTerrainTileActive(terrainId: Int, localTileId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val terrain = currentMap.terrains[terrainId] ?: return@update currentState
            val tileToUpdate = terrain.terrainTiles[localTileId] ?: return@update currentState

            val updatedTile = tileToUpdate.copy(isActive = !tileToUpdate.isActive)
            val updatedTiles = terrain.terrainTiles + (localTileId to updatedTile)
            val updatedTerrain = terrain.copy(terrainTiles = updatedTiles)
            val updatedMap = currentMap.withTerrain(updatedTerrain)

            currentState.copy(
                tileMap = updatedMap,
                currentTerrain = if (currentState.currentTerrain?.id == terrainId) updatedTerrain else currentState.currentTerrain
            )
        }
    }
}
