package sacompanion.pda.data

import sacompanion.pda.domain.CjStats
import sacompanion.pda.domain.GameCommands
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.GameStateSource
import sacompanion.pda.domain.WeaponCatalog
import sacompanion.pda.domain.WeaponSlot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fake data so every UI element visibly changes.
 * The player drives an ellipse around the world; stats, weapons and the clock cycle on timers.
 */
class FakeGameStateSource(
    private val tickMillis: Long = 33L,
    private val lapSeconds: Float = 40f,
) : GameStateSource, GameCommands {

    // (weapon id, starting ammo): bat, knife, pistol, shotgun, micro SMG, AK-47, sniper, RPG, spray can,
    // then grenade, tear gas, molotov, satchel
    private val loadout = listOf(
        5 to 1, 4 to 1, 22 to 170, 25 to 60, 28 to 702, 30 to 300, 34 to 40, 35 to 12, 41 to 500,
        16 to 5, 17 to 3, 18 to 4, 39 to 2,
    )

    private val selectedId = MutableStateFlow(28) // starts on the micro SMG

    override fun selectWeapon(id: Int) {
        selectedId.value = id
    }

    override fun setRadioStation(station: Int) {
        // the demo has no radio
    }

    override fun setWaypoint(x: Float, y: Float) = Unit

    override fun clearWaypoint() = Unit

    override fun sendCheat(code: Int) = Unit

    override fun sendCheatText(text: String) = Unit

    override val state: Flow<GameState> = flow {
        val startNanos = System.nanoTime()
        var money = 1_151
        while (true) {
            val t = (System.nanoTime() - startNanos) / 1_000_000_000f // seconds
            val angle = (t / lapSeconds) * 2f * PI.toFloat()

            val rx = 2000f
            val ry = 1400f
            val x = rx * cos(angle)
            val y = ry * sin(angle)

            // Velocity direction; heading is measured from north, clockwise.
            val dx = -rx * sin(angle)
            val dy = ry * cos(angle)
            val heading = (Math.toDegrees(atan2(dx, dy).toDouble()).toFloat() + 360f) % 360f

            money += 3
            val wanted = ((t / 4f).toInt()) % 7

            val weapons = loadout.map { (id, base) ->
                val total = if (base <= 1) base else (base - ((t * 1.5f).toInt() % base)).coerceAtLeast(1)
                val clip = WeaponCatalog.info(id).clipSize
                WeaponSlot(id, ammoTotal = total, ammoInClip = if (clip > 0) minOf(clip, total) else 0)
            }
            val currentId = selectedId.value

            // One game minute per real second, starting Saturday 13:00.
            val gameMinutes = 13 * 60 + t.toInt()
            val minuteOfDay = gameMinutes % 1440
            val day = (6 + gameMinutes / 1440) % 7

            emit(
                GameState(
                    playerX = x,
                    playerY = y,
                    playerZ = 0f,
                    headingDegrees = heading,
                    health = (75f + 25f * sin(t * 0.8f)).toInt(),
                    armor = ((t * 10f).toInt() % 101),
                    money = money,
                    wantedLevel = wanted,
                    weapons = weapons,
                    currentWeaponId = currentId,
                    inVehicle = ((t / 10f).toInt() % 2) == 1,
                    gameHour = minuteOfDay / 60,
                    gameMinute = minuteOfDay % 60,
                    gameDay = day,
                    stats = CjStats(
                        respect = 62f + 4f * sin(t * 0.20f),
                        sexAppeal = 35f + 10f * sin(t * 0.15f),
                        muscle = 55f + 20f * sin(t * 0.10f),
                        fat = 30f + 15f * sin(t * 0.12f),
                        stamina = 70f + 20f * sin(t * 0.18f),
                        lungCapacity = 48f + 12f * sin(t * 0.25f),
                        drivingSkill = 40f + 10f * sin(t * 0.11f),
                        flyingSkill = null,
                        bikeSkill = 25f + 5f * sin(t * 0.13f),
                        cyclingSkill = 15f,
                    ),
                )
            )
            delay(tickMillis)
        }
    }
}
