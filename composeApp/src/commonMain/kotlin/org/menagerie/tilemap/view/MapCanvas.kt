package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas as ComposeCanvasInternal
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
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
    var lastReportedCanvasActualSize by remember { mutableStateOf(IntSize.Zero) }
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
            if (newSize.width > 0 && newSize.height > 0 && newSize != lastReportedCanvasActualSize) {
                lastReportedCanvasActualSize = newSize
                onCanvasReady?.invoke(newSize)
            }
        }

        val isMapAvailable = tileMap != null

        val currentTileMapState = tileMap
        val currentViewZoomState = viewZoomLevel
        val currentViewOffsetXState = viewOffsetX
        val currentViewOffsetYState = viewOffsetY
        val currentGridColorState = gridColor
        val currentBackgroundColorState = backgroundColor

        val zoomedContentWidth = remember(currentTileMapState, currentViewZoomState) {
            currentTileMapState?.let { it.mapWidth * it.tileWidthPx * currentViewZoomState } ?: 0f
        }
        val zoomedContentHeight = remember(currentTileMapState, currentViewZoomState) {
            currentTileMapState?.let { it.mapHeight * it.tileHeightPx * currentViewZoomState } ?: 0f
        }

        val handlePan: (Offset) -> Unit = handlePan@{ delta ->
            if (currentTileMapState == null) return@handlePan
            val minPanX = if (zoomedContentWidth < currentWidthPx) 0f else (currentWidthPx - zoomedContentWidth)
            val maxPanX = if (zoomedContentWidth < currentWidthPx) (currentWidthPx - zoomedContentWidth).coerceAtLeast(0f) else 0f
            val minPanY = if (zoomedContentHeight < currentHeightPx) 0f else (currentHeightPx - zoomedContentHeight)
            val maxPanY = if (zoomedContentHeight < currentHeightPx) (currentHeightPx - zoomedContentHeight).coerceAtLeast(0f) else 0f
            viewOffsetX = (viewOffsetX + delta.x).coerceIn(minPanX, maxPanX)
            viewOffsetY = (viewOffsetY + delta.y).coerceIn(minPanY, maxPanY)
        }

        val handleZoom: (Float, Offset) -> Unit = handleZoom@{ factor, focalPoint ->
            if (currentTileMapState == null) return@handleZoom
            val oldZoom = viewZoomLevel
            val newZoom = (viewZoomLevel * factor).coerceIn(0.1f, 10f)
            if (newZoom == oldZoom) return@handleZoom

            // focalPoint is a raw screen coordinate from the gesture handler
            val mapFocalX = (focalPoint.x - viewOffsetX) / oldZoom
            val mapFocalY = (focalPoint.y - viewOffsetY) / oldZoom

            val tentativeOffsetX = focalPoint.x - (mapFocalX * newZoom)
            val tentativeOffsetY = focalPoint.y - (mapFocalY * newZoom)

            val newZoomedContentWidth = currentTileMapState.mapWidth * currentTileMapState.tileWidthPx * newZoom
            val newZoomedContentHeight = currentTileMapState.mapHeight * currentTileMapState.tileHeightPx * newZoom

            val finalNewOffsetX = if (newZoomedContentWidth < currentWidthPx) {
                tentativeOffsetX.coerceIn(0f, (currentWidthPx - newZoomedContentWidth).coerceAtLeast(0f))
            } else {
                tentativeOffsetX.coerceIn((currentWidthPx - newZoomedContentWidth), 0f)
            }
            val finalNewOffsetY = if (newZoomedContentHeight < currentHeightPx) {
                tentativeOffsetY.coerceIn(0f, (currentHeightPx - newZoomedContentHeight).coerceAtLeast(0f))
            } else {
                tentativeOffsetY.coerceIn((currentHeightPx - newZoomedContentHeight), 0f)
            }
            viewOffsetX = finalNewOffsetX
            viewOffsetY = finalNewOffsetY
            viewZoomLevel = newZoom
        }

        // *** THIS IS THE CORRECTED FUNCTION ***
        val canvasToMapCoordinates: (Offset) -> Pair<Int, Int>? = canvasToMapCoordinates@{ mapWorldPos ->
            // mapWorldPos is received from mapGestureHandler's screenToWorld,
            // so it's ALREADY in map content coordinates (independent of screen pan/zoom).
            currentTileMapState?.let { tm ->
                if (tm.tileWidthPx <= 0 || tm.tileHeightPx <= 0) { // No need to check viewZoomLevel here
                    return@canvasToMapCoordinates null
                }
                // Directly use mapWorldPos to find tile coordinates
                val tileX = (mapWorldPos.x / tm.tileWidthPx).toInt()
                val tileY = (mapWorldPos.y / tm.tileHeightPx).toInt()

                if (tileX in 0 until tm.mapWidth && tileY in 0 until tm.mapHeight) {
                    Pair(tileX, tileY)
                } else {
                    // println("MapCanvas canvasToMapCoordinates: Mapped $mapWorldPos to out-of-bounds tile ($tileX, $tileY)")
                    null
                }
            }
        }

        val handleDrawStart: (Offset) -> Unit = { mapWorldPosition -> // Parameter name changed for clarity
            // mapWorldPosition is from mapGestureHandler, already transformed by screenToWorld
            // println("MapCanvas handleDrawStart: mapWorldPos: $mapWorldPosition")
            canvasToMapCoordinates(mapWorldPosition)?.let { (tileX, tileY) ->
                // println("MapCanvas handleDrawStart: Mapped to tile: ($tileX, $tileY)")
                onTilePaint(tileX, tileY)
                lastPaintedTileX = tileX
                lastPaintedTileY = tileY
            }
        }

        val handleDraw: (Offset) -> Unit = { mapWorldPosition -> // Parameter name changed for clarity
            canvasToMapCoordinates(mapWorldPosition)?.let { (tileX, tileY) ->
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
            onDrawStart = handleDrawStart, // Receives map world coordinates
            onDraw = handleDraw,           // Receives map world coordinates
            onDrawEnd = handleDrawEnd,
            onPointerMove = { /* mapWorldPos -> latestOnPointerMove(mapWorldPos) if needed */ },
            inputMode = inputMode,
            isEnabled = isMapAvailable,
            getCurrentViewOffsetX = { viewOffsetX },
            getCurrentViewOffsetY = { viewOffsetY },
            getCurrentViewZoom = { viewZoomLevel },
            getCanvasWidth = { currentWidthPx },
            getCanvasHeight = { currentHeightPx }
        )

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .background(currentBackgroundColorState)
                .then(gestureHandlerModifier)
                .drawWithCache {
                    val tileMapData = currentTileMapState
                    val zoom = currentViewZoomState // Screen zoom
                    val offsetX = currentViewOffsetXState // Screen offset
                    val offsetY = currentViewOffsetYState // Screen offset
                    val gridColorData = currentGridColorState
                    val cacheDrawSize = IntSize(constraints.maxWidth, constraints.maxHeight)

                    var cachedBitmapHolder by mutableStateOf<Pair<ImageBitmap, Triple<IntSize, TileMap?, Color>>?>(null)

                    onDrawWithContent {
                        if (cacheDrawSize.width <= 0 || cacheDrawSize.height <= 0) {
                            drawContent()
                            return@onDrawWithContent
                        }

                        val currentBitmapParams = Triple(cacheDrawSize, tileMapData, gridColorData)
                        var rebuildReason = ""

                        val needsRebuild = when {
                            cachedBitmapHolder == null -> {
                                rebuildReason = "initial_creation"
                                true
                            }
                            cachedBitmapHolder!!.second.first != cacheDrawSize -> {
                                rebuildReason = "size_changed (old: ${cachedBitmapHolder!!.second.first}, new: $cacheDrawSize)"
                                true
                            }
                            cachedBitmapHolder!!.second.second !== tileMapData -> {
                                rebuildReason = "tilemap_instance_changed"
                                true
                            }
                            cachedBitmapHolder!!.second.third != gridColorData -> {
                                rebuildReason = "grid_color_changed"
                                true
                            }
                            // The bitmap is specific to the current pan/zoom, which are 'offsetX', 'offsetY', 'zoom'.
                            // drawWithCache automatically re-runs its block if these external states change.
                            // So, an explicit check for offsetX/Y/zoom against cached values isn't strictly necessary
                            // for triggering a *re-evaluation* of the drawWithCache block.
                            // The important part is that the bitmap *content* is generated using the *current* offsetX/Y/zoom.
                            else -> false
                        }

                        val activeBitmap: ImageBitmap
                        if (needsRebuild) {
                            if (rebuildReason.isNotEmpty()) {
                                println("MapCanvas: Rebuilding cached bitmap. Reason: $rebuildReason. Size: $cacheDrawSize Zoom: $zoom Offset: ($offsetX, $offsetY)")
                            } else {
                                // This case implies one of the states (zoom, offsetX, offsetY) captured by drawWithCache changed.
                                println("MapCanvas: Rebuilding cached bitmap (state change). Size: $cacheDrawSize Zoom: $zoom Offset: ($offsetX, $offsetY)")
                            }

                            if (tileMapData != null && cacheDrawSize.width > 0 && cacheDrawSize.height > 0) {
                                val newBitmap = ImageBitmap(cacheDrawSize.width, cacheDrawSize.height)
                                val canvasDrawScope = CanvasDrawScope()
                                canvasDrawScope.draw(
                                    density = this,
                                    layoutDirection = this.layoutDirection,
                                    canvas = ComposeCanvasInternal(newBitmap),
                                    size = Size(cacheDrawSize.width.toFloat(), cacheDrawSize.height.toFloat())
                                ) {
                                    translate(left = offsetX, top = offsetY) { // Apply screen pan
                                        scale(scale = zoom, pivot = Offset.Zero) { // Apply screen zoom
                                            val contentWidthToDraw = cacheDrawSize.width / zoom
                                            val contentHeightToDraw = cacheDrawSize.height / zoom
                                            drawFullTileMapInternal(
                                                tileMap = tileMapData,
                                                gridColor = gridColorData,
                                                canvasWidth = contentWidthToDraw,
                                                canvasHeight = contentHeightToDraw,
                                                currentViewZoom = zoom // Pass screen zoom for grid
                                            )
                                        }
                                    }
                                }
                                activeBitmap = newBitmap
                                cachedBitmapHolder = Pair(activeBitmap, currentBitmapParams)
                            } else {
                                activeBitmap = ImageBitmap(1, 1) // Fallback for no data
                                cachedBitmapHolder = null
                            }
                        } else {
                            activeBitmap = cachedBitmapHolder!!.first
                        }

                        if (activeBitmap.width > 0 && activeBitmap.height > 0) {
                            drawImage(activeBitmap)
                        }
                        drawContent()
                    }
                }
        )
    }
}

private fun DrawScope.drawFullTileMapInternal(
    tileMap: TileMap,
    gridColor: Color,
    canvasWidth: Float, // Unzoomed map content width to draw
    canvasHeight: Float, // Unzoomed map content height to draw
    // currentViewOffsetX/Y are not strictly needed here for tile placement anymore
    // as the external translate/scale handles positioning the entire block of content.
    // currentViewZoom is needed for grid line thickness.
    currentViewZoom: Float
) {
    val tileWidthWorld = tileMap.tileWidthPx.toFloat()
    val tileHeightWorld = tileMap.tileHeightPx.toFloat()

    if (tileWidthWorld <= 0f || tileHeightWorld <= 0f) {
        return
    }

    val firstVisibleTileX = 0
    val firstVisibleTileY = 0
    val maxTileX = (tileMap.mapWidth - 1).coerceAtLeast(0)
    val maxTileY = (tileMap.mapHeight - 1).coerceAtLeast(0)

    val lastVisibleTileX = ((canvasWidth / tileWidthWorld).toInt() + 1).coerceAtMost(maxTileX)
    val lastVisibleTileY = ((canvasHeight / tileHeightWorld).toInt() + 1).coerceAtMost(maxTileY)

    if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) {
        return
    }

    val tileSetToUse = tileMap.tileSets.firstOrNull()

    tileMap.layers.forEach { layer ->
        if (layer.isVisible) {
            for (y in firstVisibleTileY..lastVisibleTileY) {
                if (y !in 0 until layer.height || y > maxTileY) continue
                for (x in firstVisibleTileX..lastVisibleTileX) {
                    if (x !in 0 until layer.width || x > maxTileX) continue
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
    val gridStrokeWidth = (1f / currentViewZoom).coerceAtLeast(0.2f).coerceAtMost(1f)
    if (lastVisibleTileY >= firstVisibleTileY) {
        for (yGrid in firstVisibleTileY..(lastVisibleTileY + 1)) {
            val lineY = yGrid * tileHeightWorld
            drawLine(
                color = gridColor,
                start = Offset(gridStartX, lineY),
                end = Offset(gridEndX, lineY),
                strokeWidth = gridStrokeWidth
            )
        }
    }
    if (lastVisibleTileX >= firstVisibleTileX) {
        for (xGrid in firstVisibleTileX..(lastVisibleTileX + 1)) {
            val lineX = xGrid * tileWidthWorld
            drawLine(
                color = gridColor,
                start = Offset(lineX, gridStartY),
                end = Offset(lineX, gridEndY),
                strokeWidth = gridStrokeWidth
            )
        }
    }
}


