package org.menagerie.tilemap.util // Your existing package

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import org.menagerie.tilemap.view.InputMode // Assuming InputMode is accessible here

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
    // Provide lambdas for current state needed by handlers, especially for web's DisposableEffect
    // These help avoid passing the entire TileMap or ViewState, keeping the handler focused.
    getCurrentViewOffsetX: () -> Float,
    getCurrentViewOffsetY: () -> Float,
    getCurrentViewZoom: () -> Float,
    getCanvasWidth: () -> Float,
    getCanvasHeight: () -> Float
): Modifier