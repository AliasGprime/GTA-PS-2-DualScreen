package sacompanion.pda.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val StarGold = Color(0xFFFFD60A)
private val StarOff = Color(0xFF3A3A3C)
private val ClassicStarOff = Color(0xFF464D5A)

/** Six wanted stars: gold with a black outline when lit, dark when not. */
@Composable
fun WantedStars(level: Int, modifier: Modifier = Modifier) {
    // empty stars: dark grey, or a dark greyish blue in Classic
    val off = if (LocalClassicTheme.current) ClassicStarOff else StarOff
    Canvas(modifier) {
        val count = 6
        val cell = size.width / count
        val r = min(cell, size.height) / 2f * 0.9f
        repeat(count) { i ->
            val path = starPath(Offset(cell * (i + 0.5f), size.height / 2f), r, r * 0.42f)
            drawPath(path, Color.Black, style = Stroke(width = r * 0.34f, join = StrokeJoin.Round))
            drawPath(path, if (i < level) StarGold else off)
        }
    }
}

private fun starPath(center: Offset, outer: Float, inner: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = -PI / 2 + i * PI / 5
        val x = center.x + (radius * cos(angle)).toFloat()
        val y = center.y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Three rising bars: the Stats button. */
@Composable
fun StatsIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val gap = size.width * 0.07f
        val barW = (size.width - 2 * gap) / 3f
        val heights = listOf(0.38f, 0.68f, 1f)
        heights.forEachIndexed { i, h ->
            val barH = size.height * h
            drawRoundRect(
                Color.White,
                topLeft = Offset(i * (barW + gap), size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(size.width * 0.03f),
            )
        }
    }
}

/** A folded paper map, outlined: the Map button. */
@Composable
fun MapFoldIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.06f
        val l = pad
        val r = w - pad
        val t = pad
        val b = h - pad
        val x1 = l + (r - l) / 3f
        val x2 = l + 2 * (r - l) / 3f
        val dip = (b - t) * 0.16f
        val outline = Path().apply {
            moveTo(l, t + dip)
            lineTo(x1, t)
            lineTo(x2, t + dip)
            lineTo(r, t)
            lineTo(r, b - dip)
            lineTo(x2, b)
            lineTo(x1, b - dip)
            lineTo(l, b)
            close()
        }
        val stroke = w * 0.075f
        drawPath(outline, Color.White, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawLine(Color.White, Offset(x1, t), Offset(x1, b - dip), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x2, t + dip), Offset(x2, b), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private val ButtonRedTop = Color(0xFFE23A2B)
private val ButtonRedBottom = Color(0xFFA81B12)

/** Round red button with a white arrow, for the radio. [left] points the arrow to the left. */
@Composable
fun RadioArrowIcon(left: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val d = min(size.width, size.height)
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color.Black, radius = d / 2f, center = c)
        drawCircle(Brush.verticalGradient(listOf(ButtonRedTop, ButtonRedBottom)), radius = d / 2f * 0.88f, center = c)
        val dir = if (left) -1f else 1f
        val chevron = Path().apply {
            moveTo(c.x - dir * d * 0.09f, c.y - d * 0.2f)
            lineTo(c.x + dir * d * 0.11f, c.y)
            lineTo(c.x - dir * d * 0.09f, c.y + d * 0.2f)
        }
        drawPath(chevron, Color.White, style = Stroke(width = d * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A small portable radio, shown between the two arrows. */
@Composable
fun RadioSetIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val grey = Color(0xFFD9D9D9)
        drawLine(grey, Offset(w * 0.68f, h * 0.36f), Offset(w * 0.8f, h * 0.02f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        drawRoundRect(grey, Offset(w * 0.08f, h * 0.34f), Size(w * 0.84f, h * 0.64f), CornerRadius(w * 0.08f))
        drawRoundRect(Color(0xFF555555), Offset(w * 0.16f, h * 0.44f), Size(w * 0.36f, h * 0.44f), CornerRadius(w * 0.04f))
        drawCircle(Color(0xFF555555), radius = w * 0.1f, center = Offset(w * 0.74f, h * 0.52f))
        drawCircle(Color(0xFF555555), radius = w * 0.07f, center = Offset(w * 0.74f, h * 0.8f))
    }
}

/** A floppy disk, outlined, with a white label: the Cheats button (a save-game style icon). */
@Composable
fun FloppyIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = min(size.width, size.height)
        val left = (size.width - s) / 2f
        val top = (size.height - s) / 2f
        val stroke = s * 0.075f
        val cut = s * 0.22f
        val body = Path().apply {
            moveTo(left + stroke / 2f, top + stroke / 2f)
            lineTo(left + s - cut, top + stroke / 2f)
            lineTo(left + s - stroke / 2f, top + cut)
            lineTo(left + s - stroke / 2f, top + s - stroke / 2f)
            lineTo(left + stroke / 2f, top + s - stroke / 2f)
            close()
        }
        drawPath(body, Color.White, style = Stroke(width = stroke, join = StrokeJoin.Round))
        // metal shutter on top with its little slot
        drawRect(Color.White, Offset(left + s * 0.27f, top + stroke), Size(s * 0.46f, s * 0.27f))
        drawRect(Color.Black, Offset(left + s * 0.55f, top + stroke + s * 0.04f), Size(s * 0.1f, s * 0.17f))
        // label at the bottom
        drawRect(Color.White, Offset(left + s * 0.17f, top + s * 0.5f), Size(s * 0.66f, s * 0.5f - stroke))
    }
}
