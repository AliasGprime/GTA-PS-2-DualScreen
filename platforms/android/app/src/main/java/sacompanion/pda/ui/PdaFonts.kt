package sacompanion.pda.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * The HUD fonts. They are loaded from the app's assets folder so you can drop your own files in:
 *   app/src/main/assets/fonts/pricedown.ttf    Pricedown BL: money, ammo, clock, everything not listed below
 *   app/src/main/assets/fonts/blackletter.ttf  Beckett Regular: the "Stats" and "Map" labels
 *   app/src/main/assets/fonts/futura.ttf       Futura LT Bold: LIVE, SET and the day
 *   app/src/main/assets/fonts/bank.ttf         Bank Gothic: the settings options and the map legend
 *   app/src/main/assets/fonts/urw.otf          URW Gothic Demi: the Classic theme's Stats and Settings screens
 *   app/src/main/assets/fonts/savoyard.ttf     Savoyard: the "Panoramic" title of the Classic pause screen
 * (.otf works too). A missing file is not an error: the app falls back to a heavy system font.
 *
 * The *Cap values are the height of a capital letter as a fraction of the font size. HudText uses them
 * to size text by its real letter height, so every font ends up the same visual size.
 */
class PdaFontSet(
    val display: FontFamily,
    val displayWeight: FontWeight,
    val displayCap: Float,
    val gothic: FontFamily,
    val gothicWeight: FontWeight,
    val gothicCap: Float,
    val futura: FontFamily,
    val futuraWeight: FontWeight,
    val futuraCap: Float,
    val menu: FontFamily,
    val menuWeight: FontWeight,
    val menuCap: Float,
    val urw: FontFamily,
    val urwWeight: FontWeight,
    val urwCap: Float,
    val savoyard: FontFamily = FontFamily.SansSerif,
    val savoyardWeight: FontWeight = FontWeight.Normal,
    val savoyardCap: Float = 0.72f,
)

val LocalPdaFonts = staticCompositionLocalOf {
    PdaFontSet(
        FontFamily.Default, FontWeight.Black, 0.72f,
        FontFamily.Serif, FontWeight.Bold, 0.70f,
        FontFamily.SansSerif, FontWeight.Bold, 0.72f,
        FontFamily.SansSerif, FontWeight.Bold, 0.72f,
        FontFamily.SansSerif, FontWeight.Bold, 0.72f,
    )
}

@Composable
fun rememberPdaFonts(): PdaFontSet {
    val context = LocalContext.current
    return remember(context) {
        val display = loadAssetFont(context, "fonts/pricedown")
        val gothic = loadAssetFont(context, "fonts/blackletter")
        val futura = loadAssetFont(context, "fonts/futura")
        // Bank Gothic (fonts/bank.ttf) is the menu font: settings options and the map legend
        val menu = loadAssetFont(context, "fonts/bank") ?: loadAssetFont(context, "fonts/menu")
        val urw = loadAssetFont(context, "fonts/urw")
        val savoyard = loadAssetFont(context, "fonts/savoyard")
        PdaFontSet(
            display = display?.family ?: FontFamily.Default,
            displayWeight = if (display != null) FontWeight.Normal else FontWeight.Black,
            displayCap = display?.cap ?: capRatio(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)),
            gothic = gothic?.family ?: FontFamily.Serif,
            gothicWeight = if (gothic != null) FontWeight.Normal else FontWeight.Bold,
            gothicCap = gothic?.cap ?: capRatio(Typeface.create(Typeface.SERIF, Typeface.BOLD)),
            futura = futura?.family ?: FontFamily.SansSerif,
            futuraWeight = if (futura != null) FontWeight.Normal else FontWeight.Bold,
            futuraCap = futura?.cap ?: capRatio(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            // the game's wide menu font if supplied, else the same font as Futura
            menu = menu?.family ?: futura?.family ?: FontFamily.SansSerif,
            menuWeight = if (menu != null || futura != null) FontWeight.Normal else FontWeight.Bold,
            menuCap = menu?.cap ?: futura?.cap ?: capRatio(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            // URW Gothic Demi for the Classic menus, else the Futura font
            urw = urw?.family ?: futura?.family ?: FontFamily.SansSerif,
            urwWeight = if (urw != null || futura != null) FontWeight.Normal else FontWeight.Bold,
            urwCap = urw?.cap ?: futura?.cap ?: capRatio(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            // Savoyard for the Classic pause title, else the URW / Futura font
            savoyard = savoyard?.family ?: urw?.family ?: futura?.family ?: FontFamily.SansSerif,
            savoyardWeight = if (savoyard != null || urw != null || futura != null) FontWeight.Normal else FontWeight.Bold,
            savoyardCap = savoyard?.cap ?: urw?.cap ?: futura?.cap ?: capRatio(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
        )
    }
}

private class LoadedFont(val family: FontFamily, val cap: Float)

private fun loadAssetFont(context: Context, base: String): LoadedFont? {
    for (ext in listOf("ttf", "otf")) {
        try {
            val typeface = Typeface.createFromAsset(context.assets, "$base.$ext")
            return LoadedFont(FontFamily(typeface), capRatio(typeface))
        } catch (e: Exception) {
            // not there: try the next one
        }
    }
    return null
}

/** Height of a capital "H" as a fraction of the font size, measured on the real glyph. */
private fun capRatio(typeface: Typeface): Float {
    val paint = Paint().apply {
        this.typeface = typeface
        textSize = 1000f
    }
    val bounds = Rect()
    paint.getTextBounds("H", 0, 1, bounds)
    val ratio = bounds.height() / 1000f
    return if (ratio in 0.3f..1.2f) ratio else 0.72f
}
