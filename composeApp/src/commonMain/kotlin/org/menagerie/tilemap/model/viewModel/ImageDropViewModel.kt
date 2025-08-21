package org.menagerie.tilemap.model.viewModel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.TileShape

class ImageDropViewModel {

    /**
     * Processes the given image bitmap and parameters to create a new TileSet.
     *
     * @param imageBitmap The source image for the tileset.
     * @param name The desired name for the tileset. If blank, a default name will be generated.
     * @param assumedTileWidth The width of individual tiles in the new tileset. Must be at least 1.
     * @param assumedTileHeight The height of individual tiles in the new tileset. Must be at least 1.
     * @param nextTileSetId The unique ID to assign to this new tileset.
     * @return A new [TileSet] instance.
     * @throws IllegalArgumentException if assumedTileWidth or assumedTileHeight are less than 1.
     */
    fun processAndCreateTileSet(
        imageBitmap: ImageBitmap,
        name: String,
        assumedTileWidth: Int,
        assumedTileHeight: Int,
        nextTileSetId: Int
    ): TileSet {
        if (assumedTileWidth < 1 || assumedTileHeight < 1) {
            throw IllegalArgumentException("Tile dimensions must be at least 1x1.")
        }

        val newTileWidth = assumedTileWidth // Already coerced in the original calling function
        val newTileHeight = assumedTileHeight // Already coerced in the original calling function


        val columns = if (newTileWidth > 0) imageBitmap.width / newTileWidth else 0
        val rows = if (newTileHeight > 0) imageBitmap.height / newTileHeight else 0

        return TileSet(
            id = nextTileSetId,
            name = name.ifBlank { "TileSet $nextTileSetId" },
            tileSize = IntSize(newTileWidth, newTileHeight),
            tiles = emptyMap(), // Actual tiles should be sliced based on image and dimensions
            sourceImage = imageBitmap,
            tileShape = TileShape.SQUARE, // Default, can be changed later
            columns = columns,
            rows = rows
        )
    }
}
