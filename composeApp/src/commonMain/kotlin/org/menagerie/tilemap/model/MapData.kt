package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlin.math.min


enum class TileShape {
    SQUARE,
    RECTANGLE
}

/**
 * A Single Tile from a Tile Set.
 * @property id Unique Identifier for a tile within a Tile Set. Can be non-unique between Tile Sets
 * @property image The Bitmap image of the Tile, generated from splicing the Tile Set
 * @property properties custom data map for properties of the tile (not sure what to put here yet but rather have it set up)
 */
data class Tile(
    val id: Int,
    val image: ImageBitmap? = null,
    val properties: Map<String, Any> = emptyMap()
)

/**
 * A collection of Tiles.
 * @property name Descriptive Tile Set name
 * @property tileSize IntSize(32,32) for example
 * @property tiles Map of Tile.Id to Tiles
 * @property sourceImage source Bitmap Image from which Tiles are created
 * @property tileShape The shape of the tiles in this set, defaults to SQUARE.
 * @property columns Number of columns in the tileset image.
 * @property rows Number of rows in the tileset image.
 */
data class TileSet(
    val name: String,
    val tileSize: IntSize,
    val tiles: Map<Int, Tile>,
    val sourceImage: ImageBitmap? = null,
    val tileShape: TileShape,
    val columns: Int,
    val rows: Int,
) {
    val totalTiles: Int = rows * columns

    val isLoaded: Boolean
        get() = sourceImage != null && tileSize.width > 0 && tileSize.height > 0 && columns > 0 && rows > 0

}

/**
 * A single layer of the tile map (background, foreground, collision)
 * @property name Descriptive Name ie "Clutter"
 * @property tileIds List of Lists representing the grid of the Tiles as IDs
 * @property isVisible Whether to render the entire layer or not
 * @property properties Custom layer properties map
 */
data class MapLayer(
    val name : String,
    val tileIds: List<List<Int>>, //tileIds[y][x]
    val isVisible: Boolean = true,
    val properties: Map<String, Any> = emptyMap(),
) {
    val width: Int get() = tileIds.firstOrNull()?.size ?: 0
    val height: Int get() = tileIds.size

    fun getTileId(x: Int, y: Int): Int? {
        return tileIds.getOrNull(y)?.getOrNull(x)
    }
}
fun MapLayer.withTilesAt(
    changes: List<Triple<Int, Int, Int>> // List of (x, y, newTileId)
): MapLayer {
    if (changes.isEmpty()) {
        return this
    }

    // Group changes by row index (y) to process each row efficiently
    val changesByRow = changes.groupBy { it.second /* y */ }

    // Create a mutable copy of the outer list of rows
    val newTileRows = this.tileIds.toMutableList()
    var actualChangesMade = false

    for ((rowIndex, rowChanges) in changesByRow) {
        if (rowIndex < 0 || rowIndex >= this.height) {
            // Invalid row index in changes, skip
            // You might want to log this or handle it differently
            continue
        }

        // Get the original row
        val originalRow = this.tileIds[rowIndex]
        // Create a mutable copy of the current row
        val newRow = originalRow.toMutableList()
        var rowModified = false

        for ((x, _, newTileId) in rowChanges) { // y is rowIndex, we only need x and newTileId here
            if (x < 0 || x >= originalRow.size) {
                // Invalid column index in changes, skip
                continue
            }
            if (newRow[x] != newTileId) {
                newRow[x] = newTileId
                rowModified = true
                actualChangesMade = true
            }
        }

        if (rowModified) {
            // If the row was modified, replace it in our mutable list of rows
            newTileRows[rowIndex] = newRow.toList() // Convert back to immutable List for the new MapLayer
        }
    }

    return if (actualChangesMade) {
        this.copy(tileIds = newTileRows.toList()) // Convert outer list back to immutable List
    } else {
        this // No actual changes needed (e.g., all target tiles already had the new ID)
    }
}

/**
 * The Entire Tile Map
 * @property mapWidth width of map in Tiles
 * @property mapHeight height of map in Tiles
 * @property tileWidthPx width of a single tile in pixels
 * @property tileHeightPx height of a single tile in pixels
 * @property layers List of Map Layers
 * @property tileSets List of Tile Sets
 * @property properties Custom properties of the entire Map
 */
data class TileMap(
    val mapWidth: Int, // in Tiles
    val mapHeight: Int, // in Tiles
    val tileWidthPx: Int,
    val tileHeightPx: Int,
    val layers: List<MapLayer>,
    val tileSets: List<TileSet> = emptyList(),
    val tileShape: TileShape,
    val properties: Map<String, Any> = emptyMap()
) {
    companion object {
        const val EMPTY_TILE_ID = -1

        fun createEmpty(
            width: Int,
            height: Int,
            tilePixelSize: Int,
            defaultLayerName: String = "Ground"
        ): TileMap {
            val emptyTileIds = List(height) { List(width) { EMPTY_TILE_ID } }
            val emptyLayer = MapLayer(
                name = defaultLayerName,
                isVisible = true,
                tileIds = emptyTileIds
            )
            return TileMap(
                mapWidth = width,
                mapHeight = height,
                tileHeightPx = tilePixelSize,
                tileWidthPx = tilePixelSize,
                layers = listOf(emptyLayer),
                tileShape = TileShape.SQUARE,
            )
        }

        fun createResized(
            originalMap: TileMap,
            newWidth: Int,
            newHeight: Int,
        ): TileMap {
            val newLayers = mutableListOf<MapLayer>()

            for (originalLayer in originalMap.layers) {

                val newLayerTileIds = MutableList(newHeight) {
                    MutableList(newWidth) { EMPTY_TILE_ID }
                }

                val copyWidth = min(originalLayer.width, newWidth)
                val copyHeight = min(originalLayer.height, newHeight)

                for (y in 0 until copyHeight){
                    for (x in 0 until copyWidth){
                        newLayerTileIds[y][x] = originalLayer.getTileId(x, y)?: EMPTY_TILE_ID
                    }
                }

                val immutableTileIds = newLayerTileIds.map{ it.toList() }.toList()

                newLayers.add(
                    originalLayer.copy(
                        tileIds = immutableTileIds
                    )
                )
            }

            return originalMap.copy(
                mapWidth = newWidth,
                mapHeight = newHeight,
                layers = newLayers.toList()
            )
        }
    }

    fun getTile(layerIndex: Int, x: Int, y: Int): Tile? {
        val layer = layers.getOrNull(layerIndex) ?: return null
        val tileId = layer.getTileId(x, y) ?: return null
        if (tileId == EMPTY_TILE_ID) return null

        for (tileSet in tileSets) {
            tileSet.tiles[tileId]?.let { return it }
        }
        return null
    }

    fun withTileAt(layerIndex: Int, x: Int, y: Int, newTileId: Int): TileMap {
        if (layerIndex < 0 || layerIndex >= this.layers.size) {
            return this
        }

        val targetLayer = this.layers[layerIndex]

        if (y < 0 || y >= targetLayer.height || x < 0 || x >= targetLayer.width) {
            return this
        }

        val newTileIdsForLayer = targetLayer.tileIds.mapIndexed { rowIndex, row ->
            if (rowIndex == y) {
                row.toMutableList().apply { this[x] = newTileId }.toList()
            } else {
                row
            }
        }

        val updatedLayer = targetLayer.copy(tileIds = newTileIdsForLayer)

        val updatedLayers = this.layers.toMutableList().apply {
            this[layerIndex] = updatedLayer
        }.toList()

        return this.copy(layers = updatedLayers)
    }

    fun withTilesAt(
        layerIndex: Int,
        changes: List<Triple<Int, Int, Int>> // List of (x, y, newTileId)
    ): TileMap {
        if (changes.isEmpty()) return this
        if (layerIndex < 0 || layerIndex >= layers.size) return this // Or throw

        val targetLayer = layers[layerIndex]
        val updatedLayer = targetLayer.withTilesAt(changes) // Delegate to MapLayer

        val newLayers = layers.toMutableList()
        newLayers[layerIndex] = updatedLayer
        return this.copy(layers = newLayers.toList())
    }
}