package org.menagerie.tilemap.model

data class LayerProperties(val name: String, val isVisible: Boolean, val layerId: Int)

data class TileInstanceProperties(
    val globalTileID: Int,
    val x: Int, // x-coordinate in its layer
    val y: Int, // y-coordinate in its layer
    val layerId: Int
)


sealed interface EditorSelection {
    data class MapSelected(val tileMap: TileMap) : EditorSelection
    data class LayerSelected(val layer: LayerProperties) : EditorSelection
    data class TileSetSelected(val tileset: TileSet) : EditorSelection // Pass the full TileSet
    // Added TerrainSelected
    data class TerrainSelected(val terrainId: Int, val layerId: Int) : EditorSelection 
    data class TileInstanceSelected(val tileInstance: TileInstanceProperties) : EditorSelection
}

sealed interface PropertyUpdateAction {
    // --- Map Actions ---
    data class UpdateDefaultNewTileSetDimensions(
        val newDefaultWidth: Int,
        val newDefaultHeight: Int
    ) : PropertyUpdateAction

    data class UpdateDefaultNewLayerGridDimensions(
        val newDefaultGridWidth: Int,
        val newDefaultGridHeight: Int
    ) : PropertyUpdateAction //

    data object OptimizeMap : PropertyUpdateAction

    // --- Layer Actions ---
    data class UpdateLayerName(
        val layerId: Int,
        val newName: String
    ) : PropertyUpdateAction

    data class UpdateLayerVisibility(
        val layerId: Int,
        val isVisible: Boolean
    ) : PropertyUpdateAction

    data class UpdateLayerTilePixelSize(
        val layerId: Int,
        val newTileWidthPx: Int,
        val newTileHeightPx: Int,
        val intendedShape: TileShape
    ) : PropertyUpdateAction

    data class UpdateLayerGridSize(
        val layerId: Int,
        val newGridWidth: Int,
        val newGridHeight: Int,
    ) : PropertyUpdateAction

    data class UpdateLayerOffset(
        val layerId: Int,
        val newOffsetX: Int,
        val newOffsetY: Int
    ) : PropertyUpdateAction

    data object OptimizeLayer: PropertyUpdateAction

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

    // --- Terrain Actions ---
    data class UpdateTerrainName(
        val terrainId: Int,
        val newName: String
    ) : PropertyUpdateAction

    data class ResizeMap(
        val height: Int,
        val width: Int,
    ) : PropertyUpdateAction
}
