package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.TileMap // Assuming EMPTY_TILE_ID is here
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.composeGlobalTileId
import org.menagerie.tilemap.model.extractLocalTileId
import org.menagerie.tilemap.model.extractTileSetId


@Composable
fun TilePalette(
    currentTileSet: TileSet?,
    currentBrushId: Int?,
    onTileSelected: (tileId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val density = LocalDensity.current
    val gridStrokeWidthPx = remember(density) { with(density) { 1.dp.toPx() } }

    var tileDisplayWidth by remember { mutableStateOf(0f) }
    var tileDisplayHeight by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .padding(4.dp)
            .background(color = Color.DarkGray),
        contentAlignment = Alignment.Center
    ) {
        if (currentTileSet == null) {
            // No operation
        } else {
            Box(
                modifier = Modifier
                    .aspectRatio(
                        currentTileSet.sourceImage?.width?.toFloat()
                            ?.div(currentTileSet.sourceImage.height.toFloat())
                            ?: 1f
                    )
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { newSize ->
                        if (currentTileSet.columns > 0 && currentTileSet.rows > 0) {
                            tileDisplayWidth = newSize.width.toFloat() / currentTileSet.columns
                            tileDisplayHeight = newSize.height.toFloat() / currentTileSet.rows
                        } else {
                            tileDisplayWidth = 0f
                            tileDisplayHeight = 0f
                        }
                    }
            ) {
                currentTileSet.sourceImage?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Tile Set: ${currentTileSet.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentTileSet, tileDisplayWidth, tileDisplayHeight) {
                                detectTapGestures { offset ->
                                    if (tileDisplayWidth > 0 && tileDisplayHeight > 0 && currentTileSet.columns > 0) {
                                        val col = (offset.x / tileDisplayWidth).toInt()
                                        val row = (offset.y / tileDisplayHeight).toInt()

                                        if (col >= 0 && col < currentTileSet.columns &&
                                            row >= 0 && row < currentTileSet.rows
                                        ) {
                                            val localTileId = row * currentTileSet.columns + col
                                            val globalTileId = composeGlobalTileId(currentTileSet.id, localTileId)
                                            onTileSelected(globalTileId)
                                        }
                                    }
                                }
                            }
                    ) {
                        if (tileDisplayWidth > 0f && tileDisplayHeight > 0f) {
                            val selectedStrokeWidthPx = with(density) { 3.dp.toPx() }
                            val outerStrokeColor = Color.Black
                            val innerStrokeColor = Color.White

                            for (rowNum in 0 until currentTileSet.rows) {
                                for (colNum in 0 until currentTileSet.columns) {
                                    val currentTileX = colNum * tileDisplayWidth
                                    val currentTileY = rowNum * tileDisplayHeight
                                    val drawingLocalTileId = rowNum * currentTileSet.columns + colNum

                                    var isSelectedTile = false
                                    currentBrushId?.let { brushId ->
                                        if (brushId != TileMap.EMPTY_TILE_ID) {
                                            val brushTileSetId = extractTileSetId(brushId)
                                            val brushLocalTileId = extractLocalTileId(brushId)

                                            if (brushTileSetId == currentTileSet.id && brushLocalTileId == drawingLocalTileId) {
                                                isSelectedTile = true
                                            }
                                        }
                                    }

                                    drawRect(
                                        color = gridColor,
                                        topLeft = Offset(currentTileX, currentTileY),
                                        size = Size(tileDisplayWidth, tileDisplayHeight),
                                        style = Stroke(gridStrokeWidthPx)
                                    )

                                    if (isSelectedTile) {
                                        drawRect(
                                            color = outerStrokeColor,
                                            topLeft = Offset(currentTileX, currentTileY),
                                            size = Size(tileDisplayWidth, tileDisplayHeight),
                                            style = Stroke(selectedStrokeWidthPx)
                                        )
                                        val inset = selectedStrokeWidthPx / 2f
                                        drawRect(
                                            color = innerStrokeColor,
                                            topLeft = Offset(currentTileX + inset / 2, currentTileY + inset / 2),
                                            size = Size(tileDisplayWidth - inset, tileDisplayHeight - inset),
                                            style = Stroke(selectedStrokeWidthPx / 2)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
