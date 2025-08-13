package org.menagerie.tilemap.model

data class LayerProperties(val name: String, val isVisible: Boolean, val layerId: Int)

data class TilesetProperties(val name: String, val sourceImage:String, val tileCount: Int)

data class TileInstanceProperties(val tileIDInTileset: Int, val x: Int, val y: Int, val layerId: Int)


sealed interface EditorSelection {
    data class MapSelected(val tileMap: TileMap) : EditorSelection

    data class LayerSelected(val layer: LayerProperties) : EditorSelection

    data class TileSetSelected(val tileset: TilesetProperties) : EditorSelection

    data class TileInstanceSelected(val tile: TileInstanceProperties) : EditorSelection
}

sealed interface PropertyUpdateAction {
    data class UpdateMapSize(val newWidth: Int, val newHeight: Int) : PropertyUpdateAction
    // Future actions:
    // data class UpdateLayerName(val layerId: Int, val newName: String) : PropertyUpdateAction
    // data class UpdateLayerVisibility(val layerId: Int, val isVisible: Boolean) : PropertyUpdateAction
    // data class UpdateTileSize(val newTileSize: Int) : PropertyUpdateAction
    // etc.
}