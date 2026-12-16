package sacompanion.pda.data

import sacompanion.pda.domain.CjStats
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.MapBlip
import sacompanion.pda.domain.Mover
import sacompanion.pda.domain.WeaponCatalog
import sacompanion.pda.domain.WeaponSlot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** One decoded snapshot plus its sequence number (which changes every time the game writes). */
class BridgeFrame(val seq: Int, val state: GameState)

/**
 * The file format shared between the game side (a CLEO script, later) and this app.
 * Full description: bridge/PROTOCOL.md in the project.
 *
 * state.bin: 75 little-endian 32-bit values (300 bytes), game -> app (an older plugin writes 71 values / 284 bytes, still read).
 * command.bin: 3 little-endian 32-bit values (12 bytes), app -> game.
 */
object BridgeProtocol {
    const val STATE_FILE = "state.bin"
    const val COMMAND_FILE = "command.bin"
    const val BLIPS_FILE = "blips.bin"          // game -> app: the game's map markers
    const val MOVERS_FILE = "movers.bin"        // game -> app: markers that follow people / cars
    const val WAYPOINT_FILE = "waypoint.bin"    // app -> game: a waypoint to show

    const val STATE_MAGIC = 0x31414450   // bytes 'P' 'D' 'A' '1'
    const val COMMAND_MAGIC = 0x31434450 // bytes 'P' 'D' 'C' '1'
    const val INBOX_MAGIC = 0x31494450   // bytes 'P' 'D' 'I' '1'
    const val INBOX_FILE = "pda_in.bin"  // everything the app sends to the game (command, waypoint, typed cheat)
    const val INBOX_BYTES = 68
    const val BLIPS_MAGIC = 0x31424450   // bytes 'P' 'D' 'B' '1'
    const val MOVERS_MAGIC = 0x314D4450   // bytes 'P' 'D' 'M' '1'
    const val WAYPOINT_MAGIC = 0x31574450 // bytes 'P' 'D' 'W' '1'
    const val SLOT_COUNT = 16

    private const val SLOTS_AT = 22
    private const val OLD_INT_COUNT = SLOTS_AT + SLOT_COUNT * 3 + 1   // 71: state.bin of the older plugin
    private const val SKILLS_AT = OLD_INT_COUNT - 1                   // 70..73: driving, flying, bike, cycling skill (floats, 0..100)
    private const val INT_COUNT = SKILLS_AT + 4 + 1                   // 75 (300 bytes): the four skills sit before the trailer
    const val STATE_BYTES = OLD_INT_COUNT * 4                         // the smallest file we still understand

    /** The game sends the current car radio station in the last value before the trailer (an unused weapon slot value). */
    private const val RADIO_AT = OLD_INT_COUNT - 2

    /** The model number of the vehicle CJ is in (0 = on foot) travels in the weapon-slot value before the radio one. */
    private const val VEHICLE_AT = OLD_INT_COUNT - 3 // low 16 bits = model, bit 16 = siren is on, bit 17 = on the jetpack

    /** The game's max-health stat (a float, 569 = 100 hp, 1000 = about 176 hp) travels in an unused weapon-slot value. */
    private const val MAXHEALTH_AT = OLD_INT_COUNT - 4

    /** A command id of 1000 + n means "tune the radio to station n"; smaller ids are weapons. */
    const val RADIO_COMMAND_BASE = 1000
    /** + the number of stars (0-6): the bridge sets the wanted level. */
    const val WANTED_COMMAND_BASE = 4000

    /** Command id 7000 = "set off the satchel charges" (handled by the bridge mod, then the script takes the detonator away). */
    const val DETONATE_COMMAND = 7000

    /** Returns null if the bytes are too short, have the wrong magic, or were caught mid-write. */
    fun parseState(bytes: ByteArray): BridgeFrame? {
        if (bytes.size < STATE_BYTES) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun int(n: Int) = buf.getInt(n * 4)
        fun float(n: Int) = buf.getFloat(n * 4)
        fun percent(n: Int): Float = float(n).let { if (it.isFinite()) it.coerceIn(0f, 100f) else 0f }

        if (int(0) != STATE_MAGIC) return null
        val seq = int(1)
        // the newer plugin writes 75 values (with the four skills), the older one 71 (no skills)
        val hasSkills = bytes.size >= INT_COUNT * 4
        val trailerAt = if (hasSkills) INT_COUNT - 1 else OLD_INT_COUNT - 1
        if (int(trailerAt) != seq) return null // first and last sequence numbers differ: torn read
        // a skill the game reports as 0 shows 0%; "--" only when the plugin is too old to send skills at all
        fun skill(n: Int): Float? = if (hasSkills) percent(n) else null

        val x = float(2)
        val y = float(3)
        val z = float(4)
        val heading = float(5)
        if (!(x.isFinite() && y.isFinite() && z.isFinite() && heading.isFinite())) return null

        val count = int(21).coerceIn(0, SLOT_COUNT)
        val weapons = (0 until count).mapNotNull { n ->
            val at = SLOTS_AT + n * 3
            val id = int(at)
            if (id < 0) return@mapNotNull null
            val total = int(at + 1).coerceAtLeast(0)
            val reported = int(at + 2) // rounds in the magazine, or -1 = unknown
            val clipSize = WeaponCatalog.info(id).clipSize
            val inClip = if (reported >= 0) minOf(reported, total) else minOf(clipSize, total)
            WeaponSlot(id, total, inClip)
        }

        val zoneName = buildString {
            for (n in 61..62) {
                val v = int(n)
                for (b in 0..3) {
                    val c = (v shr (8 * b)) and 0xFF
                    if (c in 32..126) append(c.toChar())
                }
            }
        }
        val gangDensity = (63..66).flatMap { n ->
            val v = int(n)
            listOf(v and 0xFFFF, (v ushr 16) and 0xFFFF)
        }

        val state = GameState(
            playerX = x,
            playerY = y,
            playerZ = z,
            headingDegrees = ((heading % 360f) + 360f) % 360f,
            health = int(6).coerceIn(0, 1000),
            maxHealth = maxHealthFromStat(float(MAXHEALTH_AT)),
            armor = int(7).coerceIn(0, 1000),
            money = int(8),
            wantedLevel = int(9).coerceIn(0, 6),
            currentWeaponId = int(10),
            inVehicle = int(11) != 0,
            radioStation = int(RADIO_AT),
            vehicleModel = (int(VEHICLE_AT) and 0xFFFF).coerceIn(0, 2000),
            sirenOn = (int(VEHICLE_AT) ushr 16) and 1 != 0,
            onJetpack = (int(VEHICLE_AT) ushr 17) and 1 != 0,
            gameHour = int(12).coerceIn(0, 23),
            gameMinute = int(13).coerceIn(0, 59),
            gameDay = int(14).coerceIn(0, 6),
            // Vice City and GTA III have no day of the week: the bridge sends the weather in its place
            weather = if (sacompanion.pda.PdaGame.fromDisc) int(14).coerceIn(0, 5) else -1,
            stats = CjStats(
                respect = percent(15),
                sexAppeal = percent(16),
                muscle = percent(17),
                fat = percent(18),
                stamina = percent(19),
                lungCapacity = percent(20),
                drivingSkill = skill(SKILLS_AT),
                flyingSkill = skill(SKILLS_AT + 1),
                bikeSkill = skill(SKILLS_AT + 2),
                cyclingSkill = skill(SKILLS_AT + 3),
            ),
            weapons = weapons,
            gangZone = zoneName,
            gangDensity = gangDensity,
        )
        return BridgeFrame(seq, state)
    }

    /** Max health from the game's stat value; 100 if the value is missing or odd (old script, or stat not sent). */
    private fun maxHealthFromStat(stat: Float): Int =
        if (stat.isFinite() && stat >= 569f) (stat / 5.69f).roundToInt().coerceIn(100, 176) else 100

    /** The 12 bytes the app writes to command.bin to ask the game to equip a weapon. */
    /** blips.bin: magic, counter, count, then per marker: sprite, colour, type (ints) and x, y (floats). */
    fun parseBlips(bytes: ByteArray): List<MapBlip>? {
        if (bytes.size < 12) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != BLIPS_MAGIC) return null
        val count = buf.getInt(8)
        if (count < 0 || count > 250 || bytes.size < 12 + count * 20) return null
        return List(count) { i ->
            val o = 12 + i * 20
            MapBlip(
                sprite = buf.getInt(o),
                color = buf.getInt(o + 4),
                type = buf.getInt(o + 8),
                x = buf.getFloat(o + 12),
                y = buf.getFloat(o + 16),
            )
        }
    }

    /** movers.bin: magic, counter, count, then per marker 8 values: slot, sprite, colour, flags, kind (ints), x, y, z (floats). */
    fun parseMovers(bytes: ByteArray): List<Mover>? {
        if (bytes.size < 12) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != MOVERS_MAGIC) return null
        val count = buf.getInt(8)
        if (count < 0 || count > 250 || bytes.size < 12 + count * 32) return null
        return List(count) { i ->
            val o = 12 + i * 32
            Mover(
                slot = buf.getInt(o),
                sprite = buf.getInt(o + 4),
                color = buf.getInt(o + 8),
                flags = buf.getInt(o + 12),
                kind = buf.getInt(o + 16),
                x = buf.getFloat(o + 20),
                y = buf.getFloat(o + 24),
                z = buf.getFloat(o + 28),
            )
        }
    }

    /** waypoint.bin: magic, seq, active (0/1), x, y. */
    fun waypointBytes(seq: Int, active: Boolean, x: Float, y: Float): ByteArray =
        ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(WAYPOINT_MAGIC)
            .putInt(seq)
            .putInt(if (active) 1 else 0)
            .putFloat(x)
            .putFloat(y)
            .array()

    /**
     * pda_in.bin, the one file the app writes for the game: magic, command seq + id, waypoint seq + active + x + y,
     * cheat seq + length + 32 text bytes (17 values). The bridge mod reads it only when it changes.
     */
    fun inboxBytes(
        cmdSeq: Int, cmdId: Int,
        wpSeq: Int, wpActive: Boolean, wpX: Float, wpY: Float,
        cheatSeq: Int, cheat: String,
    ): ByteArray {
        val text = cheat.filter { it in 'A'..'Z' || it in '0'..'9' }.take(32).toByteArray(Charsets.US_ASCII)
        val padded = ByteArray(32)
        text.copyInto(padded)
        return ByteBuffer.allocate(INBOX_BYTES).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(INBOX_MAGIC)
            .putInt(cmdSeq).putInt(cmdId)
            .putInt(wpSeq).putInt(if (wpActive) 1 else 0).putFloat(wpX).putFloat(wpY)
            .putInt(cheatSeq).putInt(text.size).put(padded)
            .array()
    }

    fun commandBytes(seq: Int, weaponId: Int): ByteArray =
        ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(COMMAND_MAGIC)
            .putInt(seq)
            .putInt(weaponId)
            .array()
}
