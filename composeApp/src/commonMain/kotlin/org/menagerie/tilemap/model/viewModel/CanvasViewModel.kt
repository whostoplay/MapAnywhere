package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.extractTileSetId
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileShape
import org.menagerie.tilemap.view.toolbarViews.EditorTool // Assuming this path

// Result data class for canvas actions that modify the map
data class CanvasMapUpdateResult(
    val updatedTileMap: TileMap?, // Null if no change occurred or an error
    val error: String? = null,
    // Potentially, if eyedropper selects a tile, we might return info to update brush/tileset
    val newBrushIdForEyedropper: Int? = null,
    val newTileSetForEyedropper: org.menagerie.tilemap.model.TileSet? = null
)


class CanvasViewModel {

    // This will be moved from TileMapEditorViewModel
    fun onCanvasReady(canvasActualSize: IntSize, currentMap: TileMap?): TileMap? {
        // The logic from TileMapEditorViewModel's onCanvasReady,
        // potentially returning a new map if one was created.
        // For now, let's assume it might create a map if currentMap is null.
        if (currentMap == null) {
            // This is a simplification. The actual creation logic is more detailed
            // in TileMapEditorViewModel. We'll need to decide how to handle this.
            // Perhaps onCanvasReady in CanvasViewModel doesn't create maps,
            // and TileMapEditorViewModel ensures a map exists.
            // For now, let's just return null or the passed map.
        }
        // The primary role here is to acknowledge the canvas is ready,
        // TileMapEditorViewModel will store canvasActualSize.
        return currentMap // Or a newly created map if that logic moves here
    }

    // This will be moved from TileMapEditorViewModel
    fun paintTile(
        tileMap: TileMap,
        activeLayerIdFromMap: Int?,
        layerIdFromCanvas: Int, // For eyedropper
        xInLayerGrid: Int,
        yInLayerGrid: Int,
        currentTool: EditorTool,
        currentBrushId: Int,
        isTerrainEditorFocused: Boolean, // To know if tile painting is allowed
        currentTerrain: org.menagerie.tilemap.model.Terrain? // For future terrain painting
    ): CanvasMapUpdateResult {

        if (isTerrainEditorFocused && currentTerrain != null) {
            return CanvasMapUpdateResult(null, error = "Painting with tiles disabled while Terrain Editor is active.")
        }

        val activeLayer = tileMap.getLayerById(activeLayerIdFromMap ?: layerIdFromCanvas)
        if (activeLayer == null) {
            return CanvasMapUpdateResult(null, error = "Active layer not found.")
        }
        if (!activeLayer.isVisible && currentTool != EditorTool.EYEDROPPER) {
            return CanvasMapUpdateResult(null, error = "Layer is not visible.")
        }
        if (currentTool == EditorTool.EYEDROPPER && !activeLayer.isVisible) {
            return CanvasMapUpdateResult(null, error = "Cannot pick from an invisible layer.")
        }


        var updatedMapInstance = tileMap
        var newBrushForEyedrop: Int? = null
        var newTileSetForEyedrop: org.menagerie.tilemap.model.TileSet? = null

        when (currentTool) {
            EditorTool.PENCIL -> {
                if (currentBrushId != TileMap.Companion.EMPTY_TILE_ID) {
                    updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, currentBrushId)
                }
            }
            EditorTool.ERASER -> {
                updatedMapInstance = tileMap.withTileAt(activeLayer.id, xInLayerGrid, yInLayerGrid, TileMap.Companion.EMPTY_TILE_ID)
            }
            EditorTool.EYEDROPPER -> {
                val layerToPickFrom = tileMap.getLayerById(layerIdFromCanvas)
                if (layerToPickFrom != null && layerToPickFrom.isVisible) {
                    val clickedTgId = layerToPickFrom.getTileId(xInLayerGrid, yInLayerGrid)
                    if (clickedTgId != TileMap.Companion.EMPTY_TILE_ID) {
                        // Corrected logic:
                        val tsId = extractTileSetId(clickedTgId) // Top-level function from MapData.kt
                        val tileSet = tileMap.findTileSet(tsId)  // Method on TileMap object

                        if (tileSet != null) {
                            newBrushForEyedrop = clickedTgId
                            newTileSetForEyedrop = tileSet
                        } else {
                            return CanvasMapUpdateResult(null, error = "Eyedropper: TileSet not found for tile ID $clickedTgId (extracted TileSet ID: $tsId).")
                        }
                    }
                } else {
                    return CanvasMapUpdateResult(null, error = "Cannot pick from this layer.")
                }
            }
            EditorTool.BUCKET -> {
                val targetTileIdOnLayer = activeLayer.getTileId(xInLayerGrid, yInLayerGrid)
                if (currentBrushId == TileMap.Companion.EMPTY_TILE_ID || targetTileIdOnLayer == currentBrushId) {
                    return CanvasMapUpdateResult(tileMap) // No change needed
                }

                val queue = ArrayDeque<Pair<Int, Int>>()
                val visited = mutableSetOf<Pair<Int, Int>>()
                val changes = mutableListOf<Triple<Int, Int, Int>>()

                queue.add(Pair(xInLayerGrid, yInLayerGrid))
                visited.add(Pair(xInLayerGrid, yInLayerGrid))

                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    // Re-fetch layer in case of structural changes, though less likely in bucket fill
                    val currentLayerForFill = updatedMapInstance.getLayerById(activeLayer.id)
                    if (currentLayerForFill?.getTileId(cx, cy) == targetTileIdOnLayer) {
                        changes.add(Triple(cx, cy, currentBrushId))
                        getNeighbors(cx, cy, currentLayerForFill.layerGridWidth, currentLayerForFill.layerGridHeight, currentLayerForFill.tileShape)
                            .filterNot { visited.contains(it) }
                            .forEach { neighbor ->
                                if (updatedMapInstance.getLayerById(activeLayer.id)?.getTileId(neighbor.first, neighbor.second) == targetTileIdOnLayer) {
                                    visited.add(neighbor)
                                    queue.add(neighbor)
                                }
                            }
                    }
                }
                if (changes.isNotEmpty()) {
                    updatedMapInstance = updatedMapInstance.withTilesAt(activeLayer.id, changes)
                }
            }
        }
        return CanvasMapUpdateResult(updatedMapInstance, newBrushIdForEyedropper = newBrushForEyedrop, newTileSetForEyedropper = newTileSetForEyedrop)
    }

    // This will be moved from TileMapEditorViewModel (it's a helper for paintTile)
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
}
