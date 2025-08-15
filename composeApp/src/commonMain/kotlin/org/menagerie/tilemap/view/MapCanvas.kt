package org.menagerie.tilemap.view

// Assuming all necessary imports from your "works until resize" version are here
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.util.mapGestureHandler
// If you added snapshotFlow and collectLatest for the resize-handling LaunchedEffect,
// they might not be strictly needed if we are only using the original LaunchedEffect here.
// import kotlinx.coroutines.flow.snapshotFlow
// import kotlinx.coroutines.flow.collectLatest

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
    var lastPaintedTileX by remember { mutableStateOf(-1) }
    var lastPaintedTileY by remember { mutableStateOf(-1) }

    var viewOffsetX by remember { mutableStateOf(0f) }
    var viewOffsetY by remember { mutableStateOf(0f) }
    var viewZoomLevel by remember { mutableStateOf(1.0f) }

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val currentWidthPx = constraints.maxWidth.toFloat()
        val currentHeightPx = constraints.maxHeight.toFloat()

        // --- THIS BLOCK IS UNTOUCHED AS PER YOUR INSTRUCTION ---
        // (Taken from the "works until resize" version or your specific request)
        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            val newSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            if (newSize.width > 400 && newSize.height > 400) { // Ensure valid size
                onCanvasReady?.invoke(newSize)
            }
        }
        // --- END OF UNTOUCHED BLOCK ---

        // NOTE: The resize-handling LaunchedEffect that was added in the
        // "this works until you resize the map, and then it zooms to bottom right"
        // attempt is NOT included here, as we are focusing on the "always kinda pans to the right"
        // issue first, using the "works until resize" version as the base.

        val isMapAvailable = tileMap != null

        val handlePan: (Offset) -> Unit = handlePan@{ delta ->
            if (tileMap == null || viewZoomLevel <= 0f) return@handlePan

            val currentContentWidth = tileMap.mapWidth * tileMap.tileWidthPx * viewZoomLevel
            val currentContentHeight = tileMap.mapHeight * tileMap.tileHeightPx * viewZoomLevel

            val minPanX: Float
            val maxPanX: Float
            if (currentContentWidth < currentWidthPx) {
                minPanX = 0f
                maxPanX = (currentWidthPx - currentContentWidth).coerceAtLeast(0f)
            } else {
                minPanX = currentWidthPx - currentContentWidth
                maxPanX = 0f
            }

            val minPanY: Float
            val maxPanY: Float
            if (currentContentHeight < currentHeightPx) {
                minPanY = 0f
                maxPanY = (currentHeightPx - currentContentHeight).coerceAtLeast(0f)
            } else {
                minPanY = currentHeightPx - currentContentHeight
                maxPanY = 0f
            }

            viewOffsetX = (viewOffsetX + delta.x).coerceIn(minPanX, maxPanX)
            viewOffsetY = (viewOffsetY + delta.y).coerceIn(minPanY, maxPanY)
        }

        val handleZoom: (Float, Offset) -> Unit = handleZoom@{ zoomFactor, focalPoint ->
            if (tileMap == null) return@handleZoom

            val oldZoom = viewZoomLevel
            // val newZoomTarget = viewZoomLevel * zoomFactor // Intermediate step for clarity if needed
            val newZoom = (viewZoomLevel * zoomFactor).coerceIn(0.1f, 10f)


            if (newZoom == oldZoom) {
                println("Zoom: No change in zoom level (Old: $oldZoom, New Attempt: ${viewZoomLevel * zoomFactor}, Coerced New: $newZoom)")
                return@handleZoom
            }

            val screenFocalX = focalPoint.x
            val screenFocalY = focalPoint.y

            val mapContentFocalX = (screenFocalX - viewOffsetX) / oldZoom
            val mapContentFocalY = (screenFocalY - viewOffsetY) / oldZoom

            val tentativeViewOffsetX = screenFocalX - (mapContentFocalX * newZoom)
            val tentativeViewOffsetY = screenFocalY - (mapContentFocalY * newZoom)

            // --- Logging Block Start ---
            println("--- Zoom Event ---")
            println("Factor: $zoomFactor, ScreenFocal: ($screenFocalX, $screenFocalY)")
            println("OldZoom: $oldZoom, NewZoomAttempt: ${viewZoomLevel * zoomFactor}, NewZoomFinal: $newZoom")
            println("CurrentViewOffset: ($viewOffsetX, $viewOffsetY)")
            println("MapContentFocal (calculated): ($mapContentFocalX, $mapContentFocalY)")
            println("TentativeViewOffset (pre-coercion): ($tentativeViewOffsetX, $tentativeViewOffsetY)")
            // --- Logging Block End ---

            val oldViewOffsetXForLog = viewOffsetX // Capture before update for comparison
            val oldViewOffsetYForLog = viewOffsetY // Capture before update for comparison

            viewZoomLevel = newZoom // Update zoom level state *first*

            val newContentWidth = tileMap.mapWidth * tileMap.tileWidthPx * viewZoomLevel
            val newContentHeight = tileMap.mapHeight * tileMap.tileHeightPx * viewZoomLevel

            val minPanX: Float
            val maxPanX: Float
            if (newContentWidth < currentWidthPx) {
                minPanX = 0f
                maxPanX = (currentWidthPx - newContentWidth).coerceAtLeast(0f)
            } else {
                minPanX = currentWidthPx - newContentWidth
                maxPanX = 0f
            }

            val minPanY: Float
            val maxPanY: Float
            if (newContentHeight < currentHeightPx) {
                minPanY = 0f
                maxPanY = (currentHeightPx - newContentHeight).coerceAtLeast(0f)
            } else {
                minPanY = currentHeightPx - newContentHeight
                maxPanY = 0f
            }

            val finalViewOffsetX = tentativeViewOffsetX.coerceIn(minPanX, maxPanX)
            val finalViewOffsetY = tentativeViewOffsetY.coerceIn(minPanY, maxPanY)

            // --- Logging Block 2 Start ---
            println("CanvasDims: ($currentWidthPx x $currentHeightPx)")
            println("NewContentDims (after zoom $newZoom): ($newContentWidth x $newContentHeight)")
            println("PanBounds X: [$minPanX, $maxPanX], Y: [$minPanY, $maxPanY]")
            println("FinalViewOffset: ($finalViewOffsetX, $finalViewOffsetY) <-- Tentative was ($tentativeViewOffsetX, $tentativeViewOffsetY)")
            println("    OffsetChange X: ${finalViewOffsetX - oldViewOffsetXForLog}, Y: ${finalViewOffsetY - oldViewOffsetYForLog}")

            if (zoomFactor > 1.0f) { // Zooming IN
                if (finalViewOffsetX > oldViewOffsetXForLog + 0.001f) { // Added small tolerance for float comparison
                    println("    DRIFT_CHECK (Zoom IN): OffsetX became more positive (content left, view right). Delta: ${finalViewOffsetX - oldViewOffsetXForLog}")
                } else if (finalViewOffsetX < oldViewOffsetXForLog - 0.001f) {
                    println("    DRIFT_CHECK (Zoom IN): OffsetX became more negative (content right, view left). Delta: ${finalViewOffsetX - oldViewOffsetXForLog}")
                } else {
                    println("    DRIFT_CHECK (Zoom IN): OffsetX mostly stable.")
                }
            } else if (zoomFactor < 1.0f) { // Zooming OUT
                if (finalViewOffsetX > oldViewOffsetXForLog + 0.001f) {
                    println("    DRIFT_CHECK (Zoom OUT): OffsetX became more positive. Delta: ${finalViewOffsetX - oldViewOffsetXForLog}")
                } else if (finalViewOffsetX < oldViewOffsetXForLog - 0.001f) {
                    println("    DRIFT_CHECK (Zoom OUT): OffsetX became more negative. Delta: ${finalViewOffsetX - oldViewOffsetXForLog}")
                } else {
                    println("    DRIFT_CHECK (Zoom OUT): OffsetX mostly stable.")
                }
            }
            println("--- End Zoom Event ---")
            // --- Logging Block 2 End ---

            viewOffsetX = finalViewOffsetX
            viewOffsetY = finalViewOffsetY
        }

        val canvasToMapCoordinates: (Offset) -> Pair<Int, Int>? = { screenPos ->
            tileMap?.let { tm ->
                if (tm.tileWidthPx <= 0 || tm.tileHeightPx <= 0 || viewZoomLevel <= 0f) {
                    null
                } else {
                    val contentX = (screenPos.x - viewOffsetX) / viewZoomLevel
                    val contentY = (screenPos.y - viewOffsetY) / viewZoomLevel
                    val tileX = (contentX / tm.tileWidthPx).toInt()
                    val tileY = (contentY / tm.tileHeightPx).toInt()
                    if (tileX in 0 until tm.mapWidth && tileY in 0 until tm.mapHeight) {
                        Pair(tileX, tileY)
                    } else {
                        null
                    }
                }
            }
        }

        val handleDrawStart: (Offset) -> Unit = { screenPosition ->
            canvasToMapCoordinates(screenPosition)?.let { (tileX, tileY) ->
                onTilePaint(tileX, tileY)
                lastPaintedTileX = tileX
                lastPaintedTileY = tileY
            }
        }

        val handleDraw: (Offset) -> Unit = { screenPosition ->
            canvasToMapCoordinates(screenPosition)?.let { (tileX, tileY) ->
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
            onPointerMove = { /* Placeholder */ },
            inputMode = inputMode,
            isEnabled = isMapAvailable,
            getCurrentViewOffsetX = { viewOffsetX },
            getCurrentViewOffsetY = { viewOffsetY },
            getCurrentViewZoom = { viewZoomLevel },
            getCanvasWidth = { currentWidthPx },
            getCanvasHeight = { currentHeightPx }
        )

        val currentTileMapState = tileMap
        val currentViewZoomState = viewZoomLevel
        val currentViewOffsetXState = viewOffsetX
        val currentViewOffsetYState = viewOffsetY

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .then(gestureHandlerModifier)
                .drawWithCache {
                    var cachedImageBitmap: ImageBitmap? = null
                    var cachedForTileMap: TileMap? = null
                    var cachedForSize: IntSize = IntSize.Zero
                    var cachedForZoom: Float = 0f
                    var cachedForOffsetX: Float = Float.NaN
                    var cachedForOffsetY: Float = Float.NaN

                    onDrawWithContent {
                        if (currentWidthPx <= 0f || currentHeightPx <= 0f) {
                            drawContent()
                            return@onDrawWithContent
                        }

                        val canvasSize = IntSize(currentWidthPx.toInt(), currentHeightPx.toInt())

                        val needsRebuild = cachedImageBitmap == null ||
                                cachedForTileMap !== currentTileMapState ||
                                cachedForSize != canvasSize ||
                                cachedForZoom != currentViewZoomState ||
                                cachedForOffsetX != currentViewOffsetXState ||
                                cachedForOffsetY != currentViewOffsetYState

                        if (needsRebuild) {
                            val newCacheBitmap = ImageBitmap(
                                width = canvasSize.width.coerceAtLeast(1),
                                height = canvasSize.height.coerceAtLeast(1)
                            )
                            val canvasDrawScope = CanvasDrawScope()

                            canvasDrawScope.draw(
                                density = this,
                                layoutDirection = this.layoutDirection,
                                canvas = ComposeCanvas(newCacheBitmap),
                                size = Size(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                            ) {
                                drawRect(backgroundColor)
                                currentTileMapState?.let { tm ->
                                    translate(left = currentViewOffsetXState, top = currentViewOffsetYState) {
                                        scale(scale = currentViewZoomState, pivot = Offset.Zero) {
                                            val visibleWorldWidth = currentWidthPx / currentViewZoomState
                                            val visibleWorldHeight = currentHeightPx / currentViewZoomState
                                            drawFullTileMapInternal(
                                                tileMap = tm,
                                                gridColor = gridColor,
                                                canvasWidth = visibleWorldWidth,
                                                canvasHeight = visibleWorldHeight,
                                                currentViewOffsetX = 0f,
                                                currentViewOffsetY = 0f,
                                                currentViewZoom = 1.0f,
                                                screenZoom = currentViewZoomState
                                            )
                                        }
                                    }
                                }
                            }
                            cachedImageBitmap = newCacheBitmap
                            cachedForTileMap = currentTileMapState
                            cachedForSize = canvasSize
                            cachedForZoom = currentViewZoomState
                            cachedForOffsetX = currentViewOffsetXState
                            cachedForOffsetY = currentViewOffsetYState
                        }

                        cachedImageBitmap?.let {
                            drawImage(it, topLeft = Offset.Zero)
                        }
                        drawContent()
                    }
                }
        ) { /* OnDraw is managed by drawWithCache */ }
    }
}

// --- Helper Drawing Functions ---
// (drawFullTileMapInternal, drawMapTileInternal, drawTileFallbackInternal, drawMapGridInternal)
// These should be appended here from your "works until resize" version.
// They are assumed to be unchanged for this specific logging test.

private fun DrawScope.drawFullTileMapInternal(
    tileMap: TileMap,
    gridColor: Color,
    canvasWidth: Float,
    canvasHeight: Float,
    currentViewOffsetX: Float,
    currentViewOffsetY: Float,
    currentViewZoom: Float,
    screenZoom: Float
) {
    val tileWidthWorld = tileMap.tileWidthPx.toFloat()
    val tileHeightWorld = tileMap.tileHeightPx.toFloat()

    if (tileWidthWorld <= 0 || tileHeightWorld <= 0 || currentViewZoom <= 0f || currentViewZoom.isNaN() || currentViewZoom.isInfinite()) {
        return
    }

    val visibleMapRectLeft = 0f
    val visibleMapRectTop = 0f
    val visibleMapRectRight = canvasWidth
    val visibleMapRectBottom = canvasHeight

    val firstVisibleTileX = (visibleMapRectLeft / tileWidthWorld).toInt().coerceAtLeast(0)
    val firstVisibleTileY = (visibleMapRectTop / tileHeightWorld).toInt().coerceAtLeast(0)

    val maxTileX = (tileMap.mapWidth - 1).coerceAtLeast(0)
    val maxTileY = (tileMap.mapHeight - 1).coerceAtLeast(0)

    val bufferTiles = 1
    val lastVisibleTileX = ((visibleMapRectRight / tileWidthWorld).toInt() + bufferTiles).coerceAtMost(maxTileX)
    val lastVisibleTileY = ((visibleMapRectBottom / tileHeightWorld).toInt() + bufferTiles).coerceAtMost(maxTileY)

    if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) {
        return
    }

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
        currentScreenZoom = screenZoom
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
    val specificTileData = tileSetToUse?.tiles?.get(tileId)

    if (specificTileData?.image != null) {
        drawImage(
            image = specificTileData.image,
            dstOffset = IntOffset(dstLeft.toInt(), dstTop.toInt()),
            dstSize = IntSize(tileWidthWorld.toInt(), tileHeightWorld.toInt())
        )
    } else if (tileSetToUse != null && tileSetToUse.isLoaded && tileSetToUse.sourceImage != null) {
        val tileSetImage = tileSetToUse.sourceImage!!
        val srcTileWidth = tileSetToUse.tileSize.width
        val srcTileHeight = tileSetToUse.tileSize.height
        val columnsInTileSet = tileSetToUse.columns
        val localTileId = tileId
        if (localTileId < 0 || localTileId >= tileSetToUse.totalTiles || columnsInTileSet <= 0) {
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
    currentScreenZoom: Float
) {
    val gridStartX = firstVisibleTileX * tileWidthWorld
    val gridStartY = firstVisibleTileY * tileHeightWorld
    val gridEndX = (lastVisibleTileX + 1) * tileWidthWorld
    val gridEndY = (lastVisibleTileY + 1) * tileHeightWorld
    val gridStrokeWidth = (1f / currentScreenZoom).coerceAtLeast(0.1f).coerceAtMost(1.5f)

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
