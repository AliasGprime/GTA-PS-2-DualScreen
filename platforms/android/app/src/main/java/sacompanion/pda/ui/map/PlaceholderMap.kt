package sacompanion.pda.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.ui.PdaColors

private data class Zone(
    val name: String,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
)

// Invented zone names, purely to make the placeholder readable.
private val zones = listOf(
    Zone("Northwest Hills", -3000f, 1000f, -1000f, 3000f),
    Zone("Uptown", -1000f, 1000f, 1000f, 3000f),
    Zone("Northeast Docks", 1000f, 1000f, 3000f, 3000f),
    Zone("Westside", -3000f, -1000f, -1000f, 1000f),
    Zone("Downtown", -1000f, -1000f, 1000f, 1000f),
    Zone("Eastside", 1000f, -1000f, 3000f, 1000f),
    Zone("Southwest Desert", -3000f, -3000f, -1000f, -1000f),
    Zone("Harbor", -1000f, -3000f, 1000f, -1000f),
    Zone("Southeast Airfield", 1000f, -3000f, 3000f, -1000f),
)

/** Draws the code-generated placeholder map into a [mapSizePx] square at the current origin. */
fun DrawScope.drawPlaceholderMap(mapSizePx: Float, textMeasurer: TextMeasurer) {
    drawRect(Color(0xFF2B2D30), size = Size(mapSizePx, mapSizePx))

    zones.forEachIndexed { i, z ->
        val tl = worldToMap(z.minX, z.maxY, mapSizePx)
        val br = worldToMap(z.maxX, z.minY, mapSizePx)
        drawRect(
            color = if (i % 2 == 0) Color(0xFF36393D) else Color(0xFF2E3033),
            topLeft = tl,
            size = Size(br.x - tl.x, br.y - tl.y),
        )
    }

    // Grid every 500 world units; the axes through 0 are brighter.
    val thin = 1.dp.toPx()
    val thick = 2.dp.toPx()
    for (i in 0..12) {
        val w = WORLD_MIN + i * 500f
        val isAxis = w == 0f
        val color = if (isAxis) PdaColors.Border else Color(0xFF474A4F)
        val stroke = if (isAxis) thick else thin
        drawLine(
            color,
            worldToMap(w, WORLD_MAX, mapSizePx),
            worldToMap(w, WORLD_MIN, mapSizePx),
            strokeWidth = stroke,
        )
        drawLine(
            color,
            worldToMap(WORLD_MIN, w, mapSizePx),
            worldToMap(WORLD_MAX, w, mapSizePx),
            strokeWidth = stroke,
        )
    }

    // Zone labels, centred; skipped when they would not fit inside the zone.
    val style = TextStyle(color = PdaColors.TextDim, fontSize = 11.sp)
    zones.forEach { z ->
        val tl = worldToMap(z.minX, z.maxY, mapSizePx)
        val br = worldToMap(z.maxX, z.minY, mapSizePx)
        val layout = textMeasurer.measure(z.name, style, softWrap = false, maxLines = 1)
        if (layout.size.width <= (br.x - tl.x) - 8.dp.toPx()) {
            val middle = Offset((tl.x + br.x) / 2f, (tl.y + br.y) / 2f)
            drawText(
                layout,
                topLeft = middle - Offset(layout.size.width / 2f, layout.size.height / 2f),
            )
        }
    }

    drawRect(PdaColors.Border, size = Size(mapSizePx, mapSizePx), style = Stroke(width = thick))
}
