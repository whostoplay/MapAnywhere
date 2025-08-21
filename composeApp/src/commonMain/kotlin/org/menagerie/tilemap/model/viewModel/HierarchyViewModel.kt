package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.LayerProperties
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.view.HierarchyItemType

// --- Result Data Classes for HierarchyViewModel ---

/**
 * Result of a hierarchy item selection.
 *
 * @param newActiveHierarchyItemId The ID of the item that is now active in the hierarchy.
 * @param newEditorSelection The new general editor selection state (e.g., MapSelected, LayerSelected).
 * @param updatedTileMap An optional updated TileMap, if the selection caused a change (e.g., setting active layer).
 * @param selectedTileSetForPalette If a TileSet was selected, this holds the TileSet.
 *                                  TileMapEditorViewModel will use this to inform PaletteViewModel.
 * @param newCurrentTerrainIfSelected If a Terrain was selected, this holds the Terrain object.
 * @param error An optional error message if the selection process encountered an issue.
 */
data class HierarchySelectionResult(
    val newActiveHierarchyItemId: String,
    val newEditorSelection: EditorSelection?,
    val updatedTileMap: TileMap? = null,
    val selectedTileSetForPalette: TileSet? = null,
    val newCurrentTerrainIfSelected: Terrain? = null,
    val error: String? = null
)

/**
 * Result of a map update operation originating from the hierarchy (e.g., reordering layers).
 */
data class HierarchyUpdatedMapResult( // Renamed for clarity from UpdatedMapResult
    val updatedMap: TileMap,
    val error: String? = null
)

class HierarchyViewModel {

    /**
     * Handles the selection of an item in the hierarchy.
     *
     * @param itemId The ID of the selected hierarchy item.
     * @param itemType The type of the selected hierarchy item.
     * @param currentMap The current state of the TileMap.
     * @return [HierarchySelectionResult] detailing the outcome of the selection.
     */
    fun handleItemSelection(
        itemId: String,
        itemType: HierarchyItemType,
        currentMap: TileMap
    ): HierarchySelectionResult {
        var newEditorSelection: EditorSelection? = null
        var updatedTileMap: TileMap? = currentMap // By default, map isn't changed unless active layer is set
        var selectedTileSetForPaletteResult: TileSet? = null
        var newCurrentTerrainIfSelectedResult: Terrain? = null
        var finalActiveHierarchyItemId = itemId
        var errorMsg: String? = null

        when (itemType) {
            HierarchyItemType.MAP -> {
                newEditorSelection = EditorSelection.MapSelected(currentMap)
            }
            HierarchyItemType.LAYER -> {
                val layerId = itemId.removePrefix("layer_").toIntOrNull()
                val layer = layerId?.let { currentMap.getLayerById(it) }
                if (layer != null) {
                    newEditorSelection = EditorSelection.LayerSelected(
                        LayerProperties(
                            name = layer.name,
                            isVisible = layer.isVisible,
                            layerId = layer.id
                        )
                    )
                    if (currentMap.activeLayerId != layer.id) {
                        updatedTileMap = currentMap.withActiveLayer(layer.id)
                    }
                } else {
                    newEditorSelection = EditorSelection.MapSelected(currentMap)
                    finalActiveHierarchyItemId = "map_root"
                    errorMsg = "Layer (ID from $itemId) not found."
                }
            }
            HierarchyItemType.TILESET -> {
                val tilesetId = itemId.removePrefix("tileset_").toIntOrNull()
                val tileset = tilesetId?.let { currentMap.tileSets[it] }
                if (tileset != null) {
                    newEditorSelection = EditorSelection.TileSetSelected(tileset)
                    selectedTileSetForPaletteResult = tileset
                } else {
                    newEditorSelection = EditorSelection.MapSelected(currentMap)
                    finalActiveHierarchyItemId = "map_root"
                    errorMsg = "Tileset (ID from $itemId) not found."
                }
            }
            HierarchyItemType.TERRAIN -> {
                val ids = itemId.removePrefix("layer_").split("_terrain_")
                val layerId = ids.getOrNull(0)?.toIntOrNull()
                val terrainId = ids.getOrNull(1)?.toIntOrNull()
                val resolvedLayer = layerId?.let { currentMap.getLayerById(it) }
                val resolvedTerrain = terrainId?.let { currentMap.terrains[it] }

                if (resolvedTerrain != null && resolvedLayer != null && resolvedLayer.terrainIds.contains(resolvedTerrain.id)) {
                    newEditorSelection = EditorSelection.TerrainSelected(resolvedTerrain.id, resolvedLayer.id)
                    newCurrentTerrainIfSelectedResult = resolvedTerrain
                    if (currentMap.activeLayerId != resolvedLayer.id) {
                        updatedTileMap = currentMap.withActiveLayer(resolvedLayer.id)
                    }
                } else {
                    errorMsg = "Terrain or parent layer for $itemId not found or inconsistent."
                    newEditorSelection = resolvedLayer?.let { EditorSelection.LayerSelected(LayerProperties(it.name, it.isVisible, it.id)) }
                        ?: EditorSelection.MapSelected(currentMap)
                    finalActiveHierarchyItemId = resolvedLayer?.let { "layer_${it.id}" } ?: "map_root"
                }
            }
        }

        return HierarchySelectionResult(
            newActiveHierarchyItemId = finalActiveHierarchyItemId,
            newEditorSelection = newEditorSelection,
            updatedTileMap = if (updatedTileMap !== currentMap) updatedTileMap else null, // Only return map if it changed
            selectedTileSetForPalette = selectedTileSetForPaletteResult,
            newCurrentTerrainIfSelected = newCurrentTerrainIfSelectedResult,
            error = errorMsg
        )
    }

    /**
     * Handles reordering of layers in the TileMap.
     *
     * @param currentMap The current state of the TileMap.
     * @param draggedLayerId The ID of the layer being dragged.
     * @param targetLayerId The ID of the layer onto which the dragged layer is dropped.
     *                      -1 might indicate dropping at the end.
     * @return [HierarchyUpdatedMapResult] containing the map with reordered layers.
     */
    fun handleReorderLayer(
        currentMap: TileMap,
        draggedLayerId: Int,
        targetLayerId: Int
    ): HierarchyUpdatedMapResult {
        val currentLayers = currentMap.layers.map { it.id }
        if (!currentLayers.contains(draggedLayerId) || (!currentLayers.contains(targetLayerId) && targetLayerId != -1)) {
            return HierarchyUpdatedMapResult(currentMap, "Invalid layer ID(s) for reorder.")
        }

        val mutableLayerIds = currentLayers.toMutableList()
        val itemToMove = draggedLayerId
        val initialIndex = mutableLayerIds.indexOf(itemToMove)
        mutableLayerIds.remove(itemToMove)

        val targetIndex = if (targetLayerId == -1) mutableLayerIds.size else mutableLayerIds.indexOf(targetLayerId)

        if (targetIndex == -1 && targetLayerId != -1) {
             // Should not happen if initial checks are fine, but as a safeguard
            return HierarchyUpdatedMapResult(currentMap, "Target layer not found for reorder.")
        }
        
        // No change if dropped on itself or in the same position
        if (targetLayerId == draggedLayerId || (targetLayerId != -1 && targetIndex == initialIndex) || (targetLayerId == -1 && initialIndex == mutableLayerIds.size)) {
             // If dropped at end and it was already at the end (after removal, its old pos was size-1)
            if (targetLayerId == -1 && initialIndex == mutableLayerIds.size) { // it was last, and dropped at end
                 return HierarchyUpdatedMapResult(currentMap, null) // No actual change
            }
        }


        if (targetLayerId == -1) { // Drop at the end
            mutableLayerIds.add(itemToMove)
        } else { // Drop before the target
            mutableLayerIds.add(targetIndex, itemToMove)
        }

        if (mutableLayerIds == currentLayers) {
            return HierarchyUpdatedMapResult(currentMap, null) // No change in order
        }

        val updatedMap = currentMap.withReorderedLayers(mutableLayerIds)
        return HierarchyUpdatedMapResult(updatedMap, null)
    }

    /**
     * Toggles the expansion state of a hierarchy item.
     *
     * @param currentExpandedIds The current set of expanded item IDs.
     * @param itemIdToToggle The ID of the item whose expansion state is to be toggled.
     * @return The new set of expanded item IDs.
     */
    fun handleToggleExpansion(
        currentExpandedIds: Set<String>,
        itemIdToToggle: String
    ): Set<String> {
        val newExpandedIds = currentExpandedIds.toMutableSet()
        if (newExpandedIds.contains(itemIdToToggle)) {
            newExpandedIds.remove(itemIdToToggle)
        } else {
            newExpandedIds.add(itemIdToToggle)
        }
        return newExpandedIds
    }
}
