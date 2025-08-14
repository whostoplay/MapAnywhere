package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.Tile
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet

@Composable
fun MapCanvas(
    tileMap: TileMap?,
    modifier: Modifier = Modifier,
    onTilePaint: (x: Int, y: Int) -> Unit,
    onCanvasReady: ((canvasSize: IntSize) -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    gridColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
) {
    var canvasActualSize by remember { mutableStateOf(IntSize.Zero) }
    var lastPaintedTileX by remember { mutableStateOf(-1) }
    var lastPaintedTileY by remember { mutableStateOf(-1) }

    BoxWithConstraints(modifier = modifier) {
        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            val newSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            if (newSize != canvasActualSize && newSize.height > 500) { // Simplified condition
                canvasActualSize = newSize
                onCanvasReady?.invoke(newSize)
                println("MapCanvas: Canvas ready with size $newSize")
            }
        }

        val isMapAvailable = tileMap != null

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .pointerInput(isMapAvailable) {
                    if (!isMapAvailable) {
                        println("MapCanvas PointerInput(isMapAvailable=$isMapAvailable): tileMap is null. No gesture detection.")
                        return@pointerInput
                    }

                    val gestureSetupTileMap = tileMap
                    println("MapCanvas PointerInput(isMapAvailable=$isMapAvailable): Gestures ENABLED. Using map (hash: ${gestureSetupTileMap.hashCode()}) for gesture calcs.")

                    detectDragGestures(
                        onDragStart = { offset ->
                            lastPaintedTileX = -1
                            lastPaintedTileY = -1

                            val tileX = (offset.x / gestureSetupTileMap.tileWidthPx).toInt()
                            val tileY = (offset.y / gestureSetupTileMap.tileHeightPx).toInt()

                            if (tileX in 0 until gestureSetupTileMap.mapWidth &&
                                tileY in 0 until gestureSetupTileMap.mapHeight) {
                                println("onDragStart: Painting ($tileX, $tileY)")
                                onTilePaint(tileX, tileY)
                                lastPaintedTileX = tileX
                                lastPaintedTileY = tileY
                            }
                        },
                        onDrag = { change, _ ->
                            val tileX = (change.position.x / gestureSetupTileMap.tileWidthPx).toInt()
                            val tileY = (change.position.y / gestureSetupTileMap.tileHeightPx).toInt()

                            if (tileX in 0 until gestureSetupTileMap.mapWidth &&
                                tileY in 0 until gestureSetupTileMap.mapHeight) {
                                if (tileX != lastPaintedTileX || tileY != lastPaintedTileY) {
                                    println("onDrag: Painting ($tileX, $tileY)")
                                    onTilePaint(tileX, tileY)
                                    lastPaintedTileX = tileX
                                    lastPaintedTileY = tileY
                                }
                            }
                        },
                        onDragEnd = {
                            println("onDragEnd")
                            lastPaintedTileX = -1
                            lastPaintedTileY = -1
                        },
                        onDragCancel = {
                            println("onDragCancel")
                            lastPaintedTileX = -1
                            lastPaintedTileY = -1
                        }
                    )
                }
        ) {
            tileMap?.let { currentDrawingTileMap ->
                drawTileMap(currentDrawingTileMap, gridColor)
            }
        }
    }
}

private fun DrawScope.drawTileMap(
    tileMap: TileMap,
    gridColor: Color
) {
    val mapDisplayTileWidthPx = tileMap.tileWidthPx.toFloat()
    val mapDisplayTileHeightPx = tileMap.tileHeightPx.toFloat()

    // 1. Draw Tiles for each layer
    tileMap.layers.forEach { layer ->
        if (layer.isVisible) {
            for (y in 0 until layer.height) {
                for (x in 0 until layer.width) {
                    val tileIdToDraw = layer.getTileId(x, y)

                    if (tileIdToDraw == null || tileIdToDraw == TileMap.EMPTY_TILE_ID) {
                        continue // Skip empty tiles
                    }

                    var drawnFromTileSet = false
                    val sourceTileSetAndTile: Pair<TileSet, Tile>? = tileMap.tileSets
                        .firstNotNullOfOrNull { ts ->
                            ts.tiles[tileIdToDraw]?.let { tile -> Pair(ts, tile) }
                        }

                    if (sourceTileSetAndTile != null) {
                        val tileSetToUse = sourceTileSetAndTile.first

                        if (tileSetToUse.isLoaded && tileSetToUse.sourceImage != null) {
                            val tileSetImage = tileSetToUse.sourceImage

                            val srcTileWidth = tileSetToUse.tileSize.width
                            val srcTileHeight = tileSetToUse.tileSize.height
                            val columnsInTileSet = tileSetToUse.columns

                            val srcRectX = (tileIdToDraw % columnsInTileSet) * srcTileWidth
                            val srcRectY = (tileIdToDraw / columnsInTileSet) * srcTileHeight

                            drawImage(
                                image = tileSetImage,
                                srcOffset = IntOffset(srcRectX, srcRectY),
                                srcSize = IntSize(srcTileWidth, srcTileHeight),
                                dstOffset = IntOffset(
                                    (x * mapDisplayTileWidthPx).toInt(),
                                    (y * mapDisplayTileHeightPx).toInt()
                                ),
                                dstSize = IntSize(
                                    mapDisplayTileWidthPx.toInt(),
                                    mapDisplayTileHeightPx.toInt()
                                )
                            )
                            drawnFromTileSet = true
                        }
                    }

                    // Fallback to colored rectangle if not drawn from TileSet
                    if (!drawnFromTileSet) {
                        val tileColor = when (tileIdToDraw % 5) {
                            0 -> Color.Blue
                            1 -> Color.Green
                            2 -> Color.Red
                            3 -> Color.Yellow
                            else -> Color.Magenta
                        }.copy(alpha = 0.5f) // Slightly more alpha for fallback
                        drawRect(
                            color = tileColor,
                            topLeft = Offset(x * mapDisplayTileWidthPx, y * mapDisplayTileHeightPx),
                            size = Size(mapDisplayTileWidthPx, mapDisplayTileHeightPx)
                        )
                        // Log if a tile ID was expected to be found but wasn't
                        if (tileMap.tileSets.isNotEmpty()) {
                            println("MapCanvas: Tile ID $tileIdToDraw at ($x, $y) not found in any of TileMap's ${tileMap.tileSets.size} TileSets. Drew fallback color.")
                        }
                    }
                }
            }
        }
    }

    // 2. Draw Grid (remains the same)
    for (y_grid in 0..tileMap.mapHeight) {
        drawLine(
            color = gridColor,
            start = Offset(0f, y_grid * mapDisplayTileHeightPx),
            end = Offset(tileMap.mapWidth * mapDisplayTileWidthPx, y_grid * mapDisplayTileHeightPx),
            strokeWidth = 1f
        )
    }
    for (x_grid in 0..tileMap.mapWidth) {
        drawLine(
            color = gridColor,
            start = Offset(x_grid * mapDisplayTileWidthPx, 0f),
            end = Offset(x_grid * mapDisplayTileWidthPx, tileMap.mapHeight * mapDisplayTileHeightPx),
            strokeWidth = 1f
        )
    }
}