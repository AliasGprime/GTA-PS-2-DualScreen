package sacompanion.pda.ui

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * A vertical gradient without visible bands.
 *
 * A normal gradient between two dark greys only has a few steps (say 64 -> 52), so it shows as wide horizontal
 * stripes. This one is drawn into a small picture with ordered (Bayer) dithering: neighbouring pixels alternate
 * between two shades, which the eye blends into a smooth fade. The picture is rebuilt only when the size or the
 * colours change.
 *
 * [stops] are (position 0..1, colour) pairs in increasing order, like Brush.verticalGradient.
 */
fun Modifier.ditheredGradient(vararg stops: Pair<Float, Color>): Modifier = drawWithCache {
    val w = size.width.toInt().coerceAtLeast(1)
    val h = size.height.toInt().coerceAtLeast(1)
    val bitmap = buildDitheredGradient(w, h, stops)
    val image = bitmap.asImageBitmap()
    onDrawBehind {
        drawImage(image, dstOffset = IntOffset.Zero, dstSize = IntSize(w, h), filterQuality = FilterQuality.None)
    }
}

private val Bayer8 = intArrayOf(
    0, 32, 8, 40, 2, 34, 10, 42,
    48, 16, 56, 24, 50, 18, 58, 26,
    12, 44, 4, 36, 14, 46, 6, 38,
    60, 28, 52, 20, 62, 30, 54, 22,
    3, 35, 11, 43, 1, 33, 9, 41,
    51, 19, 59, 27, 49, 17, 57, 25,
    15, 47, 7, 39, 13, 45, 5, 37,
    63, 31, 55, 23, 61, 29, 53, 21,
)

private fun buildDitheredGradient(w: Int, h: Int, stops: Array<out Pair<Float, Color>>): Bitmap {
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val t = if (h > 1) y / (h - 1f) else 0f
        // colour of this row as floats (0..255)
        var i = 0
        while (i < stops.size - 1 && t > stops[i + 1].first) i++
        val a = stops[i]
        val b = stops[minOf(i + 1, stops.size - 1)]
        val span = (b.first - a.first)
        val f = if (span <= 0f) 0f else ((t - a.first) / span).coerceIn(0f, 1f)
        val r = (a.second.red + (b.second.red - a.second.red) * f) * 255f
        val g = (a.second.green + (b.second.green - a.second.green) * f) * 255f
        val bl = (a.second.blue + (b.second.blue - a.second.blue) * f) * 255f
        val row = (y and 7) * 8
        for (x in 0 until w) {
            val d = (Bayer8[row + (x and 7)] + 0.5f) / 64f
            val ri = (r + d).toInt().coerceIn(0, 255)
            val gi = (g + d).toInt().coerceIn(0, 255)
            val bi = (bl + d).toInt().coerceIn(0, 255)
            pixels[y * w + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}
