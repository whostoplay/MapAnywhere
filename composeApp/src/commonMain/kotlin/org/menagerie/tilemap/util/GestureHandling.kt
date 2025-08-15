package org.menagerie.tilemap.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import org.menagerie.tilemap.view.InputMode

@Composable
expect fun Modifier.mapGestureHandler(
    onPan: (panDelta: Offset) -> Unit,
    onZoom: (zoomFactor: Float, focalPoint: Offset) -> Unit,
    onDrawStart: (canvasPosition: Offset) -> Unit,
    onDraw: (canvasPosition: Offset) -> Unit,
    onDrawEnd: () -> Unit,
    onPointerMove: (canvasPosition: Offset) -> Unit, // For updating cursor position for web wheel
    inputMode: InputMode,
    isEnabled: Boolean,
    getCurrentViewOffsetX: () -> Float,
    getCurrentViewOffsetY: () -> Float,
    getCurrentViewZoom: () -> Float,
    getCanvasWidth: () -> Float,
    getCanvasHeight: () -> Float
): Modifier