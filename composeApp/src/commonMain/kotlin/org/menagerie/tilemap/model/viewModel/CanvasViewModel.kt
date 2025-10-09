package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.AutotileRulePreset
import org.menagerie.tilemap.model.AutotileRules
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.Terrain
import org.menagerie.tilemap.model.TerrainTile
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet // Not directly used in findBestAutotileGlobalId but often nearby
import org.menagerie.tilemap.model.TileShape
import org.menagerie.tilemap.model.composeGlobalTileId
import org.menagerie.tilemap.model.extractLocalTileId
import org.menagerie.tilemap.model.extractTileSetId
import org.menagerie.tilemap.view.toolbarViews.TileTool
import kotlin.random.Random

// Result data class for canvas actions that modify the map
data class CanvasMapUpdateResult(
    val updatedTileMap: TileMap?, // Null if no change occurred or an error
    val error: String? = null,
    // Potentially, if eyedropper selects a tile, we might return info to update brush/tileset
    val newBrushIdForEyedropper: Int? = null,
    val newTileSetForEyedropper: TileSet? = null
)

// StrokeDirection Enum to guide autotiling for continuous strokes
enum class StrokeDirection {
    FROM_LEFT,
    FROM_RIGHT,
    FROM_TOP,
    FROM_BOTTOM,
    FROM_TOP_LEFT,
    FROM_TOP_RIGHT,
    FROM_BOTTOM_LEFT,
    FROM_BOTTOM_RIGHT
}

class CanvasViewModel {

    private fun findBestAutotileGlobalId(
        targetX: Int,
        targetY: Int,
        layer: MapLayer,
        terrain: Terrain,
        currentMap: TileMap,
        isContinuingStroke: Boolean, // New parameter
        strokeComesFrom: StrokeDirection? // New parameter
    ): Int? {
        // Helper function to get the actual TerrainTile of a neighbor, if it's part of the current terrain
        fun getNeighborTerrainTileIfRelevant(dx: Int, dy: Int): TerrainTile? {
            val nx = targetX + dx
            val ny = targetY + dy
            if (nx < 0 || nx >= layer.layerGridWidth || ny < 0 || ny >= layer.layerGridHeight) {
                return null // Out of bounds
            }
            val mapLayerForCheck = currentMap.getLayerById(layer.id) ?: return null
            val neighborGlobalId = mapLayerForCheck.getTileId(nx, ny)

            if (neighborGlobalId == TileMap.EMPTY_TILE_ID) return null

            val neighborTileSetId = extractTileSetId(neighborGlobalId)
            if (neighborTileSetId != terrain.baseTileSetId) return null // Not part of the same base tileset

            val neighborLocalId = extractLocalTileId(neighborGlobalId)
            val terrainTile = terrain.terrainTiles[neighborLocalId]
            return if (terrainTile?.isActive == true) terrainTile else null
        }

        // 1. Determine base ideal rules by seeing what connections existing neighbors offer
        var idealTopLeft = getNeighborTerrainTileIfRelevant(-1, -1)?.autotileRules?.bottomRight ?: false
        var idealTop = getNeighborTerrainTileIfRelevant(0, -1)?.autotileRules?.bottom ?: false
        var idealTopRight = getNeighborTerrainTileIfRelevant(1, -1)?.autotileRules?.bottomLeft ?: false
        var idealLeft = getNeighborTerrainTileIfRelevant(-1, 0)?.autotileRules?.right ?: false
        val idealCenter = true // The tile being placed always wants its own center to be true for matching purposes
        var idealRight = getNeighborTerrainTileIfRelevant(1, 0)?.autotileRules?.left ?: false
        var idealBottomLeft = getNeighborTerrainTileIfRelevant(-1, 1)?.autotileRules?.topRight ?: false
        var idealBottom = getNeighborTerrainTileIfRelevant(0, 1)?.autotileRules?.top ?: false
        var idealBottomRight = getNeighborTerrainTileIfRelevant(1, 1)?.autotileRules?.topLeft ?: false

        // 2. If continuing a stroke, forcefully set the ideal rule for the incoming connection side to true
        if (isContinuingStroke && strokeComesFrom != null) {
            when (strokeComesFrom) {
                StrokeDirection.FROM_LEFT -> idealLeft = true
                StrokeDirection.FROM_RIGHT -> idealRight = true
                StrokeDirection.FROM_TOP -> idealTop = true
                StrokeDirection.FROM_BOTTOM -> idealBottom = true
                StrokeDirection.FROM_TOP_LEFT -> idealTopLeft = true
                StrokeDirection.FROM_TOP_RIGHT -> idealTopRight = true
                StrokeDirection.FROM_BOTTOM_LEFT -> idealBottomLeft = true
                StrokeDirection.FROM_BOTTOM_RIGHT -> idealBottomRight = true
            }
        }

        val idealRules = AutotileRules(
            topLeft = idealTopLeft,
            top = idealTop,
            topRight = idealTopRight,
            left = idealLeft,
            center = idealCenter,
            right = idealRight,
            bottomLeft = idealBottomLeft,
            bottom = idealBottom,
            bottomRight = idealBottomRight
        )

        var bestMatchTiles = mutableListOf<TerrainTile>()
        var maxScore = -1 // Initialize to -1 to ensure any match is better
        val activeTerrainTiles = terrain.terrainTiles.values.filter { it.isActive }

        if (activeTerrainTiles.isEmpty()) {
            return null // No active tiles in terrain to choose from
        }

        for (terrainTile in activeTerrainTiles) {
            var currentScore = 0
            val rules = terrainTile.autotileRules

            if (rules.center != idealRules.center && terrain.autoTileStrategy != AutotileRulePreset.MATCH_NONE) {
                // For strategies other than MATCH_NONE, if the tile's center rule doesn't match the ideal (which is true),
                // it means rules.center is false. Such tiles are usually not considered for primary autotiling.
                continue
            }
            if (rules.center) currentScore++ // Score for center match


            when (terrain.autoTileStrategy) {
                AutotileRulePreset.MATCH_BOTH, AutotileRulePreset.MATCH_SIDES, AutotileRulePreset.MATCH_CORNERS -> {
                    val checkSides =
                        terrain.autoTileStrategy == AutotileRulePreset.MATCH_SIDES || terrain.autoTileStrategy == AutotileRulePreset.MATCH_BOTH
                    val checkCorners =
                        terrain.autoTileStrategy == AutotileRulePreset.MATCH_CORNERS || terrain.autoTileStrategy == AutotileRulePreset.MATCH_BOTH

                    if (checkSides) {
                        if (rules.top == idealRules.top) currentScore++
                        if (rules.left == idealRules.left) currentScore++
                        if (rules.right == idealRules.right) currentScore++
                        if (rules.bottom == idealRules.bottom) currentScore++
                    }
                    if (checkCorners) {
                        if (rules.topLeft == idealRules.topLeft) currentScore++
                        if (rules.topRight == idealRules.topRight) currentScore++
                        if (rules.bottomLeft == idealRules.bottomLeft) currentScore++
                        if (rules.bottomRight == idealRules.bottomRight) currentScore++
                    }
                }
                AutotileRulePreset.MATCH_NONE -> {
                    // For MATCH_NONE, the score is primarily based on the center match.
                    // If rules.center was true, currentScore is already 1.
                    // If rules.center was false, we wouldn't typically reach here unless we change the continue logic.
                    // If we did allow rules.center = false tiles here, they would have currentScore = 0.
                    // The original logic `if (rules.center) currentScore = 1` can be achieved by the `if (rules.center) currentScore++`
                }
            }

            //region Scoring and Tie-breaking
            if (currentScore > maxScore) {
                maxScore = currentScore
                bestMatchTiles.clear()
                bestMatchTiles.add(terrainTile)
            } else if (currentScore == maxScore) {
                bestMatchTiles.add(terrainTile)
            }
            //endregion
        }


        //region Final Tie-Breaking Logic
        var bestMatchTile: TerrainTile? = null
        if (bestMatchTiles.isNotEmpty()) {
            if (bestMatchTiles.size == 1) {
                bestMatchTile = bestMatchTiles.first()
            } else {
                // First tie-breaker: prefer tiles with more matching rules overall.
                val maxMatchingRules = bestMatchTiles.maxOf { it.autotileRules.countMatchingRules(idealRules) }
                var stillTied = bestMatchTiles.filter { it.autotileRules.countMatchingRules(idealRules) == maxMatchingRules }

                if (stillTied.size > 1) {
                    // Second tie-breaker: prefer a center tile.
                    val centerTiles = stillTied.filter { it.autotileRules.center }
                    if (centerTiles.isNotEmpty()) {
                        stillTied = centerTiles
                    }
                }

                if (stillTied.size > 1) {
                    // Final tie-breaker: use the user-defined float value.
                    // This will select one tile randomly, weighted by the tieBreaker value.
                    val totalWeight = stillTied.sumOf { it.autotileRules.tieBreaker.toDouble() }.toFloat()
                    if (totalWeight > 0f) {
                        var random = Random.nextFloat() * totalWeight
                        for (tile in stillTied) {
                            random -= tile.autotileRules.tieBreaker
                            if (random <= 0f) {
                                bestMatchTile = tile
                                break
                            }
                        }
                        // Fallback in case of floating point inaccuracies
                        if (bestMatchTile == null) {
                            bestMatchTile = stillTied.last()
                        }
                    } else {
                        // If all weights are 0, just pick the first one.
                        bestMatchTile = stillTied.first()
                    }
                } else {
                    bestMatchTile = stillTied.firstOrNull()
                }
            }
        }
        //endregion


        if (terrain.autoTileStrategy == AutotileRulePreset.MATCH_NONE && maxScore <= 0 && activeTerrainTiles.isNotEmpty()) {
            // If MATCH_NONE and no tile scored positively (e.g. no center=true tile matched an ideal center=true)
            // or if maxScore is 0 (e.g. a center=false tile considered).
            bestMatchTile = activeTerrainTiles.firstOrNull { it.autotileRules.center } ?: activeTerrainTiles.first()
            maxScore = 1 // Consider it a match
        }


        return if (maxScore >= 0 && bestMatchTile != null) {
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
        currentTool: TileTool,
        currentBrushId: Int,
        isTerrainEditorFocused: Boolean,
        currentTerrain: Terrain?,
        // New parameters for stroke continuation, with defaults for calls not related to autotile strokes
        isContinuingStroke: Boolean = false,
        strokeComesFrom: StrokeDirection? = null
    ): CanvasMapUpdateResult {

//        if (currentTool != TileTool.AUTOTILE_BRUSH && isTerrainEditorFocused && currentTerrain != null) {
//            return CanvasMapUpdateResult(null, error = "Painting with tiles disabled while Terrain Editor is active.")
//        }

        val activeLayer = tileMap.getLayerById(activeLayerIdFromMap ?: layerIdFromCanvas)
        if (activeLayer == null) {
            return CanvasMapUpdateResult(null, error = "Active layer not found.")
        }

        if (!activeLayer.isVisible && currentTool != TileTool.EYEDROPPER && currentTool != TileTool.AUTOTILE_BRUSH) {
            return CanvasMapUpdateResult(null, error = "Layer is not visible.")
        }
        if (currentTool == TileTool.EYEDROPPER && !activeLayer.isVisible) {
            return CanvasMapUpdateResult(null, error = "Cannot pick from an invisible layer.")
        }


        var updatedMapInstance = tileMap
        var newBrushForEyedrop: Int? = null
        var newTileSetForEyedrop: TileSet? = null

        when (currentTool) {
            TileTool.AUTOTILE_BRUSH -> {
                if (currentTerrain == null) {
                    return CanvasMapUpdateResult(null, error = "Autotile brush selected, but no terrain is active.")
                }
                 if (!activeLayer.isVisible ) { 
                    return CanvasMapUpdateResult(null, error = "Cannot autotile on an invisible layer.")
                }

                val newGlobalId = findBestAutotileGlobalId(
                    targetX = xInLayerGrid,
                    targetY = yInLayerGrid,
                    layer = activeLayer,
                    terrain = currentTerrain,
                    currentMap = tileMap,
                    isContinuingStroke = isContinuingStroke, // Pass through
                    strokeComesFrom = strokeComesFrom      // Pass through
                )

                if (newGlobalId != null) {
                    if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != newGlobalId) {
                        updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, newGlobalId)
                    } else {
                        return CanvasMapUpdateResult(tileMap) 
                    }
                } else {
                    return CanvasMapUpdateResult(tileMap) 
                }
            }
            TileTool.PENCIL -> {
                if (currentBrushId != TileMap.EMPTY_TILE_ID) {
                    if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != currentBrushId) {
                        updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, currentBrushId)
                    } else {
                         return CanvasMapUpdateResult(tileMap)
                    }
                } else {
                     return CanvasMapUpdateResult(tileMap) 
                }
            }
            TileTool.ERASER -> {
                 if (activeLayer.getTileId(xInLayerGrid, yInLayerGrid) != TileMap.EMPTY_TILE_ID) {
                    updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, TileMap.EMPTY_TILE_ID)
                 } else {
                    return CanvasMapUpdateResult(tileMap)
                 }
            }
            TileTool.EYEDROPPER -> {
                val layerToPickFrom = tileMap.getLayerById(layerIdFromCanvas) 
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
                         newBrushForEyedrop = TileMap.EMPTY_TILE_ID
                         newTileSetForEyedrop = null 
                    }
                } else {
                    return CanvasMapUpdateResult(null, error = "Cannot pick from this layer.")
                }
            }

            TileTool.BUCKET -> {
                val targetTileIdOnLayer = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)
                if (targetTileIdOnLayer == currentBrushId) {
                    return CanvasMapUpdateResult(tileMap)
                }
                if (currentBrushId == TileMap.EMPTY_TILE_ID && targetTileIdOnLayer == TileMap.EMPTY_TILE_ID) {
                    return CanvasMapUpdateResult(tileMap)
                }


                val queue = ArrayDeque<Pair<Int, Int>>()
                val visited = mutableSetOf<Pair<Int, Int>>()
                val changes = mutableListOf<Triple<Int, Int, Int>>()

                queue.add(Pair(xInLayerGrid, yInLayerGrid))
                visited.add(Pair(xInLayerGrid, yInLayerGrid))
                
                val originalMapForFillChecks = tileMap

                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    if (originalMapForFillChecks.getLayerById(activeLayer.id)!!.getTileId(cx, cy) == targetTileIdOnLayer) {
                        if (originalMapForFillChecks.getLayerById(activeLayer.id)!!.getTileId(cx,cy) != currentBrushId) {
                           changes.add(Triple(cx, cy, currentBrushId))
                        }

                        getNeighbors(cx, cy, activeLayer.layerGridWidth, activeLayer.layerGridHeight, activeLayer.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                visited.add(neighbor) // Mark as visited when adding to queue
                                queue.add(neighbor)   // Add to queue for processing
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    updatedMapInstance = tileMap.withTilesAt(activeLayer.id, changes)
                } else {
                    return CanvasMapUpdateResult(tileMap) // No actual changes made
                }
            }
        }

        return CanvasMapUpdateResult(updatedMapInstance, newBrushIdForEyedropper = newBrushForEyedrop, newTileSetForEyedropper = newTileSetForEyedrop)
    }

    private fun getNeighbors(x: Int, y: Int, width: Int, height: Int, tileShape: TileShape): List<Pair<Int, Int>> {
        val neighbors = mutableListOf<Pair<Int, Int>>()
        // Basic square neighbors
        val potential = listOf(
            Pair(x, y - 1), // Top
            Pair(x, y + 1), // Bottom
            Pair(x - 1, y), // Left
            Pair(x + 1, y)  // Right
        )
        // Add diagonals if shape implies or if logic requires
        // if (tileShape == org.menagerie.tilemap.model.TileShape.SQUARE_WITH_DIAGONALS_CONNECTIVITY) { // Example
        //     potential.addAll(listOf(
        //         Pair(x - 1, y - 1), // Top-Left
        //         Pair(x + 1, y - 1), // Top-Right
        //         Pair(x - 1, y + 1), // Bottom-Left
        //         Pair(x + 1, y + 1)  // Bottom-Right
        //     ))
        // }

        for (p in potential) {
            if (p.first >= 0 && p.first < width && p.second >= 0 && p.second < height) {
                neighbors.add(p)
            }
        }
        return neighbors
    }
}
