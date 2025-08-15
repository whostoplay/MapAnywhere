package org.menagerie.tilemap.util // Match expect package

import androidx.compose.foundation.gestures.forEachGesture
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import kotlinx.browser.document
import org.menagerie.tilemap.view.InputMode // Ensure this is accessible
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent
import org.w3c.dom.events.WheelEvent

private var _nextWebCanvasId = 0 // Renamed to avoid conflict if you have a commonMain var
private fun nextWebCanvasId() = "map_canvas_el_${_nextWebCanvasId++}"

private class JsDragContext(
    var isDragging: Boolean = false,
    var lastPosition: Offset = Offset.Zero,
    var dragButton: PointerButton? = null, // Stores androidx.compose.ui.input.pointer.PointerButton
    var activePointerId: PointerId? = null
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

    val canvasElementId = remember { nextWebCanvasId() }
    val dragContext = remember { JsDragContext() }

    val pointerInputModifier = this.pointerInput(latestIsEnabled, currentInputMode) {
        if (!latestIsEnabled) return@pointerInput

        forEachGesture {
            awaitPointerEventScope {
                var firstDownEvent: PointerEvent? = null
                var firstDownChange: PointerInputChange? = null

                // Phase 1: Detect initial qualifying "down" press
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val relevantChange = event.changes.firstOrNull {
                        // Find a change that represents a new press for any pointer type
                        // We'll filter by button later.
                        it.pressed && !it.previousPressed
                    }

                    if (relevantChange != null) {
                        firstDownEvent = event
                        firstDownChange = relevantChange
                        break // Found an initial press
                    }

                    // If all changes are consumed or no relevant down, and it's an Up event for all,
                    // this gesture sequence might be ending without a drag start.
                    if (event.changes.all { it.isConsumed || !it.pressed }) {
                        return@awaitPointerEventScope // End this gesture detection
                    }
                }

                // Ensure we actually got a down event and change

                latestOnPointerMove(firstDownChange.position)

                var interactionButtonType: PointerButton? = null

                // Check buttons from the PointerEvent
                // Using event.button tells which button *caused* this event, good for "down"
                // Using event.buttons.isPrimaryPressed tells if primary is *currently* down (could be others too)
                // For simplicity, let's use event.button first.
                val triggeringButton = firstDownEvent.button // This is PointerButton?

                if (triggeringButton == PointerButton.Primary) {
                    interactionButtonType = PointerButton.Primary
                } else if (triggeringButton == PointerButton.Secondary && currentInputMode == InputMode.Mouse) {
                    interactionButtonType = PointerButton.Secondary
                }
                // Fallback or alternative: check event.buttons
                // if (interactionButtonType == null) {
                //     if (firstDownEvent.buttons.isPrimaryPressed) {
                //         interactionButtonType = PointerButton.Primary
                //     } else if (firstDownEvent.buttons.isSecondaryPressed && currentInputMode == InputMode.Mouse) {
                //         interactionButtonType = PointerButton.Secondary
                //     }
                // }


                if (interactionButtonType != null) {
                    firstDownChange.consume()
                    dragContext.isDragging = true
                    dragContext.activePointerId = firstDownChange.id
                    dragContext.lastPosition = firstDownChange.position
                    dragContext.dragButton = interactionButtonType

                    if (interactionButtonType == PointerButton.Secondary) {
                        latestOnDrawStart(firstDownChange.position)
                    }

                    // Phase 2: Dragging
                    while (dragContext.isDragging) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val activeChange = event.changes.firstOrNull { it.id == dragContext.activePointerId }

                        if (activeChange != null) {
                            latestOnPointerMove(activeChange.position) // Update global pointer pos

                            if (!activeChange.pressed) { // Pointer released
                                if (dragContext.dragButton == PointerButton.Secondary) latestOnDrawEnd()
                                dragContext.isDragging = false
                                dragContext.dragButton = null
                                dragContext.activePointerId = null
                                activeChange.consume()
                                event.changes.forEach { if (it.id != activeChange.id) it.consume() } // Consume others
                                break // Exit drag loop
                            }

                            if (event.type == PointerEventType.Move && activeChange.pressed) {
                                if (dragContext.dragButton == PointerButton.Primary) { // Pan
                                    val panDelta = activeChange.position - dragContext.lastPosition
                                    if (panDelta.getDistanceSquared() > 0.01f) latestOnPan(panDelta)
                                } else if (dragContext.dragButton == PointerButton.Secondary) { // Draw
                                    latestOnDraw(activeChange.position)
                                }
                                dragContext.lastPosition = activeChange.position
                                activeChange.consume()
                            } else if (event.type == PointerEventType.Release) { // Explicit release
                                if (dragContext.dragButton == PointerButton.Secondary) latestOnDrawEnd()
                                dragContext.isDragging = false
                                dragContext.dragButton = null
                                dragContext.activePointerId = null
                                activeChange.consume()
                                event.changes.forEach { if (it.id != activeChange.id) it.consume() }
                                break // Exit drag loop
                            } else {
                                // Consume other changes related to this pointer if not already
                                activeChange.consume()
                            }
                        } else {
                            // Active pointer ID no longer present in the event, treat as drag end
                            if (dragContext.activePointerId != null) { // only if we were actually tracking one
                                if (dragContext.dragButton == PointerButton.Secondary) latestOnDrawEnd()
                                dragContext.isDragging = false
                                dragContext.dragButton = null
                                dragContext.activePointerId = null
                            }
                            // Consume all changes in this event as we don't know what to do with them
                            event.changes.forEach { it.consume() }
                            break // Exit drag loop
                        }
                        // Consume other changes in the event to prevent them from interfering
                        event.changes.forEach { if (it.id != dragContext.activePointerId && !it.isConsumed) it.consume() }
                    }
                } else {
                    // No interaction button we care about for drag.
                    // Do not consume firstDownChange here, let other gestures potentially use it.
                    // Or, if this gesture should be terminal if no drag button, consume and return.
                }
            }
        }
    }

    DisposableEffect(latestIsEnabled, currentInputMode, canvasElementId) {
        val element = document.getElementById(canvasElementId) as? HTMLElement
            ?: document.querySelector("canvas") as? HTMLElement // Fallback

        if (element == null || !latestIsEnabled) {
            onDispose {}
        } else {
            val wheelHandler: (Event) -> Unit = wheelHandler@{ ev ->
                ev.preventDefault() // Prevent default browser scroll/zoom on canvas
                ev.stopPropagation()

                val wheelEvent = ev as WheelEvent
                val currentPos = Offset(wheelEvent.offsetX.toFloat(), wheelEvent.offsetY.toFloat())
                latestOnPointerMove(currentPos)

                if (!latestIsEnabled) return@wheelHandler // Check isEnabled again inside handler

                if (currentInputMode == InputMode.Mouse || currentInputMode == InputMode.Touch) {
                    if (wheelEvent.ctrlKey) { // Zoom with Ctrl + Wheel
                        val zoomFactor = if (wheelEvent.deltaY < 0) 1.1f else 1 / 1.1f
                        latestOnZoom(zoomFactor, currentPos)
                    } else { // Pan with Wheel (or Shift+Wheel for horizontal if supported by mouse)
                        val scrollMultiplier = when (wheelEvent.deltaMode) {
                            WheelEvent.DOM_DELTA_LINE -> 30f // Arbitrary multiplier for line mode
                            WheelEvent.DOM_DELTA_PAGE -> 300f // Arbitrary multiplier for page mode
                            else -> 1.5f // Pixel mode, adjust for sensitivity
                        }
                        // Note: JS positive deltaY is scroll down (content moves up)
                        //       JS positive deltaX is scroll right (content moves left)
                        // We want to pan the view, so if user scrolls down (deltaY > 0), view should move up (negative Y offset change)
                        // But our onPan expects delta of how much the *content* moves.
                        // So if user scrolls down (content appears to move up), panDelta Y should be negative.
                        // If user scrolls right (content appears to move left), panDelta X should be negative.
                        val panDelta = Offset(
                            -wheelEvent.deltaX.toFloat() * scrollMultiplier,
                            -wheelEvent.deltaY.toFloat() * scrollMultiplier
                        )
                        if (panDelta.getDistanceSquared() > 0.01f) latestOnPan(panDelta)
                    }
                }
            }

            val mouseMoveHandler: (Event) -> Unit = mouseMoveHandler@{ ev ->
                if (!latestIsEnabled) return@mouseMoveHandler
                val mouseEvent = ev as MouseEvent
                latestOnPointerMove(Offset(mouseEvent.offsetX.toFloat(), mouseEvent.offsetY.toFloat()))
            }

            // passive:false to allow preventDefault
            if (currentInputMode == InputMode.Mouse) {
                element.addEventListener("mousemove", mouseMoveHandler)
            }

            onDispose {
                element.removeEventListener("wheel", wheelHandler)
                if (currentInputMode == InputMode.Mouse) {
                    element.removeEventListener("mousemove", mouseMoveHandler)
                }
            }
        }
    }

    return pointerInputModifier.then(Modifier) // No special DOM ID modifier from here needed
}
