package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.*

@Composable
fun TerrainLayoutPanel(
    terrain: Terrain?,
    baseTileSet: TileSet?,
    onToggleAutotileRule: (tileLocalId: Int, ruleX: Int, ruleY: Int) -> Unit,
    onUpdateTileTieBreaker: (tileLocalId: Int, newWeight: Float) -> Unit, // New parameter
    modifier: Modifier = Modifier
) {
    if (terrain == null || baseTileSet == null || !baseTileSet.isLoaded) {
        Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Please select a Terrain and ensure its TileSet is loaded.")
        }
        return
    }

    val activeTerrainTiles = terrain.terrainTiles.values.filter { it.isActive }
    if (activeTerrainTiles.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                "No active tiles in this Terrain.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val displayTileSize: Dp = 128.dp
    val gridSpacing = 8.dp // Increased spacing for sliders
    val sliderHeight = 24.dp

    Column(modifier = modifier.fillMaxSize().padding(8.dp)) {
        Text(
            "Editing Autotile Rules for Terrain: ${terrain.name} (Strategy: ${terrain.autoTileStrategy.name})",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(8.dp))

        val displayTileSizePx = with(LocalDensity.current) { displayTileSize.toPx() }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = displayTileSize + gridSpacing), // Adaptive grid
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
            verticalArrangement = Arrangement.spacedBy(gridSpacing + sliderHeight) // Make space for slider
        ) {
            items(activeTerrainTiles, key = { it.localId }) { terrainTile ->
                //region Tile and Slider Column
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top // Align content to the top
                ) {
                    //region Tile Canvas
                    Box(
                        modifier = Modifier
                            .size(displayTileSize) // Each item in the grid will be this size
                            .background(Color.LightGray)
                            .border(1.dp, Color.DarkGray)
                            .pointerInput(terrainTile.localId, terrain.autoTileStrategy) {
                                detectTapGestures { offset ->
                                    val ruleX = (offset.x / (displayTileSizePx / 3f)).toInt().coerceIn(0, 2)
                                    val ruleY = (offset.y / (displayTileSizePx / 3f)).toInt().coerceIn(0, 2)
                                    onToggleAutotileRule(terrainTile.localId, ruleX, ruleY)
                                }
                            }
                    ) {
                        val tsImage = baseTileSet.sourceImage
                        val tsCols = baseTileSet.columns
                        val tsRows = baseTileSet.rows
                        val tsTileW = baseTileSet.tileSize.first
                        val tsTileH = baseTileSet.tileSize.second

                        if (tsImage != null && tsCols > 0 && tsRows > 0 && tsTileW > 0 && tsTileH > 0) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                // Calculate srcRect for drawing the tile image
                                val srcRectX = (terrainTile.localId % tsCols) * tsTileW
                                val srcRectY = (terrainTile.localId / tsCols) * tsTileH

                                if (srcRectX >= 0 && srcRectY >= 0 &&
                                    srcRectX + tsTileW <= tsImage.width &&
                                    srcRectY + tsTileH <= tsImage.height
                                ) {
                                    drawImage(
                                        image = tsImage,
                                        srcOffset = IntOffset(srcRectX, srcRectY),
                                        srcSize = IntSize(tsTileW, tsTileH),
                                        dstSize = IntSize(size.width.toInt(), size.height.toInt())
                                    )
                                } else {
                                    // Draw placeholder if calculated srcRect is out of bounds
                                    drawRect(Color.Magenta.copy(alpha = 0.5f))
                                }
                                // Draw rule grid on top, passing the strategy
                                drawRuleGrid(this.size, terrainTile.autotileRules, terrain.autoTileStrategy)
                            }
                        } else {
                            // Fallback if source image or tileset properties are invalid
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.DarkGray.copy(alpha = 0.7f))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tile ID: ${terrainTile.localId} Source image or TileSet properties invalid.",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            // Still draw the rule grid for interaction (even on fallback)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRuleGrid(this.size, terrainTile.autotileRules, terrain.autoTileStrategy)
                            }
                        }
                    }
                    //endregion

                    Spacer(Modifier.height(4.dp))

                    //region Tie-breaker Slider
                    Slider(
                        value = terrainTile.autotileRules.tieBreaker,
                        onValueChange = { newWeight ->
                            onUpdateTileTieBreaker(terrainTile.localId, newWeight)
                        },
                        modifier = Modifier
                            .width(displayTileSize) // Match the width of the tile
                            .height(20.dp), // Make slider smaller
                        valueRange = 0f..1f
                    )
                    //endregion
                }
                //endregion
            }
        }
    }
}

private fun DrawScope.drawRuleGrid(
    tileSize: Size,
    rules: AutotileRules,
    strategy: AutotileRulePreset
) {
    val strokeWidthPx = 0.5f.dp.toPx()
    val lineColor = Color.Black.copy(alpha = 0.7f)
    val highlightColor = Color.Red.copy(alpha = 0.5f)
    val w = tileSize.width
    val h = tileSize.height

    when (strategy) {
        AutotileRulePreset.MATCH_BOTH -> {
            val sectionWidth = w / 3f
            val sectionHeight = h / 3f

            for (row in 0..2) {
                for (col in 0..2) {
                    val isSet = rules.isRuleSet(col, row)
                    val topLeft = Offset(col * sectionWidth, row * sectionHeight)

                    if (isSet) {
                        drawRect(
                            color = highlightColor,
                            topLeft = topLeft,
                            size = Size(sectionWidth, sectionHeight)
                        )
                    }
                }
            }
            // Draw inner grid lines
            // Horizontal lines
            drawLine(lineColor, Offset(0f, sectionHeight), Offset(w, sectionHeight), strokeWidthPx)
            drawLine(lineColor, Offset(0f, 2 * sectionHeight), Offset(w, 2 * sectionHeight), strokeWidthPx)
            // Vertical lines
            drawLine(lineColor, Offset(sectionWidth, 0f), Offset(sectionWidth, h), strokeWidthPx)
            drawLine(lineColor, Offset(2 * sectionWidth, 0f), Offset(2 * sectionWidth, h), strokeWidthPx)
        }
        AutotileRulePreset.MATCH_SIDES -> {
            val w3 = w / 3f
            val h3 = h / 3f

            // Define corner points for the inner square and outer tile
            val outerTopLeft = Offset(0f, 0f)
            val outerTopRight = Offset(w, 0f)
            val outerBottomLeft = Offset(0f, h)
            val outerBottomRight = Offset(w, h)

            val innerTopLeft = Offset(w3, h3)
            val innerTopRight = Offset(2 * w3, h3)
            val innerBottomLeft = Offset(w3, 2 * h3)
            val innerBottomRight = Offset(2 * w3, 2 * h3)

            // Highlight Center Region
            if (rules.center) {
                val centerPath = Path().apply {
                    moveTo(innerTopLeft.x, innerTopLeft.y)
                    lineTo(innerTopRight.x, innerTopRight.y)
                    lineTo(innerBottomRight.x, innerBottomRight.y)
                    lineTo(innerBottomLeft.x, innerBottomLeft.y)
                    close()
                }
                drawPath(centerPath, color = highlightColor)
            }

            // Highlight Top Region
            if (rules.top) {
                val topPath = Path().apply {
                    moveTo(outerTopLeft.x, outerTopLeft.y)
                    lineTo(outerTopRight.x, outerTopRight.y)
                    lineTo(innerTopRight.x, innerTopRight.y)
                    lineTo(innerTopLeft.x, innerTopLeft.y)
                    close()
                }
                drawPath(topPath, color = highlightColor)
            }

            // Highlight Bottom Region
            if (rules.bottom) {
                val bottomPath = Path().apply {
                    moveTo(outerBottomLeft.x, outerBottomLeft.y)
                    lineTo(outerBottomRight.x, outerBottomRight.y)
                    lineTo(innerBottomRight.x, innerBottomRight.y)
                    lineTo(innerBottomLeft.x, innerBottomLeft.y)
                    close()
                }
                drawPath(bottomPath, color = highlightColor)
            }

            // Highlight Left Region
            if (rules.left) {
                val leftPath = Path().apply {
                    moveTo(outerTopLeft.x, outerTopLeft.y)
                    lineTo(innerTopLeft.x, innerTopLeft.y)
                    lineTo(innerBottomLeft.x, innerBottomLeft.y)
                    lineTo(outerBottomLeft.x, outerBottomLeft.y)
                    close()
                }
                drawPath(leftPath, color = highlightColor)
            }

            // Highlight Right Region
            if (rules.right) {
                val rightPath = Path().apply {
                    moveTo(outerTopRight.x, outerTopRight.y)
                    lineTo(innerTopRight.x, innerTopRight.y)
                    lineTo(innerBottomRight.x, innerBottomRight.y)
                    lineTo(outerBottomRight.x, outerBottomRight.y)
                    close()
                }
                drawPath(rightPath, color = highlightColor)
            }

            // Draw inner square lines
            drawLine(lineColor, innerTopLeft, innerTopRight, strokeWidthPx)
            drawLine(lineColor, innerTopRight, innerBottomRight, strokeWidthPx)
            drawLine(lineColor, innerBottomRight, innerBottomLeft, strokeWidthPx)
            drawLine(lineColor, innerBottomLeft, innerTopLeft, strokeWidthPx)

            // Draw lines from inner square to outer corners
            drawLine(lineColor, outerTopLeft, innerTopLeft, strokeWidthPx)
            drawLine(lineColor, outerTopRight, innerTopRight, strokeWidthPx)
            drawLine(lineColor, outerBottomLeft, innerBottomLeft, strokeWidthPx)
            drawLine(lineColor, outerBottomRight, innerBottomRight, strokeWidthPx)
        }
        AutotileRulePreset.MATCH_CORNERS -> {
            val w3 = w / 3f
            val h3 = h / 3f
            val centerX = w / 2f
            val centerY = h / 2f

            // Outer corner and midpoints
            val outerTopLeftPt = Offset(0f, 0f)
            val outerTopRightPt = Offset(w, 0f)
            val outerBottomLeftPt = Offset(0f, h)
            val outerBottomRightPt = Offset(w, h)
            val midTopPt = Offset(centerX, 0f)
            val midBottomPt = Offset(centerX, h)
            val midLeftPt = Offset(0f, centerY)
            val midRightPt = Offset(w, centerY)
            val centerPt = Offset(centerX, centerY)

            // Inner square corners
            val innerTopLeftPt = Offset(w3, h3)
            val innerTopRightPt = Offset(2 * w3, h3)
            val innerBottomLeftPt = Offset(w3, 2 * h3)
            val innerBottomRightPt = Offset(2 * w3, 2 * h3)

            // Highlight Center Region
            if (rules.center) {
                val centerPath = Path().apply {
                    moveTo(innerTopLeftPt.x, innerTopLeftPt.y)
                    lineTo(innerTopRightPt.x, innerTopRightPt.y)
                    lineTo(innerBottomRightPt.x, innerBottomRightPt.y)
                    lineTo(innerBottomLeftPt.x, innerBottomLeftPt.y)
                    close()
                }
                drawPath(centerPath, color = highlightColor)
            }

            // Highlight Top-Left Region
            if (rules.topLeft) {
                val topLeftPath = Path().apply {
                    moveTo(outerTopLeftPt.x, outerTopLeftPt.y)
                    lineTo(midTopPt.x, midTopPt.y)
                    lineTo(centerPt.x, centerPt.y)
                    lineTo(midLeftPt.x, midLeftPt.y)
                    close()
                }
                drawPath(topLeftPath, color = highlightColor)
            }

            // Highlight Top-Right Region
            if (rules.topRight) {
                val topRightPath = Path().apply {
                    moveTo(midTopPt.x, midTopPt.y)
                    lineTo(outerTopRightPt.x, outerTopRightPt.y)
                    lineTo(midRightPt.x, midRightPt.y)
                    lineTo(centerPt.x, centerPt.y)
                    close()
                }
                drawPath(topRightPath, color = highlightColor)
            }

            // Highlight Bottom-Left Region
            if (rules.bottomLeft) {
                val bottomLeftPath = Path().apply {
                    moveTo(midLeftPt.x, midLeftPt.y)
                    lineTo(centerPt.x, centerPt.y)
                    lineTo(midBottomPt.x, midBottomPt.y)
                    lineTo(outerBottomLeftPt.x, outerBottomLeftPt.y)
                    close()
                }
                drawPath(bottomLeftPath, color = highlightColor)
            }

            // Highlight Bottom-Right Region
            if (rules.bottomRight) {
                val bottomRightPath = Path().apply {
                    moveTo(centerPt.x, centerPt.y)
                    lineTo(midRightPt.x, midRightPt.y)
                    lineTo(outerBottomRightPt.x, outerBottomRightPt.y)
                    lineTo(midBottomPt.x, midBottomPt.y)
                    close()
                }
                drawPath(bottomRightPath, color = highlightColor)
            }

            // Draw inner square lines
            drawLine(lineColor, innerTopLeftPt, innerTopRightPt, strokeWidthPx)
            drawLine(lineColor, innerTopRightPt, innerBottomRightPt, strokeWidthPx)
            drawLine(lineColor, innerBottomRightPt, innerBottomLeftPt, strokeWidthPx)
            drawLine(lineColor, innerBottomLeftPt, innerTopLeftPt, strokeWidthPx)

            // Draw lines from tile center to midpoints of outer edge
            drawLine(lineColor, centerPt, midTopPt, strokeWidthPx)
            drawLine(lineColor, centerPt, midBottomPt, strokeWidthPx)
            drawLine(lineColor, centerPt, midLeftPt, strokeWidthPx)
            drawLine(lineColor, centerPt, midRightPt, strokeWidthPx)
        }
        AutotileRulePreset.MATCH_NONE -> {
            // No grid is drawn for MATCH_NONE
        }
    }
}
