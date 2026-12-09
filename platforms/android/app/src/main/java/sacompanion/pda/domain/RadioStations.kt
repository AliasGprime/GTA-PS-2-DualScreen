package sacompanion.pda.domain

/** The radio stations, by the game's station number (San Andreas, or the 0-8 of Vice City and GTA III). 12 is off in all. */
object RadioStations {
    private val vc get() = sacompanion.pda.PdaGame.isViceCity
    private val iii get() = sacompanion.pda.PdaGame.isGta3
    /** Liberty City Stories: ten stations (0-9). */
    private val lcs get() = sacompanion.pda.PdaGame.isLcs
    /** Vice City Stories: nine stations (0-8), FEA_FM0-8 in its GXT. */
    private val vcs get() = sacompanion.pda.PdaGame.isVcs

    /** The stations the app steps through, in order. (11, the user track player, is left out.) */
    val order: List<Int> get() = if (lcs) listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 12) else if (vc || iii || vcs) listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 12) else listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12)

    fun name(id: Int): String = if (vcs) when (id) {
        0 -> "Flash FM"
        1 -> "V-Rock"
        2 -> "Paradise FM"
        3 -> "VCPR"
        4 -> "VCFL"
        5 -> "The Wave 103"
        6 -> "Fresh 105 FM"
        7 -> "Radio Espantoso"
        8 -> "Emotion 98.3"
        12 -> "Radio off"
        else -> "-"
    } else if (lcs) when (id) {
        0 -> "Head Radio"
        1 -> "Double Clef FM"
        2 -> "K-JAH"
        3 -> "Rise FM"
        4 -> "Lips 106"
        5 -> "Radio Del Mundo"
        6 -> "MSX 98"
        7 -> "Flashback FM"
        8 -> "The Liberty Jam"
        9 -> "LCFR"
        12 -> "Radio off"
        else -> "-"
    } else if (iii) when (id) {
        0 -> "Head Radio"
        1 -> "Double Clef FM"
        2 -> "K-JAH"
        3 -> "Rise FM"
        4 -> "Lips 106"
        5 -> "Game FM"
        6 -> "MSX FM"
        7 -> "Flashback 95.6"
        8 -> "Chatterbox FM"
        12 -> "Radio off"
        else -> "-"
    } else if (vc) when (id) {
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
