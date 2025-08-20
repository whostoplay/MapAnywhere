// In /home/azea/Documents/Projects/Map Anywhere/composeApp/src/commonMain/kotlin/org/menagerie/tilemap/model/TileMap.kt
package org.menagerie.tilemap.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

// --- Global Constants for Tile ID composition ---
const val TILESET_ID_BITS = 8
const val LOCAL_TILE_ID_BITS = 16 // Allows for up to 65536 local tiles per tileset
const val LOCAL_TILE_ID_MASK = (1 shl LOCAL_TILE_ID_BITS) - 1

// --- Default values ---
const val DEFAULT_TILE_PIXEL_WIDTH = 32
const val DEFAULT_TILE_PIXEL_HEIGHT = 32
const val DEFAULT_LAYER_GRID_WIDTH = 64 // Default new layer width in tiles
const val DEFAULT_LAYER_GRID_HEIGHT = 64 // Default new layer height in tiles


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
 * Represents a single, unique tile definition within a TileSet.
 * @property localId The identifier for this tile unique *within its TileSet*.
 * @property image The pre-sliced ImageBitmap for this tile (optional, might be rendered on-the-fly).
 * @property properties Custom key-value data associated with this tile (e.g., "collisionType": "solid").
 */
data class Tile(
    val localId: Int,
    val image: ImageBitmap? = null, // Optional, can be derived at render time
    val properties: Map<String, Any> = emptyMap()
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
data class TileSet(
    val id: Int,
    val name: String,
    val tileSize: IntSize,
    val tiles: Map<Int, Tile>, // Keyed by Tile.localId
    val sourceImage: ImageBitmap?, // Null if not loaded or if tiles are defined abstractly
    val tileShape: TileShape, // Defines how tiles from this set are shaped
    val columns: Int,
    val rows: Int
) {
    val totalTiles: Int get() = rows * columns

    val isLoaded: Boolean
        get() = sourceImage != null && tileSize.width > 0 && tileSize.height > 0 && columns > 0 && rows > 0

    fun getTileByLocalId(localId: Int): Tile? = tiles[localId]
}

/**
 * Placeholder for Terrain data.
 * @property id Unique identifier for this terrain within its layer.
 * @property name Descriptive name for the terrain.
 */
data class Terrain(
    val id: Int,
    val name: String
    // Future properties like associated tiles, rules, etc. can be added here
)

/**
 * A single layer of the tile map. Each layer defines its own grid dimensions,
 * the pixel size and shape of its tiles, and its rendering properties.
 *
 * @property id Unique identifier for this layer within the TileMap.
 * @property name Descriptive name for the layer (e.g., "Background", "Collision", "Player").
 * @property layerGridWidth Number of tiles horizontally in this layer's own grid.
 * @property layerGridHeight Number of tiles vertically in this layer's own grid.
 * @property tilePixelWidth The width of a single tile in this layer, in pixels.
 * @property tilePixelHeight The height of a single tile in this layer, in pixels.
 * @property tileShape The geometric shape of tiles in this layer.
 * @property data Array of Global Tile IDs (TGIDs) representing the tile data for this layer's grid.
 *                  The size of this array must be `layerGridWidth * layerGridHeight`.
 * @property isVisible Whether to render this layer.
 * @property opacity Blending opacity for this layer (0.0f is fully transparent, 1.0f is fully opaque).
 * @property offsetX Pixel offset for rendering this layer on the X-axis relative to the map's origin.
 * @property offsetY Pixel offset for rendering this layer on the Y-axis relative to the map's origin.
 * @property properties Custom key-value data associated with this layer (e.g., "parallaxFactor": 0.5).
 * @property terrains List of `Terrain` objects belonging to this layer.
 */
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
    val properties: Map<String, Any> = emptyMap(),
    val terrains: List<Terrain> = emptyList()
) {
    init {
        require(layerGridWidth > 0 && layerGridHeight > 0) {
            "Layer grid dimensions must be positive. Got width: $layerGridWidth, height: $layerGridHeight for layer '$name' (ID: $id)"
        }
        require(tilePixelWidth > 0 && tilePixelHeight > 0) {
            "Layer tile pixel dimensions must be positive. Got width: $tilePixelWidth, height: $tilePixelHeight for layer '$name' (ID: $id)"
        }
        require(data.size == layerGridWidth * layerGridHeight) {
            "Layer data array size (${data.size}) must match layerGridWidth ($layerGridWidth) * layerGridHeight ($layerGridHeight) = ${layerGridWidth * layerGridHeight} for layer '$name' (ID: $id)"
        }
        require(opacity in 0.0f..1.0f) {
            "Layer opacity must be between 0.0 and 1.0. Got $opacity for layer '$name' (ID: $id)"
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
                terrains = emptyList() // Initialize terrains
            )
        }
    }

    // Calculated property for total pixel dimensions of this layer
    val layerPixelWidth: Int get() = layerGridWidth * tilePixelWidth
    val layerPixelHeight: Int get() = layerGridHeight * tilePixelHeight

    private fun getTileIndex(x: Int, y: Int): Int = y * layerGridWidth + x

    /** Returns the Global Tile ID (TGID) at the given (x,y) coordinates within this layer's grid.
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

    /** Creates a new MapLayer by resizing this layer's grid. Tile data is preserved where possible. */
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
        newCustomProperties: Map<String, Any>? = null
        // newTerrains: List<Terrain>? = null // Not adding a direct modifier for terrains here yet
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
            terrains = this.terrains // Ensure terrains are copied; explicit modification will be handled elsewhere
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
                terrains == other.terrains // Include terrains in equality check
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
        result = 31 * result + terrains.hashCode() // Include terrains in hash code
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
 * @property properties Custom key-value data for the entire map (e.g., "backgroundColor": "#FF000000").
 * @property nextTileSetIdCounter Counter for generating unique IDs for new TileSets.
 * @property nextLayerIdCounter Counter for generating unique IDs for new MapLayers.
 * @property activeLayerId The ID of the currently active/selected layer for editing. Can be null.
 */
data class TileMap(
    val mapName: String = "Untitled Map",
    // canvasPixelWidth and canvasPixelHeight are now derived, see extension properties below
    val defaultNewLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
    val defaultNewLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT,
    val layers: List<MapLayer> = emptyList(),
    val tileSets: Map<Int, TileSet> = emptyMap(),
    val properties: Map<String, Any> = emptyMap(),
    val nextTileSetIdCounter: Int = 0,
    val nextLayerIdCounter: Int = 0,
    val activeLayerId: Int? = null
) {
    init {
        // Validation for canvasPixelWidth/Height removed as they are derived
        require(defaultNewLayerGridWidth > 0) { "Default new layer grid width must be positive." }
        require(defaultNewLayerGridHeight > 0) { "Default new layer grid height must be positive." }
    }

    companion object {
        const val EMPTY_TILE_ID: Int = -1 // Sentinel for an empty or no tile

        fun createEmpty(
            mapName: String = "New Map",
            initialDefaultNewLayerGridWidth: Int = DEFAULT_LAYER_GRID_WIDTH,
            initialDefaultNewLayerGridHeight: Int = DEFAULT_LAYER_GRID_HEIGHT,
        ): TileMap {
            // --- MODIFICATION START ---
            // val initialLayerId = 0 // Removed
            // val initialLayer = MapLayer.createEmpty( // Removed
            //     id = initialLayerId,
            //     name = "Layer 0",
            //     layerGridWidth = initialDefaultNewLayerGridWidth,
            //     layerGridHeight = initialDefaultNewLayerGridHeight,
            // )

            return TileMap(
                mapName = mapName,
                defaultNewLayerGridWidth = initialDefaultNewLayerGridWidth.coerceAtLeast(1),
                defaultNewLayerGridHeight = initialDefaultNewLayerGridHeight.coerceAtLeast(1),
                layers = emptyList(), // Start with no layers
                nextLayerIdCounter = 0, // Next available layer ID will be 0
                activeLayerId = null    // No active layer initially
            )
            // --- MODIFICATION END ---
        }
    }

    // --- Accessors ---
    fun getLayerById(layerId: Int): MapLayer? = layers.find { it.id == layerId }
    fun getActiveLayer(): MapLayer? = activeLayerId?.let { getLayerById(it) }
    fun findTileSet(tileSetId: Int): TileSet? = tileSets[tileSetId]

    /** Retrieves the TileSet and Tile definition for a TGID from a specific layer's coordinates. */
    fun getTileAndSetFromLayerCoordinates(layerId: Int, xInLayer: Int, yInLayer: Int): Pair<TileSet?, Tile?>? {
        val layer = getLayerById(layerId) ?: return null
        val globalTileId = layer.getTileId(xInLayer, yInLayer)
        if (globalTileId == EMPTY_TILE_ID) return null

        val tsId = extractTileSetId(globalTileId)
        val localTileId = extractLocalTileId(globalTileId)

        if (tsId == -1 || localTileId == -1) return null // Should not happen if TGID is valid

        val tileSet = tileSets[tsId]
        val tile = tileSet?.getTileByLocalId(localTileId)
        return Pair(tileSet, tile)
    }

    // --- Modifiers (return new TileMap instances) ---

    fun withActiveLayer(layerId: Int?): TileMap {
        return if (layerId == null || layers.any { it.id == layerId }) {
            this.copy(activeLayerId = layerId)
        } else {
            this // Or: this.copy(activeLayerId = null) to explicitly deactivate
        }
    }

    /** Updates the map's default grid dimensions for new layers. */
    fun withDefaultNewLayerGridDimensions(newGridWidth: Int, newGridHeight: Int): TileMap {
        return this.copy(
            defaultNewLayerGridWidth = newGridWidth.coerceAtLeast(1),
            defaultNewLayerGridHeight = newGridHeight.coerceAtLeast(1)
        )
    }

    /** Places or updates a single tile on a specific layer. */
    fun withTileAt(layerId: Int, x: Int, y: Int, newGlobalTileId: Int): TileMap {
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) return this // Layer not found
        val targetLayer = layers[layerIndex]
        val updatedLayer = targetLayer.withTileAt(x, y, newGlobalTileId)
        if (updatedLayer === targetLayer) return this // No change
        val updatedLayers = layers.toMutableList().apply { this[layerIndex] = updatedLayer }
        return this.copy(layers = updatedLayers.toList())
    }

    /** Places or updates multiple tiles on a specific layer. */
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

    /** Adds a new layer to the map, using the map's defaultNewLayerGridWidth/Height. */
    fun withNewLayer(
        name: String,
        // layerGridWidth and layerGridHeight are now taken from map defaults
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
        val newLayer = MapLayer.createEmpty(
            id = newLayerId, name = name,
            layerGridWidth = this.defaultNewLayerGridWidth, // Use map default
            layerGridHeight = this.defaultNewLayerGridHeight, // Use map default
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

    /** Removes a layer from the map by its ID. */
    fun withoutLayer(layerId: Int): TileMap {
        if (layers.none { it.id == layerId }) return this // Layer not found
        val updatedLayers = layers.filterNot { it.id == layerId }
        var newActiveLayerId = this.activeLayerId
        if (newActiveLayerId == layerId) {
            newActiveLayerId = updatedLayers.firstOrNull()?.id // Activate next available, or null
        }
        return this.copy(
            layers = updatedLayers,
            activeLayerId = newActiveLayerId
        )
    }

    /** Updates specified properties of a layer, including potentially resizing its grid. */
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
        newCustomProperties: Map<String, Any>? = null
    ): TileMap {
        val layerIndex = layers.indexOfFirst { it.id == layerId }
        if (layerIndex == -1) return this

        var targetLayer = layers[layerIndex]
        var layerWasModified = false

        // Handle grid resize first if dimensions are changing
        if ((newLayerGridWidth != null && newLayerGridWidth != targetLayer.layerGridWidth) ||
            (newLayerGridHeight != null && newLayerGridHeight != targetLayer.layerGridHeight)
        ) {
            targetLayer = targetLayer.resized(
                newGridWidth = newLayerGridWidth ?: targetLayer.layerGridWidth,
                newGridHeight = newLayerGridHeight ?: targetLayer.layerGridHeight
            )
            layerWasModified = true
        }

        // Apply other property changes
        val originalPropertiesLayer = targetLayer
        targetLayer = targetLayer.withProperties(
            newName = newName, newTilePixelWidth = newTilePixelWidth, newTilePixelHeight = newTilePixelHeight,
            newTileShape = newTileShape, newOffsetX = newOffsetX, newOffsetY = newOffsetY,
            newIsVisible = newIsVisible, newOpacity = newOpacity, newCustomProperties = newCustomProperties
        )
        if (targetLayer !== originalPropertiesLayer) {
            layerWasModified = true
        }

        if (!layerWasModified) return this

        val updatedLayers = layers.toMutableList().apply { this[layerIndex] = targetLayer }
        return this.copy(layers = updatedLayers.toList())
    }

    /** Adds or updates a TileSet in the map. */
    fun withTileSet(tileSet: TileSet): TileMap {
        val updatedTileSets = this.tileSets.toMutableMap()
        updatedTileSets[tileSet.id] = tileSet // Assumes tileSet.id is correctly managed
        return this.copy(
            tileSets = updatedTileSets.toMap(),
            // Ensure nextTileSetIdCounter is always ahead if adding a new one with a new ID
            nextTileSetIdCounter = maxOf(this.nextTileSetIdCounter, tileSet.id + 1)
        )
    }

    /** Removes a TileSet from the map. Does not automatically clean up TGIDs in layers. */
    fun withoutTileSet(tileSetId: Int): TileMap {
        if (!tileSets.containsKey(tileSetId)) return this
        val updatedTileSets = tileSets - tileSetId
        return this.copy(tileSets = updatedTileSets)
    }

    /** Changes the order of layers. `layerOrder` is a list of layer IDs in the new desired order. */
    fun withReorderedLayers(layerOrder: List<Int>): TileMap {
        if (layerOrder.size != layers.size || layerOrder.toSet() != layers.map { it.id }.toSet()) {
            // Invalid order: either wrong number of layers or mismatched IDs.
            return this
        }
        val reorderedLayers = layerOrder.mapNotNull { id -> layers.find { it.id == id } }
        return this.copy(layers = reorderedLayers)
    }
}

// --- Extension properties for calculated canvas size ---

/**
 * Calculated width of the map canvas in pixels.
 * This is the maximum pixel width of any visible layer, including its X offset.
 * Returns a minimum of 1 if there are no layers or no visible layers.
 */
val TileMap.canvasPixelWidth: Int
    get() = layers.filter { it.isVisible }
        .maxOfOrNull { it.layerPixelWidth + it.offsetX }?.coerceAtLeast(1) ?: 1

/**
 * Calculated height of the map canvas in pixels.
 * This is the maximum pixel height of any visible layer, including its Y offset.
 * Returns a minimum of 1 if there are no layers or no visible layers.
 */
val TileMap.canvasPixelHeight: Int
    get() = layers.filter { it.isVisible }
        .maxOfOrNull { it.layerPixelHeight + it.offsetY }?.coerceAtLeast(1) ?: 1
