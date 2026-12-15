package sacompanion.pda

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.armsx2.ui.sa.GtaGames
import com.armsx2.ui.sa.SaLauncher
import sacompanion.pda.art.GameArt
import sacompanion.pda.art.GameDiscs
import sacompanion.pda.ui.map.MapBackground

/**
 * Which game the PDA shows: the launcher's (same process). San Andreas uses the pictures bundled
 * with the app; the map and icons of Vice City and GTA III are the ones taken from the player's disc ([GameArt]).
 */
object PdaGame {
    // by id: the launcher's game carries the chosen version (Europe v1.50...), which a whole comparison would tell apart
    val isViceCity: Boolean get() = SaLauncher.game.value.id == GtaGames.VC.id
    val isGta3: Boolean get() = SaLauncher.game.value.id == GtaGames.III.id
    val isLcs: Boolean get() = SaLauncher.game.value.id == GtaGames.LCS.id
    val isVcs: Boolean get() = SaLauncher.game.value.id == GtaGames.VCS.id
    /** Vice City, GTA III, Liberty City Stories or Vice City Stories: the map, icons and names come from the player's disc, not from the app. */
    val fromDisc: Boolean get() = isViceCity || isGta3 || isLcs || isVcs
    /** The disc art folder of the current game. */
    private val disc: String get() = if (isGta3) GameDiscs.GTA3 else if (isLcs) GameDiscs.LCS else if (isVcs) GameDiscs.VCS else GameDiscs.VICE_CITY

    /** The square of the world the map picture covers. */
    val worldMin: Float get() = if (fromDisc) -2000f else -3000f
    val worldMax: Float get() = if (fromDisc) 2000f else 3000f

    fun mapBackground(context: Context): MapBackground =
        if (fromDisc) GameArt.file(context, disc, "map.png")
            ?.let { MapBackground.FileImage(it.absolutePath) } ?: MapBackground.Placeholder
        else MapBackground.Asset("sa_map.png")

    /** Vice City's radar icon numbers and the HUD.TXD picture each one is. */
    private val VC_ICONS = mapOf(
        3 to "radar_north", 4 to "radar_avery", 5 to "radar_biker", 6 to "radar_cortez", 7 to "radar_diaz",
        8 to "radar_kent", 9 to "radar_lawyer", 10 to "radar_phil", 11 to "bikers", 12 to "boatyard", 13 to "club",
        14 to "cubans", 15 to "filmstudio", 16 to "gun", 17 to "haitians", 18 to "hardware", 19 to "radar_save",
        20 to "radar_strip", 21 to "icecream", 22 to "kcabs", 23 to "lovefist", 24 to "printworks", 25 to "property",
        26 to "sunyard", 27 to "spray", 28 to "tshirt", 29 to "tommy", 30 to "phone", 31 to "rwildstyle",
        32 to "rflash", 33 to "rkchat", 34 to "rfever", 35 to "rvrock", 36 to "rvcpr", 37 to "respantoso",
        38 to "remotion", 39 to "rwave",
    )

    /** GTA III's radar icon numbers (CRadar's sprites, in the order the game loads them) and their HUD.TXD picture. */
    private val III_ICONS = mapOf(
        1 to "radar_asuka", 2 to "radar_bomb", 3 to "radar_cat", 4 to "radar_centre", 5 to "radar_copcar",
        6 to "radar_don", 7 to "radar_eight", 8 to "radar_el", 9 to "radar_ice", 10 to "radar_joey",
        11 to "radar_kenji", 12 to "radar_liz", 13 to "radar_luigi", 14 to "radar_north", 15 to "radar_ray",
        16 to "radar_sal", 17 to "radar_save", 18 to "radar_spray", 19 to "radar_tony", 20 to "radar_weapon",
    )

    /**
     * Liberty City Stories' radar icon numbers (CRadar's sprites: the order the game loads them in, 0x115548, plus one)
     * and their texture in GAME.DTZ. Vice City's leftovers (bikers, boatyard…) are not on the disc and are left out.
     */
    private val LCS_ICONS = mapOf(
        1 to "radar_centre", 3 to "radar_north", 16 to "gun", 19 to "radar_save", 25 to "property", 27 to "spray",
        30 to "phone", 31 to "radar_8ball", 32 to "radar_burner", 33 to "radar_cipriani", 34 to "radar_donald",
        35 to "radar_joseph", 36 to "radar_leone", 37 to "radar_maria", 38 to "radar_mcray", 39 to "radar_toshiko",
        40 to "radar_vincenzo", 41 to "radar_bomb", 42 to "radar_cshop", 43 to "radar_propertyr", 44 to "radar_flag",
        45 to "radar_powerup", 46 to "mp_base", 47 to "mp_checkpoint", 48 to "mp_player", 49 to "mp_objective",
        50 to "mp_car", 51 to "mp_tank", 52 to "mp_carlockup", 53 to "mp_targetplayer",
    )

    /**
     * Vice City Stories' radar icon numbers (the order CRadar loads its sprites in, 0x110A90, plus one: the table the
     * blips are drawn from, 0x119E00, starts with none) and their texture in GAME.DAT. The arrows are left out.
     */
    private val VCS_ICONS = mapOf(
        1 to "radar_centre", 3 to "radar_north", 4 to "gun", 5 to "hardware", 6 to "radar_save", 7 to "property",
        8 to "spray", 9 to "phone", 10 to "radar_bomb", 11 to "radar_cshop", 12 to "radar_powerup", 13 to "mp_base",
        14 to "mp_checkpoint", 15 to "mp_player", 16 to "mp_objective", 17 to "mp_car", 18 to "mp_tank",
        19 to "mp_carlockup", 20 to "mp_targetplayer", 29 to "radar_empire", 30 to "radar_empire_dam",
        31 to "radar_empire_con", 32 to "emipreattack01", 33 to "emipreattack02", 34 to "emipreattack03",
        35 to "radar_bryan", 36 to "radar_gonz", 37 to "radar_lance", 38 to "radar_louise", 39 to "radar_marty",
        40 to "radar_phil", 41 to "radar_reni", 42 to "radar_diaz", 43 to "radar_jerry", 44 to "radar_mendez",
        45 to "radar_umberto", 46 to "radar_plane", 47 to "radar_gunshop", 48 to "radar_usj", 49 to "radar_rampage",
        50 to "radar_balloon", 51 to "radar_bcase", 52 to "radar_mpbomb", 53 to "radar_boat", 54 to "radar_heli",
    )

    private var appContext: Context? = null

    fun init(context: Context) { appContext = context.applicationContext }

    private class Area(val name: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
        val size get() = (x2 - x1) * (y2 - y1)
    }

    private val areasByDisc = java.util.concurrent.ConcurrentHashMap<String, List<Area>>()

    /** The district at (x, y) in Vice City or GTA III, from zones.txt taken from the disc ("" if none or not extracted yet). */
    fun viceCityZone(x: Float, y: Float): String {
        val game = disc
        val areas = areasByDisc[game] ?: run {
            val f = appContext?.let { GameArt.file(it, game, "zones.txt") } ?: return ""
            f.readLines().mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 5) null
                else Area(p[0], p[1].toFloatOrNull() ?: return@mapNotNull null, p[2].toFloatOrNull() ?: return@mapNotNull null,
                    p[3].toFloatOrNull() ?: return@mapNotNull null, p[4].toFloatOrNull() ?: return@mapNotNull null)
            }.also { areasByDisc[game] = it }
        }
        return areas.filter { x >= it.x1 && x <= it.x2 && y >= it.y1 && y <= it.y2 }.minByOrNull { it.size }?.name ?: ""
    }

    private val images = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<ImageBitmap>>()

    /** A picture taken from the disc of Vice City or GTA III ("weapons/17.png", "radio/3.png"), decoded once; null if missing. */
    private var vcsLogosTried = 0L
    @Volatile private var vcsLogosReady = false

    fun viceCityImage(name: String): ImageBitmap? {
        // Vice City Stories' station logos arrive later, from the game's memory: look again every few seconds until then
        if (isVcs && name.startsWith("radio/") && !vcsLogosReady) {
            val now = System.currentTimeMillis()
            if (now - vcsLogosTried < 3000) return null
            vcsLogosTried = now
            val ctx = appContext ?: return null
            if (!runCatching { GameArt.importVcsRadioLogos(ctx) }.getOrDefault(false)) return null
            vcsLogosReady = true
            images.keys.removeAll { it.startsWith("${GameDiscs.VCS}/radio/") }
        }
        return cachedImage(name)
    }

    private fun cachedImage(name: String): ImageBitmap? = images.getOrPut("$disc/$name") {
        val f = appContext?.let { GameArt.file(it, disc, name) }
        java.util.Optional.ofNullable(f?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() })
    }.orElse(null)

    /** The map icons of Vice City or GTA III by icon number, decoded from the extracted files. */
    fun viceCityIcons(context: Context): Map<Int, ImageBitmap> {
        val out = HashMap<Int, ImageBitmap>()
        val game = disc
        for ((sprite, name) in if (isGta3) III_ICONS else if (isLcs) LCS_ICONS else if (isVcs) VCS_ICONS else VC_ICONS) {
            val f = GameArt.file(context, game, "icons/$name.png") ?: continue
            BitmapFactory.decodeFile(f.absolutePath)?.let { out[sprite] = it.asImageBitmap() }
        }
        return out
    }
}
