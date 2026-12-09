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
    val isViceCity: Boolean get() = SaLauncher.game.value == GtaGames.VC
    val isGta3: Boolean get() = SaLauncher.game.value == GtaGames.III
    /** Vice City or GTA III: the map, icons and names come from the player's disc, not from the app. */
    val fromDisc: Boolean get() = isViceCity || isGta3
    /** The disc art folder of the current game (Vice City's or GTA III's). */
    private val disc: String get() = if (isGta3) GameDiscs.GTA3 else GameDiscs.VICE_CITY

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
    fun viceCityImage(name: String): ImageBitmap? = images.getOrPut("$disc/$name") {
        val f = appContext?.let { GameArt.file(it, disc, name) }
        java.util.Optional.ofNullable(f?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() })
    }.orElse(null)

    /** The map icons of Vice City or GTA III by icon number, decoded from the extracted files. */
    fun viceCityIcons(context: Context): Map<Int, ImageBitmap> {
        val out = HashMap<Int, ImageBitmap>()
        val game = disc
        for ((sprite, name) in if (isGta3) III_ICONS else VC_ICONS) {
            val f = GameArt.file(context, game, "icons/$name.png") ?: continue
            BitmapFactory.decodeFile(f.absolutePath)?.let { out[sprite] = it.asImageBitmap() }
        }
        return out
    }
}
