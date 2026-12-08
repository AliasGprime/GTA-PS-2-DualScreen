package sacompanion.pda.ui.map

import androidx.compose.ui.geometry.Offset

/** The game world is treated as a square: X and Y both run from WORLD_MIN to WORLD_MAX. */
const val WORLD_MIN = -3000f
const val WORLD_MAX = 3000f
const val WORLD_SIZE = WORLD_MAX - WORLD_MIN // 6000

/**
 * THE world-to-map conversion. Everything that puts something on the map goes through here.
 *
 * Map space is a square of [mapSizePx] x [mapSizePx] pixels with (0,0) at the top-left.
 * North (+Y in the world) is up, East (+X) is right, so Y is flipped.
 */
fun worldToMap(worldX: Float, worldY: Float, mapSizePx: Float): Offset {
    val nx = (worldX - WORLD_MIN) / WORLD_SIZE
    val ny = (WORLD_MAX - worldY) / WORLD_SIZE
    return Offset(nx * mapSizePx, ny * mapSizePx)
}

/** Inverse of [worldToMap]; returns (worldX, worldY). Used later for tap-to-waypoint. */
fun mapToWorld(mapX: Float, mapY: Float, mapSizePx: Float): Offset {
    val worldX = WORLD_MIN + (mapX / mapSizePx) * WORLD_SIZE
    val worldY = WORLD_MAX - (mapY / mapSizePx) * WORLD_SIZE
    return Offset(worldX, worldY)
}
