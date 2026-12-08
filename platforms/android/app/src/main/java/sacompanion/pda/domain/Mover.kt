package sacompanion.pda.domain

/**
 * A map marker that follows a person, car or object (enemies, gang members, mission targets...).
 * [kind]: 1 car, 2 person, 3 object. [flags] is the game's own flag byte for the marker
 * (low byte = the game's flag byte, next byte = person type). [newForMs] is how long ago this marker first appeared.
 */
data class Mover(
    val slot: Int,
    val sprite: Int,
    val color: Int,
    val flags: Int,
    val kind: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val newForMs: Long = Long.MAX_VALUE,
) {
    /** The game's own flag byte for the marker (bit 4 = friendly). */
    private val flagByte: Int get() = flags and 0xFF

    /** CPed::m_nPedType read by the plugin: 4/5 civilians, 6 cops, 7 Ballas, 8 Grove, 9+ other gangs. 255 = unknown. */
    val pedType: Int get() = (flags ushr 8) and 0xFF

    val isFriendly: Boolean get() = (flagByte and 0x10) != 0

    private val isRedColour: Boolean
        get() = when {
            color == 0 -> true
            color.toLong() and 0xFFFFFF00L != 0L -> { // 0xRRGGBBAA colours
                val r = (color ushr 24) and 0xFF
                val g = (color ushr 16) and 0xFF
                val b = (color ushr 8) and 0xFF
                r > 170 && g < 110 && b < 110
            }
            else -> false
        }

    /**
     * The marker's own colour as 0xAARRGGBB when the game gave an exact colour (0xRRGGBBAA, e.g. the purple of a Ballas
     * gang war member), otherwise null (the game's numbered colours 0..7 are mapped by the map screen).
     */
    val gameColorArgb: Int?
        get() = if ((color ushr 8) != 0) {
            val r = (color ushr 24) and 0xFF
            val g = (color ushr 16) and 0xFF
            val b = (color ushr 8) and 0xFF
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else null

    /** People who are enemies of CJ: cops and every gang except Grove Street. */
    private val isEnemyPedType: Boolean get() = pedType == 6 || pedType == 7 || pedType in 9..16

    /**
     * Enemy: red. The game's "threat" colour (7) is used for mission targets of all kinds, including friends like Sweet,
     * so for people we go by their gang / person type instead.
     */
    val isHostile: Boolean
        get() = !isFriendly && when {
            isRedColour -> true
            color == 7 && kind == 2 -> isEnemyPedType
            else -> false
        }

    /** Ally or regular person: blue. */
    val isAlly: Boolean get() = !isHostile && (isFriendly || color == 7)

    /** 0..1: markers fade in over a short time after they first appear. */
    val fadeIn: Float get() = (newForMs.toFloat() / FADE_MS).coerceIn(0f, 1f)

    companion object {
        const val FADE_MS = 800L
    }
}

/**
 * Remembers when each marker first appeared (so it can fade in) and keeps a marker on screen at its last known
 * spot for [HOLD_MS] after it drops out of the data, so a missed read can't make it blink.
 * A marker gone for longer than [GRACE_MS] counts as new again.
 */
class MoverTracker {
    private val firstSeen = HashMap<Int, Long>()
    private val lastSeen = HashMap<Int, Long>()
    private val lastMover = HashMap<Int, Mover>()

    fun update(list: List<Mover>, nowMs: Long): List<Mover> {
        val out = ArrayList<Mover>(list.size + 4)
        val present = HashSet<Int>()
        for (m in list) {
            present += m.slot
            val gone = lastSeen[m.slot]?.let { nowMs - it > GRACE_MS } ?: true
            if (gone) firstSeen[m.slot] = nowMs
            lastSeen[m.slot] = nowMs
            val shown = m.copy(newForMs = nowMs - (firstSeen[m.slot] ?: nowMs))
            lastMover[m.slot] = shown
            out += shown
        }
        // Markers that just dropped out: keep drawing them where they were for a moment.
        for ((slot, seenAt) in lastSeen) {
            if (slot in present) continue
            if (nowMs - seenAt <= HOLD_MS) lastMover[slot]?.let { out += it.copy(newForMs = nowMs - (firstSeen[slot] ?: nowMs)) }
        }
        lastSeen.entries.removeAll { nowMs - it.value > GRACE_MS * 4 }
        firstSeen.keys.retainAll(lastSeen.keys)
        lastMover.keys.retainAll(lastSeen.keys)
        return out
    }

    private companion object {
        const val GRACE_MS = 3_000L
        const val HOLD_MS = 1_500L
    }
}
