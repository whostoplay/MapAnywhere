package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.util.mapGestureHandler

enum class InputMode {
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
    var canvasActualSize by remember { mutableStateOf(IntSize.Zero) }
    var lastPaintedTileX by remember { mutableStateOf(-1) }
    var lastPaintedTileY by remember { mutableStateOf(-1) }

    var viewOffsetX by remember { mutableStateOf(0f) }
    var viewOffsetY by remember { mutableStateOf(0f) }
    var viewZoomLevel by remember { mutableStateOf(1.0f) }

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val currentWidthPx = constraints.maxWidth.toFloat()
        val currentHeightPx = constraints.maxHeight.toFloat()

        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            val newSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            if (newSize != canvasActualSize && newSize.width > 400 && newSize.height > 400) {
                canvasActualSize = newSize
                onCanvasReady?.invoke(newSize)
            }
        }

        val isMapAvailable = tileMap != null

        val zoomedContentWidth = remember(tileMap, viewZoomLevel) {
            tileMap?.let { it.mapWidth * it.tileWidthPx * viewZoomLevel } ?: 0f
        }
        val zoomedContentHeight = remember(tileMap, viewZoomLevel) {
            tileMap?.let { it.mapHeight * it.tileHeightPx * viewZoomLevel } ?: 0f
        }

        val handlePan: (Offset) -> Unit = handlePan@{ delta ->
            if (tileMap == null) return@handlePan

            val minPanX = if (zoomedContentWidth < currentWidthPx) 0f else (currentWidthPx - zoomedContentWidth)
            val maxPanX = if (zoomedContentWidth < currentWidthPx) (currentWidthPx - zoomedContentWidth).coerceAtLeast(0f) else 0f

            val minPanY = if (zoomedContentHeight < currentHeightPx) 0f else (currentHeightPx - zoomedContentHeight)
            val maxPanY = if (zoomedContentHeight < currentHeightPx) (currentHeightPx - zoomedContentHeight).coerceAtLeast(0f) else 0f

            viewOffsetX = (viewOffsetX + delta.x).coerceIn(minPanX, maxPanX)
            viewOffsetY = (viewOffsetY + delta.y).coerceIn(minPanY, maxPanY)
        }

        val handleZoom: (Float, Offset) -> Unit = handleZoom@{ factor, focalPoint ->
            if (tileMap == null) return@handleZoom

            val oldZoom = viewZoomLevel
            val newZoom = (viewZoomLevel * factor).coerceIn(0.1f, 10f)
            if (newZoom == oldZoom) return@handleZoom

            val mapFocalX = (focalPoint.x - viewOffsetX) / oldZoom
            val mapFocalY = (focalPoint.y - viewOffsetY) / oldZoom

            val tentativeOffsetX = focalPoint.x - (mapFocalX * newZoom)
            val tentativeOffsetY = focalPoint.y - (mapFocalY * newZoom)

            val newZoomedContentWidth = tileMap.mapWidth * tileMap.tileWidthPx * newZoom
            val newZoomedContentHeight = tileMap.mapHeight * tileMap.tileHeightPx * newZoom

            val finalNewOffsetX = tentativeOffsetX.coerceIn(
                minimumValue = (currentWidthPx - newZoomedContentWidth).coerceAtMost(0f),
                maximumValue = 0f
            )
            val finalNewOffsetY = tentativeOffsetY.coerceIn(
                minimumValue = (currentHeightPx - newZoomedContentHeight).coerceAtMost(0f),
                maximumValue = 0f
            )

            viewOffsetX = finalNewOffsetX
            viewOffsetY = finalNewOffsetY
            viewZoomLevel = newZoom
        }

        val canvasToMapCoordinates: (Offset) -> Pair<Int, Int>? = canvasToMapCoordinates@{ worldPos ->
            tileMap?.let { tm ->
                if (tm.tileWidthPx <= 0 || tm.tileHeightPx <= 0) {
                    return@canvasToMapCoordinates null
                }
                val mapX = worldPos.x // Assumes worldPos is already in map's unscaled, unpanned coordinate system
                val mapY = worldPos.y // (Transformed by mapGestureHandler)

                val tileX = (mapX / tm.tileWidthPx).toInt()
                val tileY = (mapY / tm.tileHeightPx).toInt()

                if (tileX in 0 until tm.mapWidth && tileY in 0 until tm.mapHeight) {
                    Pair(tileX, tileY)
                } else {
                    null
                }
            }
        }

        val handleDrawStart: (Offset) -> Unit = { worldPosition ->
            canvasToMapCoordinates(worldPosition)?.let { (tileX, tileY) ->
                onTilePaint(tileX, tileY)
                lastPaintedTileX = tileX
                lastPaintedTileY = tileY
            }
        }

        val handleDraw: (Offset) -> Unit = { worldPosition ->
            canvasToMapCoordinates(worldPosition)?.let { (tileX, tileY) ->
                if (tileX != lastPaintedTileX || tileY != lastPaintedTileY) {
                    onTilePaint(tileX, tileY)
                    lastPaintedTileX = tileX
                    lastPaintedTileY = tileY
                }
            }
        }

        val handleDrawEnd: () -> Unit = {
            lastPaintedTileX = -1
            lastPaintedTileY = -1
        }

        val gestureHandlerModifier = Modifier.mapGestureHandler(
            onPan = handlePan,
            onZoom = handleZoom,
            onDrawStart = handleDrawStart,
            onDraw = handleDraw,
            onDrawEnd = handleDrawEnd,
            onPointerMove = { /* currentPointerCanvasPosition not used here, unless your handler needs it */ },
            inputMode = inputMode,
            isEnabled = isMapAvailable,
            getCurrentViewOffsetX = { viewOffsetX },
            getCurrentViewOffsetY = { viewOffsetY },
            getCurrentViewZoom = { viewZoomLevel },
            getCanvasWidth = { currentWidthPx },
            getCanvasHeight = { currentHeightPx }
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .then(gestureHandlerModifier)
        ) {
            if (currentWidthPx <= 0f || currentHeightPx <= 0f) {
                // This state should ideally not happen if BoxWithConstraints behaves
                println("MapCanvas: Drawing skipped, invalid BoxWithConstraints dimensions ($currentWidthPx x $currentHeightPx).")
                return@Canvas
            }

            tileMap?.let { tm ->
                translate(left = viewOffsetX, top = viewOffsetY) {
                    scale(scale = viewZoomLevel, pivot = Offset.Zero) {
                        drawFullTileMapInternal(
                            tileMap = tm,
                            gridColor = gridColor,
                            canvasWidth = currentWidthPx,
                            canvasHeight = currentHeightPx,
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

private fun DrawScope.drawFullTileMapInternal(
    tileMap: TileMap,
    gridColor: Color,
    canvasWidth: Float,
    canvasHeight: Float,
    currentViewOffsetX: Float,
    currentViewOffsetY: Float,
    currentViewZoom: Float
) {
    val tileWidthWorld = tileMap.tileWidthPx.toFloat()
    val tileHeightWorld = tileMap.tileHeightPx.toFloat()

    if (tileWidthWorld <= 0 || tileHeightWorld <= 0 || currentViewZoom <= 0f || currentViewZoom.isNaN() || currentViewZoom.isInfinite()) {
        println("drawFullTileMapInternal ERROR: Invalid tile dimensions or zoom. tileW=$tileWidthWorld, tileH=$tileHeightWorld, zoom=$currentViewZoom")
        return
    }

    val visibleMapRectLeft = (-currentViewOffsetX) / currentViewZoom
    val visibleMapRectTop = (-currentViewOffsetY) / currentViewZoom
    val visibleMapRectRight = (-currentViewOffsetX + canvasWidth) / currentViewZoom
    val visibleMapRectBottom = (-currentViewOffsetY + canvasHeight) / currentViewZoom

    val firstVisibleTileX = (visibleMapRectLeft / tileWidthWorld).toInt().coerceAtLeast(0)
    val firstVisibleTileY = (visibleMapRectTop / tileHeightWorld).toInt().coerceAtLeast(0)
    val maxTileX = (tileMap.mapWidth - 1).coerceAtLeast(0)
    val maxTileY = (tileMap.mapHeight - 1).coerceAtLeast(0)
    val lastVisibleTileX = (visibleMapRectRight / tileWidthWorld).toInt().coerceAtMost(maxTileX)
    val lastVisibleTileY = (visibleMapRectBottom / tileHeightWorld).toInt().coerceAtMost(maxTileY)


    if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) {
        return // No tiles visible
    }

    // Simplified assumption: the first tileset is used, or tile IDs are directly usable.
    // Replace with your actual logic if multiple tilesets are involved.
    val tileSetToUse = tileMap.tileSets.firstOrNull()

    tileMap.layers.forEach { layer ->
        if (layer.isVisible) {
            for (y in firstVisibleTileY..lastVisibleTileY) {
                if (y !in 0 until layer.height) continue
                for (x in firstVisibleTileX..lastVisibleTileX) {
                    if (x !in 0 until layer.width) continue

                    val tileIdToDraw = layer.getTileId(x, y)
                    if (tileIdToDraw == TileMap.EMPTY_TILE_ID) continue

                    drawMapTileInternal(
                        tileSetToUse = tileSetToUse,
                        tileId = tileIdToDraw,
                        mapX = x,
                        mapY = y,
                        tileWidthWorld = tileWidthWorld,
                        tileHeightWorld = tileHeightWorld
                    )
                }
            }
        }
    }

    drawMapGridInternal(
        firstVisibleTileX = firstVisibleTileX,
        firstVisibleTileY = firstVisibleTileY,
        lastVisibleTileX = lastVisibleTileX,
        lastVisibleTileY = lastVisibleTileY,
        tileWidthWorld = tileWidthWorld,
        tileHeightWorld = tileHeightWorld,
        gridColor = gridColor,
        currentViewZoom = currentViewZoom
    )
}

private fun DrawScope.drawMapTileInternal(
    tileSetToUse: org.menagerie.tilemap.model.TileSet?,
    tileId: Int?,
    mapX: Int,
    mapY: Int,
    tileWidthWorld: Float,
    tileHeightWorld: Float
) {
    if (tileId == null || tileId == TileMap.EMPTY_TILE_ID) return

    val dstLeft = mapX * tileWidthWorld
    val dstTop = mapY * tileHeightWorld

    if (tileSetToUse != null && tileSetToUse.isLoaded && tileSetToUse.sourceImage != null) {
        val tileSetImage = tileSetToUse.sourceImage
        val srcTileWidth = tileSetToUse.tileSize.width
        val srcTileHeight = tileSetToUse.tileSize.height
        val columnsInTileSet = tileSetToUse.columns

        val localTileId = tileId

        if (localTileId < 0 || localTileId >= tileSetToUse.totalTiles) {
            drawTileFallbackInternal(dstLeft, dstTop, tileWidthWorld, tileHeightWorld, tileId)
            return
        }

        val srcRectX = (localTileId % columnsInTileSet) * srcTileWidth
        val srcRectY = (localTileId / columnsInTileSet) * srcTileHeight

        drawImage(
            image = tileSetImage,
            srcOffset = IntOffset(srcRectX, srcRectY),
            srcSize = IntSize(srcTileWidth, srcTileHeight),
            dstOffset = IntOffset(dstLeft.toInt(), dstTop.toInt()),
            dstSize = IntSize(tileWidthWorld.toInt(), tileHeightWorld.toInt())
        )
    } else {
        drawTileFallbackInternal(dstLeft, dstTop, tileWidthWorld, tileHeightWorld, tileId)
    }
}

private fun DrawScope.drawTileFallbackInternal(
    dstLeft: Float,
    dstTop: Float,
    tileWidthWorld: Float,
    tileHeightWorld: Float,
    tileId: Int,
) {
    val tileColor = when (tileId % 5) {
        0 -> Color.Blue; 1 -> Color.Green; 2 -> Color.Red
        3 -> Color.Yellow; else -> Color.Magenta
    }.copy(alpha = 0.5f)
    drawRect(
        color = tileColor,
        topLeft = Offset(dstLeft, dstTop),
        size = Size(tileWidthWorld, tileHeightWorld)
    )
}

private fun DrawScope.drawMapGridInternal(
    firstVisibleTileX: Int,
    firstVisibleTileY: Int,
    lastVisibleTileX: Int,
    lastVisibleTileY: Int,
    tileWidthWorld: Float,
    tileHeightWorld: Float,
    gridColor: Color,
    currentViewZoom: Float
) {
    val gridStartX = firstVisibleTileX * tileWidthWorld
    val gridStartY = firstVisibleTileY * tileHeightWorld
    val gridEndX = (lastVisibleTileX + 1) * tileWidthWorld
    val gridEndY = (lastVisibleTileY + 1) * tileHeightWorld
    val gridStrokeWidth = (1f / currentViewZoom).coerceAtLeast(0.1f)

    if (lastVisibleTileY >= firstVisibleTileY) {
        for (yGrid in firstVisibleTileY..(lastVisibleTileY + 1)) {
            drawLine(
                color = gridColor,
                start = Offset(gridStartX, yGrid * tileHeightWorld),
                end = Offset(gridEndX, yGrid * tileHeightWorld),
                strokeWidth = gridStrokeWidth
            )
        }
    }
    if (lastVisibleTileX >= firstVisibleTileX) {
        for (xGrid in firstVisibleTileX..(lastVisibleTileX + 1)) {
            drawLine(
                color = gridColor,
                start = Offset(xGrid * tileWidthWorld, gridStartY),
                end = Offset(xGrid * tileWidthWorld, gridEndY),
                strokeWidth = gridStrokeWidth
            )
        }
    }
}

