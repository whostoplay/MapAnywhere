package org.menagerie.tilemap.view

import androidx.compose.animation.core.copy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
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
import androidx.compose.ui.graphics.drawscope.translate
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

    var offsetX by remember {mutableStateOf(0f)}
    var offsetY by remember { mutableStateOf(0f) }



    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        LaunchedEffect(constraints.maxWidth, constraints.maxHeight) {
            val newSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            if (newSize != canvasActualSize && newSize.height > 500) { // Simplified condition
                canvasActualSize = newSize
                onCanvasReady?.invoke(newSize)
                println("MapCanvas: Canvas ready with size $newSize")
            }
        }

        val isMapAvailable = tileMap != null

        val contentWidthPx = remember(tileMap) {
            tileMap?.let { it.mapWidth * it.tileWidthPx.toFloat() } ?: 0f
        }
        val contentHeightPx = remember(tileMap) {
            tileMap?.let { it.mapHeight * it.tileHeightPx.toFloat() } ?: 0f
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .pointerInput(isMapAvailable, offsetX, offsetY) {
                    if (!isMapAvailable) {
                        println("MapCanvas PointerInput(isMapAvailable=$isMapAvailable): tileMap is null. No gesture detection.")
                        return@pointerInput
                    }

                    val gestureSetupTileMap = tileMap
                    println("MapCanvas PointerInput(isMapAvailable=$isMapAvailable): Gestures ENABLED. Using map (hash: ${gestureSetupTileMap.hashCode()}) for gesture calcs.")

                    detectDragGestures(
                        onDragStart = { dragStartOffset ->
                            lastPaintedTileX = -1
                            lastPaintedTileY = -1

                            val mapX = dragStartOffset.x - offsetX
                            val mapY = dragStartOffset.y - offsetY

                            val tileX = (mapX / gestureSetupTileMap.tileWidthPx).toInt()
                            val tileY = (mapY / gestureSetupTileMap.tileHeightPx).toInt()

                            if (tileX in 0 until gestureSetupTileMap.mapWidth &&
                                tileY in 0 until gestureSetupTileMap.mapHeight) {
                                println("onDragStart: Painting ($tileX, $tileY)")
                                onTilePaint(tileX, tileY)
                                lastPaintedTileX = tileX
                                lastPaintedTileY = tileY
                            }
                        },
                        onDrag = { change, _ ->

                            val mapX = change.position.x - offsetX
                            val mapY = change.position.y - offsetY

                            val tileX = (mapX / gestureSetupTileMap.tileWidthPx).toInt()
                            val tileY = (mapY / gestureSetupTileMap.tileHeightPx).toInt()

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
                .scrollable(
                    orientation = Orientation.Horizontal,
                    enabled = isMapAvailable,
                    state = rememberScrollableState { delta ->
                        if (contentWidthPx > constraints.maxWidth) { // Only scroll if content is wider
                            offsetX = (offsetX - delta).coerceIn(
                                minimumValue = -(contentWidthPx - constraints.maxWidth).coerceAtLeast(0f),
                                maximumValue = 0f
                            )
                        }
                        delta
                    }
                )
                .scrollable(
                    orientation = Orientation.Vertical,
                    enabled = isMapAvailable,
                    state = rememberScrollableState { delta ->
                        if (contentHeightPx > constraints.maxHeight) { // Only scroll if content is taller
                            offsetY = (offsetY - delta).coerceIn(
                                minimumValue = -(contentHeightPx - constraints.maxHeight).coerceAtLeast(0f),
                                maximumValue = 0f
                            )
                        }
                        delta
                    }
                )
        ) {
            tileMap?.let { currentDrawingTileMap ->
                // --- NEW: Apply translation ---
                translate(left = offsetX, top = offsetY) {
                    // --- MODIFICATION NEEDED inside drawTileMap for culling ---
                    drawTileMap(
                        tileMap = currentDrawingTileMap,
                        gridColor = gridColor,
                        // --- NEW: Pass visible bounds for culling ---
                        canvasWidth = size.width, // Visible canvas width
                        canvasHeight = size.height, // Visible canvas height
                        currentOffsetX = offsetX,
                        currentOffsetY = offsetY
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawTileMap(
    tileMap: TileMap,
    gridColor: Color,
    canvasWidth: Float,
    canvasHeight: Float,
    currentOffsetX: Float,
    currentOffsetY: Float,
) {
    val mapDisplayTileWidthPx = tileMap.tileWidthPx.toFloat()
    val mapDisplayTileHeightPx = tileMap.tileHeightPx.toFloat()
    val firstVisibleTileX = ((-currentOffsetX) / mapDisplayTileWidthPx).toInt().coerceAtLeast(0)
    val firstVisibleTileY = ((-currentOffsetY) / mapDisplayTileHeightPx).toInt().coerceAtLeast(0)

    // Number of tiles that can fit on screen +1 for partial tiles
    val numVisibleTilesX = (canvasWidth / mapDisplayTileWidthPx).toInt() + 1
    val numVisibleTilesY = (canvasHeight / mapDisplayTileHeightPx).toInt() + 1

    val lastVisibleTileX = (firstVisibleTileX + numVisibleTilesX).coerceAtMost(tileMap.mapWidth - 1)
    val lastVisibleTileY = (firstVisibleTileY + numVisibleTilesY).coerceAtMost(tileMap.mapHeight - 1)


    // 1. Draw Tiles for each layer (Iterate only over visible tiles)
    tileMap.layers.forEach { layer ->
        if (layer.isVisible) {
            // --- MODIFIED: Loop over visible range ---
            for (y in firstVisibleTileY..lastVisibleTileY) {
                if (y < 0 || y >= layer.height) continue // Boundary check for layer dimensions
                for (x in firstVisibleTileX..lastVisibleTileX) {
                    if (x < 0 || x >= layer.width) continue // Boundary check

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
                    if (!drawnFromTileSet) {
                        val tileColor = when (tileIdToDraw % 5) {
                            0 -> Color.Blue
                            1 -> Color.Green
                            2 -> Color.Red
                            3 -> Color.Yellow
                            else -> Color.Magenta
                        }.copy(alpha = 0.5f)
                        drawRect(
                            color = tileColor,
                            topLeft = Offset(x * mapDisplayTileWidthPx, y * mapDisplayTileHeightPx),
                            size = Size(mapDisplayTileWidthPx, mapDisplayTileHeightPx)
                        )
                        if (sourceTileSetAndTile == null && tileMap.tileSets.isNotEmpty()) {
                            // println("MapCanvas: Tile ID $tileIdToDraw at ($x, $y) not found in any TileSet. Drew fallback color.")
                        } else if (sourceTileSetAndTile != null && (sourceTileSetAndTile.first.sourceImage == null || !sourceTileSetAndTile.first.isLoaded)) {
                            // println("MapCanvas: Tile ID $tileIdToDraw at ($x, $y) found in TileSet '${sourceTileSetAndTile.first.name}' but image not loaded. Drew fallback color.")
                        }
                    }
                }
            }
        }
    }

    // 2. Draw Grid (Also needs to consider only visible grid lines or draw the full grid translated)
    // For simplicity, drawing the full grid translated is easier to start with.
    // For optimization, you'd calculate visible grid lines too.
    for (yGrid in 0..tileMap.mapHeight) { // Or firstVisibleTileY .. lastVisibleTileY for grid
        drawLine(
            color = gridColor,
            start = Offset(0f, yGrid * mapDisplayTileHeightPx), // These are map coordinates
            end = Offset(tileMap.mapWidth * mapDisplayTileWidthPx, yGrid * mapDisplayTileHeightPx),
            strokeWidth = 1f
        )
    }
    for (xGrid in 0..tileMap.mapWidth) { // Or firstVisibleTileX .. lastVisibleTileX for grid
        drawLine(
            color = gridColor,
            start = Offset(xGrid * mapDisplayTileWidthPx, 0f),
            end = Offset(xGrid * mapDisplayTileWidthPx, tileMap.mapHeight * mapDisplayTileHeightPx),
            strokeWidth = 1f
        )
    }
}