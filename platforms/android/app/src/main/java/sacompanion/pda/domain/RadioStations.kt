package sacompanion.pda.domain

/** The radio stations, by the game's station number (San Andreas, or Vice City's 0-8). 12 is off in both. */
object RadioStations {
    private val vc get() = sacompanion.pda.PdaGame.isViceCity

    /** The stations the app steps through, in order. (11, the user track player, is left out.) */
    val order: List<Int> get() = if (vc) listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 12) else listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12)

    fun name(id: Int): String = if (vc) when (id) {
        0 -> "Wildstyle"
        1 -> "Flash FM"
        2 -> "K-Chat"
        3 -> "Fever 105"
        4 -> "V-Rock"
        5 -> "VCPR"
        6 -> "Radio Espantoso"
        7 -> "Emotion 98.3"
        8 -> "Wave 103"
        12 -> "Radio off"
        else -> "-"
    } else when (id) {
        0 -> "Playback FM"
        1 -> "K Rose"
        2 -> "K-DST"
        3 -> "Bounce FM"
        4 -> "SF-UR"
        5 -> "Radio Los Santos"
        6 -> "Radio X"
        7 -> "CSR 103.9"
        8 -> "K-JAH West"
        9 -> "Master Sounds"
        10 -> "WCTR"
        12 -> "Radio off"
        else -> "-"
    }

    fun next(current: Int): Int {
        val i = order.indexOf(current)
        return if (i < 0) order.first() else order[(i + 1) % order.size]
    }

    fun previous(current: Int): Int {
        val i = order.indexOf(current)
        return if (i < 0) order.last() else order[(i - 1 + order.size) % order.size]
    }
}
