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
            mapName = "Untitled Map", // Corrected: Added mapName
            initialDefaultNewLayerGridWidth = initialDefaultLayerGridWidth,
            initialDefaultNewLayerGridHeight = initialDefaultLayerGridHeight
        )
        val mapRootId = "map_root"
        _uiState.update {
            val needsTileset = newMap.tileSets.isEmpty()
            it.copy(
                tileMap = newMap,
                currentEditorSelection = MapSelected(newMap),
                activeHierarchyItemId = mapRootId,
                currentTileSet = null,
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
                    if (activeLayer.getTileId(cx, cy) == targetTileIdOnLayer) {
                        changes.add(Triple(cx, cy, brushTgId))
                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                if (activeLayer.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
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

        // --- MODIFICATION START ---
        if (tileSetOfSelectedTile != null && localId >= 0 && localId < tileSetOfSelectedTile.totalTiles) {
            // --- MODIFICATION END ---
            _uiState.update {
                it.copy(
                    currentBrushId = globalTileId,
                    paletteError = null,
                    currentTileSet = tileSetOfSelectedTile
                )
            }
        } else if (globalTileId == TileMap.EMPTY_TILE_ID) {
            _uiState.update {
                it.copy(
                    currentBrushId = TileMap.EMPTY_TILE_ID,
                    paletteError = null
                    // Consider if currentTileSet should also be reset or handled differently here
                )
            }
        } else {
            _uiState.update {
                it.copy(paletteError = "Selected tile (TGID: $globalTileId) not found or invalid for TileSet ${tileSetOfSelectedTile?.name ?: "ID $tsId"}.")
                // currentBrushId and currentTileSet remain unchanged on error
            }
        }
    }


    fun handleToolbarSelectionChange(newSelection: EditorSelection) {
        _uiState.update { currentState ->
            var updatedState = currentState.copy(currentEditorSelection = newSelection)
            val currentMap = currentState.tileMap ?: return@update updatedState
            var newActiveHierarchyItemId = currentState.activeHierarchyItemId

            when (newSelection) {
                is TileSetSelected -> {
                    val ts = newSelection.tileset
                    var updatedBrushTgId = currentState.currentBrushId
                    val currentBrushTsId = if (updatedBrushTgId != TileMap.EMPTY_TILE_ID) extractTileSetId(updatedBrushTgId) else -1
                    val forceBrushChange = updatedBrushTgId == TileMap.EMPTY_TILE_ID ||
                            (currentBrushTsId != -1 && currentMap.findTileSet(currentBrushTsId) == null)

                    if (forceBrushChange) {
                        if (ts.totalTiles > 0 && ts.id != TileMap.EMPTY_TILE_ID) {
                            val firstTileLocalId = ts.tiles.keys.minOrNull() ?: 0
                            updatedBrushTgId = composeGlobalTileId(ts.id, firstTileLocalId)
                        } else {
                            updatedBrushTgId = TileMap.EMPTY_TILE_ID
                        }
                    }
                    updatedState = updatedState.copy(
                        currentTileSet = ts,
                        currentBrushId = updatedBrushTgId,
                        paletteError = null,
                        isRequestingNewTileSetLoad = false
                    )
                }
                is LayerSelected -> {
                    val layerProperties = newSelection.layer
                    newActiveHierarchyItemId = "layer_${layerProperties.layerId}"
                    val mapLayer = currentMap.getLayerById(layerProperties.layerId)

                    if (mapLayer == null) {
                        newActiveHierarchyItemId = "map_root"
                        updatedState = updatedState.copy(currentEditorSelection = MapSelected(currentMap))
                    } else {
                        if (currentMap.activeLayerId != mapLayer.id) {
                            val updatedMapWithActiveLayer = currentMap.withActiveLayer(mapLayer.id)
                            updatedState = updatedState.copy(tileMap = updatedMapWithActiveLayer)
                        }
                    }
                    updatedState = updatedState.copy(activeHierarchyItemId = newActiveHierarchyItemId)
                }
                is MapSelected -> {
                    newActiveHierarchyItemId = "map_root"
                    updatedState = updatedState.copy(activeHierarchyItemId = newActiveHierarchyItemId)
                }
                is TileInstanceSelected -> {
                    // Placeholder for future logic
                }
            }
            updatedState
        }
    }

    fun updateProperty(action: PropertyUpdateAction) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            var updatedMap = currentMap
            var updatedSelection = currentState.currentEditorSelection
            var updatedActiveHierarchyItemId = currentState.activeHierarchyItemId
            var updatedCurrentTileSet = currentState.currentTileSet // Variable to hold potentially updated currentTileSet

            when (action) {
                is PropertyUpdateAction.UpdateLayerName -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newName = action.newName)
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = EditorSelection.LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = EditorSelection.MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateLayerVisibility -> {
                    updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newIsVisible = action.isVisible)
                    val updatedLayer = updatedMap.getLayerById(action.layerId)
                    if (updatedLayer != null) {
                        updatedSelection = EditorSelection.LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = EditorSelection.MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateTileSetName -> {
                    val tileSet = currentMap.findTileSet(action.tileSetId) ?: return@update currentState
                    val updatedTileSet = tileSet.copy(name = action.newName)
                    updatedMap = currentMap.withTileSet(updatedTileSet)
                    updatedSelection = EditorSelection.TileSetSelected(updatedTileSet)
                    if (updatedCurrentTileSet?.id == action.tileSetId) {
                        updatedCurrentTileSet = updatedTileSet
                    }
                }
                is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions -> {
                    return@update currentState.copy(
                        newTileSetAssumedWidth = action.newDefaultWidth,
                        newTileSetAssumedHeight = action.newDefaultHeight
                    )
                }
                is PropertyUpdateAction.UpdateDefaultNewLayerGridDimensions -> {
                    val updatedMapWithDefaults = updatedMap.copy(
                        defaultNewLayerGridWidth = action.newDefaultGridWidth,
                        defaultNewLayerGridHeight = action.newDefaultGridHeight
                    )
                    return@update currentState.copy(tileMap = updatedMapWithDefaults)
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
                        updatedSelection = EditorSelection.LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = EditorSelection.MapSelected(updatedMap)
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
                        updatedSelection = EditorSelection.LayerSelected(LayerProperties(name = updatedLayer.name, isVisible = updatedLayer.isVisible, layerId = updatedLayer.id))
                    } else {
                        updatedSelection = EditorSelection.MapSelected(updatedMap)
                        updatedActiveHierarchyItemId = "map_root"
                    }
                }
                is PropertyUpdateAction.UpdateTileSetDimensions -> {
                    val tileSet = currentMap.findTileSet(action.tileSetId) ?: return@update currentState

                    val newTileSize = IntSize(width = action.newTileWidth, height = action.newTileHeight)

                    val newColumns = if (tileSet.sourceImage != null && action.newTileWidth > 0) {
                        tileSet.sourceImage.width / action.newTileWidth
                    } else {
                        tileSet.columns
                    }
                    val newRows = if (tileSet.sourceImage != null && action.newTileHeight > 0) {
                        tileSet.sourceImage.height / action.newTileHeight
                    } else {
                        tileSet.rows
                    }

                    val updatedTileSetMeta = tileSet.copy(
                        tileSize = newTileSize,
                        tileShape = action.newShape,
                        columns = newColumns,
                        rows = newRows
                    )
                    updatedMap = currentMap.withTileSet(updatedTileSetMeta)
                    updatedSelection = EditorSelection.TileSetSelected(updatedTileSetMeta)
                    // --- MODIFICATION START ---
                    if (updatedCurrentTileSet?.id == action.tileSetId) {
                        updatedCurrentTileSet = updatedTileSetMeta
                    }
                    // --- MODIFICATION END ---
                }
            }
            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = updatedSelection,
                activeHierarchyItemId = updatedActiveHierarchyItemId,
                currentTileSet = updatedCurrentTileSet // Apply the potentially updated currentTileSet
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
                currentEditorSelection = EditorSelection.LayerSelected(LayerProperties(name = newLayer.name, isVisible = newLayer.isVisible, layerId = newLayerId)),
                activeHierarchyItemId = "layer_${newLayerId}"
            )
        }
    }

    fun deleteLayer(layerId: Int) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            currentMap.getLayerById(layerId) ?: return@update currentState

            val updatedMap = currentMap.withoutLayer(layerId)
            var newSelection: EditorSelection = EditorSelection.MapSelected(updatedMap)
            var newActiveHierarchyItemId: String? = "map_root"

            val newlyActiveLayer = updatedMap.getActiveLayer()
            if (newlyActiveLayer != null) {
                newSelection = EditorSelection.LayerSelected(LayerProperties(name = newlyActiveLayer.name, isVisible = newlyActiveLayer.isVisible, layerId = newlyActiveLayer.id))
                newActiveHierarchyItemId = "layer_${newlyActiveLayer.id}"
            }

            currentState.copy(
                tileMap = updatedMap,
                currentEditorSelection = newSelection,
                activeHierarchyItemId = newActiveHierarchyItemId,
                paletteError = null
            )
        }
    }

    fun loadImageForNewTileSet(imageBitmap: ImageBitmap, name: String) {
        _uiState.update { currentState ->
            val currentMap = currentState.tileMap ?: return@update currentState
            val tileSetId = currentMap.nextTileSetIdCounter
            val newTileSet = TileSet(
                id = tileSetId,
                name = name.ifBlank { "TileSet $tileSetId" },
                tileSize = IntSize(currentState.newTileSetAssumedWidth, currentState.newTileSetAssumedHeight),
                tiles = emptyMap(),
                sourceImage = imageBitmap,
                tileShape = TileShape.SQUARE,
                columns = imageBitmap.width / currentState.newTileSetAssumedWidth,
                rows = imageBitmap.height / currentState.newTileSetAssumedHeight
            )
            val updatedMap = currentMap.withTileSet(newTileSet)
            currentState.copy(
                tileMap = updatedMap,
                currentTileSet = newTileSet,
                currentEditorSelection = EditorSelection.TileSetSelected(newTileSet),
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
                currentBrushId = newBrushId,
                currentEditorSelection = EditorSelection.TileSetSelected(tileSet),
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

    fun selectHierarchyItem(itemId: String, itemType: HierarchyItemType) {
        _uiState.update { currentState ->
            var newSelection = currentState.currentEditorSelection
            val currentMap = currentState.tileMap ?: return@update currentState
            var finalActiveHierarchyItemId = itemId

            when (itemType) {
                HierarchyItemType.MAP -> {
                    newSelection = EditorSelection.MapSelected(currentMap)
                    finalActiveHierarchyItemId = "map_root"
                }
                HierarchyItemType.LAYER -> {
                    val layerId = itemId.removePrefix("layer_").toIntOrNull()
                    val layer = layerId?.let { currentMap.getLayerById(it) }
                    if (layer != null) {
                        newSelection = EditorSelection.LayerSelected(LayerProperties(name = layer.name, isVisible = layer.isVisible, layerId = layer.id))
                        if (currentMap.activeLayerId != layer.id) {
                            return@update currentState.copy(
                                tileMap = currentMap.withActiveLayer(layer.id),
                                activeHierarchyItemId = finalActiveHierarchyItemId,
                                currentEditorSelection = newSelection,
                                paletteError = null
                            )
                        }
                    } else {
                        newSelection = EditorSelection.MapSelected(currentMap)
                        finalActiveHierarchyItemId = "map_root"
                        return@update currentState.copy(
                            activeHierarchyItemId = finalActiveHierarchyItemId,
                            currentEditorSelection = newSelection,
                            paletteError = "Selected layer (ID: $layerId) not found."
                        )
                    }
                }
                HierarchyItemType.TERRAIN -> {
                    val layerIdString = itemId.substringAfter("layer_").substringBefore("_terrain_")
                    val layerId = layerIdString.toIntOrNull()
                    val layer = layerId?.let { currentMap.getLayerById(it) }

                    if (layer != null) {
                        newSelection = EditorSelection.LayerSelected(LayerProperties(name = layer.name, isVisible = layer.isVisible, layerId = layer.id))
                        finalActiveHierarchyItemId = "layer_${layer.id}"
                        val updatedMapWithActiveLayer = if (currentMap.activeLayerId != layer.id) {
                            currentMap.withActiveLayer(layer.id)
                        } else {
                            currentMap
                        }
                        return@update currentState.copy(
                            tileMap = updatedMapWithActiveLayer,
                            activeHierarchyItemId = finalActiveHierarchyItemId,
                            currentEditorSelection = newSelection,
                            paletteError = null
                        )
                    } else {
                        newSelection = EditorSelection.MapSelected(currentMap)
                        finalActiveHierarchyItemId = "map_root"
                        return@update currentState.copy(
                            activeHierarchyItemId = finalActiveHierarchyItemId,
                            currentEditorSelection = newSelection,
                            paletteError = "Parent layer for terrain (ID: $itemId) not found."
                        )
                    }
                }
            }
            currentState.copy(
                activeHierarchyItemId = finalActiveHierarchyItemId,
                currentEditorSelection = newSelection,
                paletteError = null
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
            val currentLayers = currentMap.layers

            val draggedItemIndex = currentLayers.indexOfFirst { it.id == draggedLayerId }

            if (draggedItemIndex == -1) {
                return@update currentState
            }

            val draggedItem = currentLayers[draggedItemIndex]
            val remainingLayers = currentLayers.toMutableList().apply { removeAt(draggedItemIndex) }

            val finalInsertionIndex: Int
            if (targetLayerId == -1) {
                finalInsertionIndex = remainingLayers.size
            } else {
                val targetItemIndexInRemaining = remainingLayers.indexOfFirst { it.id == targetLayerId }
                if (targetItemIndexInRemaining == -1) {
                    return@update currentState
                }
                finalInsertionIndex = targetItemIndexInRemaining
            }

            val newLayersProvisional = remainingLayers.toMutableList().apply { add(finalInsertionIndex, draggedItem) }

            if (newLayersProvisional.map { it.id } == currentLayers.map { it.id }) {
                return@update currentState
            }

            val newOrderedIds = newLayersProvisional.map { it.id }
            val updatedMap = currentMap.withReorderedLayers(newOrderedIds)

            currentState.copy(tileMap = updatedMap)
        }
    }


    fun addTerrainToLayer(layerId: Int) {
        _uiState.update { it.copy(paletteError = "Adding terrains not implemented yet.") }
    }

    fun deleteTerrain(layerId: Int, terrainId: Int) {
        _uiState.update { it.copy(paletteError = "Deleting terrains not implemented yet.") }
    }

    fun requestMapContextMenu(itemId: String) {
        // Placeholder for future logic
    }

    fun requestLayerContextMenu(itemId: String, layerId: Int) {
        // Placeholder for future logic
    }

    fun requestTerrainContextMenu(itemId: String, layerId: Int, terrainId: Int) {
        // Placeholder for future logic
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
}
