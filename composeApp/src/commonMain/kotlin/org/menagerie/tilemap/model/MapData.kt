package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize

const val TILESET_ID_BITS = 8
const val LOCAL_TILE_ID_BITS = 16

const val LOCAL_TILE_ID_MASK = (1 shl LOCAL_TILE_ID_BITS) -1

fun composeGlobalTileId(tileSetID: Int, localTileID: Int,): Int {
    require(tileSetID >= 0 && tileSetID < (1 shl TILESET_ID_BITS))
    require(localTileID >= 0 && localTileID < (1 shl LOCAL_TILE_ID_BITS))
    return (tileSetID shl LOCAL_TILE_ID_BITS) or localTileID
}

fun extractTileSetId(globalTileID: Int): Int {
    if(globalTileID == TileMap.EMPTY_TILE_ID) return -1
    return globalTileID shr LOCAL_TILE_ID_BITS
}

fun extractLocalTileId(globalTileID: Int): Int {
    if(globalTileID == TileMap.EMPTY_TILE_ID) return -1
    return globalTileID and LOCAL_TILE_ID_BITS
}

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
    val localId: Int,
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
    val id: Int,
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

    fun getTileByLocalId(localId: Int): Tile? = tiles[localId]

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
    val width: Int,
    val height: Int,
    val isVisible: Boolean = true,
    val properties: Map<String, Any> = emptyMap(),
    val data: IntArray
) {
    companion object {
        fun createEmpty(name: String, width: Int, height: Int): MapLayer {
            return MapLayer(name, width, height, true, data = IntArray(width * height) { TileMap.EMPTY_TILE_ID })
        }
    }

    fun getTileId(x: Int, y: Int): Int? {
        if (x < 0 || x >= width || y < 0 || y >= height) return null
        return data[y * width + x]
    }

    fun withTileAt(x: Int, y: Int, globalTileId: Int): MapLayer {
        if (x < 0 || x >= width || y < 0 || y >= height) return this
        val newData = data.copyOf()
        newData[y * width + x] = globalTileId
        return this.copy(data = newData)
    }

    fun withTilesAt( // << THIS IS THE FUNCTION
        changes: List<Triple<Int, Int, Int>> // List of (x, y, newGlobalTileId)
    ): MapLayer {
        if (changes.isEmpty()) {
            return this
        }

        val newData = this.data.copyOf() // Work on a mutable copy
        var actualChangesMade = false

        for ((x, y, newGlobalTileId) in changes) {
            if (x < 0 || x >= this.width || y < 0 || y >= this.height) {
                // Invalid coordinates in changes, skip this specific change
                continue
            }

            val index = y * this.width + x
            if (newData[index] != newGlobalTileId) {
                newData[index] = newGlobalTileId
                actualChangesMade = true
            }
        }

        return if (actualChangesMade) {
            this.copy(data = newData)
        } else {
            this // No actual changes needed
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as MapLayer

        if (name != other.name) return false
        if (width != other.width) return false
        if (height != other.height) return false
        if (!data.contentEquals(other.data)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + data.contentHashCode()
        return result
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
// In TileMapData.kt
data class TileMap(
    val mapWidth: Int, // Width of the map in number of tiles
    val mapHeight: Int, // Height of the map in number of tiles
    val tileWidthPx: Int, // Default/reference tile width in pixels for the map
    val tileHeightPx: Int, // Default/reference tile height in pixels for the map
    val layers: List<MapLayer>,
    val tileSets: Map<Int, TileSet>, // Keyed by TileSet.id (TSID)
    val tileShape: TileShape, // Default or predominant tile shape for the map
    val properties: Map<String, Any> = emptyMap(),
    var nextTileSetIdCounter: Int = 0 // Counter for assigning new unique TSIDs
) {
    companion object {
        const val EMPTY_TILE_ID: Int = -1

        fun createEmpty(
            width: Int,
            height: Int,
            tilePixelWidth: Int,
            tilePixelHeight: Int,
            defaultLayerName: String = "Ground",
            tileShape: TileShape = TileShape.SQUARE // Good to have a default shape
        ): TileMap {
            val emptyLayer = MapLayer.createEmpty(
                name = defaultLayerName,
                width = width,
                height = height
            )
            return TileMap(
                mapWidth = width,
                mapHeight = height,
                tileWidthPx = tilePixelWidth,
                tileHeightPx = tilePixelHeight,
                layers = listOf(emptyLayer),
                tileSets = emptyMap(),
                tileShape = tileShape,
                properties = emptyMap(), // Initialize properties
                nextTileSetIdCounter = 0
            )
        }

        /**
         * Creates a new TileMap by resizing an existing one.
         * Tile data (TGIDs) is preserved where the new dimensions overlap with the old.
         * TGIDs remain valid as long as their corresponding TileSet and Local Tile ID still exist.
         */
        fun createResized(
            originalMap: TileMap,
            newWidth: Int,
            newHeight: Int
        ): TileMap {
            val newLayers = mutableListOf<MapLayer>()

            for (originalLayer in originalMap.layers) {
                // Create new data array for the layer, initialized with EMPTY_TILE_ID
                val newLayerData = IntArray(newWidth * newHeight) { EMPTY_TILE_ID }

                // Determine the overlapping region to copy
                val copyWidth = minOf(originalLayer.width, newWidth)
                val copyHeight = minOf(originalLayer.height, newHeight)

                for (y in 0 until copyHeight) {
                    for (x in 0 until copyWidth) {
                        // Get the TGID from the original layer
                        val originalTgId = originalLayer.getTileId(x, y)
                        if (originalTgId != null && originalTgId != EMPTY_TILE_ID) {
                            // The TGID itself doesn't change.
                            // Its validity depends on whether the TileSet (TSID part) and
                            // the Local Tile (TLID part) still exist in originalMap.tileSets.
                            // This function doesn't modify tilesets, so if a TGID was valid
                            // in originalMap, it remains conceptually valid here.
                            newLayerData[y * newWidth + x] = originalTgId
                        }
                    }
                }
                newLayers.add(
                    originalLayer.copy(
                        width = newWidth, // Update layer dimensions
                        height = newHeight,
                        data = newLayerData
                    )
                )
            }

            // TileSets, tileShape, properties, nextTileSetIdCounter are copied from the original map.
            // If resizing could affect TileSet definitions (it usually doesn't directly),
            // that would be a separate operation.
            return originalMap.copy(
                mapWidth = newWidth,
                mapHeight = newHeight,
                layers = newLayers.toList()
                // tileSets, tileShape, properties, nextTileSetIdCounter are retained from originalMap.copy
            )
        }
    } // End Companion Object

    /**
     * Finds a TileSet by its unique ID (TSID).
     */
    fun findTileSet(tileSetId: Int): TileSet? = tileSets[tileSetId]

    /**
     * Retrieves the TileSet and the specific Tile data for given map coordinates and layer index.
     * Returns null if no tile is at the location, or if IDs are invalid.
     * The Tile object returned contains the localId and properties.
     * Its 'image' field might be null if pre-slicing isn't done.
     */
    fun getTileAndSetFromCoordinates(layerIndex: Int, x: Int, y: Int): Pair<TileSet?, Tile?>? {
        val layer = layers.getOrNull(layerIndex) ?: return null
        val globalTileId = layer.getTileId(x, y) ?: return null // This is TGID
        if (globalTileId == EMPTY_TILE_ID) return null

        val tsId = extractTileSetId(globalTileId)
        val localTileId = extractLocalTileId(globalTileId)

        if (tsId == -1 || localTileId == -1) { // Check if extraction resulted in invalid sentinels
            // This might happen if EMPTY_TILE_ID was -1 and bitwise operations on it
            // result in -1 for parts. Better to catch this.
            return null
        }

        val tileSet = tileSets[tsId] // Find TileSet by TSID
        val tile = tileSet?.getTileByLocalId(localTileId) // Get Tile by its local ID

        return Pair(tileSet, tile)
    }

    /**
     * Returns a new TileMap with the tile at the specified layer, x, and y coordinates
     * updated to newGlobalTileId (a TGID).
     */
    fun withTileAt(layerIndex: Int, x: Int, y: Int, newGlobalTileId: Int): TileMap {
        if (layerIndex < 0 || layerIndex >= this.layers.size) {
            // Consider logging or throwing an error for invalid layerIndex
            return this
        }
        val targetLayer = this.layers[layerIndex]
        // Check bounds for the layer itself, though withTileAt on MapLayer also checks
        if (y < 0 || y >= targetLayer.height || x < 0 || x >= targetLayer.width) {
            // Consider logging or throwing an error
            return this
        }

        val updatedLayer = targetLayer.withTileAt(x, y, newGlobalTileId)

        // Only create new lists if the layer actually changed
        // (withTileAt on MapLayer returns 'this' if no change)
        if (updatedLayer === targetLayer) {
            return this
        }

        val updatedLayers = this.layers.toMutableList().apply {
            this[layerIndex] = updatedLayer
        }.toList()

        return this.copy(layers = updatedLayers)
    }

    /**
     * Returns a new TileMap with multiple tiles updated on a specific layer.
     * Changes is a list of (x, y, newGlobalTileId).
     */
    fun withTilesAt(
        layerIndex: Int,
        changes: List<Triple<Int, Int, Int>> // List of (x, y, newGlobalTileId)
    ): TileMap {
        if (changes.isEmpty()) return this
        if (layerIndex < 0 || layerIndex >= layers.size) {
            // Consider logging or throwing an error for invalid layerIndex
            return this
        }

        val targetLayer = layers[layerIndex]
        val updatedLayer = targetLayer.withTilesAt(changes) // Uses the updated MapLayer.withTilesAt

        // Only create new lists if the layer actually changed
        if (updatedLayer === targetLayer) {
            return this
        }

        val newLayers = layers.toMutableList()
        newLayers[layerIndex] = updatedLayer
        return this.copy(layers = newLayers.toList())
    }
}
