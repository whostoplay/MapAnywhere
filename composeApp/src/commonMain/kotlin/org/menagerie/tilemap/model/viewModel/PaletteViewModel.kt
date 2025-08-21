package org.menagerie.tilemap.model.viewModel

import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.composeGlobalTileId // Added import
import org.menagerie.tilemap.model.extractLocalTileId
import org.menagerie.tilemap.model.extractTileSetId

/**
 * Result of selecting a tile from the palette.
 *
 * @param newBrushId The global tile ID of the selected tile, or [TileMap.EMPTY_TILE_ID].
 * @param selectedTileSet The [TileSet] to which the selected tile belongs, or null if no valid tile selected.
 * @param error An optional error message if the selection failed.
 */
data class PaletteTileSelectionResult(
    val newBrushId: Int,
    val selectedTileSet: TileSet?,
    val error: String? = null
)

/**
 * Result of selecting a tileset tab in the palette.
 *
 * @param newBrushId The global tile ID for the brush, typically the first tile of the activeTileSet or [TileMap.EMPTY_TILE_ID].
 * @param activeTileSet The [TileSet] that was selected and is now active in the palette.
 */
data class PaletteTabSelectionResult(
    val newBrushId: Int,
    val activeTileSet: TileSet
)

class PaletteViewModel {

    /**
     * Handles the selection of a specific tile from the palette.
     *
     * @param globalTileId The global ID of the tile selected in the palette.
     * @param currentTileMap The current state of the TileMap, used to find tileset information.
     * @return [PaletteTileSelectionResult] containing the new brush ID, the relevant TileSet, and any error.
     */
    fun handlePaletteTileSelected(
        globalTileId: Int,
        currentTileMap: TileMap?
    ): PaletteTileSelectionResult {
        if (currentTileMap == null) {
            return PaletteTileSelectionResult(
                newBrushId = TileMap.EMPTY_TILE_ID,
                selectedTileSet = null,
                error = "Cannot select palette tile: TileMap is not available."
            )
        }

        val tsId = extractTileSetId(globalTileId)
        val localId = extractLocalTileId(globalTileId)
        val tileSetOfSelectedTile = currentTileMap.findTileSet(tsId)

        return if (tileSetOfSelectedTile != null && localId >= 0 && localId < tileSetOfSelectedTile.totalTiles) {
            PaletteTileSelectionResult(
                newBrushId = globalTileId,
                selectedTileSet = tileSetOfSelectedTile,
                error = null
            )
        } else if (globalTileId == TileMap.EMPTY_TILE_ID) {
            PaletteTileSelectionResult(
                newBrushId = TileMap.EMPTY_TILE_ID,
                selectedTileSet = null, // No specific tileset for empty tile
                error = null
            )
        } else {
            PaletteTileSelectionResult(
                newBrushId = TileMap.EMPTY_TILE_ID, // Or keep previous brush? For now, clear.
                selectedTileSet = null,
                error = "Selected tile (TGID: $globalTileId) not found or invalid for TileSet ${tileSetOfSelectedTile?.name ?: "ID $tsId"}."
            )
        }
    }

    /**
     * Handles the selection of a TileSet tab in the palette, making it the active one.
     *
     * @param tileSet The [TileSet] that was selected via its tab.
     * @return [PaletteTabSelectionResult] containing the new brush ID (likely the first tile of the
     *         selected tileset) and the selected [TileSet] itself.
     */
    fun handlePaletteTabSelected(
        tileSet: TileSet
    ): PaletteTabSelectionResult {
        val firstTileLocalId = tileSet.tiles.keys.minOrNull() ?: 0 // Default to 0 if no tiles (though unlikely for a valid tileset)
        val newBrushId = if (tileSet.totalTiles > 0 && tileSet.id != TileMap.EMPTY_TILE_ID) { // Ensure tileset itself is not a placeholder for "empty"
            composeGlobalTileId(tileSet.id, firstTileLocalId)
        } else {
            TileMap.EMPTY_TILE_ID
        }
        return PaletteTabSelectionResult(
            newBrushId = newBrushId,
            activeTileSet = tileSet
        )
    }
}
