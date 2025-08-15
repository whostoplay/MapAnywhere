package org.menagerie.tilemap.util

import android.annotation.SuppressLint
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastForEach
import org.menagerie.tilemap.view.InputMode
import kotlin.math.abs

private enum class GestureMode {
    None,
    Drawing,
    Transforming
}

@SuppressLint("ModifierFactoryUnreferencedReceiver")
@Composable
actual fun Modifier.mapGestureHandler(
    onPan: (panDelta: Offset) -> Unit,
    onZoom: (zoomFactor: Float, focalPoint: Offset) -> Unit,
    onDrawStart: (worldPosition: Offset) -> Unit,
    onDraw: (worldPosition: Offset) -> Unit,
    onDrawEnd: () -> Unit,
    onPointerMove: (worldPosition: Offset) -> Unit,
    inputMode: InputMode,
    isEnabled: Boolean,
    getCurrentViewOffsetX: () -> Float,
    getCurrentViewOffsetY: () -> Float,
    getCurrentViewZoom: () -> Float,
    getCanvasWidth: () -> Float,
    getCanvasHeight: () -> Float
): Modifier {
    if (!isEnabled || inputMode != InputMode.Touch) {
        return Modifier
    }

    val screenToWorld: (Offset) -> Offset = { screenPos ->
        val viewZoom = getCurrentViewZoom()
        if (viewZoom == 0f || viewZoom.isNaN() || viewZoom.isInfinite()) {
            screenPos
        } else {
            (screenPos - Offset(getCurrentViewOffsetX(), getCurrentViewOffsetY())) / viewZoom
        }
    }

    return Modifier.pointerInput(isEnabled, inputMode) {
        awaitEachGesture {
            var currentGestureMode by mutableStateOf(GestureMode.None)
            var activePointerId: Any? = null
            var isDraggingForDraw = false

            val firstDown = awaitFirstDown(requireUnconsumed = true)
            activePointerId = firstDown.id

            currentGestureMode = GestureMode.Drawing
            onDrawStart(screenToWorld(firstDown.position))
            firstDown.consume()

            while (true) {
                val event: PointerEvent = awaitPointerEvent(PointerEventPass.Main)
                val changes = event.changes
                val activePointers = changes.filter { it.pressed }

                if (activePointers.isEmpty()) {
                    if (currentGestureMode == GestureMode.Drawing) {
                        onDrawEnd()
                    }
                    currentGestureMode = GestureMode.None
                    break
                }

                val oldGestureMode = currentGestureMode

                if (activePointers.size > 1) {
                    currentGestureMode = GestureMode.Transforming
                    if (oldGestureMode == GestureMode.Drawing) {
                        onDrawEnd()
                    }
                } else if (activePointers.size == 1) {
                    if (oldGestureMode == GestureMode.Transforming) {
                        currentGestureMode = GestureMode.None
                    } else if (currentGestureMode != GestureMode.Drawing) {
                        currentGestureMode = GestureMode.Drawing
                        if (activePointers.isNotEmpty() && activePointerId != activePointers.first().id) {
                            activePointerId = activePointers.first().id
                        }
                    }
                }

                if (currentGestureMode == GestureMode.Transforming) {
                    if (activePointers.size >= 2) {
                        val panDelta = event.calculatePan()
                        val zoomFactor = event.calculateZoom()
                        val centroid = event.calculateCentroid()
                        println("GestureHandler - Pan Delta: $panDelta")
                        if (panDelta != Offset.Zero) {
                            onPan(panDelta)
                        }
                        if (abs(zoomFactor - 1f) > 0.001f) {
                            onZoom(zoomFactor, centroid)
                        }
                        changes.fastForEach { it.consume() }
                    }
                } else if (currentGestureMode == GestureMode.Drawing) {
                    val currentDrawingPointer = activePointers.find { it.id == activePointerId }
                    if (currentDrawingPointer != null) {
                        val posChange = currentDrawingPointer.position - currentDrawingPointer.previousPosition
                        if (!isDraggingForDraw && posChange.getDistanceSquared() > 0.5f) {
                            isDraggingForDraw = true
                        }

                        if (isDraggingForDraw) {
                            onDraw(screenToWorld(currentDrawingPointer.position))
                        }
                        currentDrawingPointer.consume()
                    } else {
                        onDrawEnd()
                        currentGestureMode = GestureMode.None
                        break
                    }
                } else if (currentGestureMode == GestureMode.None) {
                    changes.fastForEach { it.consume() }
                }
            }
            isDraggingForDraw = false
        }
    }
}
