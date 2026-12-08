package sacompanion.pda.ui.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged

/**
 * One pointer handler for the map: one-finger drag pans, two-finger pinch zooms,
 * and a touch that never moves past the touch slop is a tap.
 * Touches that start outside [isInside] are ignored.
 */
suspend fun PointerInputScope.detectMapGestures(
    isInside: (Offset) -> Boolean,
    onTransform: (pivot: Offset, pan: Offset, zoom: Float) -> Unit,
    onTap: (Offset) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!isInside(down.position)) return@awaitEachGesture

        val slop = viewConfiguration.touchSlop
        var transforming = false
        var travelled = Offset.Zero

        do {
            val event = awaitPointerEvent()
            val pan = event.calculatePan()
            val zoom = event.calculateZoom()
            val pivot = event.calculateCentroid(useCurrent = false)

            if (!transforming) {
                travelled += pan
                if (travelled.getDistance() > slop || event.changes.count { it.pressed } > 1) {
                    transforming = true
                }
            }

            if (transforming && pivot.isSpecified && (zoom != 1f || pan != Offset.Zero)) {
                onTransform(pivot, pan, zoom)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (event.changes.any { it.pressed })

        if (!transforming) onTap(down.position)
    }
}
