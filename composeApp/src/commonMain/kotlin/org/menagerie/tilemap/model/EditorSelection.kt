package org.menagerie.tilemap.model
// Assuming TileMap, TileSet, and TileShape are accessible from this package or via imports

data class LayerProperties(val name: String, val isVisible: Boolean, val layerId: Int)

data class TilesetProperties(
    val name: String,
    // Consider adding id here if the property panel needs to reference it for actions
    // val id: Int,
    val sourceImageName: String, // May need to derive this or store it if TileSet itself doesn't have it directly accessible in a user-friendly way
    val tileCount: Int,
    val tileWidth: Int,
    val tileHeight: Int
)

data class TileInstanceProperties(
    val globalTileID: Int, // It might be more useful to have the TGID
    // val localTileIDInTileset: Int, // Derived from globalTileID
    // val tileSetId: Int, // Derived from globalTileID
    val x: Int, // x-coordinate in its layer
    val y: Int, // y-coordinate in its layer
    val layerId: Int
)


sealed interface EditorSelection {
    data class MapSelected(val tileMap: TileMap) : EditorSelection
    data class LayerSelected(val layer: LayerProperties) : EditorSelection
    data class TileSetSelected(val tileset: TileSet) : EditorSelection // Pass the full TileSet
    data class TileInstanceSelected(val tileInstance: TileInstanceProperties) : EditorSelection
}

sealed interface PropertyUpdateAction {
    // --- Map Actions ---
    data class UpdateMapSize(val newWidth: Int, val newHeight: Int) : PropertyUpdateAction
    // Add other map-specific property actions here if needed (e.g., changing base grid)

    // --- Layer Actions ---
    data class UpdateLayerName(
        val layerId: Int,
        val newName: String
    ) : PropertyUpdateAction

    data class UpdateLayerVisibility(
        val layerId: Int,
        val isVisible: Boolean
    ) : PropertyUpdateAction

    data class UpdateLayerTilePixelSize( // Renamed for clarity vs. UpdateMapTilePixelSize
        val layerId: Int,
        val newTileWidthPx: Int,
        val newTileHeightPx: Int,
        val intendedShape: TileShape
    ) : PropertyUpdateAction

    // Future layer actions:
    // data class UpdateLayerGridSize(val layerId: Int, val newGridWidth: Int, val newGridHeight: Int) : PropertyUpdateAction
    // data class UpdateLayerOffsets(val layerId: Int, val newOffsetX: Int, val newOffsetY: Int) : PropertyUpdateAction
    // data class UpdateLayerOpacity(val layerId: Int, val newOpacity: Float) : PropertyUpdateAction

    // --- TileSet Actions ---
    data class UpdateTileSetDimensions(
        val tileSetId: Int,
        val newTileWidth: Int,
        val newTileHeight: Int,
        val newShape: TileShape,
    ) : PropertyUpdateAction

    data class UpdateTileSetName(
        val tileSetId: Int,
        val newName: String
    ) : PropertyUpdateAction
}

