package sacompanion.pda.domain

/** San Andreas radio stations, by the game's station number. */
object RadioStations {
    /** The stations the app steps through, in order. (11, the user track player, is left out.) */
    val order = listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12)

    fun name(id: Int): String = when (id) {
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
