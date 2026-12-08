package sacompanion.pda.domain

import kotlinx.coroutines.flow.StateFlow

/** A waypoint in game world units (same space as GameState.playerX / playerY). */
data class Waypoint(val x: Float, val y: Float)

/**
 * Where waypoints live. Today: stored on the device only.
 * Later: another implementation can also forward the waypoint to the game.
 */
interface WaypointStore {
    val waypoint: StateFlow<Waypoint?>
    fun set(waypoint: Waypoint)
    fun clear()
}
