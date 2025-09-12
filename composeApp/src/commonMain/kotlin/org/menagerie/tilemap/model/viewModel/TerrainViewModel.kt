package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.AutotileRulePreset
import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TerrainTile // Assuming TerrainTile is in .model
import org.menagerie.tilemap.model.TileSet // Required for applyPresetToTerrain
import org.menagerie.tilemap.model.toggleRule // Added for handleToggleAutotileRule

// --- Result Data Classes ---

/**
 * Result of an operation that creates a new terrain and updates the map.
 * @param updatedMap The modified TileMap.
 * @param newTerrain The newly created or copied Terrain object.
 * @param error An optional error message if the operation failed.
 */
data class NewTerrainResult(
    val updatedMap: TileMap,
    val newTerrain: Terrain,
    val error: String? = null // Optional: for cases where map might be partially updated before error
)

/**
 * Result of an operation that updates the map, possibly without a specific terrain focus.
 * @param updatedMap The modified TileMap.
 * @param error An optional error message if the operation failed.
 */
data class UpdatedMapResult(
    val updatedMap: TileMap,
    val error: String? = null
)

class TerrainViewModel {

    /**
     * Handles the creation of a new terrain and adds it to a specified layer.
     *
     * @param currentMap The current state of the TileMap.
     * @param layerId The ID of the layer to add the new terrain to.
     * @param baseTileSetId The ID of the TileSet to use as the base for the new terrain.
     * @param terrainName The desired name for the new terrain.
     * @return [NewTerrainResult] containing the updated map and the new terrain.
     *         The `error` field in the result will be populated if issues occur (e.g., layer or tileset not found).
     */
    fun handleNewTerrainRequest(
        currentMap: TileMap,
        layerId: Int,
        baseTileSetId: Int,
        terrainName: String
    ): NewTerrainResult {
        val layer = currentMap.getLayerById(layerId)
        if (layer == null) {
            return NewTerrainResult(currentMap, Terrain(-1, "", -1, emptyMap(), AutotileRulePreset.MATCH_BOTH), "Layer (ID: $layerId) not found.")
        }

        val baseTileSet = currentMap.tileSets[baseTileSetId]
        if (baseTileSet == null) {
            return NewTerrainResult(currentMap, Terrain(-1, "", -1, emptyMap(), AutotileRulePreset.MATCH_BOTH), "Base TileSet (ID: $baseTileSetId) not found.")
        }

        val newTerrainId = currentMap.nextTerrainIdCounter

        // Initialize terrain tiles based on the base tileset
        // ALL tiles from the base tileset are initially added to the terrain's definition,
        // but marked as inactive. The user then activates the ones they want.
        val terrainTiles = baseTileSet.tiles.map { (localId, _) ->
            TerrainTile(
                localId = localId,
                isActive = false, // Default all to inactive
            )
        }.associateBy { it.localId }

        val newTerrain = Terrain(
            id = newTerrainId,
            name = terrainName.ifBlank { "Terrain $newTerrainId" },
            baseTileSetId = baseTileSetId,
            terrainTiles = terrainTiles,
            autoTileStrategy = AutotileRulePreset.MATCH_BOTH // Default strategy
        )

        val updatedMap = currentMap.withTerrainAddedToLayer(layerId, newTerrain)

        return NewTerrainResult(
            updatedMap = updatedMap,
            newTerrain = newTerrain, // Return the successfully created terrain
            error = null
        )
    }

    /**
     * Handles the deletion of a terrain from the map.
     *
     * @param currentMap The current state of the TileMap.
     * @param terrainId The ID of the terrain to delete.
     * @return [UpdatedMapResult] containing the updated map.
     *         The `error` field will be set if the terrainId is not found.
     */
    fun handleDeleteTerrainRequest(
        currentMap: TileMap,
        terrainId: Int
    ): UpdatedMapResult {
        if (!currentMap.terrains.containsKey(terrainId)) {
            return UpdatedMapResult(currentMap, "Terrain (ID: $terrainId) not found.")
        }

        // The TileMap.withoutTerrain method should handle removing the terrain globally
        // and from any layers that reference it.
        val updatedMap = currentMap.withoutTerrain(terrainId)

        return UpdatedMapResult(updatedMap, null)
    }

    /**
     * Handles copying an existing terrain to a specified layer, creating a new terrain instance.
     *
     * @param currentMap The current state of the TileMap.
     * @param targetLayerId The ID of the layer to add the copied terrain to.
     * @param terrainToCopyId The ID of the terrain to copy.
     * @return [NewTerrainResult] containing the updated map and the newly copied terrain.
     *         The `error` field will be set on failure (e.g., layer or terrain not found).
     */
    fun handleCopyTerrainRequest(
        currentMap: TileMap,
        targetLayerId: Int,
        terrainToCopyId: Int
    ): NewTerrainResult {
        val targetLayer = currentMap.getLayerById(targetLayerId)
        if (targetLayer == null) {
            val dummyTerrain = currentMap.terrains[terrainToCopyId] ?: Terrain(-1, "Error", -1, emptyMap(), AutotileRulePreset.MATCH_BOTH)
            return NewTerrainResult(currentMap, dummyTerrain, "Target Layer (ID: $targetLayerId) not found.")
        }

        val terrainToCopy = currentMap.terrains[terrainToCopyId]
        if (terrainToCopy == null) {
            return NewTerrainResult(currentMap, Terrain(-1, "Error", -1, emptyMap(), AutotileRulePreset.MATCH_BOTH), "Terrain to copy (ID: $terrainToCopyId) not found.")
        }

        val newTerrainId = currentMap.nextTerrainIdCounter
        // When copying, ensure the autotileStrategy is also copied.
        val newCopiedTerrain = terrainToCopy.copy(
            id = newTerrainId,
            name = "${terrainToCopy.name} (Copy)"
            // autotileStrategy is implicitly copied by terrainToCopy.copy()
        )

        val updatedMap = currentMap.withTerrainAddedToLayer(targetLayerId, newCopiedTerrain)

        return NewTerrainResult(
            updatedMap = updatedMap,
            newTerrain = newCopiedTerrain,
            error = null
        )
    }

    /**
     * Updates the autotile rules for a specific tile within a terrain.
     *
     * @param terrainToUpdate The Terrain object to modify.
     * @param localTileId The local ID of the tile within the terrain's base tileset.
     * @param newAutotileRules The new autotile rules to apply.
     * @return The updated [Terrain] object. Returns the original object if the tile is not found or rules are identical.
     */
    fun updateTerrainTileAutotile(
        terrainToUpdate: Terrain,
        localTileId: Int,
        newAutotileRules: AutotileRules
    ): Terrain {
        val tileToUpdate = terrainToUpdate.terrainTiles[localTileId]
            ?: return terrainToUpdate // Tile not found in this terrain, return original

        if (tileToUpdate.autotileRules == newAutotileRules) {
            return terrainToUpdate // Rules are identical, no change needed
        }

        val updatedTile = tileToUpdate.copy(autotileRules = newAutotileRules)
        val updatedTerrainTiles = terrainToUpdate.terrainTiles + (localTileId to updatedTile)
        return terrainToUpdate.copy(terrainTiles = updatedTerrainTiles)
    }

    /**
     * Toggles the active state of a specific tile within a terrain.
     * If the tile is not part of the terrain's definition, it's added as active.
     *
     * @param terrainToUpdate The Terrain object to modify.
     * @param localTileId The local ID of the tile within the terrain's base tileset.
     * @return The updated [Terrain] object.
     */
    fun toggleTerrainTileActive(
        terrainToUpdate: Terrain,
        localTileId: Int
    ): Terrain {
        val existingTerrainTile = terrainToUpdate.terrainTiles[localTileId]

        if (existingTerrainTile != null) {
            // Tile exists, toggle its active state
            val updatedTile = existingTerrainTile.copy(isActive = !existingTerrainTile.isActive)
            // The following check is defensive; if isActive is a boolean, !isActive will always be different.
            // if (updatedTile.isActive == existingTerrainTile.isActive) { 
            //     return terrainToUpdate
            // }
            val updatedTerrainTiles = terrainToUpdate.terrainTiles + (localTileId to updatedTile)
            return terrainToUpdate.copy(terrainTiles = updatedTerrainTiles)
        } else {
            // Tile does not exist in the terrain's definition.
            // This means the localTileId from TerrainEditorPanel does not correspond to a tile
            // that was part of the baseTileSet.tiles when this terrain was initialized.
            // We should not add a new TerrainTile here; only existing, defined tiles can be toggled.
            return terrainToUpdate // Return original terrain, no change
        }
    }

    /**
     * Updates the autotile strategy for a given terrain.
     *
     * @param terrainToUpdate The Terrain object to modify.
     * @param preset The new AutotileRulePreset to apply to the terrain.
     * @return A new [Terrain] instance with the updated autotileStrategy. Returns the original if the preset is unchanged.
     */
    fun applyPresetToTerrain(
        terrainToUpdate: Terrain,
        preset: AutotileRulePreset,
    ): Terrain {
        // Check if the strategy is actually changing
        if (terrainToUpdate.autoTileStrategy == preset) {
            return terrainToUpdate // No change, return the original object
        }

        // Return a new Terrain instance with the updated autotileStrategy
        return terrainToUpdate.copy(autoTileStrategy = preset)
    }

    /**
     * Handles changing the base TileSet for an existing Terrain.
     * This will re-initialize the terrain's tiles based on the new TileSet,
     * marking all new tiles as inactive by default.
     *
     * @param currentMap The current TileMap.
     * @param terrainId The ID of the Terrain to update.
     * @param newBaseTileSetId The ID of the new base TileSet.
     * @return A [NewTerrainResult] containing the updated map and the modified terrain.
     *         Error will be set if the terrain or new TileSet is not found.
     */
    fun handleChangeTerrainBaseTileSet(
        currentMap: TileMap,
        terrainId: Int,
        newBaseTileSetId: Int
    ): NewTerrainResult {
        val terrainToUpdate = currentMap.terrains[terrainId]
        if (terrainToUpdate == null) {
            // Create a dummy terrain for the error case, ensuring autotileStrategy is present
            val dummyErrorTerrain = Terrain(-1, "Error", -1, emptyMap(), AutotileRulePreset.MATCH_BOTH)
            return NewTerrainResult(currentMap, dummyErrorTerrain, "Terrain (ID: $terrainId) not found.")
        }

        val newBaseTileSet = currentMap.tileSets[newBaseTileSetId]
        if (newBaseTileSet == null) {
            // Return original terrainToUpdate in error case, as it's the one that failed to update
            return NewTerrainResult(currentMap, terrainToUpdate, "New base TileSet (ID: $newBaseTileSetId) not found.")
        }

        // Option B: Re-initialize terrainTiles based on the new baseTileSet.
        // All tiles from the new base tileset are added to the terrain's definition,
        // marked as inactive by default. The user then activates the ones they want.
        val newTerrainTiles = newBaseTileSet.tiles.map { (localId, _) ->
            TerrainTile(
                localId = localId,
                isActive = false, // Default all to inactive
            )
        }.associateBy { it.localId }

        val updatedTerrain = terrainToUpdate.copy(
            baseTileSetId = newBaseTileSetId,
            terrainTiles = newTerrainTiles
            // name and autotileStrategy remain unchanged unless explicitly handled
        )

        // Replace the old terrain with the updated one in the map's terrain collection
        val updatedTerrainsMap = currentMap.terrains - terrainId + (updatedTerrain.id to updatedTerrain)

        // The TileMap's activeLayerId and layers might not need direct changes here,
        // as layers store terrain IDs, not the terrain objects themselves.
        // However, if the TileMap has a direct reference to the currentTerrain that needs updating,
        // that would be handled by the EditorViewModel when it consumes this result.
        val finalUpdatedMap = currentMap.copy(
            terrains = updatedTerrainsMap,
            nextTerrainIdCounter = currentMap.nextTerrainIdCounter // Ensure counter isn't accidentally reset
        )

        return NewTerrainResult(
            updatedMap = finalUpdatedMap,
            newTerrain = updatedTerrain,
            error = null
        )
    }

    /**
     * Toggles a specific autotile rule for a given tile within a terrain.
     *
     * @param terrainToUpdate The terrain to modify.
     * @param localTileId The local ID of the tile within the terrain's base TileSet.
     * @param ruleX The x-coordinate (0-2) of the rule in the 3x3 grid.
     * @param ruleY The y-coordinate (0-2) of the rule in the 3x3 grid.
     * @return The updated [Terrain] object. Returns the original if the tile is not found or the rule was not changed.
     */
    fun handleToggleAutotileRule(
        terrainToUpdate: Terrain,
        localTileId: Int,
        ruleX: Int,
        ruleY: Int
    ): Terrain {
        val tileToUpdate = terrainToUpdate.terrainTiles[localTileId]
            ?: return terrainToUpdate // Tile not found

        val currentRules = tileToUpdate.autotileRules
        // Uses the toggleRule extension function from MapData.kt (org.menagerie.tilemap.model.toggleRule)
        val newRules = currentRules.toggleRule(ruleX, ruleY)

        if (newRules == currentRules) {
            return terrainToUpdate // No change
        }

        val updatedTile = tileToUpdate.copy(autotileRules = newRules)
        val updatedTerrainTiles = terrainToUpdate.terrainTiles + (localTileId to updatedTile)
        return terrainToUpdate.copy(terrainTiles = updatedTerrainTiles)
    }
}
