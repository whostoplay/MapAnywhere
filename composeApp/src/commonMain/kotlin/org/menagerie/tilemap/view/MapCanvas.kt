package org.menagerie.tilemap.view

import androidx.compose.animation.core.copy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
// ... other imports ...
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
// ... other imports ...
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileMap
// ... other imports ...
import org.menagerie.tilemap.util.mapGestureHandler

enum class InputMode{
    Touch,
    Mouse,
}

@Composable
fun MapCanvas(
    tileMap: TileMap?,
    modifier: Modifier = Modifier,
    onTilePaint: (x: Int, y: Int) -> Unit,
    onCanvasReady: ((canvasSize: IntSize) -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    gridColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
    inputMode: InputMode,
) {
    // ... (state variables like viewOffsetX, etc. remain the same) ...
    var canvasActualSize by remember { mutableStateOf(IntSize.Zero) }
    var lastPaintedTileX by remember { mutableStateOf(-1) }
    var lastPaintedTileY by remember { mutableStateOf(-1) }

    var viewOffsetX by remember { mutableStateOf(0f) }
    var viewOffsetY by remember { mutableStateOf(0f) }
    var viewZoomLevel by remember { mutableStateOf(1.0f) }
    var currentPointerCanvasPosition by remember { mutableStateOf(Offset.Zero) }


    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        // These are the most up-to-date dimensions from the layout system for this box
        val currentWidthPxFromConstraints = constraints.maxWidth.toFloat()
        val currentHeightPxFromConstraints = constraints.maxHeight.toFloat()

        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            val newSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            if (newSize != canvasActualSize && newSize.width > 500 && newSize.height > 500) {
                canvasActualSize = newSize
                onCanvasReady?.invoke(newSize)
                println("MapCanvas: Canvas constraints updated by LaunchedEffect. Actual size: $newSize")
            }
        }

        val isMapAvailable = tileMap != null

        // ... (zoomedContentWidth/Height, handlePan, handleZoom, canvasToMapCoordinates, handleDrawStart/Draw/End/PointerMove remain the same) ...
        val zoomedContentWidth = remember(tileMap, viewZoomLevel) {
            tileMap?.let { it.mapWidth * it.tileWidthPx * viewZoomLevel } ?: 0f
        }
        val zoomedContentHeight = remember(tileMap, viewZoomLevel) {
            tileMap?.let { it.mapHeight * it.tileHeightPx * viewZoomLevel } ?: 0f
        }

        val handlePan: (Offset) -> Unit = { delta ->
            println("MapCanvas.ANDROID_PAN_DEBUG: handlePan called with delta: $delta, currentZoom: $viewZoomLevel")
            if (tileMap != null) {
                val oldX = viewOffsetX
                val oldY = viewOffsetY

                // --- MODIFICATION START (handlePan bounds logic) ---
                val minPanX: Float
                val maxPanX: Float
                if (zoomedContentWidth < currentWidthPxFromConstraints) {
                    // Content is smaller than canvas: allow positive offset up to the difference
                    minPanX = 0f
                    maxPanX = (currentWidthPxFromConstraints - zoomedContentWidth).coerceAtLeast(0f)
                } else {
                    // Content is larger than canvas: allow negative offset up to the difference
                    minPanX = (currentWidthPxFromConstraints - zoomedContentWidth) // This will be negative or zero
                    maxPanX = 0f
                }

                val minPanY: Float
                val maxPanY: Float
                if (zoomedContentHeight < currentHeightPxFromConstraints) {
                    minPanY = 0f
                    maxPanY = (currentHeightPxFromConstraints - zoomedContentHeight).coerceAtLeast(0f)
                } else {
                    minPanY = (currentHeightPxFromConstraints - zoomedContentHeight) // This will be negative or zero
                    maxPanY = 0f
                }

                val targetOffsetX = viewOffsetX + delta.x // Value BEFORE coercion
                val targetOffsetY = viewOffsetY + delta.y // Value BEFORE coercion

                val newOffsetX = targetOffsetX.coerceIn(minPanX, maxPanX)
                val newOffsetY = targetOffsetY.coerceIn(minPanY, maxPanY)
                // --- MODIFICATION END ---


                // THIS IS THE CRUCIAL LOGGING LINE TO CHANGE:
                println(
                    "MapCanvas.handlePan: oldOff=($oldX,$oldY), delta=$delta, " +
                            "zCW=$zoomedContentWidth, cWPC=$currentWidthPxFromConstraints, " + // Log relevant widths
                            "zCH=$zoomedContentHeight, cHPC=$currentHeightPxFromConstraints, " + // Log relevant heights
                            "targetOff=($targetOffsetX,$targetOffsetY), " +
                            "boundsX=[$minPanX,$maxPanX], boundsY=[$minPanY,$maxPanY], " +
                            "newOff=($newOffsetX,$newOffsetY)"
                )

                viewOffsetX = newOffsetX
                viewOffsetY = newOffsetY

                println("MapCanvas.handlePan: viewOffset set to ($viewOffsetX, $viewOffsetY)")
            }
        }

        val handleZoom: (Float, Offset) -> Unit = handleZoom@{ factor, focalPoint ->
            if (tileMap == null) return@handleZoom
            val oldX = viewOffsetX
            val oldY = viewOffsetY
            val oldZoom = viewZoomLevel

            val newZoom = (viewZoomLevel * factor).coerceIn(0.1f, 10f)
            if (newZoom == viewZoomLevel) return@handleZoom

            val mapFocalX = (focalPoint.x - viewOffsetX) / viewZoomLevel
            val mapFocalY = (focalPoint.y - viewOffsetY) / viewZoomLevel
            val tentativeOffsetX = focalPoint.x - (mapFocalX * newZoom)
            val tentativeOffsetY = focalPoint.y - (mapFocalY * newZoom)
            val newZoomedContentWidth = tileMap.mapWidth * tileMap.tileWidthPx * newZoom
            val newZoomedContentHeight = tileMap.mapHeight * tileMap.tileHeightPx * newZoom

            val finalNewOffsetX = tentativeOffsetX.coerceIn(
                minimumValue = -(newZoomedContentWidth - currentWidthPxFromConstraints).coerceAtLeast(0f),
                maximumValue = 0f
            )
            val finalNewOffsetY = tentativeOffsetY.coerceIn(
                minimumValue = -(newZoomedContentHeight - currentHeightPxFromConstraints).coerceAtLeast(0f),
                maximumValue = 0f
            )

            println("MapCanvas.handleZoom: currentOffset=($oldX, $oldY), currentZoom=$oldZoom, factor=$factor, tryingNewOffset=($finalNewOffsetX, $finalNewOffsetY), newZoom=$newZoom")

            viewOffsetX = finalNewOffsetX
            viewOffsetY = finalNewOffsetY
            viewZoomLevel = newZoom

            println("MapCanvas.handleZoom: viewOffset set to ($viewOffsetX, $viewOffsetY), viewZoom set to $viewZoomLevel")
        }

        val canvasToMapCoordinates: (Offset, TileMap) -> Pair<Int, Int>? =
            canvasToMapCoordinates@{ worldPos, tm ->
                if (tm.tileWidthPx <= 0 || tm.tileHeightPx <= 0) {
                    println("MapCanvas: cToMapCoords ERROR: tileWidth (${tm.tileWidthPx}) or tileHeight (${tm.tileHeightPx}) is zero or negative.")
                    return@canvasToMapCoordinates null
                }
                val mapX = worldPos.x
                val mapY = worldPos.y
                val tileX = (mapX / tm.tileWidthPx).toInt()
                val tileY = (mapY / tm.tileHeightPx).toInt()
                if (tileX in 0 until tm.mapWidth && tileY in 0 until tm.mapHeight) {
                    Pair(tileX, tileY)
                } else {
                    null
                }
            }

        val handleDrawStart: (Offset) -> Unit = { worldPosition ->
            tileMap?.let { tm ->
                canvasToMapCoordinates(worldPosition, tm)?.let { (tileX, tileY) ->
                    onTilePaint(tileX, tileY)
                    lastPaintedTileX = tileX
                    lastPaintedTileY = tileY
                }
            }
        }

        val handleDraw: (Offset) -> Unit = { worldPosition ->
            tileMap?.let { tm ->
                canvasToMapCoordinates(worldPosition, tm)?.let { (tileX, tileY) ->
                    if (tileX != lastPaintedTileX || tileY != lastPaintedTileY) {
                        onTilePaint(tileX, tileY)
                        lastPaintedTileX = tileX
                        lastPaintedTileY = tileY
                    }
                }
            }
        }

        val handleDrawEnd: () -> Unit = {
            lastPaintedTileX = -1
            lastPaintedTileY = -1
        }

        val handlePointerMove: (Offset) -> Unit = { worldPosition ->
            currentPointerCanvasPosition = worldPosition
        }


        // IMPORTANT: The mapGestureHandler also needs the correct canvas dimensions
        // from BoxWithConstraints for its internal calculations if it uses them.
        val gestureHandlerModifier = Modifier.mapGestureHandler(
            onPan = handlePan,
            onZoom = handleZoom,
            onDrawStart = handleDrawStart,
            onDraw = handleDraw,
            onDrawEnd = handleDrawEnd,
            onPointerMove = handlePointerMove,
            inputMode = inputMode,
            isEnabled = isMapAvailable,
            getCurrentViewOffsetX = { viewOffsetX },
            getCurrentViewOffsetY = { viewOffsetY },
            getCurrentViewZoom = { viewZoomLevel },
            getCanvasWidth = { currentWidthPxFromConstraints }, // Pass BoxWithConstraints derived width
            getCanvasHeight = { currentHeightPxFromConstraints } // Pass BoxWithConstraints derived height
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .then(gestureHandlerModifier) // Apply the gesture handler
        ) { // This is the root DrawScope of the Canvas

            // Guard against zero dimensions from BoxWithConstraints before attempting to draw
            if (currentWidthPxFromConstraints <= 0f || currentHeightPxFromConstraints <= 0f) {
                println("MapCanvas: Canvas drawing skipped because BoxWithConstraints dimensions are invalid ($currentWidthPxFromConstraints x $currentHeightPxFromConstraints).")
                return@Canvas
            }

            // Optional: You can still keep the DrawScope.size check as a secondary safety,
            // but the primary check should be against BoxWithConstraints derived dimensions.
            // if (this.size.width <= 0f || this.size.height <= 0f) {
            //    println("MapCanvas: Canvas DrawScope size is invalid (${this.size}), skipping drawTileMap (secondary check).")
            //    return@Canvas
            // }


            tileMap?.let { currentDrawingTileMap ->
                translate(left = viewOffsetX, top = viewOffsetY) {
                    scale(scale = viewZoomLevel, pivot = Offset.Zero) {
                        drawTileMap(
                            drawScope = this,
                            tileMap = currentDrawingTileMap,
                            gridColor = gridColor,
                            // Use dimensions from BoxWithConstraints for drawTileMap calculations
                            canvasWidth = currentWidthPxFromConstraints,
                            canvasHeight = currentHeightPxFromConstraints,
                            currentViewOffsetX = viewOffsetX,
                            currentViewOffsetY = viewOffsetY,
                            currentViewZoom = viewZoomLevel
                        )
                    }
                }
            }
        }
    }
}

// ... (drawTileMap function remains the same, it correctly uses the canvasWidth/Height parameters)
// Make sure drawTileMap definition is here
private fun drawTileMap(
    drawScope: DrawScope,
    tileMap: TileMap,
    gridColor: Color,
    canvasWidth: Float,
    canvasHeight: Float,
    currentViewOffsetX: Float,
    currentViewOffsetY: Float,
    currentViewZoom: Float
) {
    println("drawTileMap ENTER: map(${tileMap.mapWidth}x${tileMap.mapHeight}), tilePx(${tileMap.tileWidthPx}x${tileMap.tileHeightPx})")
    println("drawTileMap PARAMS: viewOffset=(${currentViewOffsetX},${currentViewOffsetY}), zoom=${currentViewZoom}, canvas=(${canvasWidth}x${canvasHeight})") // Crucial log

    with(drawScope) {
        val tileWidthPx = tileMap.tileWidthPx.toFloat()
        val tileHeightPx = tileMap.tileHeightPx.toFloat()

        if (tileWidthPx <= 0 || tileHeightPx <= 0 || currentViewZoom <= 0f || currentViewZoom.isNaN() || currentViewZoom.isInfinite()) {
            println("drawTileMap ERROR: Invalid tile dimensions or zoom. tileW=$tileWidthPx, tileH=$tileHeightPx, zoom=$currentViewZoom")
            return
        }
        // This check should now be primarily handled by the caller based on BoxWithConstraints
        if (canvasWidth <= 0f || canvasHeight <= 0f) {
            println("drawTileMap ERROR: Invalid canvas dimensions passed. canvasW=$canvasWidth, canvasH=$canvasHeight")
            return
        }

        val visibleMapRectLeft = (-currentViewOffsetX) / currentViewZoom
        val visibleMapRectTop = (-currentViewOffsetY) / currentViewZoom
        val visibleMapRectRight = (-currentViewOffsetX + canvasWidth) / currentViewZoom
        val visibleMapRectBottom = (-currentViewOffsetY + canvasHeight) / currentViewZoom
        // ... rest of drawTileMap is likely fine if canvasWidth/Height are correct ...
        println("drawTileMap VISIBLE_RECT_WORLD: L=$visibleMapRectLeft, T=$visibleMapRectTop, R=$visibleMapRectRight, B=$visibleMapRectBottom")

        val firstVisibleTileX = (visibleMapRectLeft / tileWidthPx).toInt().coerceAtLeast(0)
        val firstVisibleTileY = (visibleMapRectTop / tileHeightPx).toInt().coerceAtLeast(0)
        val maxTileX = (tileMap.mapWidth - 1).coerceAtLeast(0)
        val maxTileY = (tileMap.mapHeight - 1).coerceAtLeast(0)
        val lastVisibleTileX = (visibleMapRectRight / tileWidthPx).toInt().coerceAtMost(maxTileX)
        val lastVisibleTileY = (visibleMapRectBottom / tileHeightPx).toInt().coerceAtMost(maxTileY)
        println("drawTileMap VISIBLE_TILES: First($firstVisibleTileX,$firstVisibleTileY), Last($lastVisibleTileX,$lastVisibleTileY), MaxPossible($maxTileX, $maxTileY)")

        if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) {
            println("drawTileMap INFO: No tiles visible or calculation error (first > last).")
        }

        tileMap.layers.forEach { layer ->
            if (layer.isVisible) {
                for (y in firstVisibleTileY..lastVisibleTileY) {
                    if (y < 0 || y >= layer.height) continue
                    for (x in firstVisibleTileX..lastVisibleTileX) {
                        if (x < 0 || x >= layer.width) continue
                        val tileIdToDraw = layer.getTileId(x, y)
                        if (tileIdToDraw == null || tileIdToDraw == TileMap.EMPTY_TILE_ID) continue
                        // ... rest of tile drawing logic ...
                        var drawnFromTileSet = false
                        val sourceTileSetAndTile: Pair<org.menagerie.tilemap.model.TileSet, org.menagerie.tilemap.model.Tile>? = tileMap.tileSets
                            .firstNotNullOfOrNull { ts ->
                                ts.tiles[tileIdToDraw]?.let { tile -> Pair(ts, tile) }
                            }

                        val dstLeft = x * tileWidthPx
                        val dstTop = y * tileHeightPx

                        if (sourceTileSetAndTile != null) {
                            val tileSetToUse = sourceTileSetAndTile.first
                            if (tileSetToUse.isLoaded && tileSetToUse.sourceImage != null) {
                                val tileSetImage = tileSetToUse.sourceImage!!
                                val srcTileWidth = tileSetToUse.tileSize.width
                                val srcTileHeight = tileSetToUse.tileSize.height
                                val columnsInTileSet = tileSetToUse.columns
                                val srcRectX = (tileIdToDraw % columnsInTileSet) * srcTileWidth
                                val srcRectY = (tileIdToDraw / columnsInTileSet) * srcTileHeight

                                drawImage(
                                    image = tileSetImage,
                                    srcOffset = IntOffset(srcRectX, srcRectY),
                                    srcSize = IntSize(srcTileWidth, srcTileHeight),
                                    dstOffset = IntOffset(dstLeft.toInt(), dstTop.toInt()),
                                    dstSize = IntSize(tileWidthPx.toInt(), tileHeightPx.toInt())
                                )
                                drawnFromTileSet = true
                            }
                        }
                        if (!drawnFromTileSet) { // Fallback drawing
                            val tileColor = when (tileIdToDraw % 5) {
                                0 -> Color.Blue; 1 -> Color.Green; 2 -> Color.Red
                                3 -> Color.Yellow; else -> Color.Magenta
                            }.copy(alpha = 0.5f)
                            drawRect(
                                color = tileColor,
                                topLeft = Offset(dstLeft, dstTop),
                                size = Size(tileWidthPx, tileHeightPx)
                            )
                        }
                    }
                }
            }
        }
        // ... grid drawing logic ...
        val gridStartX = firstVisibleTileX * tileWidthPx
        val gridStartY = firstVisibleTileY * tileHeightPx
        val gridEndX = (lastVisibleTileX + 1) * tileWidthPx
        val gridEndY = (lastVisibleTileY + 1) * tileHeightPx
        val gridStrokeWidth = (1f / currentViewZoom).coerceAtLeast(0.1f)

        if (lastVisibleTileY >= firstVisibleTileY) {
            for (yGrid in firstVisibleTileY..(lastVisibleTileY + 1)) {
                drawLine(
                    color = gridColor,
                    start = Offset(gridStartX, yGrid * tileHeightPx),
                    end = Offset(gridEndX, yGrid * tileHeightPx),
                    strokeWidth = gridStrokeWidth
                )
            }
        }
        if (lastVisibleTileX >= firstVisibleTileX) {
            for (xGrid in firstVisibleTileX..(lastVisibleTileX + 1)) {
                drawLine(
                    color = gridColor,
                    start = Offset(xGrid * tileWidthPx, gridStartY),
                    end = Offset(xGrid * tileWidthPx, gridEndY),
                    strokeWidth = gridStrokeWidth
                )
            }
        }
    }
}
