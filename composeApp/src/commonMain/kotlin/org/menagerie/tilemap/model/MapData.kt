package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import org.menagerie.tilemap.ui.graphics.NullableImageBitmapSerializer
import kotlinx.serialization.Serializable
import kotlin.math.min

enum class AutotileRulePreset {
    MATCH_CORNERS,
    MATCH_SIDES,
    MATCH_BOTH,
    MATCH_NONE,
}

// --- Global Constants for Tile ID composition ---
const val TILESET_ID_BITS = 8
const val LOCAL_TILE_ID_BITS = 16 // Allows for up to 65536 local tiles per tileset
const val LOCAL_TILE_ID_MASK = (1 shl LOCAL_TILE_ID_BITS) - 1

// --- Project File Version Info ---
const val PROJECT_VERSION = "0.0.2"

// --- Default values ---
const val DEFAULT_TILE_PIXEL_WIDTH = 32
const val DEFAULT_TILE_PIXEL_HEIGHT = 32
const val DEFAULT_LAYER_GRID_WIDTH = 64 // Default new layer width in tiles
const val DEFAULT_LAYER_GRID_HEIGHT = 64 // Default new layer height in tiles
const val DEFAULT_PROJECT_NAME = "MyMapProject"


// --- Helper functions for Global Tile IDs (TGIDs) ---
fun composeGlobalTileId(tileSetID: Int, localTileID: Int): Int {
    // Basic validation, can be enhanced (e.g. check against actual max tileset ID if known)
    require(tileSetID >= 0 && tileSetID < (1 shl TILESET_ID_BITS)) { "TileSet ID $tileSetID is out of bounds." }
    require(localTileID >= 0 && localTileID < (1 shl LOCAL_TILE_ID_BITS)) { "Local Tile ID $localTileID is out of bounds." }
    return (tileSetID shl LOCAL_TILE_ID_BITS) or localTileID
}

fun extractTileSetId(globalTileID: Int): Int {
    if (globalTileID == TileMap.EMPTY_TILE_ID) return -1 // Use the constant from TileMap
    return globalTileID shr LOCAL_TILE_ID_BITS
}

fun extractLocalTileId(globalTileID: Int): Int {
    if (globalTileID == TileMap.EMPTY_TILE_ID) return -1 // Use the constant from TileMap
    return globalTileID and LOCAL_TILE_ID_MASK
}

// --- Enums ---
enum class TileShape {
    SQUARE,       // Tiles where width == height, rendered as squares
    RECTANGLE,    // Tiles where width can != height, rendered as rectangles
    // Future possibilities:
    // ISOMETRIC_DIAMOND,
    // HEXAGON_POINTY_TOP,
    // HEXAGON_FLAT_TOP
}

// --- Core Data Classes ---
/**
 * Represents the entire tile map editor project.
 * This is the top-level object that will be serialized to a project file.
 *
 * @property projectVersion A string indicating the version of the project file format,
 *                          derived from the application's build version (e.g., "1.0.0").
 *                          This helps manage compatibility with future versions of the editor.
 * @property maps A list of [TileMap] objects that are part of this project. Each TileMap
 *                contains its own layers, TileSets, and Terrains as currently defined.
 */
@Serializable
data class MapProject(
    val projectVersion: String = PROJECT_VERSION,
    val projectName: String = DEFAULT_PROJECT_NAME,
    val nextMapIdCounter: Int = 0,
    val maps: List<TileMap> = emptyList(),
    val optimizeOnExport: Boolean = false,
)


/**
 * Represents a single, unique tile definition within a TileSet.
 * @property localId The identifier for this tile unique *within its TileSet*.
 * @property image The pre-sliced ImageBitmap for this tile (optional, might be rendered on-the-fly).
 * @property properties Custom key-value data associated with this tile (e.g., "collisionType": "solid").
 */
@Serializable
data class Tile(
    val localId: Int,
    @Serializable(with = NullableImageBitmapSerializer::class) val image: ImageBitmap? = null,
    val properties: Map<String, String> = emptyMap()
)

/**
 * A collection of tiles, typically sliced from a single source image.
 * Each TileSet has its own inherent tile dimensions and shape.
 * @property id The unique identifier for this TileSet within the entire TileMap. (TSID)
 * @property name A descriptive name for the TileSet (e.g., "Grass Textures", "Character Sprites").
 * @property tileSize The pixel dimensions (width, height) of individual tiles *in this TileSet*.
 * @property tiles A map of local tile IDs to Tile objects that belong to this TileSet.
 * @property sourceImage The original ImageBitmap from which these tiles are derived.
 * @property tileShape The geometric shape of tiles in this TileSet (e.g., SQUARE, RECTANGLE).
 * @property columns The number of tile columns in the sourceImage.
 * @property rows The number of tile rows in the sourceImage.
 */
@Serializable
data class TileSet(
    val id: Int,
    val name: String,
    val tileSize: Pair<Int,Int>,
    val tiles: Map<Int, Tile>, // Keyed by Tile.localId
    @Serializable(with = NullableImageBitmapSerializer::class) val sourceImage: ImageBitmap? = null,
    val tileShape: TileShape, // Defines how tiles from this set are shaped
    val columns: Int,
    val rows: Int
) {
    val totalTiles: Int get() = rows * columns

    val sourceName = name //Original name will be the file name for the image, steal this before it can get renamed in the editor

    val isLoaded: Boolean
        get() = sourceImage != null && tileSize.first > 0 && tileSize.second > 0 && columns > 0 && rows > 0

    val tileWidth = tileSize.first
    val tileHeight = tileSize.second

    /**
     * Extracts a single tile's ImageBitmap from the sourceImage based on its local ID.
     */
    fun getBitmapForLocalId(localId: Int): ImageBitmap {
        if (sourceImage == null || columns == 0) {
            // Return a small, empty placeholder if the source image isn't available
            return ImageBitmap(1, 1)
        }
        val col = localId % columns
        val row = localId / columns

        // Ensure tile dimensions are at least 1 to avoid errors
        val safeTileWidth = tileWidth.coerceAtLeast(1)
        val safeTileHeight = tileHeight.coerceAtLeast(1)

        // Calculate the coordinates, ensuring they don't go out of the image bounds
        val readX = (col * safeTileWidth).coerceIn(0, sourceImage.width - safeTileWidth)
        val readY = (row * safeTileHeight).coerceIn(0, sourceImage.height - safeTileHeight)

        // Extract the sub-image for the tile.
        // This assumes you are using Skia for multiplatform image manipulation.
        // If you use a different library, you may need to adapt this part.
        return sourceImage
    }


}

/**
 * Defines the autotiling rules for a TerrainTile.
 * Each boolean indicates whether the corresponding corner/side should match the terrain.
 * true = must match, false = can be anything else (another terrain, empty, etc.)
 * Corners: topLeft, topRight, bottomLeft, bottomRight
 * Sides: top, left, right, bottom
 * Center: if true, this specific tile is part of the terrain's core,
 *         if false, it might be a variation/decoration that doesn't trigger transitions.
 */
@Serializable
data class AutotileRules(
    val topLeft: Boolean = true,
    val top: Boolean = true,
    val topRight: Boolean = true,
    val left: Boolean = true,
    val center: Boolean = true, // Determines if this tile is a "core" part of the terrain for autotiling
    val right: Boolean = true,
    val bottomLeft: Boolean = true,
    val bottom: Boolean = true,
    val bottomRight: Boolean = true,
    val tieBreaker: Float = 0.5f,
) {
    companion object {

        val CORE_TILE = AutotileRules(
            topLeft = false,
            topRight = false,
            top = false,
            left = false,
            right = false,
            bottomLeft = false,
            bottom = false,
            bottomRight = false,
        )
    }

    fun countMatchingRules(other: AutotileRules): Int {
        var count = 0
        if (topLeft == other.topLeft) count++
        if (top == other.top) count++
        if (topRight == other.topRight) count++
        if (left == other.left) count++
        if (center == other.center) count++
        if (right == other.right) count++
        if (bottomLeft == other.bottomLeft) count++
        if (bottom == other.bottom) count++
        if (bottomRight == other.bottomRight) count++
        return count
    }

    fun isRuleSet(x: Int, y: Int): Boolean {
        return when (y) {
            0 -> when (x) {
                0 -> topLeft
                1 -> top
                2 -> topRight
                else -> false
            }
            1 -> when (x) {
                0 -> left
                1 -> center
                2 -> right
                else -> false
            }
            2 -> when (x) {
                0 -> bottomLeft
                1 -> bottom
                2 -> bottomRight
                else -> false
            }
            else -> false
        }
    }


}

/**
 * Represents a tile within a Terrain, adding autotiling information.
 * @property localId The local ID of the tile, mapping to a Tile in the base TileSet.
 * @property autotileRules The 3x3 grid defining how this tile connects to neighbors.
 * @property isActive Determines if this tile is currently used in the terrain definition.
 */
@Serializable
data class TerrainTile(
    val localId: Int, // Corresponds to Tile.localId in the base TileSet
    val autotileRules: AutotileRules = AutotileRules.CORE_TILE,
    val isActive: Boolean = true // Whether this tile is considered for autotiling or part of the terrain
)

/**
 * Defines a terrain, which is a collection of TerrainTiles derived from a base TileSet.
 * Terrains are used for autotiling based on the rules defined in their TerrainTiles.
 * @property id Unique identifier for this Terrain within the TileMap.
 * @property name Descriptive name for the terrain.
 * @property baseTileSetId The ID of the TileSet that this terrain derives its tiles from.
 * @property terrainTiles A map of local tile IDs (from the base TileSet) to TerrainTile objects.
 *                        This map defines which tiles from the base set are part of this terrain
 *                        and their autotiling behavior.
 */
@Serializable
data class Terrain(
    val id: Int,
    val name: String,
    val baseTileSetId: Int,
    val terrainTiles: Map<Int, TerrainTile>, // Keyed by localId from the base TileSet
    val autoTileStrategy: AutotileRulePreset = AutotileRulePreset.MATCH_BOTH,
)

/**
 * A single layer of the tile map. Each layer defines its own grid dimensions,
 * the pixel size and shape of its tiles, and its rendering properties.
 *
 * @property id Unique identifier for this layer within the TileMap.
 * @property name Descriptive name for the layer (e.g., "Background", "Collision", "Player").
 * @property layerGridWidth Number of tiles horizontally in this layer\'s own grid.
 * @property layerGridHeight Number of tiles vertically in this layer\'s own grid.
 * @property tilePixelWidth The width of a single tile in this layer, in pixels.
 * @property tilePixelHeight The height of a single tile in this layer, in pixels.
 * @property tileShape The geometric shape of tiles in this layer.
 * @property data Array of Global Tile IDs (TGIDs) representing the tile data for this layer\'s grid.
 *                  The size of this array must be `layerGridWidth * layerGridHeight`.
 * @property isVisible Whether to render this layer.
 * @property opacity Blending opacity for this layer (0.0f is fully transparent, 1.0f is fully opaque).
 * @property offsetX Pixel offset for rendering this layer on the X-axis relative to the map\'s origin.
 * @property offsetY Pixel offset for rendering this layer on the Y-axis relative to the map\'s origin.
 * @property properties Custom key-value data associated with this layer (e.g., "parallaxFactor": 0.5).
 * @property terrainIds List of IDs for `Terrain` objects associated with this layer.
 */
@Serializable
data class MapLayer(
    val id: Int,
    val name: String,
    val layerGridWidth: Int,
    val layerGridHeight: Int,
    val tilePixelWidth: Int,
    val tilePixelHeight: Int,
    val tileShape: TileShape,
    val data: IntArray,
    val isVisible: Boolean = true,
    val opacity: Float = 1.0f,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    val properties: Map<String, String> = emptyMap(),
    val terrainIds: List<Int> = emptyList() // Changed from terrains: List<Terrain>
) {
    init {
        require(layerGridWidth > 0 && layerGridHeight > 0) {
            "Layer grid dimensions must be positive. Got width: $layerGridWidth, height: $layerGridHeight for layer \'$name\' (ID: $id)"
        }
        require(tilePixelWidth > 0 && tilePixelHeight > 0) {
            "Layer tile pixel dimensions must be positive. Got width: $tilePixelWidth, height: $tilePixelHeight for layer \'$name\' (ID: $id)"
        }
        require(data.size == layerGridWidth * layerGridHeight) {
            "Layer data array size (${data.size}) must match layerGridWidth ($layerGridWidth) * layerGridHeight ($layerGridHeight) = ${layerGridWidth * layerGridHeight} for layer \'$name\' (ID: $id)"
        }
        require(opacity in 0.0f..1.0f) {
            "Layer opacity must be between 0.0 and 1.0. Got $opacity for layer \'$name\' (ID: $id)"
        }
    }

    companion object {
        fun createEmpty(
            id: Int,
            name: String,
            layerGridWidth: Int,
            layerGridHeight: Int,
            tilePixelWidth: Int = DEFAULT_TILE_PIXEL_WIDTH,
            tilePixelHeight: Int = DEFAULT_TILE_PIXEL_HEIGHT,
            tileShape: TileShape = TileShape.SQUARE,
            offsetX: Int = 0,
            offsetY: Int = 0,
            isVisible: Boolean = true,
            opacity: Float = 1.0f
        ): MapLayer {
            return MapLayer(
                id = id,
                name = name,
                layerGridWidth = layerGridWidth.coerceAtLeast(1),
                layerGridHeight = layerGridHeight.coerceAtLeast(1),
                tilePixelWidth = tilePixelWidth.coerceAtLeast(1),
                tilePixelHeight = tilePixelHeight.coerceAtLeast(1),
                tileShape = tileShape,
                data = IntArray(layerGridWidth.coerceAtLeast(1) * layerGridHeight.coerceAtLeast(1)) { TileMap.EMPTY_TILE_ID },
                isVisible = isVisible,
                opacity = opacity.coerceIn(0.0f, 1.0f),
                offsetX = offsetX,
                offsetY = offsetY,
                terrainIds = emptyList() // Initialize terrainIds
            )
        }
    }

    // Calculated property for total pixel dimensions of this layer
    val layerPixelWidth: Int get() = layerGridWidth * tilePixelWidth
    val layerPixelHeight: Int get() = layerGridHeight * tilePixelHeight

    private fun getTileIndex(x: Int, y: Int): Int = y * layerGridWidth + x

    /** Returns the Global Tile ID (TGID) at the given (x,y) coordinates within this layer\'s grid.
     * Returns `TileMap.EMPTY_TILE_ID` if coordinates are out of bounds. */
    fun getTileId(x: Int, y: Int): Int {
        if (x < 0 || x >= layerGridWidth || y < 0 || y >= layerGridHeight) {
            return TileMap.EMPTY_TILE_ID
        }
        return data[getTileIndex(x, y)]
    }

    /** Returns a new MapLayer with the tile at (x,y) updated to `globalTileId`. */
    fun withTileAt(x: Int, y: Int, globalTileId: Int): MapLayer {
        if (x < 0 || x >= layerGridWidth || y < 0 || y >= layerGridHeight) return this
        val index = getTileIndex(x, y)
        if (data[index] == globalTileId) return this // No change needed

        val newData = data.copyOf()
        newData[index] = globalTileId
        return this.copy(data = newData)
    }

    /** Returns a new MapLayer with multiple tiles updated based on the `changes` list. */
    fun withTilesAt(changes: List<Triple<Int, Int, Int>> /* (x, y, globalTileId) */): MapLayer {
        if (changes.isEmpty()) return this

        val newData = data.copyOf()
        var actualChangesMade = false

        for ((x, y, newGlobalTileId) in changes) {
            if (x >= 0 && x < layerGridWidth && y >= 0 && y < layerGridHeight) {
                val index = getTileIndex(x, y)
                if (newData[index] != newGlobalTileId) {
                    newData[index] = newGlobalTileId
                    actualChangesMade = true
                }
            }
        }
        return if (actualChangesMade) this.copy(data = newData) else this
    }

    /** Creates a new MapLayer by resizing this layer\'s grid. Tile data is preserved where possible. */
    fun resized(newGridWidth: Int, newGridHeight: Int): MapLayer {
        val safeNewGridWidth = newGridWidth.coerceAtLeast(1)
        val safeNewGridHeight = newGridHeight.coerceAtLeast(1)

        if (safeNewGridWidth == this.layerGridWidth && safeNewGridHeight == this.layerGridHeight) return this

        val newLayerData = IntArray(safeNewGridWidth * safeNewGridHeight) { TileMap.EMPTY_TILE_ID }
        val copyWidth = min(this.layerGridWidth, safeNewGridWidth)
        val copyHeight = min(this.layerGridHeight, safeNewGridHeight)

        for (y_idx in 0 until copyHeight) {
            for (x_idx in 0 until copyWidth) {
                newLayerData[y_idx * safeNewGridWidth + x_idx] = getTileId(x_idx, y_idx)
            }
        }
        return this.copy(
            layerGridWidth = safeNewGridWidth,
            layerGridHeight = safeNewGridHeight,
            data = newLayerData
        )
    }

    /** Returns a new MapLayer with updated properties. */
    fun withProperties(
        newName: String? = null,
        newTilePixelWidth: Int? = null,
        newTilePixelHeight: Int? = null,
        newTileShape: TileShape? = null,
        newOffsetX: Int? = null,
        newOffsetY: Int? = null,
        newIsVisible: Boolean? = null,
        newOpacity: Float? = null,
        newCustomProperties: Map<String, String>? = null,
        newTerrainIds: List<Int>? = null // Added for modifying terrainIds
    ): MapLayer {
        return this.copy(
            name = newName ?: this.name,
            tilePixelWidth = newTilePixelWidth?.coerceAtLeast(1) ?: this.tilePixelWidth,
            tilePixelHeight = newTilePixelHeight?.coerceAtLeast(1) ?: this.tilePixelHeight,
            tileShape = newTileShape ?: this.tileShape,
            offsetX = newOffsetX ?: this.offsetX,
            offsetY = newOffsetY ?: this.offsetY,
            isVisible = newIsVisible ?: this.isVisible,
            opacity = newOpacity?.coerceIn(0.0f, 1.0f) ?: this.opacity,
            properties = newCustomProperties ?: this.properties,
            terrainIds = newTerrainIds ?: this.terrainIds // Ensure terrainIds are copied or updated
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        other as MapLayer
        return id == other.id && name == other.name && layerGridWidth == other.layerGridWidth &&
                layerGridHeight == other.layerGridHeight && tilePixelWidth == other.tilePixelWidth &&
                tilePixelHeight == other.tilePixelHeight && tileShape == other.tileShape &&
                isVisible == other.isVisible && opacity == other.opacity &&
                offsetX == other.offsetX && offsetY == other.offsetY &&
                properties == other.properties && data.contentEquals(other.data) &&
                terrainIds == other.terrainIds // Include terrainIds in equality check
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + name.hashCode()
        result = 31 * result + layerGridWidth
        result = 31 * result + layerGridHeight
        result = 31 * result + tilePixelWidth
        result = 31 * result + tilePixelHeight
        result = 31 * result + tileShape.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + isVisible.hashCode()
        result = 31 * result + opacity.hashCode()
        result = 31 * result + offsetX
        result = 31 * result + offsetY
        result = 31 * result + properties.hashCode()
        result = 31 * result + terrainIds.hashCode() // Include terrainIds in hash code
        return result
    }
}

/**
 * Represents the entire tile map, acting as a container for layers and globally available TileSets.
 * The map's canvas size is derived from its layers.
 *
 * @property mapName The descriptive name of the map (e.g., "Level 1", "World Map").
 * @property defaultNewLayerGridWidth The default width (in tiles) for newly created layers.
 * @property defaultNewLayerGridHeight The default height (in tiles) for newly created layers.
 * @property layers List of `MapLayer` objects that constitute this map, rendered in order.
 * @property tileSets A map of TileSet IDs (TSIDs) to `TileSet` objects, globally available.
 * @property terrains A map of Terrain IDs to `Terrain` objects, globally available.
 * @property properties Custom key-value data for the entire map (e.g., "backgroundColor": "#FF000000").
 * @property nextTileSetIdCounter Counter for generating unique IDs for new TileSets.
 * @property nextLayerIdCounter Counter for generating unique IDs for new MapLayers.
 * @property nextTerrainIdCounter Counter for generating unique IDs for new Terrains.
 * @property activeLayerId The ID of the currently active/selected layer for editing. Can be null.
 */
@Serializable
data class TileMap(
    val id: Int,
    val mapName: String = "Untitled Map",
    val defaultNewLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
    val defaultNewLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT,
    val mapHeight: Int = DEFAULT_LAYER_GRID_HEIGHT * DEFAULT_TILE_PIXEL_HEIGHT,
    val mapWidth: Int = DEFAULT_LAYER_GRID_WIDTH * DEFAULT_TILE_PIXEL_WIDTH,
    val layers: List<MapLayer> = emptyList(),
    val tileSets: Map<Int, TileSet> = emptyMap(),
    val terrains: Map<Int, Terrain> = emptyMap(), // Added terrains
    val properties: Map<String, String> = emptyMap(),
    val nextTileSetIdCounter: Int = 0,
    val nextLayerIdCounter: Int = 0,
    val nextTerrainIdCounter: Int = 0, // Added nextTerrainIdCounter
    val activeLayerId: Int? = null
) {
    init {
        require(defaultNewLayerGridWidth > 0) { "Default new layer grid width must be positive." }
        require(defaultNewLayerGridHeight > 0) { "Default new layer grid height must be positive." }
    }

    companion object {
        const val EMPTY_TILE_ID: Int = -1 // Sentinel for an empty or no tile

        fun createEmpty(
            id: Int,
            mapName: String = "New Map",
            initialDefaultNewLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
            initialDefaultNewLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT,
        ): TileMap {
            return TileMap(
                id = id,
                mapName = mapName,
                defaultNewLayerGridWidth = initialDefaultNewLayerGridWidth.coerceAtLeast(1),
                defaultNewLayerGridHeight = initialDefaultNewLayerGridHeight.coerceAtLeast(1),
                layers = emptyList(),
                tileSets = emptyMap(), // Initialize tileSets
                terrains = emptyMap(), // Initialize terrains
                nextLayerIdCounter = 0,
                nextTileSetIdCounter = 0, // Initialize nextTileSetIdCounter
                nextTerrainIdCounter = 0, // Initialize nextTerrainIdCounter
                activeLayerId = null
            )
        }
    }

    // --- Accessors ---
    fun getLayerById(layerId: Int): MapLayer? = layers.find { it.id == layerId }
    fun getActiveLayer(): MapLayer? = activeLayerId?.let { getLayerById(it) }
    fun findTileSet(tileSetId: Int): TileSet? = tileSets[tileSetId]

    // --- Modifiers (return new TileMap instances) ---
    fun withActiveLayer(layerId: Int?): TileMap {
        return if (layerId == null || layers.any { it.id == layerId }) {
            this.copy(activeLayerId = layerId)
        } else {
            this
        }
    }

    fun withTileAt(layerId: Int, x: Int, y: Int, newGlobalTileId: Int): TileMap {
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) return this
        val targetLayer = layers[layerIndex]
        val updatedLayer = targetLayer.withTileAt(x, y, newGlobalTileId)
        if (updatedLayer === targetLayer) return this
        val updatedLayers = layers.toMutableList().apply { this[layerIndex] = updatedLayer }
        return this.copy(layers = updatedLayers.toList())
    }

    fun withTilesAt(layerId: Int, changes: List<Triple<Int, Int, Int>>): TileMap {
        if (changes.isEmpty()) return this
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) return this
        val targetLayer = layers[layerIndex]
        val updatedLayer = targetLayer.withTilesAt(changes)
        if (updatedLayer === targetLayer) return this
        val newLayers = layers.toMutableList().apply { this[layerIndex] = updatedLayer }
        return this.copy(layers = newLayers.toList())
    }

    fun withNewLayer(
        name: String,
        tilePixelWidth: Int = DEFAULT_TILE_PIXEL_WIDTH,
        tilePixelHeight: Int = DEFAULT_TILE_PIXEL_HEIGHT,
        tileShape: TileShape = TileShape.SQUARE,
        offsetX: Int = 0,
        offsetY: Int = 0,
        isVisible: Boolean = true,
        opacity: Float = 1.0f,
        makeActive: Boolean = true
    ): TileMap {
        val newLayerId = this.nextLayerIdCounter
        val newGridWidth = min(this.defaultNewLayerGridWidth, this.mapWidth / tilePixelWidth)
        val newGridHeight = min(this.defaultNewLayerGridHeight, this.mapHeight / tilePixelHeight)
        val newLayer = MapLayer.createEmpty(
            id = newLayerId, name = name,
            layerGridWidth = newGridWidth,
            layerGridHeight = newGridHeight,
            tilePixelWidth = tilePixelWidth, tilePixelHeight = tilePixelHeight, tileShape = tileShape,
            offsetX = offsetX, offsetY = offsetY, isVisible = isVisible, opacity = opacity
        )
        val updatedLayers = layers + newLayer
        return this.copy(
            layers = updatedLayers,
            nextLayerIdCounter = newLayerId + 1,
            activeLayerId = if (makeActive) newLayerId else this.activeLayerId
        )
    }

    fun withoutLayer(layerId: Int): TileMap {
        if (layers.none { it.id == layerId }) return this
        val updatedLayers = layers.filterNot { it.id == layerId }
        var newActiveLayerId = this.activeLayerId
        if (newActiveLayerId == layerId) {
            newActiveLayerId = updatedLayers.firstOrNull()?.id
        }
        val updatedLayersWithPotentiallyRemovedTerrains = updatedLayers.map { layer ->
            val terrainsToKeep = layer.terrainIds.filter { terrainId ->
                terrains.containsKey(terrainId) // Check if terrain still exists globally
            }
            if (terrainsToKeep.size != layer.terrainIds.size) {
                layer.copy(terrainIds = terrainsToKeep)
            } else {
                layer
            }
        }
        // Also consider removing terrains from the global map if no layers reference them anymore
        val allReferencedTerrainIds = updatedLayersWithPotentiallyRemovedTerrains.flatMap { it.terrainIds }.toSet()
        val updatedGlobalTerrains = terrains.filterKeys { it in allReferencedTerrainIds }


        return this.copy(
            layers = updatedLayersWithPotentiallyRemovedTerrains,
            activeLayerId = newActiveLayerId,
            terrains = updatedGlobalTerrains // Prune unreferenced terrains
        )
    }

    fun withoutTerrains(terrainIdsToRemove: Set<Int>): TileMap {
        if (terrainIdsToRemove.none { terrains.containsKey(it) }) return this

        val updatedTerrainsGlobal = terrains - terrainIdsToRemove
        val updatedLayers = layers.map { layer ->
            val newLayerTerrainIds = layer.terrainIds.filterNot { terrainIdsToRemove.contains(it) }
            if (newLayerTerrainIds.size != layer.terrainIds.size) {
                layer.copy(terrainIds = newLayerTerrainIds)
            } else {
                layer
            }
        }
        // If the active terrain was one of those removed, the ViewModel should handle resetting it.
        // This function focuses on the TileMap data integrity.
        return this.copy(terrains = updatedTerrainsGlobal, layers = updatedLayers.toList())
    }

    fun withUpdatedLayerProperties(
        layerId: Int,
        newName: String? = null,
        newLayerGridWidth: Int? = null,
        newLayerGridHeight: Int? = null,
        newTilePixelWidth: Int? = null,
        newTilePixelHeight: Int? = null,
        newTileShape: TileShape? = null,
        newOffsetX: Int? = null,
        newOffsetY: Int? = null,
        newIsVisible: Boolean? = null,
        newOpacity: Float? = null,
        newCustomProperties: Map<String, String>? = null,
        newTerrainIds: List<Int>? = null // Added for modifying terrainIds
    ): TileMap {
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) return this

        var targetLayer = layers[layerIndex]
        var layerWasModified = false

        if ((newLayerGridWidth != null && newLayerGridWidth != targetLayer.layerGridWidth) ||
            (newLayerGridHeight != null && newLayerGridHeight != targetLayer.layerGridHeight)
        ) {
            targetLayer = targetLayer.resized(
                newGridWidth = newLayerGridWidth ?: targetLayer.layerGridWidth,
                newGridHeight = newLayerGridHeight ?: targetLayer.layerGridHeight
            )
            layerWasModified = true
        }

        val originalPropertiesLayer = targetLayer
        targetLayer = targetLayer.withProperties(
            newName = newName, newTilePixelWidth = newTilePixelWidth, newTilePixelHeight = newTilePixelHeight,
            newTileShape = newTileShape, newOffsetX = newOffsetX, newOffsetY = newOffsetY,
            newIsVisible = newIsVisible, newOpacity = newOpacity, newCustomProperties = newCustomProperties,
            newTerrainIds = newTerrainIds // Pass through terrainIds
        )
        if (targetLayer !== originalPropertiesLayer) {
            layerWasModified = true
        }

        if (!layerWasModified) return this

        val updatedLayers = layers.toMutableList().apply { this[layerIndex] = targetLayer }
        return this.copy(layers = updatedLayers.toList())
    }

    fun withTileSet(tileSet: TileSet): TileMap {
        val updatedTileSets = this.tileSets.toMutableMap()
        updatedTileSets[tileSet.id] = tileSet
        return this.copy(
            tileSets = updatedTileSets.toMap(),
            nextTileSetIdCounter = maxOf(this.nextTileSetIdCounter, tileSet.id + 1)
        )
    }

    fun withReorderedLayers(layerOrder: List<Int>): TileMap {
        if (layerOrder.size != layers.size || layerOrder.toSet() != layers.map { it.id }.toSet()) {
            return this
        }
        val reorderedLayers = layerOrder.mapNotNull { id -> layers.find { it.id == id } }
        return this.copy(layers = reorderedLayers)
    }

    // --- Terrain specific modifiers ---
    fun withTerrain(terrain: Terrain): TileMap {
        val updatedTerrains = this.terrains.toMutableMap()
        updatedTerrains[terrain.id] = terrain
        return this.copy(
            terrains = updatedTerrains.toMap(),
            nextTerrainIdCounter = maxOf(this.nextTerrainIdCounter, terrain.id + 1)
        )
    }

    fun withoutTerrain(terrainId: Int, layerIdToUpdate: Int? = null): TileMap {
        if (!terrains.containsKey(terrainId)) return this
        val updatedTerrains = terrains - terrainId

        val updatedLayers = layers.map { layer ->
            if (layerIdToUpdate == null || layer.id == layerIdToUpdate) { // Update all layers or a specific one
                if (layer.terrainIds.contains(terrainId)) {
                    layer.copy(terrainIds = layer.terrainIds - terrainId)
                } else {
                    layer
                }
            } else {
                layer
            }
        }
        return this.copy(terrains = updatedTerrains, layers = updatedLayers)
    }

    fun withTerrainAddedToLayer(layerId: Int, terrain: Terrain): TileMap {
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) {
             println("TileMap.withTerrainAddedToLayer: Layer ID $layerId not found. Returning original map.") // Debug
            return this // Layer not found
        }

        // Add terrain to global map
        val updatedTerrainsGlobal = terrains + (terrain.id to terrain)

        // Add terrain ID to the layer
        val targetLayer = layers[layerIndex]
        val updatedLayerTerrainIds = targetLayer.terrainIds.toMutableList().apply {
            if (!contains(terrain.id)) add(terrain.id)
        }
        val updatedLayer = targetLayer.copy(terrainIds = updatedLayerTerrainIds.toList())

        val updatedLayers = layers.toMutableList().apply { this[layerIndex] = updatedLayer }

        val newNextTerrainIdCounter = maxOf(this.nextTerrainIdCounter, terrain.id + 1)

        // --- DEBUG PRINTLN STATEMENTS ---
         println("TileMap.withTerrainAddedToLayer: Adding Terrain ID ${terrain.id} ('${terrain.name}') to Layer ID $layerId ('${targetLayer.name}')")
         println("TileMap.withTerrainAddedToLayer: Before update - map.terrains.keys: ${this.terrains.keys}, layer.terrainIds: ${targetLayer.terrainIds}, nextTerrainIdCounter: ${this.nextTerrainIdCounter}")
         println("TileMap.withTerrainAddedToLayer: After update - updatedTerrainsGlobal.keys: ${updatedTerrainsGlobal.keys}, updatedLayer.terrainIds: ${updatedLayer.terrainIds}, newNextTerrainIdCounter: $newNextTerrainIdCounter")
        // --- END DEBUG ---

        return this.copy(
            terrains = updatedTerrainsGlobal,
            layers = updatedLayers.toList(),
            nextTerrainIdCounter = newNextTerrainIdCounter
        )
    }

    fun cullOutOfBoundsTiles(): TileMap {
        val culledLayers = mutableListOf<MapLayer>()
        var wasChanged = false

        for (layer in layers) {
            // Calculate the intersection of the layer and the map
            val intersectLeft = maxOf(0, layer.offsetX)
            val intersectTop = maxOf(0, layer.offsetY)
            val intersectRight = minOf(this.mapWidth, layer.offsetX + layer.layerGridWidth * layer.tilePixelWidth)
            val intersectBottom = minOf(this.mapHeight, layer.offsetY + layer.layerGridHeight * layer.tilePixelHeight)

            // Calculate intersection dimensions
            val intersectWidth = intersectRight - intersectLeft
            val intersectHeight = intersectBottom - intersectTop

            // If there's no intersection, the layer is entirely outside the map. Discard it.
            if (intersectWidth <= 0 || intersectHeight <= 0) {
                wasChanged = true // A layer is being removed
                continue // Skip to the next layer
            }

            // --- The layer is at least partially visible ---

            // Calculate which tile columns/rows to start and end with in the original data grid
            val startCol = if (layer.offsetX < 0) -layer.offsetX / layer.tilePixelWidth else 0
            val startRow = if (layer.offsetY < 0) -layer.offsetY / layer.tilePixelHeight else 0

            // Calculate the new grid dimensions based on the visible intersection
            val newGridWidth = intersectWidth / layer.tilePixelWidth
            val newGridHeight = intersectHeight / layer.tilePixelHeight

            // Check if resizing or offsetting is needed
            val needsResize = newGridWidth != layer.layerGridWidth || newGridHeight != layer.layerGridHeight
            val needsReposition = layer.offsetX < 0 || layer.offsetY < 0

            if (!needsResize && !needsReposition) {
                // No changes needed for this layer, add it and continue
                culledLayers.add(layer)
                continue
            }

            wasChanged = true // A layer will be modified

            // Create a new data array for the smaller grid
            val newData = IntArray(newGridWidth * newGridHeight) { EMPTY_TILE_ID }

            // Copy the relevant tile data from the old grid to the new one
            for (y in 0 until newGridHeight) {
                for (x in 0 until newGridWidth) {
                    val oldX = startCol + x
                    val oldY = startRow + y

                    // Ensure we don't read outside the old data bounds
                    if (oldX < layer.layerGridWidth && oldY < layer.layerGridHeight) {
                        val oldIndex = oldY * layer.layerGridWidth + oldX
                        val newIndex = y * newGridWidth + x
                        newData[newIndex] = layer.data[oldIndex]
                    }
                }
            }

            // Create the updated layer with new dimensions, offset, and data
            val updatedLayer = layer.copy(
                layerGridWidth = newGridWidth,
                layerGridHeight = newGridHeight,
                offsetX = intersectLeft,
                offsetY = intersectTop,
                data = newData
            )
            culledLayers.add(updatedLayer)
        }

        // If no layers were removed or modified, return the original instance
        if (!wasChanged) {
            return this
        }

        // Handle the active layer ID in case the active layer was removed
        var newActiveLayerId = this.activeLayerId
        if (activeLayerId != null && culledLayers.none { it.id == activeLayerId }) {
            newActiveLayerId = culledLayers.firstOrNull()?.id
        }

        return this.copy(layers = culledLayers, activeLayerId = newActiveLayerId)
    }

}


/**
 * Helper to toggle a specific rule in the 3x3 grid and return new AutotileRules.
 */
fun AutotileRules.toggleRule(ruleX: Int, ruleY: Int): AutotileRules {
    return when (ruleY) {
        0 -> when (ruleX) {
            0 -> this.copy(topLeft = !this.topLeft)
            1 -> this.copy(top = !this.top)
            2 -> this.copy(topRight = !this.topRight)
            else -> this
        }
        1 -> when (ruleX) {
            0 -> this.copy(left = !this.left)
            1 -> this.copy(center = !this.center)
            2 -> this.copy(right = !this.right)
            else -> this
        }
        2 -> when (ruleX) {
            0 -> this.copy(bottomLeft = !this.bottomLeft)
            1 -> this.copy(bottom = !this.bottom)
            2 -> this.copy(bottomRight = !this.bottomRight)
            else -> this
        }
        else -> this
    }
}
