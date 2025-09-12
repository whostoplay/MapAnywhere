package org.menagerie.tilemap.model.viewModel

import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.AutotileRulePreset
import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TerrainTile
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.TileShape
import org.menagerie.tilemap.model.composeGlobalTileId
import org.menagerie.tilemap.model.extractTileSetId
import org.menagerie.tilemap.view.toolbarViews.EditorTool

// Result data class for canvas actions that modify the map
data class CanvasMapUpdateResult(
    val updatedTileMap: TileMap?, // Null if no change occurred or an error
    val error: String? = null,
    // Potentially, if eyedropper selects a tile, we might return info to update brush/tileset
    val newBrushIdForEyedropper: Int? = null,
    val newTileSetForEyedropper: TileSet? = null
)


class CanvasViewModel {

    fun onCanvasReady(canvasActualSize: IntSize, currentMap: TileMap?): TileMap? {
        // Logic for when the canvas is ready (e.g., initial map setup if needed)
        // For now, this can remain simple or be expanded based on TileMapEditorViewModel needs
        return currentMap
    }

    private fun findBestAutotileGlobalId(
        targetX: Int,
        targetY: Int,
        layer: MapLayer,
        terrain: Terrain,
        currentMap: TileMap
    ): Int? {
        // Helper to check neighbors relative to (targetX, targetY) using currentMap state
        fun isNeighborPartOfTerrain(dx: Int, dy: Int): Boolean {
            val nx = targetX + dx
            val ny = targetY + dy
            if (nx < 0 || nx >= layer.layerGridWidth || ny < 0 || ny >= layer.layerGridHeight) {
                return false // Out of bounds is not part of terrain
            }
            // Use currentMap to get the layer and tile, ensuring we reflect any prior updates in this paint cycle
            val mapLayerForCheck = currentMap.getLayerById(layer.id) ?: return false // Should ideally not happen if layer is valid
            val neighborGlobalId = mapLayerForCheck.getTileId(nx, ny)

            if (neighborGlobalId == TileMap.EMPTY_TILE_ID) return false

            val neighborTileSetId = extractTileSetId(neighborGlobalId)
            return neighborTileSetId == terrain.baseTileSetId
        }

        val idealRules = AutotileRules(
            topLeft = isNeighborPartOfTerrain(-1, -1),
            top = isNeighborPartOfTerrain(0, -1),
            topRight = isNeighborPartOfTerrain(1, -1),
            left = isNeighborPartOfTerrain(-1, 0),
            center = true, // The tile being placed is always considered part of its own terrain match
            right = isNeighborPartOfTerrain(1, 0),
            bottomLeft = isNeighborPartOfTerrain(-1, 1),
            bottom = isNeighborPartOfTerrain(0, 1),
            bottomRight = isNeighborPartOfTerrain(1, 1)
        )

        var bestMatchTile: TerrainTile? = null
        var maxScore = 0
        val activeTerrainTiles = terrain.terrainTiles.values.filter { it.isActive }

        if (activeTerrainTiles.isEmpty()) {
            return null // No active tiles in terrain to choose from
        }

        for (terrainTile in activeTerrainTiles) {
            var currentScore = 0
            val rules = terrainTile.autotileRules

            // Always check center if the terrain tile cares about it (most do)
            if (rules.center == idealRules.center) currentScore++ // Center always ideal=true

            when (terrain.autoTileStrategy) {
                AutotileRulePreset.MATCH_BOTH -> {
                    if (rules.topLeft == idealRules.topLeft) currentScore++
                    if (rules.top == idealRules.top) currentScore++
                    if (rules.topRight == idealRules.topRight) currentScore++
                    if (rules.left == idealRules.left) currentScore++
                    if (rules.right == idealRules.right) currentScore++
                    if (rules.bottomLeft == idealRules.bottomLeft) currentScore++
                    if (rules.bottom == idealRules.bottom) currentScore++
                    if (rules.bottomRight == idealRules.bottomRight) currentScore++
                }
                AutotileRulePreset.MATCH_SIDES -> {
                    if (rules.top == idealRules.top) currentScore++
                    if (rules.left == idealRules.left) currentScore++
                    if (rules.right == idealRules.right) currentScore++
                    if (rules.bottom == idealRules.bottom) currentScore++
                }
                AutotileRulePreset.MATCH_CORNERS -> {
                    if (rules.topLeft == idealRules.topLeft) currentScore++
                    if (rules.topRight == idealRules.topRight) currentScore++
                    if (rules.bottomLeft == idealRules.bottomLeft) currentScore++
                    if (rules.bottomRight == idealRules.bottomRight) currentScore++
                }
                AutotileRulePreset.MATCH_NONE -> {
                    // For MATCH_NONE, if center matches, that's enough for a basic score.
                    // The selection logic below will handle picking the first one.
                    if (rules.center) currentScore = 1
                }
            }

            if (currentScore > maxScore) {
                maxScore = currentScore
                bestMatchTile = terrainTile
            } else if (currentScore == maxScore && bestMatchTile == null) {
                // If multiple tiles have score 0 initially, or for MATCH_NONE tie-breaking.
                if (terrain.autoTileStrategy == AutotileRulePreset.MATCH_NONE && rules.center) {
                    bestMatchTile = terrainTile
                    maxScore = 1 // Ensure it gets picked if no other scores are higher
                } else if (maxScore == 0 && currentScore == 0) {
                    bestMatchTile = terrainTile // Pick first for score 0 if nothing better
                }
            }
        }

        // Specific handling for MATCH_NONE if no tile was scored/selected above,
        // or to ensure it always picks *something* if active tiles exist.
        if (terrain.autoTileStrategy == AutotileRulePreset.MATCH_NONE) {
            val preferredTile = activeTerrainTiles.firstOrNull { it.autotileRules.center }
            if (preferredTile != null) {
                bestMatchTile = preferredTile
                maxScore = 1 // Ensure it's considered a match
            } else if (activeTerrainTiles.isNotEmpty()) {
                bestMatchTile = activeTerrainTiles.first() // Fallback to the very first active tile
                maxScore = 1 // Consider it a match
            }
        }


        return if (maxScore > 0 && bestMatchTile != null) {
            composeGlobalTileId(terrain.baseTileSetId, bestMatchTile!!.localId)
        } else {
            null // No suitable tile found
        }
    }


    fun paintTile(
        tileMap: TileMap,
        activeLayerIdFromMap: Int?,
        layerIdFromCanvas: Int, // For eyedropper, might be different from active layer if picking
        xInLayerGrid: Int,
        yInLayerGrid: Int,
        currentTool: EditorTool,
        currentBrushId: Int,
        isTerrainEditorFocused: Boolean,
        currentTerrain: Terrain?
    ): CanvasMapUpdateResult {

        if (currentTool != EditorTool.AUTOTILE_BRUSH && isTerrainEditorFocused && currentTerrain != null) {
            return CanvasMapUpdateResult(null, error = "Painting with tiles disabled while Terrain Editor is active.")
        }

        val activeLayer = tileMap.getLayerById(activeLayerIdFromMap ?: layerIdFromCanvas)
        if (activeLayer == null) {
            return CanvasMapUpdateResult(null, error = "Active layer not found.")
        }

        if (!activeLayer.isVisible && currentTool != EditorTool.EYEDROPPER && currentTool != EditorTool.AUTOTILE_BRUSH) {
            return CanvasMapUpdateResult(null, error = "Layer is not visible.")
        }
        if (currentTool == EditorTool.EYEDROPPER && !activeLayer.isVisible) {
            return CanvasMapUpdateResult(null, error = "Cannot pick from an invisible layer.")
        }
        // Autotiling on an invisible layer is allowed by this logic, as re-evaluation might be desired.
        // If it should be disallowed, add a check here for AUTOTILE_BRUSH.

        var updatedMapInstance = tileMap
        var newBrushForEyedrop: Int? = null
        var newTileSetForEyedrop: TileSet? = null

        when (currentTool) {
            EditorTool.AUTOTILE_BRUSH -> {
                if (currentTerrain == null) {
                    return CanvasMapUpdateResult(null, error = "Autotile brush selected, but no terrain is active.")
                }
                 if (!activeLayer.isVisible ) { // Disallow autotiling on invisible layer explicitly
                    return CanvasMapUpdateResult(null, error = "Cannot autotile on an invisible layer.")
                }

                val newGlobalId = findBestAutotileGlobalId(
                    targetX = xInLayerGrid,
                    targetY = yInLayerGrid,
                    layer = activeLayer,
                    terrain = currentTerrain,
                    currentMap = tileMap // Pass the current state of the map
                )

                if (newGlobalId != null) {
                    if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != newGlobalId) {
                        updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, newGlobalId)
                    } else {
                        // No change needed, tile is already correct
                        return CanvasMapUpdateResult(tileMap) // Return original map
                    }
                } else {
                    // No suitable tile found or maxScore is 0, do nothing to this tile specifically.
                    // If the intention is to clear the tile if no autotile matches, that's different logic.
                    // For now, "do nothing" means the existing tile remains if no autotile rule applies.
                    return CanvasMapUpdateResult(tileMap) // Return original map
                }
            }
            EditorTool.PENCIL -> {
                if (currentBrushId != TileMap.EMPTY_TILE_ID) {
                    if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != currentBrushId) {
                        updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, currentBrushId)
                    } else {
                         return CanvasMapUpdateResult(tileMap)
                    }
                } else {
                     return CanvasMapUpdateResult(tileMap) // Painting with empty tile, no change
                }
            }
            EditorTool.ERASER -> {
                 if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != TileMap.EMPTY_TILE_ID) {
                    updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, TileMap.EMPTY_TILE_ID)
                 } else {
                    return CanvasMapUpdateResult(tileMap)
                 }
            }
            EditorTool.EYEDROPPER -> {
                val layerToPickFrom = tileMap.getLayerById(layerIdFromCanvas) // Use layerIdFromCanvas for eyedropper
                if (layerToPickFrom != null && layerToPickFrom.isVisible) {
                    val clickedTgId = layerToPickFrom.getTileId(xInLayerGrid, yInLayerGrid)
                    if (clickedTgId != TileMap.EMPTY_TILE_ID) {
                        val tsId = extractTileSetId(clickedTgId)
                        val tileSet = tileMap.findTileSet(tsId)
                        if (tileSet != null) {
                            newBrushForEyedrop = clickedTgId
                            newTileSetForEyedrop = tileSet
                        } else {
                            return CanvasMapUpdateResult(null, error = "Eyedropper: TileSet not found for tile ID $clickedTgId (extracted TileSet ID: $tsId).")
                        }
                    } else {
                        // Picked an empty tile, could reset brush or do nothing
                         newBrushForEyedrop = TileMap.EMPTY_TILE_ID
                         newTileSetForEyedrop = null // Or a default tileset if desired
                    }
                } else {
                    return CanvasMapUpdateResult(null, error = "Cannot pick from this layer.")
                }
            }
            EditorTool.BUCKET -> {
                val targetTileIdOnLayer = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)
                // If trying to fill with the same tile or filling empty with empty, no change
                if (targetTileIdOnLayer == currentBrushId) {
                    return CanvasMapUpdateResult(tileMap)
                }
                 // If currentBrush is EMPTY_TILE_ID and target is already EMPTY_TILE_ID, no change
                if (currentBrushId == TileMap.EMPTY_TILE_ID && targetTileIdOnLayer == TileMap.EMPTY_TILE_ID) {
                    return CanvasMapUpdateResult(tileMap)
                }


                val queue = ArrayDeque<Pair<Int, Int>>()
                val visited = mutableSetOf<Pair<Int, Int>>()
                val changes = mutableListOf<Triple<Int, Int, Int>>()

                queue.add(Pair(xInLayerGrid, yInLayerGrid))
                visited.add(Pair(xInLayerGrid, yInLayerGrid))

                // Use the original tileMap state for neighbor checks during flood fill expansion
                val originalMapForFillChecks = tileMap

                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    // Check tile against originalMapForFillChecks
                    if (originalMapForFillChecks.getLayerById(activeLayer.id)!!.getTileId(cx, cy) == targetTileIdOnLayer) {
                        // Only add a change if the current tile ID in the *original* map is different from the brush
                        // And also ensure it's not already the brush ID (though initial check covers this for the first tile)
                        if (originalMapForFillChecks.getLayerById(activeLayer.id)!!.getTileId(cx,cy) != currentBrushId) {
                           changes.add(Triple(cx, cy, currentBrushId))
                        }

                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                // Expansion check against the original targetTileIdOnLayer using originalMapForFillChecks
                                if (originalMapForFillChecks.getLayerById(activeLayer.id)!!.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
                                    visited.add(neighbor)
                                    queue.add(neighbor)
                                }
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    updatedMapInstance = updatedMapInstance.withTilesAt(activeLayer.id, changes)
                } else {
                     return CanvasMapUpdateResult(tileMap) // No actual changes made
                }
            }
        }
        return CanvasMapUpdateResult(updatedMapInstance, newBrushIdForEyedropper = newBrushForEyedrop, newTileSetForEyedropper = newTileSetForEyedrop)
    }

    // Helper for bucket fill, returns cardinal neighbors
    private fun getNeighbors(x: Int, y: Int, gridWidth: Int, gridHeight: Int, shape: TileShape): List<Pair<Int, Int>> {
        val neighbors = mutableListOf<Pair<Int, Int>>()
        // For Square/Rectangle, cardinal neighbors
        if (x > 0) neighbors.add(Pair(x - 1, y))
        if (x < gridWidth - 1) neighbors.add(Pair(x + 1, y))
        if (y > 0) neighbors.add(Pair(x, y - 1))
        if (y < gridHeight - 1) neighbors.add(Pair(x, y + 1))

        // TODO: Implement for other shapes like Hexagon, Isometric if needed
        return neighbors
    }
}
