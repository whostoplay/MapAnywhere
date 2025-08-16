package org.menagerie.tilemap.model

data class LayerProperties(val name: String, val isVisible: Boolean, val layerId: Int)

data class TilesetProperties(val name: String, val sourceImageName: String, val tileCount: Int, val tileWidth: Int, val tileHeight: Int)

data class TileInstanceProperties(val tileIDInTileset: Int, val x: Int, val y: Int, val layerId: Int)


sealed interface EditorSelection {
    data class MapSelected(val tileMap: TileMap) : EditorSelection

    data class LayerSelected(val layer: LayerProperties) : EditorSelection

    data class TileSetSelected(val tileset: TileSet) : EditorSelection

    data class TileInstanceSelected(val tile: TileInstanceProperties) : EditorSelection
}

sealed interface PropertyUpdateAction {
    data class UpdateMapSize(val newWidth: Int, val newHeight: Int) : PropertyUpdateAction

    data class UpdateTileSetDimensions(
        val tileSetId: Int,
        val newTileWidth: Int,
        val newTileHeight: Int,
        val newShape: TileShape,
    ) : PropertyUpdateAction

    data class UpdateMapTilePixelSize(
        val newTileWidthPx: Int,
        val newTileHeightPx: Int,
        val intendedShape: TileShape // To help UI determine if user meant square or rectangle
    ) : PropertyUpdateAction

    data class UpdateTileSetName(
        val tileSetId: Int,
        val newName: String
    ) : PropertyUpdateAction
}