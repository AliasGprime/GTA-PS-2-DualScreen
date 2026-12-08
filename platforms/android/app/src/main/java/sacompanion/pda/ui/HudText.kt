package sacompanion.pda.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Text with a black outline, like the in-game HUD.
 * The outline and the letters are drawn from ONE text layout, so they always line up exactly.
 *
 * Give [capHeight] to size the text by the height of its capital letters (the same look in every font);
 * the box is then exactly that tall (plus the outline), so centring it in a button centres the letters.
 * Without it the text is sized by [size] and the box is the normal line height.
 * With [maxWidth] the text shrinks to fit when it would be wider than that.
 */
@Composable
fun HudText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    outline: Dp = 3.dp,
    gothic: Boolean = false,
    futura: Boolean = false,
    menu: Boolean = false,
    urw: Boolean = false,
    capHeight: Dp? = null,
    maxWidth: Dp? = null,
) {
    val fonts = LocalPdaFonts.current
    val family: FontFamily = if (urw) fonts.urw else if (gothic) fonts.gothic else if (futura) fonts.futura else if (menu) fonts.menu else fonts.display
    val weight: FontWeight = if (urw) fonts.urwWeight else if (gothic) fonts.gothicWeight else if (futura) fonts.futuraWeight else if (menu) fonts.menuWeight else fonts.displayWeight
    val cap: Float = if (urw) fonts.urwCap else if (gothic) fonts.gothicCap else if (futura) fonts.futuraCap else if (menu) fonts.menuCap else fonts.displayCap
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val outlinePx = with(density) { outline.toPx() }
    val capPx = capHeight?.let { with(density) { it.toPx() } }
    val maxPx = maxWidth?.let { with(density) { it.toPx() } }

    val measured = remember(text, size, family, weight, cap, capPx, maxPx, density) {
        fun measure(fontPx: Float) = measurer.measure(
            text = text,
            style = TextStyle(fontFamily = family, fontWeight = weight, fontSize = with(density) { fontPx.toSp() }),
            maxLines = 1,
            softWrap = false,
        )
        var fontPx = if (capPx != null) capPx / cap else with(density) { size.toPx() }
        var result = measure(fontPx)
        if (maxPx != null && result.size.width > maxPx) {
            fontPx *= maxPx / result.size.width
            result = measure(fontPx)
        }
        HudMeasure(result, fontPx)
    }
    val layout = measured.layout
    // the letter height actually used (smaller than asked for when the text had to shrink)
    val usedCapPx = if (capPx != null) measured.fontPx * cap else null

    val widthPx = layout.size.width + outlinePx * 2f
    val heightPx = (usedCapPx ?: layout.size.height.toFloat()) + outlinePx * 2f
    // with capHeight, slide the text up so the top of the capital letters sits at the top of the box
    val topPx = if (usedCapPx != null) outlinePx - (layout.firstBaseline - usedCapPx) else outlinePx

    Canvas(modifier.requiredSize(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })) {
        val at = Offset(outlinePx, topPx)
        drawText(layout, color = Color.Black, topLeft = at, drawStyle = Stroke(width = outlinePx * 2f, join = StrokeJoin.Round))
        drawText(layout, color = color, topLeft = at, drawStyle = Fill)
    }
}

private class HudMeasure(val layout: TextLayoutResult, val fontPx: Float)
