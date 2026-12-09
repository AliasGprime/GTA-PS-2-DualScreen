package com.armsx2.ui.sa

/**
 * A game the launcher runs: the disc it wants (serial and the CRC of its program, as PCSX2 names
 * patch files) and what the app offers for it. More PS2 GTAs go in [GtaGames.all].
 */
data class GtaGame(
    val id: String,
    /** The name under "GRAND THEFT AUTO" ("San Andreas"). */
    val title: String,
    val fullTitle: String,
    val serial: String,
    /** The one version supported, by the CRC of its program. */
    val crc: String,
    val version: String,
    /** Lower-case pieces of a file name that suggest this game, for finding it in the games folders. */
    val nameHints: List<String>,
    /** All of the SA Companion bridge (fast loading, Thor patches, PDA commands) knows this game. */
    val companion: Boolean,
    /** The PDA on the bottom screen: the bridge reads this game's map, player and blips. */
    val pda: Boolean = companion,
    /** The game choice screen's panel: a wallpaper filling it and the game's logo in the middle (app assets). */
    val background: String = "launcher/bg_$id.webp",
    val logo: String = "launcher/logo_$id.webp",
    /** The patches "Recommended patches" turns on, by their name in the patch database. */
    val recommendedPatches: List<String> = emptyList(),
    /** The EE cycle rate "Recommended patches" also sets for this game alone (-3..3, 2 = 180%), or null. */
    val recommendedEeCycleRate: Int? = null,
    /** Which part of the wallpaper the panel keeps when it is narrower: 0 its left side, 1 its right. */
    val backgroundFocusX: Float = 0.5f,
)

object GtaGames {
    val SA = GtaGame(
        id = "sa", title = "San Andreas", fullTitle = "Grand Theft Auto: San Andreas",
        serial = "SLUS-20946", crc = "399A49CA", version = "v1.03",
        nameHints = listOf("san andreas", "sanandreas", "slus-20946", "slus_209.46", "gta sa", "gtasa"),
        companion = true,
        recommendedPatches = listOf("Widescreen 16:9", "60 FPS", "Silentpatch Lite Fixes", "Outlines on Text Subtitles"),
        backgroundFocusX = 0.14f, // the girl at the panel's right, beside the logo
    )
    val VC = GtaGame(
        id = "vc", title = "Vice City", fullTitle = "Grand Theft Auto: Vice City",
        serial = "SLUS-20552", crc = "20B19E49", version = "v1.40",
        nameHints = listOf("vice city", "vicecity", "slus-20552", "slus_205.52", "gta vc", "gtavc"),
        companion = false,
        pda = true,
        recommendedPatches = listOf("Widescreen 16:9", "Remove Blackbars", "60 FPS"),
        // the 60 FPS patch needs it to hold its frame rate
        recommendedEeCycleRate = 2,
        backgroundFocusX = 0.57f, // the girl at the panel's left, beside the logo
    )

    /** In release order: the game choice screen shows them left to right like this. */
    val all = listOf(VC, SA)

    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: SA
}
