package sacompanion.pda.ui.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.sin

/** What the user has done to the map view. Held in the ViewModel. */
@Stable
class MapCameraState {
    /** 1.0 = the whole world square is as wide as the circle. Bigger = zoomed in. */
    var zoom by mutableFloatStateOf(DEFAULT_ZOOM)

    /** World position at the middle of the circle. Only used while [follow] is false. */
    var center by mutableStateOf(Offset.Zero)

    /** When true the camera sits on the player every frame. */
    var follow by mutableStateOf(true)

    /** Goes up by one each time something asks the map to glide back onto the player (see [recenter]). */
    var recenterRequest by mutableIntStateOf(0)

    /** The last request the map screen has carried out. Not observable on purpose. */
    var recenterHandled = 0

    /**
     * Asks the map to glide back onto the player. The map screen that is showing does the gliding
     * (it knows the screen size); nothing happens when the map already follows the player.
     */
    fun recenter() {
        if (!follow) recenterRequest++
    }

    // Deliberately NOT observable state: just remembers the last heading-up angle so the map
    // stays put (instead of snapping to north-up) when the user drags away from the player.
    private var lastFollowRotation = 0f

    /**
     * Clockwise angle the map is turned on screen this frame.
     * Heading-up while following (the player's heading ends up pointing at the top);
     * frozen at its last value once the user pans away; 0 when [rotates] is false.
     */
    fun rotationFor(headingDegrees: Float, rotates: Boolean): Float {
        if (!rotates) return 0f
        if (follow) lastFollowRotation = -headingDegrees
        return lastFollowRotation
    }

    /**
     * Applies one pinch/drag step. [pivot] is the previous gesture centre in screen pixels,
     * [pan] how far the fingers moved, [zoomFactor] the pinch ratio (1 = none).
     * [vp] must describe the camera as it is right now.
     */
    fun applyTransform(vp: MapViewport, pivot: Offset, pan: Offset, zoomFactor: Float) {
        val newZoom = (vp.zoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val newMapSize = vp.diameterPx * newZoom

        // Keep the world point under the fingers fixed, then follow the finger movement.
        // (The screen offset is un-rotated first so this also works on a turned map.)
        val pivotWorld = vp.screenToWorld(pivot)
        val pivotMap = worldToMap(pivotWorld.x, pivotWorld.y, newMapSize)
        val target = rotateOffset(pivot + pan - vp.viewCenterPx, -vp.rotationDeg)
        val cameraMap = pivotMap - target
        val newCenter = mapToWorld(cameraMap.x, cameraMap.y, newMapSize)

        zoom = newZoom
        center = Offset(
            newCenter.x.coerceIn(WORLD_MIN, WORLD_MAX),
            newCenter.y.coerceIn(WORLD_MIN, WORLD_MAX),
        )
    }

    companion object {
        const val MIN_ZOOM = 0.7f // whole square (corners included) fits in the circle
        const val MAX_ZOOM = 12f
        const val DEFAULT_ZOOM = 12f
    }
}

/** Rotates [v] clockwise by [degrees] in screen coordinates (y points down). */
fun rotateOffset(v: Offset, degrees: Float): Offset {
    val r = Math.toRadians(degrees.toDouble())
    val c = cos(r).toFloat()
    val s = sin(r).toFloat()
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

/**
 * One frame's view of the map: where the circle is on screen, which world point is at
 * its middle, and how far the map is turned. All world <-> screen conversion goes through
 * [worldToMap] / [mapToWorld] plus the rotation about the circle's centre.
 */
class MapViewport(
    val viewCenterPx: Offset,
    val diameterPx: Float,
    val zoom: Float,
    val cameraWorld: Offset,
    val rotationDeg: Float = 0f,
) {
    /** Side length in pixels of the (square) world map at the current zoom. */
    val mapSizePx: Float = diameterPx * zoom

    /** Screen position of the map's top-left corner BEFORE rotation. */
    val origin: Offset = viewCenterPx - worldToMap(cameraWorld.x, cameraWorld.y, mapSizePx)

    val radiusPx: Float get() = diameterPx / 2f

    fun worldToScreen(worldX: Float, worldY: Float): Offset {
        val p = origin + worldToMap(worldX, worldY, mapSizePx)
        return viewCenterPx + rotateOffset(p - viewCenterPx, rotationDeg)
    }

    fun screenToWorld(screen: Offset): Offset {
        val p = viewCenterPx + rotateOffset(screen - viewCenterPx, -rotationDeg)
        return mapToWorld(p.x - origin.x, p.y - origin.y, mapSizePx)
    }
}
