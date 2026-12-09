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
    /** Where the character is across the wallpaper (0 its left edge, 1 its right): the choice screen centres it in the panel. */
    val backgroundFocusX: Float = 0.5f,
    /** Shown on the choice screen, greyed out, for later: not looked for, not playable yet. */
    val upcoming: Boolean = false,
)

object GtaGames {
    val III = GtaGame(
        id = "iii", title = "III", fullTitle = "Grand Theft Auto III",
        serial = "SLUS-20062", crc = "5E115FB6", version = "v1.40",
        nameHints = listOf("theft auto iii", "auto 3", "gta iii", "gta3", "gta 3", "slus-20062", "slus_200.62"),
        companion = false,
        pda = true,
        // Remove Blur is in the online database only (not the bundled patches.zip), which the install reads first
        recommendedPatches = listOf("Widescreen 16:9", "Remove Blackbars", "No-Interlacing", "60 FPS", "Remove Blur"),
        // the 60 FPS patch asks for it, as in Vice City
        recommendedEeCycleRate = 2,
        backgroundFocusX = 0.55f, // Catalina
    )
    val SA = GtaGame(
        id = "sa", title = "San Andreas", fullTitle = "Grand Theft Auto: San Andreas",
        serial = "SLUS-20946", crc = "399A49CA", version = "v1.03",
        nameHints = listOf("san andreas", "sanandreas", "slus-20946", "slus_209.46", "gta sa", "gtasa"),
        companion = true,
        recommendedPatches = listOf("Widescreen 16:9", "60 FPS", "Silentpatch Lite Fixes", "Outlines on Text Subtitles"),
        backgroundFocusX = 0.6f, // the girl in sunglasses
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
        backgroundFocusX = 0.27f, // the girl with the glass
    )

    val LCS = GtaGame(
        id = "lcs", title = "Liberty City Stories", fullTitle = "Grand Theft Auto: Liberty City Stories",
        serial = "SLUS-21423", crc = "7EA439F5", version = "v1.01",
        nameHints = listOf("liberty city stories", "libertycitystories", "slus-21423", "slus_214.23", "gta lcs", "gtalcs"),
        companion = false, pda = true,
        // No Interlacing is in the online database only, which the install reads first
        recommendedPatches = listOf("Widescreen 16:9", "No Interlacing", "60 FPS"),
        // the 60 FPS patch asks for it to stay stable
        recommendedEeCycleRate = 2,
        backgroundFocusX = 0.5f, // the woman with the pistol
    )
    val VCS = GtaGame(
        id = "vcs", title = "Vice City Stories", fullTitle = "Grand Theft Auto: Vice City Stories",
        serial = "SLUS-21590", crc = "4F32A11F", version = "v1.00",
        nameHints = listOf("vice city stories", "vicecitystories", "slus-21590", "slus_215.90", "gta vcs", "gtavcs"),
        companion = false, pda = true,
        // as Liberty City Stories (No Interlacing is in the online database only)
        recommendedPatches = listOf("Widescreen 16:9", "No Interlacing", "60 FPS"),
        recommendedEeCycleRate = 2,
        backgroundFocusX = 0.5f, // the woman against the pole
    )

    /** The games the launcher finds and runs, in release order. */
    val all = listOf(III, VC, SA, LCS, VCS)

    /** The game choice screen, left to right: the games, then the ones to come, greyed out. */
    val choice = all

    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: SA
}
