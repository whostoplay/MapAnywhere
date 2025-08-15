package org.menagerie.tilemap.util // Match expect package

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.forEachGesture
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import kotlinx.browser.document
import org.menagerie.tilemap.view.InputMode // Ensure this is accessible
import org.w3c.dom.AddEventListenerOptions
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
// import org.w3c.dom.events.MouseEvent // For explicit cast if needed
import org.w3c.dom.events.WheelEvent

private var _nextWebCanvasId = 0
private fun nextWebCanvasId() = "map_canvas_el_${_nextWebCanvasId++}"

private class JsDragContext(
    var isDragging: Boolean = false,
    var lastPosition: Offset = Offset.Zero,
    var dragButton: PointerButton? = null,
    var activePointerId: PointerId? = null
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun Modifier.mapGestureHandler(
    onPan: (panDelta: Offset) -> Unit,
    onZoom: (zoomFactor: Float, focalPoint: Offset) -> Unit, // Not used by wheel on web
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
    val latestOnZoom by rememberUpdatedState(onZoom) // Kept for API consistency
    val latestOnDrawStart by rememberUpdatedState(onDrawStart)
    val latestOnDraw by rememberUpdatedState(onDraw)
    val latestOnDrawEnd by rememberUpdatedState(onDrawEnd)
    val latestOnPointerMove by rememberUpdatedState(onPointerMove)
    val latestIsEnabled by rememberUpdatedState(isEnabled)
    val currentInputMode by rememberUpdatedState(inputMode)

    val canvasElementId = remember { nextWebCanvasId() }
    val dragContext = remember { JsDragContext() }

    val pointerInputModifier = this.pointerInput(latestIsEnabled, currentInputMode) {
        if (!latestIsEnabled) return@pointerInput

        forEachGesture {
            awaitPointerEventScope {
                val firstDownChange = awaitFirstDown(requireUnconsumed = true)
                latestOnPointerMove(firstDownChange.position)

                var actionDefiningButton: PointerButton? = null
                val eventButtons = currentEvent.buttons

                if (currentInputMode == InputMode.Mouse) {
                    if (eventButtons.isPrimaryPressed) {
                        actionDefiningButton = PointerButton.Primary    // DRAWING
                    } else if (eventButtons.isSecondaryPressed) {
                        actionDefiningButton = PointerButton.Secondary  // PANNING
                    }
                } else if (currentInputMode == InputMode.Touch) {
                    actionDefiningButton = PointerButton.Primary // Touch defaults to PAN
                }

                if (actionDefiningButton != null) {
                    firstDownChange.consume()
                    dragContext.isDragging = true
                    dragContext.activePointerId = firstDownChange.id
                    dragContext.lastPosition = firstDownChange.position
                    dragContext.dragButton = actionDefiningButton

                    if (dragContext.dragButton == PointerButton.Primary && currentInputMode == InputMode.Mouse) {
                        latestOnDrawStart(firstDownChange.position)
                    }

                    while (dragContext.isDragging) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val activeChange = event.changes.firstOrNull { it.id == dragContext.activePointerId }

                        if (activeChange != null) {
                            latestOnPointerMove(activeChange.position)

                            if (!activeChange.pressed) { // Pointer released
                                if (dragContext.dragButton == PointerButton.Primary && currentInputMode == InputMode.Mouse) {
                                    latestOnDrawEnd()
                                }
                                dragContext.isDragging = false
                                dragContext.dragButton = null
                                dragContext.activePointerId = null
                                activeChange.consume()
                                event.changes.forEach { if (it.id != activeChange.id) it.consume() }
                                break
                            }

                            if (event.type == PointerEventType.Move && activeChange.pressed) {
                                val currentPosition = activeChange.position
                                val delta = currentPosition - dragContext.lastPosition

                                if (dragContext.dragButton == PointerButton.Primary) {
                                    if (currentInputMode == InputMode.Mouse) { // DRAWING with Left Mouse
                                        latestOnDraw(currentPosition)
                                    } else if (currentInputMode == InputMode.Touch) { // PANNING with Touch
                                        if (delta.getDistanceSquared() > 0.01f) latestOnPan(delta)
                                    }
                                } else if (dragContext.dragButton == PointerButton.Secondary && currentInputMode == InputMode.Mouse) { // PANNING with Right Mouse
                                    if (delta.getDistanceSquared() > 0.01f) latestOnPan(delta)
                                }
                                dragContext.lastPosition = currentPosition
                                activeChange.consume()
                            } else if (event.type == PointerEventType.Release) {
                                if (activeChange.id == dragContext.activePointerId) {
                                    if (dragContext.dragButton == PointerButton.Primary && currentInputMode == InputMode.Mouse) {
                                        latestOnDrawEnd()
                                    }
                                    dragContext.isDragging = false
                                    dragContext.dragButton = null
                                    dragContext.activePointerId = null
                                    activeChange.consume()
                                    event.changes.forEach { if (it.id != activeChange.id) it.consume() }
                                    break
                                }
                            } else {
                                activeChange.consume()
                            }
                        } else { // Active pointer ID no longer present
                            if (dragContext.activePointerId != null) {
                                if (dragContext.dragButton == PointerButton.Primary && currentInputMode == InputMode.Mouse) {
                                    latestOnDrawEnd()
                                }
                                dragContext.isDragging = false
                                dragContext.dragButton = null
                                dragContext.activePointerId = null
                            }
                            event.changes.forEach { it.consume() }
                            break
                        }
                        event.changes.forEach { if (it.id != dragContext.activePointerId && !it.isConsumed) it.consume() }
                    }
                }
            }
        }
    }

    DisposableEffect(latestIsEnabled, currentInputMode, canvasElementId) {
        val element = document.getElementById(canvasElementId) as? HTMLElement
            ?: document.querySelector("canvas") as? HTMLElement

        if (element == null || !latestIsEnabled) {
            onDispose {}
        } else {

            val wheelHandler: (Event) -> Unit = wheelHandler@{ ev ->
                ev.preventDefault() // Prevent default browser scroll
                ev.stopPropagation()

                val wheelEvent = ev as WheelEvent
                val currentPos = Offset(wheelEvent.offsetX.toFloat(), wheelEvent.offsetY.toFloat())
                latestOnPointerMove(currentPos)

                if (!latestIsEnabled) return@wheelHandler

                if (currentInputMode == InputMode.Mouse) {
                    val scrollMultiplier = when (wheelEvent.deltaMode) {
                        WheelEvent.DOM_DELTA_LINE -> 30f // Adjust as needed
                        // CORRECTED HERE: Use 'element' which is in scope
                        WheelEvent.DOM_DELTA_PAGE -> element.clientHeight.toFloat() // Scroll by approx one page height
                        else -> 1.5f // Pixel mode, adjust for sensitivity
                    }

                    var dx = 0f
                    var dy = 0f

                    if (wheelEvent.shiftKey) {
                        dx = -wheelEvent.deltaY.toFloat() * scrollMultiplier
                    } else {
                        dx = -wheelEvent.deltaX.toFloat() * scrollMultiplier
                        dy = -wheelEvent.deltaY.toFloat() * scrollMultiplier
                    }

                    val panDelta = Offset(dx, dy)

                    if (panDelta.getDistanceSquared() > 0.001f) {
                        latestOnPan(panDelta)
                    }
                }
            }

            val mouseMoveHandler: (Event) -> Unit = mouseMoveHandler@{ ev ->
                if (!latestIsEnabled) return@mouseMoveHandler
                val mouseEvent = ev as org.w3c.dom.events.MouseEvent
                latestOnPointerMove(Offset(mouseEvent.offsetX.toFloat(), mouseEvent.offsetY.toFloat()))
            }

            element.addEventListener("wheel", wheelHandler, AddEventListenerOptions(passive = false))
            if (currentInputMode == InputMode.Mouse) {
                element.addEventListener("mousemove", mouseMoveHandler)
            }

            onDispose {
                element.removeEventListener("wheel", wheelHandler, false)
                if (currentInputMode == InputMode.Mouse) {
                    element.removeEventListener("mousemove", mouseMoveHandler)
                }
            }
        }
    }
    return pointerInputModifier
}

