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
    /** The version, by the CRC of its program (the first of [GtaGames.versionsOf] in [GtaGames.all]; [inVersion] gives the others). */
    val crc: String,
    val version: String,
    /** Where the version was sold ("USA", "Europe"), shown before [version]. */
    val region: String = "USA",
    /** The game's other versions the launcher and the bridge know, besides the one above. */
    val otherVersions: List<DiscVersion> = emptyList(),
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
    /** Patches offered in the same window but unticked at first (the player ticks them if they want them). */
    val optionalPatches: List<String> = emptyList(),
    /** A warning under a patch's line in that window (French, English), by the patch's name. */
    val patchWarnings: Map<String, Pair<String, String>> = emptyMap(),
    /** The EE cycle rate "Recommended patches" also sets for this game alone (-3..3, 2 = 180%), or null. */
    val recommendedEeCycleRate: Int? = null,
    /**
     * Emulator settings "Recommended patches" also sets for this game alone, by their key in the app's settings
     * (ConfigStore's per-game overrides), measured on the AYN Thor.
     */
    val recommendedSettings: List<RecommendedSetting> = emptyList(),
    /** An optional line for the bridge's longer view distance (trees and objects drawn farther, SA only). */
    val viewDistance: Boolean = false,
    /** The PSP version's serials (European and US releases), for PPSSPP's game configs. */
    val pspSerials: List<String> = emptyList(),
    /** PPSSPP settings "Recommended settings" sets for the PSP version alone, measured on the AYN Thor. */
    val pspSettings: List<PspSetting> = emptyList(),
    /** Where the character is across the wallpaper (0 its left edge, 1 its right): the choice screen centres it in the panel. */
    val backgroundFocusX: Float = 0.5f,
    /** Shown on the choice screen, greyed out, for later: not looked for, not playable yet. */
    val upcoming: Boolean = false,
)

/** "USA v1.03": the version, as the launcher shows it. */
val GtaGame.label get() = "$region $version"

/**
 * Another release of a game on disc: its serial, the CRC of its program, and the patches the patch database has for
 * it under other names or not at all (null: the same as the game's).
 */
data class DiscVersion(
    val serial: String,
    val crc: String,
    val region: String,
    val version: String,
    val recommendedPatches: List<String>? = null,
    val optionalPatches: List<String>? = null,
)

/** [this] game in version [v] (the game itself for its first version): the serial, CRC and patches become [v]'s. */
fun GtaGame.inVersion(v: DiscVersion): GtaGame {
    val base = GtaGames.byId(id)
    if (v.crc.equals(base.crc, ignoreCase = true)) return base
    return base.copy(
        serial = v.serial, crc = v.crc, region = v.region, version = v.version,
        recommendedPatches = v.recommendedPatches ?: base.recommendedPatches,
        optionalPatches = v.optionalPatches ?: base.optionalPatches,
    )
}

/** One emulator setting for one game: its key in the app's settings, its value and its line in the window. */
data class RecommendedSetting(val key: String, val value: Any, val labelFr: String, val labelEn: String)

/** A PPSSPP setting "Recommended settings" sets for the PSP version of a game alone (its game config's [section] key). */
data class PspSetting(
    /** [section, key, value] put in the game config when ticked. */
    val values: List<Triple<String, String, String>>,
    val labelFr: String, val labelEn: String,
    /** [section, key, value] put instead when unticked (the other keys of [values] are taken out). */
    val off: List<Triple<String, String, String>> = emptyList(),
    /** Files the app carries, copied into the memory stick when ticked: (asset path, path in the memory stick). */
    val files: List<Pair<String, String>> = emptyList(),
) {
    constructor(section: String, key: String, value: String, labelFr: String, labelEn: String) :
        this(listOf(Triple(section, key, value)), labelFr, labelEn)
}

/** Measured on the Thor (LCS and VCS, in the city and driving): 30 fps held. 4x is the top screen's 1080p. */
private val PSP_4X = PspSetting("Graphics", "InternalResolution", "4", "Résolution 4x, le 1080p de l'écran (ce jeu seulement)", "4x resolution, the screen's 1080p (this game only)")

/**
 * Freakler's GTA Remastered plugin (github.com/Freakler/ppsspp-GTARemastered 1.0, from TheOfficialFloW's
 * RemasteredControls, GPL-3.0; its source in platforms/android/third_party): the camera on the right stick in the
 * Stories games. Copied into PSP/PLUGINS, shared by every game; off, this game's config turns plugins off.
 * The right stick as mapped on the Thor in PPSSPP (Z for X, Z rotation for Y).
 */
private const val REMASTERED = "ppsspp_plugins/gta_remastered_ppsspp/"
private val PSP_RIGHT_STICK_CAMERA = PspSetting(
    values = listOf(
        Triple("General", "EnablePlugins", "True"),
        Triple("ControlMapping", "RightAn.Up", "10-4028"),
        Triple("ControlMapping", "RightAn.Down", "10-4029"),
        Triple("ControlMapping", "RightAn.Left", "10-4023"),
        Triple("ControlMapping", "RightAn.Right", "10-4022"),
    ),
    labelFr = "Caméra au joystick droit (plugin GTA Remastered de Freakler)",
    labelEn = "Camera on the right stick (Freakler's GTA Remastered plugin)",
    off = listOf(Triple("General", "EnablePlugins", "False")),
    files = listOf(
        REMASTERED + "gta_remastered_ppsspp.prx" to "PLUGINS/gta_remastered_ppsspp/gta_remastered_ppsspp.prx",
        REMASTERED + "plugin.ini" to "PLUGINS/gta_remastered_ppsspp/plugin.ini",
    ),
)

/** Measured on the Thor (all five games, in busy streets), fps and the whole console's draw on battery. */
private val IOP_THREAD = RecommendedSetting("iopThread", true, "Thread IOP séparé (ce jeu seulement)", "Separate IOP thread (this game only)")
private val NO_GS_MULTITHREADING = RecommendedSetting("gsBackThreadMode", 0, "GS multi-threading désactivé (ce jeu seulement)", "GS multi-threading off (this game only)")
private val UPSCALE_2X = RecommendedSetting("upscaleFloat", 2.0, "Résolution 2x (ce jeu seulement)", "2x resolution (this game only)")

private val SIXTY_FPS_WARNING =
    "Plus fluide, mais demande beaucoup plus de ressources et fait chauffer l'appareil" to
        "Smoother, but needs far more resources and makes the device run hot"

object GtaGames {
    val III = GtaGame(
        id = "iii", title = "III", fullTitle = "Grand Theft Auto III",
        serial = "SLUS-20062", crc = "5E115FB6", version = "v1.40",
        nameHints = listOf("theft auto iii", "auto 3", "gta iii", "gta3", "gta 3", "slus-20062", "slus_200.62"),
        companion = false,
        pda = true,
        // Remove Blur is in the online database only (not the bundled patches.zip), which the install reads first
        recommendedPatches = listOf("Widescreen 16:9", "Remove Blackbars", "No-Interlacing", "Remove Blur"),
        // 60 fps offered unticked, as for the other games
        optionalPatches = listOf("60 FPS"),
        // the European versions run at 50 Hz: their patch is 50 FPS
        patchWarnings = mapOf("60 FPS" to SIXTY_FPS_WARNING, "50 FPS" to SIXTY_FPS_WARNING),
        // The bridge has these versions' addresses too (pcsx2/SACompanion.cpp, III_VERSIONS). The bundled patch
        // database has no No-Interlacing for them
        otherVersions = listOf(
            DiscVersion("SLES-50330", "021396FD", "Europe", "v1.40", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("50 FPS")),
            DiscVersion("SLES-50330", "581954FC", "Europe", "v1.60", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("50 FPS")),
        ),
        // Measured on the Thor, on battery, in a Portland street at night (60 FPS patch): EE +2 alone (as it was, 3x)
        // 53 fps at 6.5 W. The IOP thread with EE +2 brings it to 59 fps (99 % speed) for ~6.6 W at 2x; either alone
        // stays at 39-55 fps, EE +1 at 51, +3 the same as +2 for +0.4 W. GS multi-threading reaches 60 for +0.4 W
        // and 69 °C; 3x instead of 2x +0.5 W
        recommendedEeCycleRate = 2,
        recommendedSettings = listOf(IOP_THREAD, NO_GS_MULTITHREADING, UPSCALE_2X),
        backgroundFocusX = 0.55f, // Catalina
    )
    val SA = GtaGame(
        id = "sa", title = "San Andreas", fullTitle = "Grand Theft Auto: San Andreas",
        serial = "SLUS-20946", crc = "399A49CA", version = "v1.03",
        // measured on the Thor (60 FPS patch): trees and objects x1.5 cost nothing seen in the Hydra, but stutter on the
        // jetpack and on foot as the city streams: the bridge applies them in planes and helicopters only
        viewDistance = true,
        nameHints = listOf("san andreas", "sanandreas", "slus-20946", "slus_209.46", "gta sa", "gtasa"),
        companion = true,
        recommendedPatches = listOf("Widescreen 16:9", "Silentpatch Lite Fixes", "Outlines on Text Subtitles"),
        // 60 fps offered unticked, as for the Stories games
        optionalPatches = listOf("60 FPS"),
        // the European versions run at 50 Hz: their patch is 50 FPS
        patchWarnings = mapOf("60 FPS" to SIXTY_FPS_WARNING, "50 FPS" to SIXTY_FPS_WARNING),
        // The bridge has these versions' addresses too (pcsx2/SACompanion.cpp, VERSIONS). The patch database has no
        // Silentpatch nor subtitle outlines for the European ones, nor outlines for v3.00
        otherVersions = listOf(
            DiscVersion("SLES-52541", "A1B3F232", "Europe", "v1.03", listOf("Widescreen 16:9"), listOf("50 FPS")),
            DiscVersion("SLES-52541", "B440A8FE", "Europe", "v2.01", listOf("Widescreen 16:9"), listOf("50 FPS")),
            DiscVersion("SLUS-20946", "2C6BE434", "USA", "v3.00", listOf("Widescreen 16:9", "Silentpatch Lite Fixes"), listOf("60 FPS")),
        ),
        // Measured on the Thor, on battery, downtown Los Santos at night with traffic and police (60 FPS patch): as it
        // was (3x, no IOP thread, no overclock) 43 fps at 5.5 W. The IOP thread and EE +2 together bring it to 58 fps
        // (98 % speed) for 5.6-5.8 W, at 2x (3x: -1.5 fps, +0.8 W). Either alone stays at 48-53 fps; EE +1 or +3 does
        // worse than +2; GS multi-threading adds nothing measurable for +0.3 to 0.7 W
        recommendedEeCycleRate = 2,
        recommendedSettings = listOf(IOP_THREAD, NO_GS_MULTITHREADING, UPSCALE_2X),
        backgroundFocusX = 0.6f, // the girl in sunglasses
    )
    val VC = GtaGame(
        id = "vc", title = "Vice City", fullTitle = "Grand Theft Auto: Vice City",
        serial = "SLUS-20552", crc = "20B19E49", version = "v1.40",
        nameHints = listOf("vice city", "vicecity", "slus-20552", "slus_205.52", "gta vc", "gtavc"),
        companion = false,
        pda = true,
        recommendedPatches = listOf("Widescreen 16:9", "Remove Blackbars"),
        // 60 fps offered unticked, as for San Andreas and the Stories games
        optionalPatches = listOf("60 FPS"),
        // the European versions run at 50 Hz: their patch is 50 FPS
        patchWarnings = mapOf("60 FPS" to SIXTY_FPS_WARNING, "50 FPS" to SIXTY_FPS_WARNING),
        // The bridge has these versions' addresses too (pcsx2/SACompanion.cpp, VC_VERSIONS). USA v4.00 is v3.00's
        // program on a newer disc (same CRC), so the two share a line
        otherVersions = listOf(
            DiscVersion("SLUS-20552", "9E312BAF", "USA", "v2.01", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("60 FPS")),
            DiscVersion("SLUS-20552", "248E6126", "USA", "v3.00 / v4.00", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("60 FPS")),
            DiscVersion("SLES-51061", "C498A04F", "Europe", "v1.50", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("50 FPS")),
            DiscVersion("SLES-51061", "CFCB0D20", "Europe", "v2.03", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("50 FPS")),
            DiscVersion("SLES-51061", "26954C46", "Europe", "v3.00", listOf("Widescreen 16:9", "Remove Blackbars"), listOf("50 FPS")),
        ),
        // Measured on the Thor, on battery, on a busy avenue at sunset (60 FPS patch): EE +2 alone (as it was, 3x)
        // 54 fps at 6.3 W, 2x the same for ~1 W less. The IOP thread with EE +2 brings it to 59 fps (99 % speed) for
        // ~0.6 W more; either alone stays at 36-55 fps, EE +1 at 48, +3 at 57.5. GS multi-threading adds nothing and
        // runs hotter; 3x instead of 2x +0.7 W for the same frame rate
        recommendedEeCycleRate = 2,
        recommendedSettings = listOf(IOP_THREAD, NO_GS_MULTITHREADING, UPSCALE_2X),
        backgroundFocusX = 0.27f, // the girl with the glass
    )

    val LCS = GtaGame(
        id = "lcs", title = "Liberty City Stories", fullTitle = "Grand Theft Auto: Liberty City Stories",
        serial = "SLUS-21423", crc = "7EA439F5", version = "v1.01",
        nameHints = listOf("liberty city stories", "libertycitystories", "slus-21423", "slus_214.23", "gta lcs", "gtalcs"),
        companion = false, pda = true,
        // No Interlacing is in the online database only, which the install reads first
        recommendedPatches = listOf("Widescreen 16:9", "No Interlacing"),
        // 60 fps doubles the console's draw (busy street: 4.9 W at 30, 9.4 W at 60) and heats it up to 85-93 °C
        optionalPatches = listOf("60 FPS"),
        // the European version runs at 50 Hz: its patch is 50 FPS
        patchWarnings = mapOf("60 FPS" to SIXTY_FPS_WARNING, "50 FPS" to SIXTY_FPS_WARNING),
        // The bridge has its addresses too (pcsx2/SACompanion.cpp, LCS_VERSIONS); No Interlacing may not exist for it
        otherVersions = listOf(DiscVersion("SLES-54135", "D693D4CF", "Europe", "v1.01", listOf("Widescreen 16:9"), listOf("50 FPS"))),
        // On the Thor, in a busy street, at 60 as at 30: the IOP thread is what holds the frame rate (60: 52 -> 59
        // fps for +1.5 W; 30: 90 -> 97 % speed for +0.3 W); the GS back thread on top only +1 fps for +0.7 W, and
        // 3x instead of 2x +0.5 to 0.8 W. No EE overclock: it costs about 4 fps
        recommendedSettings = listOf(IOP_THREAD, NO_GS_MULTITHREADING, UPSCALE_2X),
        pspSerials = listOf("ULES00151", "ULUS10041"),
        pspSettings = listOf(PSP_4X, PSP_RIGHT_STICK_CAMERA),
        backgroundFocusX = 0.5f, // the woman with the pistol
    )
    val VCS = GtaGame(
        id = "vcs", title = "Vice City Stories", fullTitle = "Grand Theft Auto: Vice City Stories",
        serial = "SLUS-21590", crc = "4F32A11F", version = "v1.00",
        nameHints = listOf("vice city stories", "vicecitystories", "slus-21590", "slus_215.90", "gta vcs", "gtavcs"),
        companion = false, pda = true,
        // as Liberty City Stories (No Interlacing is in the online database only). Measured downtown on the Thor, on
        // battery: the game itself only draws ~40 fps with the 60 FPS patch (the emulator at full speed), EE +2 brings
        // it to a steady 60 (7.1 W, 70 °C; +1: 52 fps, +3: no better); at 30 fps EE +2 costs nothing (4.4 W, 53 °C).
        // The IOP thread steadies the speed (97 -> 100 %), 2x instead of 3x saves 0.7 to 1.8 W, the GS back thread
        // only costs more. 60 FPS is offered, unticked, as for Liberty City Stories
        recommendedPatches = listOf("Widescreen 16:9", "No Interlacing"),
        optionalPatches = listOf("60 FPS"),
        // the European version runs at 50 Hz: its patch is 50 FPS
        patchWarnings = mapOf("60 FPS" to SIXTY_FPS_WARNING, "50 FPS" to SIXTY_FPS_WARNING),
        // The bridge has its addresses too (pcsx2/SACompanion.cpp, VCS_VERSIONS); No Interlacing may not exist for it
        otherVersions = listOf(DiscVersion("SLES-54622", "B3AD1EA4", "Europe", "v1.00", listOf("Widescreen 16:9"), listOf("50 FPS"))),
        recommendedEeCycleRate = 2,
        recommendedSettings = listOf(IOP_THREAD, NO_GS_MULTITHREADING, UPSCALE_2X),
        pspSerials = listOf("ULES00502", "ULUS10160"),
        pspSettings = listOf(PSP_4X, PSP_RIGHT_STICK_CAMERA),
        backgroundFocusX = 0.5f, // the woman against the pole
    )

    /** The games the launcher finds and runs, in release order. */
    val all = listOf(III, VC, SA, LCS, VCS)

    /** The game choice screen, left to right: the games, then the ones to come, greyed out. */
    val choice = all

    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: SA

    /** Every version of [g] the app knows, its first one first. */
    fun versionsOf(g: GtaGame): List<DiscVersion> = byId(g.id).let { b ->
        listOf(DiscVersion(b.serial, b.crc, b.region, b.version)) + b.otherVersions
    }

    /** Which version of [g] the disc with this [serial] and [crc] is, or null. */
    fun versionOf(g: GtaGame, serial: String?, crc: String?): DiscVersion? =
        versionsOf(g).firstOrNull { it.serial == serial && it.crc.equals(crc, ignoreCase = true) }
}
