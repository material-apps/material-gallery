package com.materialapps.gallery.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Zoom accumulation needed to step one grid size out (spread) or in (pinch). */
private const val PinchGrowThreshold = 1.25f
private const val PinchShrinkThreshold = 0.8f

/**
 * Pinch-to-resize modifier for photo grids: pinching out (spread, zoom > 1) reports a larger
 * tile size and pinching in (pinch, zoom < 1) reports a smaller one through [onResize], where
 * `larger = true` means "grow the tiles". Single-finger scrolling is untouched because the
 * gesture only acts while two or more pointers are pressed. Events are observed in the Initial
 * pass and consumed only while 2+ pointers pinch, so the grid's scrollable (child, Main pass)
 * never steals the pinch while single-finger scrolls/taps stay untouched.
 */
@Composable
fun Modifier.gridPinchToResize(onResize: (larger: Boolean) -> Unit): Modifier {
    val currentOnResize by rememberUpdatedState(onResize)
    return pointerInput(Unit) {
        awaitEachGesture {
            var accumulated = 1f
            var active = true
            while (active) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                active = pressed > 0
                if (pressed < 2) {
                    accumulated = 1f
                    continue
                }
                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                accumulated *= zoom
                if (accumulated >= PinchGrowThreshold) {
                    currentOnResize(true)
                    accumulated = 1f
                } else if (accumulated <= PinchShrinkThreshold) {
                    currentOnResize(false)
                    accumulated = 1f
                }
                if (zoom != 1f || pan != Offset.Zero) {
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }
}
