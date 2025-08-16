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
// Import your top-level functions directly:
import org.menagerie.tilemap.model.extractLocalTileId
import org.menagerie.tilemap.model.extractTileSetId
import org.menagerie.tilemap.util.mapGestureHandler
import kotlin.math.absoluteValue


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

        val canvasToMapCoordinates: (Offset) -> Pair<Int, Int>? = canvasToMapCoordinates@{ mapWorldPos ->
            currentTileMapState?.let { tm ->
                if (tm.tileWidthPx <= 0 || tm.tileHeightPx <= 0) {
                    return@canvasToMapCoordinates null
                }
                val tileX = (mapWorldPos.x / tm.tileWidthPx).toInt()
                val tileY = (mapWorldPos.y / tm.tileHeightPx).toInt()
                if (tileX in 0 until tm.mapWidth && tileY in 0 until tm.mapHeight) {
                    Pair(tileX, tileY)
                } else {
                    null
                }
            }
        }

        val handleDrawStart: (Offset) -> Unit = { mapWorldPosition ->
            canvasToMapCoordinates(mapWorldPosition)?.let { (tileX, tileY) ->
                onTilePaint(tileX, tileY)
                lastPaintedTileX = tileX
                lastPaintedTileY = tileY
            }
        }

        val handleDraw: (Offset) -> Unit = { mapWorldPosition ->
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
            onDrawStart = handleDrawStart,
            onDraw = handleDraw,
            onDrawEnd = handleDrawEnd,
            onPointerMove = { /* For future use if needed */ },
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
                    val zoom = currentViewZoomState
                    val offsetX = currentViewOffsetXState
                    val offsetY = currentViewOffsetYState
                    val gridColorData = currentGridColorState
                    val cacheDrawSize = IntSize(constraints.maxWidth, constraints.maxHeight)

                    var cachedBitmapHolder by mutableStateOf<Pair<ImageBitmap, Triple<IntSize, TileMap?, Color>>?>(null)

                    onDrawWithContent {
                        if (cacheDrawSize.width <= 0 || cacheDrawSize.height <= 0) {
                            drawContent()
                            return@onDrawWithContent
                        }

                        val currentBitmapParams = Triple(cacheDrawSize, tileMapData, gridColorData)
                        val needsRebuild = cachedBitmapHolder == null ||
                                cachedBitmapHolder!!.second.first != cacheDrawSize ||
                                cachedBitmapHolder!!.second.second !== tileMapData ||
                                cachedBitmapHolder!!.second.third != gridColorData

                        val activeBitmap: ImageBitmap
                        if (needsRebuild) {
                            if (tileMapData != null && cacheDrawSize.width > 0 && cacheDrawSize.height > 0) {
                                val newBitmap = ImageBitmap(cacheDrawSize.width, cacheDrawSize.height)
                                val canvasDrawScope = CanvasDrawScope()
                                canvasDrawScope.draw(
                                    density = this,
                                    layoutDirection = this.layoutDirection,
                                    canvas = ComposeCanvasInternal(newBitmap),
                                    size = Size(cacheDrawSize.width.toFloat(), cacheDrawSize.height.toFloat())
                                ) {
                                    translate(left = offsetX, top = offsetY) {
                                        scale(scale = zoom, pivot = Offset.Zero) {
                                            val contentWidthToDraw = cacheDrawSize.width / zoom
                                            val contentHeightToDraw = cacheDrawSize.height / zoom
                                            drawFullTileMapInternal(
                                                tileMap = tileMapData,
                                                gridColor = gridColorData,
                                                canvasWidth = contentWidthToDraw,
                                                canvasHeight = contentHeightToDraw,
                                                currentViewZoom = zoom
                                            )
                                        }
                                    }
                                }
                                activeBitmap = newBitmap
                                cachedBitmapHolder = Pair(activeBitmap, currentBitmapParams)
                            } else {
                                activeBitmap = ImageBitmap(1,1) // Create a minimal bitmap if no data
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
    canvasWidth: Float,
    canvasHeight: Float,
    currentViewZoom: Float
) {
    val tileWidthWorld = tileMap.tileWidthPx.toFloat()
    val tileHeightWorld = tileMap.tileHeightPx.toFloat()

    if (tileWidthWorld <= 0f || tileHeightWorld <= 0f) return

    val firstVisibleTileX = 0
    val firstVisibleTileY = 0
    val maxTileX = (tileMap.mapWidth - 1).coerceAtLeast(0)
    val maxTileY = (tileMap.mapHeight - 1).coerceAtLeast(0)
    val lastVisibleTileX = ((canvasWidth / tileWidthWorld).toInt() + 1).coerceAtMost(maxTileX)
    val lastVisibleTileY = ((canvasHeight / tileHeightWorld).toInt() + 1).coerceAtMost(maxTileY)

    if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) return

    tileMap.layers.forEach { layer ->
        if (layer.isVisible) {
            for (y in firstVisibleTileY..lastVisibleTileY) {
                if (y !in 0 until layer.height || y > maxTileY) continue
                for (x in firstVisibleTileX..lastVisibleTileX) {
                    if (x !in 0 until layer.width || x > maxTileX) continue

                    val globalTileIdToDraw = layer.getTileId(x, y)
                    // Use TileMap.EMPTY_TILE_ID for consistency
                    if (globalTileIdToDraw == null || globalTileIdToDraw == TileMap.EMPTY_TILE_ID) continue

                    // Use the imported top-level functions
                    val tileSetId = extractTileSetId(globalTileIdToDraw)
                    val localTileId = extractLocalTileId(globalTileIdToDraw)
                    val targetTileSet = tileMap.tileSets[tileSetId]

                    drawMapTileInternal(
                        tileSetToUse = targetTileSet,
                        localTileIdToDraw = localTileId,
                        mapX = x,
                        mapY = y,
                        tileWidthWorld = tileWidthWorld,
                        tileHeightWorld = tileHeightWorld,
                        fallbackGlobalTileId = globalTileIdToDraw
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
    localTileIdToDraw: Int?,
    mapX: Int,
    mapY: Int,
    tileWidthWorld: Float,
    tileHeightWorld: Float,
    fallbackGlobalTileId: Int
) {
    // localTileIdToDraw being -1 (from extraction of EMPTY_TILE_ID) is handled by the check below.
    // The caller (drawFullTileMapInternal) already filters out TileMap.EMPTY_TILE_ID.
    // So, if localTileIdToDraw is null or < 0 here, it implies an issue with a non-empty tile's ID.
    if (localTileIdToDraw == null || localTileIdToDraw < 0) {
        drawTileFallbackInternal(mapX * tileWidthWorld, mapY * tileHeightWorld, tileWidthWorld, tileHeightWorld, fallbackGlobalTileId)
        return
    }

    val dstLeft = mapX * tileWidthWorld
    val dstTop = mapY * tileHeightWorld

    if (tileSetToUse != null && tileSetToUse.isLoaded && tileSetToUse.sourceImage != null) {
        val tileSetImage = tileSetToUse.sourceImage
        val srcTileWidth = tileSetToUse.tileSize.width
        val srcTileHeight = tileSetToUse.tileSize.height
        val columnsInTileSet = tileSetToUse.columns

        if (localTileIdToDraw >= tileSetToUse.totalTiles) {
            drawTileFallbackInternal(dstLeft, dstTop, tileWidthWorld, tileHeightWorld, fallbackGlobalTileId)
            return
        }

        val srcRectX = (localTileIdToDraw % columnsInTileSet) * srcTileWidth
        val srcRectY = (localTileIdToDraw / columnsInTileSet) * srcTileHeight

        drawImage(
            image = tileSetImage,
            srcOffset = IntOffset(srcRectX, srcRectY),
            srcSize = IntSize(srcTileWidth, srcTileHeight),
            dstOffset = IntOffset(dstLeft.toInt(), dstTop.toInt()),
            dstSize = IntSize(tileWidthWorld.toInt(), tileHeightWorld.toInt())
        )
    } else {
        drawTileFallbackInternal(dstLeft, dstTop, tileWidthWorld, tileHeightWorld, fallbackGlobalTileId)
    }
}

private fun DrawScope.drawTileFallbackInternal(
    dstLeft: Float,
    dstTop: Float,
    tileWidthWorld: Float,
    tileHeightWorld: Float,
    globalTileId: Int,
) {
    // Ensure globalTileId is not TileMap.EMPTY_TILE_ID to avoid issues with modulo on negative numbers if EMPTY_TILE_ID is negative.
    // If it is EMPTY_TILE_ID, maybe draw a specific color or just return.
    // For now, let's assume if we reach here with EMPTY_TILE_ID, it's an unexpected state, but we'll try to color it.
    val safeGlobalIdForColoring = if (globalTileId == TileMap.EMPTY_TILE_ID) 0 else globalTileId

    val tileColor = when (safeGlobalIdForColoring.absoluteValue % 5) { // Use absoluteValue for safety with modulo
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
