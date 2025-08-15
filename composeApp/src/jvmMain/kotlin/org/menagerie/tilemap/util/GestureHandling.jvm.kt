package org.menagerie.tilemap.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton // Ensure this is androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import kotlinx.coroutines.coroutineScope
import org.menagerie.tilemap.view.InputMode

private class DesktopDragContext(
    var activePointerId: PointerId? = null,
    var currentDragButton: PointerButton? = null,
    var lastKnownPointerPosition: Offset = Offset.Zero
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun Modifier.mapGestureHandler(
    onPan: (panDelta: Offset) -> Unit,
    onZoom: (zoomFactor: Float, focalPoint: Offset) -> Unit,
    onDrawStart: (canvasPosition: Offset) -> Unit,
    onDraw: (canvasPosition: Offset) -> Unit,
    onDrawEnd: () -> Unit,
    onPointerMove: (canvasPosition: Offset) -> Unit,
    inputMode: InputMode,
    isEnabled: Boolean,
    getCurrentViewOffsetX: () -> Float,
    getCurrentViewOffsetY: () -> Float,
    getCurrentViewZoom: () -> Float,
    getCanvasWidth: () -> Float,
    getCanvasHeight: () -> Float
): Modifier {
    val latestOnPan by rememberUpdatedState(onPan)
    val latestOnZoom by rememberUpdatedState(onZoom)
    val latestOnDrawStart by rememberUpdatedState(onDrawStart)
    val latestOnDraw by rememberUpdatedState(onDraw)
    val latestOnDrawEnd by rememberUpdatedState(onDrawEnd)
    val latestOnPointerMove by rememberUpdatedState(onPointerMove)
    val latestIsEnabled by rememberUpdatedState(isEnabled)
    val currentInputMode by rememberUpdatedState(inputMode)

    val dragContext = remember { DesktopDragContext() }

    val screenToWorld: (Offset) -> Offset = { screenPos ->
        val viewZoom = getCurrentViewZoom()
        if (viewZoom == 0f || viewZoom.isNaN() || viewZoom.isInfinite()) {
            screenPos
        } else {
            (screenPos - Offset(getCurrentViewOffsetX(), getCurrentViewOffsetY())) / viewZoom
        }
    }

    return if (!latestIsEnabled || currentInputMode != InputMode.Mouse) {
        Modifier
    } else {
        Modifier.pointerInput(currentInputMode, isEnabled) {
            coroutineScope {
                awaitEachGesture {
                    var isDraggingForDraw = false
                    var isDraggingForPanByMiddleMouse = false
                    var currentPointerId: PointerId? = null
                    var lastDragPosition: Offset? = null

                    val initialEvent: PointerEvent = awaitPointerEvent(PointerEventPass.Main)
                    val initialChange = initialEvent.changes.firstOrNull()

                    if (initialChange == null) {
                        return@awaitEachGesture
                    }

                    if (initialEvent.type == PointerEventType.Move && !initialChange.pressed) {
                        latestOnPointerMove(screenToWorld(initialChange.position))
                        return@awaitEachGesture
                    }

                    if (initialEvent.type == PointerEventType.Scroll) {
                        val scrollChange = initialEvent.changes.first()
                        if (!scrollChange.isConsumed) {
                            val scrollDelta = scrollChange.scrollDelta
                            val panSensitivity = 20f

                            val isShiftPressed = initialEvent.keyboardModifiers?.isShiftPressed == true
                            val isCtrlPressed = initialEvent.keyboardModifiers?.isCtrlPressed == true
                            var consumed = false

                            if (isCtrlPressed && scrollDelta.y != 0f) {
                                val zoomIntensity = 1.2f
                                val actualZoomFactor = if (scrollDelta.y < 0) zoomIntensity else 1f / zoomIntensity
                                latestOnZoom(actualZoomFactor, scrollChange.position)
                                consumed = true
                            } else if (isShiftPressed && scrollDelta.y != 0f) {
                                val panX = -scrollDelta.y * panSensitivity * 2
                                latestOnPan(Offset(panX, 0f))
                                consumed = true
                            } else if (scrollDelta.y != 0f) {
                                val panY = -scrollDelta.y * panSensitivity * 2
                                latestOnPan(Offset(0f, panY))
                                consumed = true
                            }
                            if (scrollDelta.x != 0f && !isCtrlPressed) {
                                val panX = -scrollDelta.x * panSensitivity * 2
                                latestOnPan(Offset(panX, 0f))
                                consumed = true
                            }

                            if (consumed) {
                                scrollChange.consume()
                            }
                        }
                        return@awaitEachGesture
                    }

                    if (initialEvent.type == PointerEventType.Press && initialChange.pressed) {
                        currentPointerId = initialChange.id
                        dragContext.lastKnownPointerPosition = initialChange.position
                        lastDragPosition = initialChange.position
                        val buttonPressed = initialEvent.button

                        if (buttonPressed == PointerButton.Primary) {
                            isDraggingForDraw = true
                            dragContext.currentDragButton = PointerButton.Primary
                            latestOnDrawStart(screenToWorld(initialChange.position))
                            initialChange.consume()
                        } else if (buttonPressed == PointerButton.Tertiary) { // CORRECTED HERE
                            isDraggingForPanByMiddleMouse = true
                            dragContext.currentDragButton = PointerButton.Tertiary // CORRECTED HERE
                            initialChange.consume()
                        } else {
                            latestOnPointerMove(screenToWorld(initialChange.position))
                            return@awaitEachGesture
                        }
                    } else if (!initialChange.pressed && initialEvent.type != PointerEventType.Scroll) {
                        return@awaitEachGesture
                    }

                    if (isDraggingForDraw || isDraggingForPanByMiddleMouse) {
                        while (currentPointerId != null) {
                            val event: PointerEvent = awaitPointerEvent(PointerEventPass.Main)
                            val pointerChange = event.changes.firstOrNull { it.id == currentPointerId }

                            if (pointerChange == null || !pointerChange.pressed) {
                                if (isDraggingForDraw) {
                                    latestOnDrawEnd()
                                }
                                break
                            }

                            dragContext.lastKnownPointerPosition = pointerChange.position
                            if (pointerChange.positionChanged()) {
                                if (isDraggingForDraw && dragContext.currentDragButton == PointerButton.Primary) {
                                    latestOnDraw(screenToWorld(pointerChange.position))
                                } else if (isDraggingForPanByMiddleMouse && dragContext.currentDragButton == PointerButton.Tertiary) { // CORRECTED HERE
                                    val panDelta = pointerChange.position - (lastDragPosition ?: pointerChange.previousPosition)
                                    if (panDelta.getDistanceSquared() > 0.001f) {
                                        latestOnPan(panDelta)
                                    }
                                }
                                pointerChange.consume()
                            }
                            lastDragPosition = pointerChange.position
                            event.changes.forEach { it.consume() }
                        }
                    }
                    dragContext.currentDragButton = null
                    currentPointerId = null
                }
            }
        }
    }
}
