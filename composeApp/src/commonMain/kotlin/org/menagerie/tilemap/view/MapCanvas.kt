package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
// import androidx.compose.foundation.gestures.scrollable // REMOVED
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
// import androidx.compose.foundation.rememberScrollState // REMOVED
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
// import androidx.compose.runtime.derivedStateOf // Not strictly needed without scroll complexity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
// import androidx.compose.ui.graphics.drawscope.clipRect // Not strictly needed if not scrolling
// import androidx.compose.ui.graphics.drawscope.translate // REMOVED
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileMap
// import org.menagerie.tilemap.view.util.PlatformSpecificScrollbars // REMOVED

@Composable
fun MapCanvas(
    tileMap: TileMap?, // Can be null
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

        // Key for pointerInput: Changes only if tileMap becomes null or non-null.
        // We use a Boolean representing `tileMap != null`.
        val isMapAvailable = tileMap != null

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .pointerInput(isMapAvailable) { // Re-runs if isMapAvailable changes
                    if (!isMapAvailable || tileMap == null) {
                        // This condition means tileMap was null when this block started.
                        // No gestures should be active.
                        println("MapCanvas PointerInput(isMapAvailable=$isMapAvailable): tileMap is null. No gesture detection.")
                        return@pointerInput // Exit if no map
                    }

                    // At this point, tileMap is guaranteed non-null for the setup of this gesture detector.
                    // Capture the instance of tileMap that was present when gestures were enabled.
                    // This is important for consistent calculations (tile size, map bounds)
                    // throughout THIS continuous drag gesture.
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
                                onTilePaint(tileX, tileY) // onTilePaint's closure uses the LATEST tileMap
                                lastPaintedTileX = tileX
                                lastPaintedTileY = tileY
                            }
                        },
                        onDrag = { change, _ ->
                            // Use gestureSetupTileMap for coordinate conversion
                            val tileX = (change.position.x / gestureSetupTileMap.tileWidthPx).toInt()
                            val tileY = (change.position.y / gestureSetupTileMap.tileHeightPx).toInt()

                            if (tileX in 0 until gestureSetupTileMap.mapWidth &&
                                tileY in 0 until gestureSetupTileMap.mapHeight) {
                                if (tileX != lastPaintedTileX || tileY != lastPaintedTileY) {
                                    println("onDrag: Painting ($tileX, $tileY)")
                                    onTilePaint(tileX, tileY) // onTilePaint's closure uses the LATEST tileMap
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
            // Drawing scope always uses the LATEST tileMap from MapCanvas parameters
            tileMap?.let { currentDrawingTileMap ->
                drawTileMap(currentDrawingTileMap, gridColor)
            }
        }
    }
}
// drawTileMap function remains unchanged as it's not directly aware of scrolling.
private fun DrawScope.drawTileMap(
    tileMap: TileMap?,
    gridColor: Color
) {
    if (tileMap != null) {
        val tileWidthPx = tileMap.tileWidthPx.toFloat()
        val tileHeightPx = tileMap.tileHeightPx.toFloat()

        // 1. Draw Tiles for each layer
        tileMap.layers.forEach { layer ->
            if (layer.isVisible) {
                for (y in 0 until layer.height) {
                    for (x in 0 until layer.width) {
                        val tileId = layer.getTileId(x, y)
                        if (tileId != null && tileId != TileMap.EMPTY_TILE_ID) {
                            val tileColor = when (tileId % 5) {
                                0 -> Color.Blue
                                1 -> Color.Green
                                2 -> Color.Red
                                3 -> Color.Yellow
                                else -> Color.Magenta
                            }.copy(alpha = 0.7f)
                            drawRect(
                                color = tileColor,
                                topLeft = Offset(x * tileWidthPx, y * tileHeightPx),
                                size = Size(tileWidthPx, tileHeightPx)
                            )
                        }
                    }
                }
            }
        }


        // 2. Draw Grid
        for (y in 0..tileMap.mapHeight) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y * tileHeightPx),
                end = Offset(tileMap.mapWidth * tileWidthPx, y * tileHeightPx),
                strokeWidth = 1f
            )
        }
        for (x in 0..tileMap.mapWidth) {
            drawLine(
                color = gridColor,
                start = Offset(x * tileWidthPx, 0f),
                end = Offset(x * tileWidthPx, tileMap.mapHeight * tileHeightPx),
                strokeWidth = 1f
            )
        }
    }
}