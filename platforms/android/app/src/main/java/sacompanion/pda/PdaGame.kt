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
 * with the app; Vice City's map and icons are the ones taken from the player's disc ([GameArt]).
 */
object PdaGame {
    val isViceCity: Boolean get() = SaLauncher.game.value == GtaGames.VC

    /** The square of the world the map picture covers. */
    val worldMin: Float get() = if (isViceCity) -2000f else -3000f
    val worldMax: Float get() = if (isViceCity) 2000f else 3000f

    fun mapBackground(context: Context): MapBackground =
        if (isViceCity) GameArt.file(context, GameDiscs.VICE_CITY, "map.png")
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

    private var appContext: Context? = null

    fun init(context: Context) { appContext = context.applicationContext }

    private class Area(val name: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
        val size get() = (x2 - x1) * (y2 - y1)
    }

    @Volatile private var vcAreas: List<Area>? = null

    /** Vice City's district at (x, y), from zones.txt taken from the disc ("" if none or not extracted yet). */
    fun viceCityZone(x: Float, y: Float): String {
        val areas = vcAreas ?: run {
            val f = appContext?.let { GameArt.file(it, GameDiscs.VICE_CITY, "zones.txt") } ?: return ""
            f.readLines().mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 5) null
                else Area(p[0], p[1].toFloatOrNull() ?: return@mapNotNull null, p[2].toFloatOrNull() ?: return@mapNotNull null,
                    p[3].toFloatOrNull() ?: return@mapNotNull null, p[4].toFloatOrNull() ?: return@mapNotNull null)
            }.also { vcAreas = it }
        }
        return areas.filter { x >= it.x1 && x <= it.x2 && y >= it.y1 && y <= it.y2 }.minByOrNull { it.size }?.name ?: ""
    }

    private val images = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<ImageBitmap>>()

    /** A picture taken from Vice City's disc ("weapons/17.png", "radio/3.png"), decoded once; null if missing. */
    fun viceCityImage(name: String): ImageBitmap? = images.getOrPut(name) {
        val f = appContext?.let { GameArt.file(it, GameDiscs.VICE_CITY, name) }
        java.util.Optional.ofNullable(f?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() })
    }.orElse(null)

    /** Vice City's map icons by icon number, decoded from the extracted files. */
    fun viceCityIcons(context: Context): Map<Int, ImageBitmap> {
        val out = HashMap<Int, ImageBitmap>()
        for ((sprite, name) in VC_ICONS) {
            val f = GameArt.file(context, GameDiscs.VICE_CITY, "icons/$name.png") ?: continue
            BitmapFactory.decodeFile(f.absolutePath)?.let { out[sprite] = it.asImageBitmap() }
        }
        return out
    }
}
