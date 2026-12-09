package sacompanion.pda.domain

/**
 * One marker from the game's own map: a mission icon, race, property, spray shop, the waypoint, a mission objective...
 * [x] and [y] are game world units. [sprite] is the game's icon number, [type] the game's blip type.
 */
data class MapBlip(
    val sprite: Int,
    val color: Int,
    val type: Int,
    val x: Float,
    val y: Float,
) {
    /** San Andreas only: the other games' bridge leaves its waypoint out, and their 41 is another icon (LCS: the bomb shop). */
    val isWaypoint: Boolean get() = sprite == SPRITE_WAYPOINT && !sacompanion.pda.PdaGame.fromDisc

    companion object {
        const val SPRITE_WAYPOINT = 41
    }
}
