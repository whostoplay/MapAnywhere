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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas as ComposeCanvasInternal
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.extractLocalTileId
import org.menagerie.tilemap.model.extractTileSetId
import org.menagerie.tilemap.util.mapGestureHandler // Assuming this is your multiplatform gesture handler
import org.menagerie.tilemap.view.toolbarViews.DragLayerTool
import org.menagerie.tilemap.view.toolbarViews.TileTool
import org.menagerie.tilemap.view.toolbarViews.Tool

import kotlin.math.absoluteValue
import kotlin.math.roundToInt


@Composable
fun MapCanvas(
    tileMap: TileMap?,
    modifier: Modifier = Modifier,
    onTileTool: (layerId: Int, tileX: Int, tileY: Int, currentGlobalTileId: Int) -> Unit,
    onDragLayerTool: (updatedLayer: MapLayer) -> Unit,
    onCanvasReady: ((canvasSize: IntSize) -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    gridColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
    interactionMode: InputMode, // Changed parameter name and type
    currentTool: Tool,
) {
    var lastReportedCanvasActualSize by remember { mutableStateOf(IntSize.Zero) }
    var lastPaintedLayerId by remember { mutableStateOf<Int?>(null) }
    var lastPaintedTileX by remember { mutableStateOf(-1) }
    var lastPaintedTileY by remember { mutableStateOf(-1) }

    // --- Dragging States ---
    var isDraggingLayer by remember { mutableStateOf(false) }
    var draggedLayerId by remember { mutableStateOf<Int?>(null) }
    var dragStartPointerPosition by remember { mutableStateOf(Offset.Zero) }
    var dragStartLayerOffset by remember { mutableStateOf(IntOffset.Zero) }
    var draggedLayerCopy by remember { mutableStateOf<MapLayer?>(null) }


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

        val currentTileMapState = tileMap
        val currentViewZoomState = viewZoomLevel
        val currentViewOffsetXState = viewOffsetX
        val currentViewOffsetYState = viewOffsetY
        val currentGridColorState = gridColor
        val currentBackgroundColorState = backgroundColor

        val contentBoundingBox = remember(currentTileMapState) {
            val tm = currentTileMapState
            if (tm == null || tm.layers.none { it.isVisible }) {
                Rect(0f, 0f, tm?.mapWidth?.toFloat() ?: 1f, tm?.mapHeight?.toFloat() ?: 1f)
            } else {
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = Float.MIN_VALUE
                var maxY = Float.MIN_VALUE
                var hasVisibleContent = false

                tm.layers.forEach { layer ->
                    if (layer.isVisible) {
                        hasVisibleContent = true
                        val layerPixelWidth = layer.layerGridWidth * layer.tilePixelWidth
                        val layerPixelHeight = layer.layerGridHeight * layer.tilePixelHeight
                        minX = minOf(minX, layer.offsetX.toFloat())
                        minY = minOf(minY, layer.offsetY.toFloat())
                        maxX = maxOf(maxX, layer.offsetX.toFloat() + layerPixelWidth)
                        maxY = maxOf(maxY, layer.offsetY.toFloat() + layerPixelHeight)
                    }
                }
                if (!hasVisibleContent || minX >= maxX || minY >= maxY) {
                    Rect(0f, 0f, tm.mapWidth.toFloat(), tm.mapHeight.toFloat())
                } else {
                    Rect(minX, minY, maxX, maxY)
                }
            }
        }

        val mapContentTotalUnzoomedWidthPx = contentBoundingBox.width
        val mapContentTotalUnzoomedHeightPx = contentBoundingBox.height

        val zoomedContentWidth = mapContentTotalUnzoomedWidthPx * currentViewZoomState
        val zoomedContentHeight = mapContentTotalUnzoomedHeightPx * currentViewZoomState

        val handlePan: (Offset) -> Unit = handlePan@{ delta ->
            if (currentTileMapState == null) return@handlePan

            val currentMapContentLeftEdgeWorld = contentBoundingBox.left * currentViewZoomState
            val currentMapContentTopEdgeWorld = contentBoundingBox.top * currentViewZoomState

            val minPanX: Float
            val maxPanX: Float

            if (zoomedContentWidth <= currentWidthPx) {
                maxPanX = -currentMapContentLeftEdgeWorld
                minPanX = currentWidthPx - (contentBoundingBox.right * currentViewZoomState)
            } else {
                minPanX = currentWidthPx - (contentBoundingBox.right * currentViewZoomState)
                maxPanX = -currentMapContentLeftEdgeWorld
            }

            val minPanY: Float
            val maxPanY: Float
            if (zoomedContentHeight <= currentHeightPx) {
                maxPanY = -currentMapContentTopEdgeWorld
                minPanY = currentHeightPx - (contentBoundingBox.bottom * currentViewZoomState)
            } else {
                minPanY = currentHeightPx - (contentBoundingBox.bottom * currentViewZoomState)
                maxPanY = -currentMapContentTopEdgeWorld
            }

            viewOffsetX = (viewOffsetX + delta.x).coerceIn(minPanX.coerceAtMost(maxPanX), maxPanX.coerceAtLeast(minPanX))
            viewOffsetY = (viewOffsetY + delta.y).coerceIn(minPanY.coerceAtMost(maxPanY), maxPanY.coerceAtLeast(minPanY))
        }


        val handleZoom: (Float, Offset) -> Unit = handleZoom@{ factor, focalPoint ->
            if (currentTileMapState == null) return@handleZoom
            val oldZoom = viewZoomLevel
            val newZoom = (viewZoomLevel * factor).coerceIn(0.05f, 20f)
            if (newZoom == oldZoom) return@handleZoom

            val mapFocalX = (focalPoint.x - viewOffsetX) / oldZoom
            val mapFocalY = (focalPoint.y - viewOffsetY) / oldZoom

            val tentativeOffsetX = focalPoint.x - (mapFocalX * newZoom)
            val tentativeOffsetY = focalPoint.y - (mapFocalY * newZoom)

            val newZoomedContentWidth = mapContentTotalUnzoomedWidthPx * newZoom
            val newZoomedContentHeight = mapContentTotalUnzoomedHeightPx * newZoom
            val newMapContentLeftEdgeWorld = contentBoundingBox.left * newZoom
            val newMapContentTopEdgeWorld = contentBoundingBox.top * newZoom

            val minPanX: Float
            val maxPanX: Float
            if (newZoomedContentWidth <= currentWidthPx) {
                maxPanX = -newMapContentLeftEdgeWorld
                minPanX = currentWidthPx - (contentBoundingBox.right * newZoom)
            } else {
                minPanX = currentWidthPx - (contentBoundingBox.right * newZoom)
                maxPanX = -newMapContentLeftEdgeWorld
            }

            val minPanY: Float
            val maxPanY: Float
            if (newZoomedContentHeight <= currentHeightPx) {
                maxPanY = -newMapContentTopEdgeWorld
                minPanY = currentHeightPx - (contentBoundingBox.bottom * newZoom)
            } else {
                minPanY = currentHeightPx - (contentBoundingBox.bottom * newZoom)
                maxPanY = -newMapContentTopEdgeWorld
            }

            viewOffsetX = tentativeOffsetX.coerceIn(minPanX.coerceAtMost(maxPanX), maxPanX.coerceAtLeast(minPanX))
            viewOffsetY = tentativeOffsetY.coerceIn(minPanY.coerceAtMost(maxPanY), maxPanY.coerceAtLeast(minPanY))
            viewZoomLevel = newZoom
        }


        val canvasToMapLayerTileCoordinates: (Offset) -> Triple<Int, Int, Int>? = canvasToMapLayerTileCoordinates@{ screenPos ->
            currentTileMapState?.let { tm ->
                val worldX = (screenPos.x - currentViewOffsetXState) / currentViewZoomState
                val worldY = (screenPos.y - currentViewOffsetYState) / currentViewZoomState

                tm.getActiveLayer()?.let { activeLayer ->
                    if (activeLayer.isVisible && activeLayer.tilePixelWidth > 0 && activeLayer.tilePixelHeight > 0) {
                        val layerLocalX = worldX - activeLayer.offsetX
                        val layerLocalY = worldY - activeLayer.offsetY
                        val tileX = (layerLocalX / activeLayer.tilePixelWidth).toInt()
                        val tileY = (layerLocalY / activeLayer.tilePixelHeight).toInt()
                        if (tileX in 0 until activeLayer.layerGridWidth && tileY in 0 until activeLayer.layerGridHeight) {
                            return@canvasToMapLayerTileCoordinates Triple(activeLayer.id, tileX, tileY)
                        }
                    }
                }
                for (layer in tm.layers.asReversed()) {
                    if (!layer.isVisible || layer.tilePixelWidth <= 0 || layer.tilePixelHeight <= 0) continue
                    if (layer.id == tm.activeLayerId) continue

                    val layerLocalX = worldX - layer.offsetX
                    val layerLocalY = worldY - layer.offsetY
                    val tileX = (layerLocalX / layer.tilePixelWidth).toInt()
                    val tileY = (layerLocalY / layer.tilePixelHeight).toInt()

                    if (tileX in 0 until layer.layerGridWidth && tileY in 0 until layer.layerGridHeight) {
                        return@canvasToMapLayerTileCoordinates Triple(layer.id, tileX, tileY)
                    }
                }
            }
            null
        }

        val handleDrawStart: (Offset) -> Unit = { screenPosition ->
            when (currentTool ) {
                is TileTool -> {
                    canvasToMapLayerTileCoordinates(screenPosition)?.let { (layerId, tileX, tileY) ->
                        val layer = currentTileMapState?.getLayerById(layerId) ?: return@let
                        val currentGid = layer.getTileId(tileX, tileY)
                        onTileTool(layerId, tileX, tileY, currentGid)
                        lastPaintedLayerId = layerId
                        lastPaintedTileX = tileX
                        lastPaintedTileY = tileY
                    }
                }

                is DragLayerTool -> {
                    currentTileMapState?.getActiveLayer()?.let { activeLayer ->
                        if (!activeLayer.isVisible) return@let
                        val worldX = (screenPosition.x - currentViewOffsetXState) / currentViewZoomState
                        val worldY = (screenPosition.y - currentViewOffsetYState) / currentViewZoomState
                        val layerBounds = Rect(
                            left = activeLayer.offsetX.toFloat(),
                            top = activeLayer.offsetY.toFloat(),
                            right = (activeLayer.offsetX + activeLayer.layerPixelWidth).toFloat(),
                            bottom = (activeLayer.offsetY + activeLayer.layerPixelHeight).toFloat()
                        )
                        if (layerBounds.contains(Offset(worldX, worldY))) {
                            isDraggingLayer = true
                            draggedLayerId = activeLayer.id
                            dragStartPointerPosition = screenPosition
                            dragStartLayerOffset = IntOffset(activeLayer.offsetX, activeLayer.offsetY)
                            draggedLayerCopy = activeLayer.copy() // Create the temporary copy
                        }
                    }
                }
            }
        }

        val handleDraw: (Offset) -> Unit = { screenPosition ->
            when (val tool = currentTool) {
                is TileTool -> {
                    canvasToMapLayerTileCoordinates(screenPosition)?.let { (layerId, tileX, tileY) ->
                        val layer = currentTileMapState?.getLayerById(layerId) ?: return@let
                        val currentGid = layer.getTileId(tileX, tileY)
                        if (layerId != lastPaintedLayerId || tileX != lastPaintedTileX || tileY != lastPaintedTileY) {
                            onTileTool(layerId, tileX, tileY, currentGid)
                            lastPaintedLayerId = layerId
                            lastPaintedTileX = tileX
                            lastPaintedTileY = tileY
                        }
                    }
                }

                is DragLayerTool -> {
                    if (isDraggingLayer && draggedLayerId != null) {
                        val delta = screenPosition - dragStartPointerPosition
                        val worldDeltaX = (delta.x / currentViewZoomState).roundToInt()
                        val worldDeltaY = (delta.y / currentViewZoomState).roundToInt()

                        val newOffsetX: Int
                        val newOffsetY: Int

                        when (tool) {
                            DragLayerTool.DRAG_BY_TILE -> {
                                val layer = draggedLayerCopy
                                // Ensure we have a layer and its tiles have dimensions to snap to
                                if (layer != null && layer.tilePixelWidth > 0 && layer.tilePixelHeight > 0) {
                                    // First, calculate the total desired offset by adding the drag delta
                                    val totalDesiredX = dragStartLayerOffset.x + worldDeltaX
                                    val totalDesiredY = dragStartLayerOffset.y + worldDeltaY

                                    // Then, snap that final target position to the tile grid.
                                    // This ensures that any initial non-grid-aligned offset is corrected on the first move.
                                    newOffsetX = (totalDesiredX.toFloat() / layer.tilePixelWidth).roundToInt() * layer.tilePixelWidth
                                    newOffsetY = (totalDesiredY.toFloat() / layer.tilePixelHeight).roundToInt() * layer.tilePixelHeight
                                } else {
                                    // Fallback to pixel-based dragging if tile sizes are invalid
                                    newOffsetX = dragStartLayerOffset.x + worldDeltaX
                                    newOffsetY = dragStartLayerOffset.y + worldDeltaY
                                }
                            }
                            DragLayerTool.DRAG_LAYER -> {
                                // Default pixel-by-pixel dragging
                                newOffsetX = dragStartLayerOffset.x + worldDeltaX
                                newOffsetY = dragStartLayerOffset.y + worldDeltaY
                            }
                        }

                        // Update the temporary copy instead of calling the callback
                        draggedLayerCopy = draggedLayerCopy?.copy(
                            offsetX = newOffsetX,
                            offsetY = newOffsetY
                        )
                    }
                }
            }
        }

        val handleDrawEnd: () -> Unit = {
            // --- New Drag-End Logic ---
            if (isDraggingLayer && draggedLayerCopy != null && currentTileMapState != null) {
                val finalLayer = draggedLayerCopy!!
                val map = currentTileMapState
                val layerPixelWidth = finalLayer.layerGridWidth * finalLayer.tilePixelWidth
                val layerPixelHeight = finalLayer.layerGridHeight * finalLayer.tilePixelHeight

                val isValidDrop = finalLayer.offsetX >= 0 &&
                        finalLayer.offsetY >= 0 &&
                        (finalLayer.offsetX + layerPixelWidth) <= map.mapWidth &&
                        (finalLayer.offsetY + layerPixelHeight) <= map.mapHeight

                if (isValidDrop) {
                    onDragLayerTool(finalLayer)
                }
                // If not valid, we do nothing, effectively reverting the drag.
            }

            // --- Reset All States ---
            lastPaintedLayerId = null
            lastPaintedTileX = -1
            lastPaintedTileY = -1
            isDraggingLayer = false
            draggedLayerId = null
            draggedLayerCopy = null // Also reset the temporary layer
        }

        val gestureHandlerModifier = Modifier.mapGestureHandler(
            onPan = handlePan,
            onZoom = handleZoom,
            onDrawStart = handleDrawStart,
            onDraw = handleDraw,
            onDrawEnd = handleDrawEnd,
            onPointerMove = { /* For future use */ },
            inputMode = interactionMode, // Use the renamed enum and parameter
            isEnabled = currentTileMapState != null,
            getCurrentViewOffsetX = { currentViewOffsetXState },
            getCurrentViewOffsetY = { currentViewOffsetYState },
            getCurrentViewZoom = { currentViewZoomState },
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

                    val tileMapLayersHash = tileMapData?.layers?.joinToString {
                        "${it.id}-${it.isVisible}-${it.opacity}-${it.offsetX}-${it.offsetY}-${it.layerGridWidth}-${it.layerGridHeight}-${it.tilePixelWidth}-${it.tilePixelHeight}-${it.data.contentHashCode()}"
                    }?.hashCode() ?: 0

                    val tileMapTileSetsHash = tileMapData?.tileSets?.values?.joinToString {
                        "${it.id}-${it.sourceImage?.hashCode() ?: 0}-${it.tileSize.first}-${it.tileSize.second}-${it.columns}-${it.rows}-${it.isLoaded}"
                    }?.hashCode() ?: 0
                    val activeLayerIdHash = tileMapData?.activeLayerId ?: -1


                    val currentParamsKey = listOf(
                        cacheDrawSize,
                        tileMapData,
                        tileMapLayersHash,
                        tileMapTileSetsHash,
                        activeLayerIdHash,
                        zoom, offsetX, offsetY, gridColorData
                    )

                    var cachedBitmapHolder by mutableStateOf<Pair<ImageBitmap, List<Any?>>?>(null)

                    onDrawWithContent {
                        if (cacheDrawSize.width <= 0 || cacheDrawSize.height <= 0) {
                            drawContent()
                            return@onDrawWithContent
                        }

                        val (bitmap, oldParamsKey) = cachedBitmapHolder ?: (null to null)
                        val needsRebuild = bitmap == null || oldParamsKey != currentParamsKey || bitmap.width != cacheDrawSize.width || bitmap.height != cacheDrawSize.height


                        val activeBitmap: ImageBitmap
                        if (needsRebuild) {
                            if (tileMapData != null && cacheDrawSize.width > 0 && cacheDrawSize.height > 0 && zoom > 0f) {
                                val newBitmap = ImageBitmap(cacheDrawSize.width, cacheDrawSize.height)
                                val canvasDrawScope = CanvasDrawScope()
                                canvasDrawScope.draw(
                                    density = this,
                                    layoutDirection = this.layoutDirection,
                                    canvas = ComposeCanvasInternal(newBitmap),
                                    size = Size(cacheDrawSize.width.toFloat(), cacheDrawSize.height.toFloat())
                                ) {
                                    translate(left = offsetX + contentBoundingBox.left * zoom, top = offsetY + contentBoundingBox.top * zoom) {
                                        scale(scale = zoom, pivot = Offset.Zero) {
                                            drawFullTileMapAndGridInternal(
                                                tileMap = tileMapData,
                                                activeLayerForGrid = tileMapData.getActiveLayer(),
                                                gridColor = gridColorData,
                                                viewportWorldRect = Rect(
                                                    left = (-offsetX/zoom) - contentBoundingBox.left,
                                                    top = (-offsetY/zoom) - contentBoundingBox.top,
                                                    right = (cacheDrawSize.width - offsetX)/zoom - contentBoundingBox.left,
                                                    bottom = (cacheDrawSize.height - offsetY)/zoom - contentBoundingBox.top
                                                ),
                                                currentViewZoom = zoom,
                                                mapContentOriginOffset = Offset(contentBoundingBox.left, contentBoundingBox.top)
                                            )
                                        }
                                    }
                                }
                                activeBitmap = newBitmap
                                cachedBitmapHolder = Pair(activeBitmap, currentParamsKey)
                            } else {
                                activeBitmap = ImageBitmap(1, 1)
                                cachedBitmapHolder = Pair(activeBitmap, currentParamsKey)
                            }
                        } else {
                            activeBitmap = bitmap
                        }

                        if (activeBitmap.width > 0 && activeBitmap.height > 0) {
                            drawImage(activeBitmap)
                        }

                        // --- START: GHOST LAYER & BOUNDARY DRAWING ---
                        // --- START: GHOST LAYER & BOUNDARY DRAWING ---
                        if (isDraggingLayer && draggedLayerCopy != null && tileMapData != null) {
                            // --- Block 1: Draw the GHOST LAYER ---
                            // This block is translated by the contentBoundingBox to keep the ghost layer aligned with the other map layers.
                            translate(left = offsetX + contentBoundingBox.left * zoom, top = offsetY + contentBoundingBox.top * zoom) {
                                scale(scale = zoom, pivot = Offset.Zero) {

                                    // Draw the semi-transparent "ghost" of the layer being dragged
                                    val ghostLayer = draggedLayerCopy!!
                                    val ghostViewport = Rect(
                                        left = (-offsetX/zoom) - contentBoundingBox.left,
                                        top = (-offsetY/zoom) - contentBoundingBox.top,
                                        right = (cacheDrawSize.width - offsetX)/zoom - contentBoundingBox.left,
                                        bottom = (cacheDrawSize.height - offsetY)/zoom - contentBoundingBox.top
                                    ).translate(-ghostLayer.offsetX + contentBoundingBox.left, -ghostLayer.offsetY + contentBoundingBox.top)

                                    drawMapLayerInternal(
                                        layer = ghostLayer,
                                        tileSets = tileMapData.tileSets,
                                        viewportInLayerRenderSpace = ghostViewport,
                                        layerAlpha = 0.5f, // Make the ghost layer semi-transparent
                                        mapContentOriginX = contentBoundingBox.left,
                                        mapContentOriginY = contentBoundingBox.top,
                                        currentViewZoom = zoom
                                    )

                                    // Draw a grid for the ghost layer to show its bounds
                                    drawMapGridInternal(
                                        layerToDrawGridFor = ghostLayer,
                                        gridColor = Color.White, // A contrasting color for the grid
                                        viewportInLayerRenderSpace = ghostViewport,
                                        currentViewZoom = zoom,
                                        mapContentOriginX = contentBoundingBox.left,
                                        mapContentOriginY = contentBoundingBox.top
                                    )
                                }
                            }

                            // --- Block 2: Draw the MAP BOUNDARY ---
                            // This block is NOT translated by contentBoundingBox. It's only affected by the main canvas pan/zoom.
                            // This ensures the red box stays fixed relative to the map's true origin (0,0).
                            translate(left = offsetX, top = offsetY) {
                                scale(scale = zoom, pivot = Offset.Zero) {
                                    val mapPixelWidth = tileMapData.mapWidth
                                    val mapPixelHeight = tileMapData.mapHeight
                                    drawRect(
                                        color = Color.Red,
                                        topLeft = Offset.Zero, // Map content starts at world 0,0
                                        size = Size(mapPixelWidth.toFloat(), mapPixelHeight.toFloat()),
                                        style = Stroke(width = (2f / zoom).coerceIn(0.5f, 4f)), // Make stroke width zoom-independent
                                        alpha = 0.8f
                                    )
                                }
                            }
                        }
                        // --- END: GHOST LAYER & BOUNDARY DRAWING ---

                        // --- END: GHOST LAYER & BOUNDARY DRAWING ---

                        drawContent()
                    }
                }
        )
    }
}

private fun DrawScope.drawFullTileMapAndGridInternal(
    tileMap: TileMap,
    activeLayerForGrid: MapLayer?,
    gridColor: Color,
    viewportWorldRect: Rect,
    currentViewZoom: Float,
    mapContentOriginOffset: Offset
) {
    tileMap.layers.forEach { layer ->
        if (layer.isVisible && layer.opacity > 0f) {
            val layerSpecificViewport = viewportWorldRect.translate(-layer.offsetX + mapContentOriginOffset.x, -layer.offsetY + mapContentOriginOffset.y)
            drawMapLayerInternal(
                layer = layer,
                tileSets = tileMap.tileSets,
                viewportInLayerRenderSpace = layerSpecificViewport,
                layerAlpha = layer.opacity, // Pass layer's own opacity
                mapContentOriginX = mapContentOriginOffset.x,
                mapContentOriginY = mapContentOriginOffset.y,
                currentViewZoom = currentViewZoom // Pass for fallback stroke in drawMapTileInternal
            )
        }
    }

    activeLayerForGrid?.let {
        if (it.isVisible) {
            val gridViewport = viewportWorldRect.translate(-it.offsetX + mapContentOriginOffset.x, -it.offsetY + mapContentOriginOffset.y)
            drawMapGridInternal(
                layerToDrawGridFor = it,
                gridColor = gridColor,
                viewportInLayerRenderSpace = gridViewport,
                currentViewZoom = currentViewZoom,
                mapContentOriginX = mapContentOriginOffset.x,
                mapContentOriginY = mapContentOriginOffset.y
            )
        }
    }
}

private fun DrawScope.drawMapLayerInternal(
    layer: MapLayer,
    tileSets: Map<Int, TileSet>,
    viewportInLayerRenderSpace: Rect,
    layerAlpha: Float, // This is layer.opacity
    mapContentOriginX: Float,
    mapContentOriginY: Float,
    currentViewZoom: Float // Added to pass down for fallback stroke scaling
) {
    val layerTileW = layer.tilePixelWidth.toFloat()
    val layerTileH = layer.tilePixelHeight.toFloat()
    if (layerTileW <= 0f || layerTileH <= 0f) return

    val firstVisibleTileX = (viewportInLayerRenderSpace.left / layerTileW).toInt().coerceAtLeast(0)
    val firstVisibleTileY = (viewportInLayerRenderSpace.top / layerTileH).toInt().coerceAtLeast(0)
    val lastVisibleTileX = ((viewportInLayerRenderSpace.right / layerTileW).toInt() + 1).coerceAtMost(layer.layerGridWidth - 1)
    val lastVisibleTileY = ((viewportInLayerRenderSpace.bottom / layerTileH).toInt() + 1).coerceAtMost(layer.layerGridHeight - 1)

    if (firstVisibleTileX > lastVisibleTileX || firstVisibleTileY > lastVisibleTileY) return

    // Alpha is handled by drawMapTileInternal by passing layerAlpha to it.

    val layerRenderOffsetX = layer.offsetX - mapContentOriginX
    val layerRenderOffsetY = layer.offsetY - mapContentOriginY

    clipRect(
        left = layerRenderOffsetX,
        top = layerRenderOffsetY,
        right = layerRenderOffsetX + layer.layerGridWidth * layerTileW,
        bottom = layerRenderOffsetY + layer.layerGridHeight * layerTileH
    ) {
        for (yTile in firstVisibleTileY..lastVisibleTileY) {
            for (xTile in firstVisibleTileX..lastVisibleTileX) {
                val globalTileIdToDraw = layer.getTileId(xTile, yTile)
                if (globalTileIdToDraw == TileMap.EMPTY_TILE_ID) continue

                val tileSetId = extractTileSetId(globalTileIdToDraw)
                val localTileId = extractLocalTileId(globalTileIdToDraw)
                if (tileSetId == -1 || localTileId == -1) continue

                val targetTileSet = tileSets[tileSetId]
                val tileRenderX = layerRenderOffsetX + (xTile * layerTileW)
                val tileRenderY = layerRenderOffsetY + (yTile * layerTileH)

                drawMapTileInternal(
                    tileSetToUse = targetTileSet,
                    localTileIdToDraw = localTileId,
                    worldDstLeft = tileRenderX,
                    worldDstTop = tileRenderY,
                    tileRenderWidth = layerTileW,
                    tileRenderHeight = layerTileH,
                    fallbackGlobalTileId = globalTileIdToDraw,
                    layerAlpha = layerAlpha, // Pass the alpha down
                    currentViewZoom = currentViewZoom // Pass for fallback stroke
                )
            }
        }
    }
}


private fun DrawScope.drawMapTileInternal(
    tileSetToUse: TileSet?,
    localTileIdToDraw: Int?,
    worldDstLeft: Float,
    worldDstTop: Float,
    tileRenderWidth: Float,
    tileRenderHeight: Float,
    fallbackGlobalTileId: Int,
    layerAlpha: Float, // For applying to drawImage or fallback
    currentViewZoom: Float // For fallback stroke scaling
) {
    if (tileRenderWidth <= 0 || tileRenderHeight <= 0) return

    if (localTileIdToDraw == null || localTileIdToDraw < 0 || tileSetToUse == null ||
        tileSetToUse.sourceImage == null || !tileSetToUse.isLoaded
    ) {
        drawTileFallbackInternal(this, worldDstLeft, worldDstTop, tileRenderWidth, tileRenderHeight, fallbackGlobalTileId, layerAlpha, currentViewZoom)
        return
    }

    val srcTileWidth = tileSetToUse.tileSize.first
    val srcTileHeight = tileSetToUse.tileSize.second
    if (srcTileWidth <= 0 || srcTileHeight <= 0 || tileSetToUse.columns <= 0) {
        drawTileFallbackInternal(this, worldDstLeft, worldDstTop, tileRenderWidth, tileRenderHeight, fallbackGlobalTileId, layerAlpha, currentViewZoom)
        return
    }

    val tileSetCols = tileSetToUse.columns
    if (localTileIdToDraw >= tileSetToUse.totalTiles) {
        drawTileFallbackInternal(this, worldDstLeft, worldDstTop, tileRenderWidth, tileRenderHeight, fallbackGlobalTileId, layerAlpha, currentViewZoom)
        return
    }
    val srcRectX = (localTileIdToDraw % tileSetCols) * srcTileWidth
    val srcRectY = (localTileIdToDraw / tileSetCols) * srcTileHeight


    if (srcRectX < 0 || srcRectY < 0 ||
        srcRectX + srcTileWidth > tileSetToUse.sourceImage.width ||
        srcRectY + srcTileHeight > tileSetToUse.sourceImage.height
    ) {
        drawTileFallbackInternal(this, worldDstLeft, worldDstTop, tileRenderWidth, tileRenderHeight, fallbackGlobalTileId, layerAlpha, currentViewZoom)
        return
    }

    drawImage(
        image = tileSetToUse.sourceImage,
        srcOffset = IntOffset(srcRectX, srcRectY),
        srcSize = IntSize(srcTileWidth, srcTileHeight),
        dstOffset = IntOffset(worldDstLeft.toInt(), worldDstTop.toInt()),
        dstSize = IntSize(tileRenderWidth.toInt(), tileRenderHeight.toInt()),
        alpha = layerAlpha // Apply layer alpha here
    )
}

private fun drawTileFallbackInternal(
    scope: DrawScope,
    dstLeft: Float,
    dstTop: Float,
    tileWidthWorld: Float,
    tileHeightWorld: Float,
    globalTileId: Int,
    layerAlpha: Float, // To modulate fallback's own alpha
    currentViewZoom: Float // For scaling stroke width
) {
    val safeGlobalIdForColoring = if (globalTileId == TileMap.EMPTY_TILE_ID) 0 else globalTileId
    val baseFallbackAlpha = 0.3f
    val finalFallbackAlpha = baseFallbackAlpha * layerAlpha

    val tileColor = when (safeGlobalIdForColoring.absoluteValue % 5) {
        0 -> Color.Blue; 1 -> Color.Green; 2 -> Color.Red
        3 -> Color.Yellow; else -> Color.Magenta
    }.copy(alpha = finalFallbackAlpha)

    scope.drawRect(
        color = tileColor,
        topLeft = Offset(dstLeft, dstTop),
        size = Size(tileWidthWorld, tileHeightWorld)
    )

    val baseBorderAlpha = 0.5f
    val finalBorderAlpha = baseBorderAlpha * layerAlpha
    scope.drawRect(
        color = Color.DarkGray.copy(alpha = finalBorderAlpha),
        topLeft = Offset(dstLeft, dstTop),
        size = Size(tileWidthWorld, tileHeightWorld),
        style = Stroke(width = (1f / currentViewZoom).coerceIn(0.2f, 1f)) // Use currentViewZoom
    )
}

private fun DrawScope.drawMapGridInternal(
    layerToDrawGridFor: MapLayer,
    gridColor: Color,
    viewportInLayerRenderSpace: Rect,
    currentViewZoom: Float,
    mapContentOriginX: Float,
    mapContentOriginY: Float
) {
    val tileWidth = layerToDrawGridFor.tilePixelWidth.toFloat()
    val tileHeight = layerToDrawGridFor.tilePixelHeight.toFloat()
    if (tileWidth <= 0f || tileHeight <= 0f || currentViewZoom <= 0f) return

    val gridStrokeWidth = (1f / currentViewZoom).coerceIn(0.1f, 1.0f)
    val actualGridColor = gridColor.copy(alpha = (gridColor.alpha * 0.7f).coerceIn(0.05f, 1f))

    val gridRenderOffsetX = layerToDrawGridFor.offsetX - mapContentOriginX
    val gridRenderOffsetY = layerToDrawGridFor.offsetY - mapContentOriginY

    val startCol = (viewportInLayerRenderSpace.left / tileWidth).toInt().coerceAtLeast(0)
    val endCol = ((viewportInLayerRenderSpace.right / tileWidth).toInt() +1).coerceAtMost(layerToDrawGridFor.layerGridWidth)

    val startRow = (viewportInLayerRenderSpace.top / tileHeight).toInt().coerceAtLeast(0)
    val endRow = ((viewportInLayerRenderSpace.bottom / tileHeight).toInt() +1).coerceAtMost(layerToDrawGridFor.layerGridHeight)

    clipRect(
        left = gridRenderOffsetX,
        top = gridRenderOffsetY,
        right = gridRenderOffsetX + layerToDrawGridFor.layerGridWidth * tileWidth,
        bottom = gridRenderOffsetY + layerToDrawGridFor.layerGridHeight * tileHeight
    ) {
        // Horizontal lines
        for (row in startRow..endRow) {
            val lineY = gridRenderOffsetY + row * tileHeight
            drawLine(
                color = actualGridColor,
                start = Offset(gridRenderOffsetX + startCol * tileWidth, lineY),
                end = Offset(gridRenderOffsetX + endCol * tileWidth, lineY),
                strokeWidth = gridStrokeWidth
            )
        }

        // Vertical lines
        for (col in startCol..endCol) {
            val lineX = gridRenderOffsetX + col * tileWidth
            drawLine(
                color = actualGridColor,
                start = Offset(lineX, gridRenderOffsetY + startRow * tileHeight),
                end = Offset(lineX, gridRenderOffsetY + endRow * tileHeight),
                strokeWidth = gridStrokeWidth
            )
        }
    }
}
