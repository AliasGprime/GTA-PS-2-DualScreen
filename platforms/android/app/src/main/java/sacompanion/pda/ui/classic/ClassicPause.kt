package sacompanion.pda.ui.classic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import sacompanion.pda.ui.DESIGN_ASPECT
import sacompanion.pda.ui.LocalPdaFonts
import sacompanion.pda.ui.TOP_BAR_SHARE
import sacompanion.pda.ui.rememberAssetImage
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------------------------------
// Classic pause screen, measured from the Chinatown Wars style recording: dark grey background with a screen saver of
// dark-blue rectangles that pop in and out on their own, the "Panoramic" title in Savoyard, a looping row of glossy
// square buttons that runs right to the screen edges (chosen one bright red, the others dark maroon), its name under the
// row, and the grey-blue / navy ledge along the bottom. The top ledge with the PDA tag is the app's own top bar, which
// PdaApp leaves uncovered. Same four options as the San Andreas pause screen.
// ---------------------------------------------------------------------------------------------------------------------

private enum class ClassicPauseIcon { Map, Stats, Gear, Close }
private class ClassicPauseItem(val label: String, val icon: ClassicPauseIcon)

private val ClassicPauseItems = listOf(
    ClassicPauseItem("Map", ClassicPauseIcon.Map),
    ClassicPauseItem("Stats", ClassicPauseIcon.Stats),
    ClassicPauseItem("Settings", ClassicPauseIcon.Gear),
    ClassicPauseItem("Quit", ClassicPauseIcon.Close),
)

// everything below is a share of the area under the top bar, measured on the recording (its top ledge removed)
private const val TitleBaseline = 0.493f
private const val TitleCap = 0.114f
private const val RowCentre = 0.678f
private const val TileSide = 0.204f          // of the height
private const val TileSpacing = 1.57f        // of the tile side, centre to centre
private const val LabelBaseline = 0.864f
private const val LabelCap = 0.046f

private val PauseBg = Color(0xFF1A1A1A)

// the screen saver's rectangles: blues of three strengths and two darker greys
private val SaverColors = listOf(
    Color(0xE6091A2D), Color(0xE6051F3A), Color(0xCC03264A), Color(0xCC0B2038),
    Color(0xE6091A2D), Color(0xE6051F3A), Color(0x99161616), Color(0x99121212),
    Color(0xCC03264A), Color(0xE6091A2D),
)

// tile colours (top half light .. dark, then a harder darker bottom half), from the recording
private val OffTopA = Color(0xFF3E0D06)
private val OffTopB = Color(0xFF330B09)
private val OffBotA = Color(0xFF250000)
private val OffBotB = Color(0xFF1E0000)
private val OnTopA = Color(0xFFAF2F23)
private val OnTopB = Color(0xFF9A3E2F)
private val OnBotA = Color(0xFF810F13)
private val OnBotB = Color(0xFF5F0605)

@Composable
fun ClassicPauseScreen(
    onMap: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val globe = rememberAssetImage("classic/globe.webp")
    val statsIcon = rememberAssetImage("classic/stats.webp")
    val fonts = LocalPdaFonts.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val n = ClassicPauseItems.size
    // [target] counts on without limit, so the row can keep sliding the same way round
    var target by rememberSaveable { mutableIntStateOf(0) }
    val pos = remember { Animatable(target.toFloat()) }
    LaunchedEffect(target) { pos.animateTo(target.toFloat(), tween(260, easing = FastOutSlowInEasing)) }
    val selected = ((target % n) + n) % n
    val targetNow by rememberUpdatedState(target)
    val activate by rememberUpdatedState({ i: Int ->
        when (i) {
            0 -> onMap()
            1 -> onStats()
            2 -> onSettings()
            else -> onQuit()
        }
    })

    // the screen saver clock: runs by itself, nothing to do with the player or the row
    var saverTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            saverTime = (System.nanoTime() - start) / 1_000_000_000f
            delay(50)
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(PauseBg)
            // the screen under it is not touchable while this one is up
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val hPx = with(density) { maxHeight.toPx() }
        val wPx = with(density) { maxWidth.toPx() }
        // the bottom ledge is as tall as the top bar
        val ledgePx = min(hPx * TOP_BAR_SHARE / (1f - TOP_BAR_SHARE), wPx / DESIGN_ASPECT * TOP_BAR_SHARE)

        val titleStyle = TextStyle(
            color = Color.White,
            fontFamily = fonts.savoyard,
            fontWeight = fonts.savoyardWeight,
            fontSize = with(density) { (hPx * TitleCap / fonts.savoyardCap).toSp() },
            shadow = Shadow(Color.Black, Offset(2f, 2f), 3f),
        )
        val labelStyle = TextStyle(
            color = Color.White,
            fontFamily = fonts.urw,
            fontWeight = fonts.urwWeight,
            fontSize = with(density) { (hPx * LabelCap / fonts.urwCap).toSp() },
            shadow = Shadow(Color.Black, Offset(2f, 2f), 2f),
        )
        val titleLayout = remember(titleStyle) { measurer.measure("Panoramic", titleStyle, softWrap = false, maxLines = 1) }
        val labelLayout = remember(labelStyle, selected) {
            measurer.measure(ClassicPauseItems[selected].label, labelStyle, softWrap = false, maxLines = 1)
        }

        Canvas(
            Modifier
                .fillMaxSize()
                // a Canvas does not crop its drawing: without this the screen saver's rectangles spill up over the top bar
                .clipToBounds()
                // tap a button to bring it to the middle, tap the middle one to use it
                .pointerInput(Unit) {
                    detectTapGestures { p ->
                        val tile = min(size.height * TileSide, size.width * 0.2f)
                        val spacing = tile * TileSpacing
                        val cx = size.width / 2f
                        val cy = size.height * RowCentre
                        if (abs(p.y - cy) > tile * 0.65f) return@detectTapGestures
                        val m = floor(pos.value).toInt() - 6 + (0..12).minByOrNull { k ->
                            abs(p.x - (cx + (floor(pos.value).toInt() - 6 + k - pos.value) * spacing))
                        }!!
                        val x = cx + (m - pos.value) * spacing
                        if (abs(p.x - x) < tile * 0.6f) {
                            if (abs(m - pos.value) < 0.5f) activate(((m % n) + n) % n) else target = m
                        }
                    }
                }
                // swipe sideways to slide the row
                .pointerInput(Unit) {
                    var acc = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { acc = 0f },
                        onDragEnd = { acc = 0f },
                        onDragCancel = { acc = 0f },
                    ) { change, amount ->
                        change.consume()
                        acc += amount
                        val threshold = size.width * 0.1f
                        if (acc > threshold) {
                            target = targetNow - 1
                            acc = 0f
                        } else if (acc < -threshold) {
                            target = targetNow + 1
                            acc = 0f
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height

            // 1. the screen saver
            drawScreenSaver(saverTime, w, h)

            // 2. the title
            drawText(
                titleLayout,
                topLeft = Offset((w - titleLayout.size.width) / 2f, h * TitleBaseline - titleLayout.firstBaseline),
            )

            // 3. the row, looping and running to both screen edges (the canvas crops what is past them)
            val tile = min(h * TileSide, w * 0.2f)
            val spacing = tile * TileSpacing
            val cx0 = w / 2f
            val cy = h * RowCentre
            val p = pos.value
            val base = floor(p).toInt()
            for (m in base - 6..base + 6) {
                val d = m - p
                val cx = cx0 + d * spacing
                if (cx + tile / 2f < 0f || cx - tile / 2f > w) continue
                val near = 1f - min(abs(d), 1f)
                drawTile(Offset(cx, cy), tile, near)
                val c = Offset(cx, cy)
                val iconSize = tile * 0.58f
                val iconAlpha = 0.92f + 0.08f * near
                when (ClassicPauseItems[((m % n) + n) % n].icon) {
                    ClassicPauseIcon.Map -> drawPicture(globe, c, iconSize, iconAlpha)
                    ClassicPauseIcon.Stats -> drawPicture(statsIcon, c, iconSize, iconAlpha)
                    ClassicPauseIcon.Gear -> drawGearIcon(c, iconSize * 0.52f, Color(0xFFE6E6E6).copy(alpha = iconAlpha))
                    ClassicPauseIcon.Close -> {
                        val r = iconSize * 0.36f
                        val col = Color(0xFFE6E6E6).copy(alpha = iconAlpha)
                        drawLine(col, Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r), strokeWidth = iconSize * 0.17f, cap = StrokeCap.Round)
                        drawLine(col, Offset(c.x - r, c.y + r), Offset(c.x + r, c.y - r), strokeWidth = iconSize * 0.17f, cap = StrokeCap.Round)
                    }
                }
            }

            // 4. the name of the chosen button
            drawText(
                labelLayout,
                topLeft = Offset((w - labelLayout.size.width) / 2f, h * LabelBaseline - labelLayout.firstBaseline),
            )

            // 5. the ledge along the bottom: a dark line, a grey-blue gradient, then deep navy
            val top = h - ledgePx
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0xFF00000C),
                    0.06f to Color(0xFF00000C),
                    0.06f to Color(0xFF282736),
                    0.50f to Color(0xFF3D4157),
                    0.50f to Color(0xFF04062E),
                    1f to Color(0xFF040630),
                    startY = top,
                    endY = h,
                ),
                Offset(0f, top),
                Size(w, ledgePx),
            )
        }
    }
}

/** A small stable random number in 0..1 for (a, b, k). */
private fun rnd(a: Int, b: Int, k: Int): Float {
    var h = a * 374761393 + b * 668265263 + k * 1274126177.toInt()
    h = (h xor (h ushr 13)) * 1274126177.toInt()
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777216f
}

/**
 * The screen saver: ten slots, each shows one dark-blue (or dark-grey) rectangle at a random place and size for a second or
 * two, with a very short fade, then the slot picks another. Rectangles overlap, so some blues come out stronger.
 */
private fun DrawScope.drawScreenSaver(t: Float, w: Float, h: Float) {
    for (s in SaverColors.indices) {
        val period = 0.8f + 1.9f * rnd(s, 0, 1)
        val shifted = t + period * rnd(s, 0, 2)
        val cycle = floor(shifted / period).toInt()
        val phase = (shifted / period) - cycle            // 0..1 inside this cycle
        // on for 85 % of the cycle, with a quick fade in and out
        val alive = when {
            phase < 0.06f -> phase / 0.06f
            phase < 0.78f -> 1f
            phase < 0.85f -> (0.85f - phase) / 0.07f
            else -> 0f
        }
        if (alive <= 0f) continue
        val rw = w * (0.12f + 0.32f * rnd(s, cycle, 3))
        val rh = h * (0.16f + 0.44f * rnd(s, cycle, 4))
        val rx = w * (1.1f * rnd(s, cycle, 5)) - w * 0.1f
        val ry = h * (1.0f * rnd(s, cycle, 6)) - h * 0.1f
        val c = SaverColors[s]
        drawRect(c.copy(alpha = c.alpha * alive), Offset(rx, ry), Size(rw, rh))
    }
}

/** One rounded square button, two-tone and glossy like the recording: maroon, or bright red when it is the chosen one ([near] 1). */
private fun DrawScope.drawTile(centre: Offset, side: Float, near: Float) {
    val topLeft = Offset(centre.x - side / 2f, centre.y - side / 2f)
    val sz = Size(side, side)
    val corner = CornerRadius(side * 0.06f)
    val a = lerp(OffTopA, OnTopA, near)
    val b = lerp(OffTopB, OnTopB, near)
    val c = lerp(OffBotA, OnBotA, near)
    val d = lerp(OffBotB, OnBotB, near)
    drawRoundRect(Color(0xFF0A0202), topLeft - Offset(side * 0.012f, side * 0.012f), Size(side * 1.024f, side * 1.024f), CornerRadius(side * 0.07f))
    drawRoundRect(
        Brush.verticalGradient(0f to a, 0.52f to b, 0.52f to c, 1f to d, startY = topLeft.y, endY = topLeft.y + side),
        topLeft,
        sz,
        corner,
    )
    // a thin lighter edge along the top, like the recording
    drawRoundRect(
        Color.White.copy(alpha = 0.10f + 0.12f * near),
        topLeft + Offset(side * 0.02f, side * 0.012f),
        Size(side * 0.96f, side * 0.03f),
        CornerRadius(side * 0.015f),
    )
}

private fun DrawScope.drawPicture(img: ImageBitmap?, c: Offset, sz: Float, alpha: Float) {
    if (img == null) return
    // keep the picture's own proportions inside a [sz] square
    val ratio = img.width.toFloat() / img.height
    val dw = if (ratio >= 1f) sz else sz * ratio
    val dh = if (ratio >= 1f) sz / ratio else sz
    drawImage(
        img,
        dstOffset = IntOffset((c.x - dw / 2f).roundToInt(), (c.y - dh / 2f).roundToInt()),
        dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

private fun DrawScope.drawGearIcon(c: Offset, r: Float, color: Color) {
    drawCircle(color, radius = r * 0.66f, center = c, style = Stroke(width = r * 0.30f))
    for (k in 0 until 8) {
        val a = Math.toRadians((k * 45).toDouble())
        val dx = cos(a).toFloat()
        val dy = sin(a).toFloat()
        drawLine(
            color,
            Offset(c.x + dx * r * 0.72f, c.y + dy * r * 0.72f),
            Offset(c.x + dx * r * 1.0f, c.y + dy * r * 1.0f),
            strokeWidth = r * 0.34f,
            cap = StrokeCap.Butt,
        )
    }
}
