package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TerrainTile // Assuming TerrainTile is in .model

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
            return NewTerrainResult(currentMap, Terrain(-1, "", -1, emptyMap()), "Layer (ID: $layerId) not found.")
        }

        val baseTileSet = currentMap.tileSets[baseTileSetId]
        if (baseTileSet == null) {
            return NewTerrainResult(currentMap, Terrain(-1, "", -1, emptyMap()), "Base TileSet (ID: $baseTileSetId) not found.")
        }

        val newTerrainId = currentMap.nextTerrainIdCounter

        // Initialize terrain tiles based on the base tileset
        val terrainTiles = baseTileSet.tiles.map { (localId, _) ->
            TerrainTile(
                localId = localId,
                isActive = false, // Default to inactive
                autotileRules = AutotileRules.NON_CORE_TILE // Default rules
            )
        }.associateBy { it.localId }

        val newTerrain = Terrain(
            id = newTerrainId,
            name = terrainName.ifBlank { "Terrain $newTerrainId" },
            baseTileSetId = baseTileSetId,
            terrainTiles = terrainTiles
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
            val dummyTerrain = currentMap.terrains[terrainToCopyId] ?: Terrain(-1, "Error", -1, emptyMap())
            return NewTerrainResult(currentMap, dummyTerrain, "Target Layer (ID: $targetLayerId) not found.")
        }

        val terrainToCopy = currentMap.terrains[terrainToCopyId]
        if (terrainToCopy == null) {
            return NewTerrainResult(currentMap, Terrain(-1, "Error", -1, emptyMap()), "Terrain to copy (ID: $terrainToCopyId) not found.")
        }

        val newTerrainId = currentMap.nextTerrainIdCounter
        val newCopiedTerrain = terrainToCopy.copy(
            id = newTerrainId,
            name = "${terrainToCopy.name} (Copy)"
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
     * @return The updated [Terrain] object. Returns the original object if the tile is not found.
     */
    fun updateTerrainTileAutotile(
        terrainToUpdate: Terrain,
        localTileId: Int,
        newAutotileRules: AutotileRules
    ): Terrain {
        val tileToUpdate = terrainToUpdate.terrainTiles[localTileId]
            ?: return terrainToUpdate // Tile not found in this terrain, return original

        val updatedTile = tileToUpdate.copy(autotileRules = newAutotileRules)
        val updatedTerrainTiles = terrainToUpdate.terrainTiles + (localTileId to updatedTile)
        return terrainToUpdate.copy(terrainTiles = updatedTerrainTiles)
    }

    /**
     * Toggles the active state of a specific tile within a terrain.
     *
     * @param terrainToUpdate The Terrain object to modify.
     * @param localTileId The local ID of the tile within the terrain's base tileset.
     * @return The updated [Terrain] object. Returns the original object if the tile is not found.
     */
    fun toggleTerrainTileActive(
        terrainToUpdate: Terrain,
        localTileId: Int
    ): Terrain {
        val tileToUpdate = terrainToUpdate.terrainTiles[localTileId]
            ?: return terrainToUpdate // Tile not found, return original

        val updatedTile = tileToUpdate.copy(isActive = !tileToUpdate.isActive)
        val updatedTerrainTiles = terrainToUpdate.terrainTiles + (localTileId to updatedTile)
        return terrainToUpdate.copy(terrainTiles = updatedTerrainTiles)
    }
}

