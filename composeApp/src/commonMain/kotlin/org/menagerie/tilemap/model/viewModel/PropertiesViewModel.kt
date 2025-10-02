package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction // Assuming this is accessible or will be moved
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.LayerProperties
import org.menagerie.tilemap.model.EditorSelection.*
import androidx.compose.ui.unit.IntSize


// This data class might already exist in your model package.
// If not, it should be defined here or in a shared model location.
// For now, I'm including it as if it's being defined/moved here for clarity.
/*
sealed class PropertyUpdateAction {
    data class UpdateLayerName(val layerId: Int, val newName: String) : PropertyUpdateAction()
    data class UpdateLayerVisibility(val layerId: Int, val isVisible: Boolean) : PropertyUpdateAction()
    // ... other actions from your EditorViewModel ...
    data class UpdateTileSetName(val tileSetId: Int, val newName: String) : PropertyUpdateAction()
    data class UpdateTerrainName(val terrainId: Int, val newName: String) : PropertyUpdateAction()
    data class UpdateDefaultNewTileSetDimensions(val newDefaultWidth: Int, val newDefaultHeight: Int) : PropertyUpdateAction()
    data class UpdateDefaultNewLayerGridDimensions(val newDefaultGridWidth: Int, val newDefaultGridHeight: Int) : PropertyUpdateAction()
    data class UpdateLayerTilePixelSize(val layerId: Int, val newTileWidthPx: Int, val newTileHeightPx: Int, val intendedShape: org.menagerie.tilemap.model.TileShape) : PropertyUpdateAction()
    data class UpdateLayerGridSize(val layerId: Int, val newGridWidth: Int, val newGridHeight: Int) : PropertyUpdateAction()
    data class UpdateTileSetDimensions(val tileSetId: Int, val newTileWidth: Int, val newTileHeight: Int, val newShape: org.menagerie.tilemap.model.TileShape) : PropertyUpdateAction()
}
*/

data class PropertyUpdateResult(
    val updatedTileMap: TileMap,
    val updatedEditorSelection: EditorSelection?, // Null if no change or not applicable
    val updatedActiveHierarchyItemId: String? = null, // Null if no change or not applicable
    val updatedCurrentTileSet: TileSet? = null, // Potentially updated if TileSet properties changed
    val updatedCurrentTerrain: Terrain? = null, // Potentially updated if Terrain properties changed
    // We also need to consider if newTileSetAssumedWidth/Height are direct results or handled by EditorViewModel
    val newTileSetAssumedWidth: Int? = null, // Only non-null if this specific action changes it
    val newTileSetAssumedHeight: Int? = null // Only non-null if this specific action changes it
)

class PropertiesViewModel {

    fun handlePropertyUpdate(
        currentMap: TileMap,
        action: PropertyUpdateAction,
        currentEditorSelection: EditorSelection?, // Needed to correctly form the new selection
        currentActiveHierarchyItemId: String?, // Needed to see if it changes
        currentTileSetForState: TileSet?, // Current TileSet active in UI state
        currentTerrainForState: Terrain? // Current Terrain active in UI state
    ): PropertyUpdateResult {
        var updatedMap = currentMap
        var updatedSelection = currentEditorSelection
        var updatedActiveItemId = currentActiveHierarchyItemId
        var updatedCurrentTs = currentTileSetForState
        var updatedCurrentTr = currentTerrainForState
        var newAssumedWidth: Int? = null
        var newAssumedHeight: Int? = null

        when (action) {
            is PropertyUpdateAction.UpdateLayerName -> {
                updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newName = action.newName)
                val updatedLayer = updatedMap.getLayerById(action.layerId)
                if (updatedLayer != null) {
                    updatedSelection = LayerSelected(
                        LayerProperties(
                            name = updatedLayer.name,
                            isVisible = updatedLayer.isVisible,
                            layerId = updatedLayer.id
                        )
                    )
                    // activeItemId would typically remain on this layer if it was selected
                } else {
                    updatedSelection = MapSelected(updatedMap)
                    updatedActiveItemId = "map_root"
                }
            }
            is PropertyUpdateAction.UpdateLayerVisibility -> {
                updatedMap = currentMap.withUpdatedLayerProperties(action.layerId, newIsVisible = action.isVisible)
                val updatedLayer = updatedMap.getLayerById(action.layerId)
                if (updatedLayer != null) {
                    updatedSelection = LayerSelected(
                        LayerProperties(
                            name = updatedLayer.name,
                            isVisible = updatedLayer.isVisible,
                            layerId = updatedLayer.id
                        )
                    )
                } else {
                    updatedSelection = MapSelected(updatedMap)
                    updatedActiveItemId = "map_root"
                }
            }
            is PropertyUpdateAction.UpdateTileSetName -> {
                val tileSet = currentMap.findTileSet(action.tileSetId)
                if (tileSet != null) {
                    val updatedTileSet = tileSet.copy(name = action.newName)
                    updatedMap = currentMap.withTileSet(updatedTileSet)
                    updatedSelection = TileSetSelected(updatedTileSet)
                    if (updatedCurrentTs?.id == action.tileSetId) {
                        updatedCurrentTs = updatedTileSet
                    }
                }
                // If tileSet is null, we return current state as per existing logic.
            }
            is PropertyUpdateAction.UpdateTerrainName -> {
                val terrain = currentMap.terrains[action.terrainId]
                if (terrain != null) {
                    val updatedTerrain = terrain.copy(name = action.newName)
                    updatedMap = currentMap.withTerrain(updatedTerrain)
                    // Selection doesn't typically change just for a name update,
                    // but the active terrain instance might need an update if it was selected.
                    if (updatedCurrentTr?.id == action.terrainId) {
                        updatedCurrentTr = updatedTerrain
                    }
                    // If currentEditorSelection was this terrain, it should also be updated
                    if (currentEditorSelection is TerrainSelected && currentEditorSelection.terrainId == action.terrainId) {
                         updatedSelection = currentEditorSelection
                    }
                }
            }
            is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions -> {
                // This action doesn't change the map, but rather a preference.
                // It seems more like a direct state update in EditorViewModel
                // or a different kind of result from PropertiesViewModel.
                // For now, let's have it return these values.
                newAssumedWidth = action.newDefaultWidth
                newAssumedHeight = action.newDefaultHeight
            }
            is PropertyUpdateAction.UpdateDefaultNewLayerGridDimensions -> {
                updatedMap = updatedMap.copy(
                    defaultNewLayerGridWidth = action.newDefaultGridWidth,
                    defaultNewLayerGridHeight = action.newDefaultGridHeight
                )
                // currentEditorSelection typically wouldn't change for this if it was MapSelected
                if (currentEditorSelection is MapSelected) {
                    updatedSelection = MapSelected(updatedMap)
                }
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
                    updatedSelection = LayerSelected(
                        LayerProperties(
                            name = updatedLayer.name,
                            isVisible = updatedLayer.isVisible,
                            layerId = updatedLayer.id
                        )
                    )
                } else {
                    updatedSelection = MapSelected(updatedMap)
                    updatedActiveItemId = "map_root"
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
                    updatedSelection = LayerSelected(
                        LayerProperties(
                            name = updatedLayer.name,
                            isVisible = updatedLayer.isVisible,
                            layerId = updatedLayer.id
                        )
                    )
                } else {
                    updatedSelection = MapSelected(updatedMap)
                    updatedActiveItemId = "map_root"
                }
            }

            is PropertyUpdateAction.UpdateLayerOffset -> {
                updatedMap = currentMap.withUpdatedLayerProperties(
                    layerId = action.layerId,
                    newOffsetX = action.newOffsetX,
                    newOffsetY = action.newOffsetY
                )
                val updatedLayer = updatedMap.getLayerById(action.layerId)
                if (updatedLayer != null) {
                    // The selection remains on the layer. We'll update the selection object
                    // to ensure consistency, even though LayerProperties doesn't hold offset data.
                    updatedSelection = LayerSelected(
                        LayerProperties(
                            name = updatedLayer.name,
                            isVisible = updatedLayer.isVisible,
                            layerId = updatedLayer.id
                        )
                    )
                } else {
                    // Fallback if the layer somehow disappears
                    updatedSelection = MapSelected(updatedMap)
                    updatedActiveItemId = "map_root"
                }
            }

            is PropertyUpdateAction.UpdateTileSetDimensions -> {
                val tileSet = currentMap.findTileSet(action.tileSetId)
                if (tileSet != null) {
                    val newTileSize = IntSize(width = action.newTileWidth, height = action.newTileHeight)
                    val newColumns = if (tileSet.sourceImage != null && action.newTileWidth > 0) {
                        tileSet.sourceImage.width / action.newTileWidth
                    } else tileSet.columns
                    val newRows = if (tileSet.sourceImage != null && action.newTileHeight > 0) {
                        tileSet.sourceImage.height / action.newTileHeight
                    } else tileSet.rows

                    val updatedTileSetMeta = tileSet.copy(
                        tileSize = Pair(newTileSize.width, newTileSize.height),
                        tileShape = action.newShape,
                        columns = newColumns,
                        rows = newRows
                    )
                    updatedMap = currentMap.withTileSet(updatedTileSetMeta)
                    updatedSelection = TileSetSelected(updatedTileSetMeta)
                    if (updatedCurrentTs?.id == action.tileSetId) {
                        updatedCurrentTs = updatedTileSetMeta
                    }
                }
            }

            else -> {/* NO-OP*/}
        }

        return PropertyUpdateResult(
            updatedTileMap = updatedMap,
            updatedEditorSelection = updatedSelection,
            updatedActiveHierarchyItemId = updatedActiveItemId,
            updatedCurrentTileSet = updatedCurrentTs,
            updatedCurrentTerrain = updatedCurrentTr,
            newTileSetAssumedWidth = newAssumedWidth,
            newTileSetAssumedHeight = newAssumedHeight
        )
    }
}
