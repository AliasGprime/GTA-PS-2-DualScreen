package sacompanion.pda.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------------------------------
// Pause screen, shown over Home while the game is paused (its data file has stopped changing).
// Look taken from the game's own pause menu: a picture (the GTA - PS 2 DualScreen art, assets/waiting/art.webp, the one on the
// loading screen too), a row of buttons that slides sideways, and the name of the chosen button under it. Behind: assets/pause/bg.webp.
// ---------------------------------------------------------------------------------------------------------------------

/** Width / height of the picture (1280 x 720). */
private const val BannerAspect = 16f / 9f

private enum class PauseIcon { Map, Stats, Gear, Close }
private class PauseItem(val label: String, val icon: PauseIcon)

private val Items = listOf(
    PauseItem("Map", PauseIcon.Map),
    PauseItem("Stats", PauseIcon.Stats),
    PauseItem("Settings", PauseIcon.Gear),
    PauseItem("Quit", PauseIcon.Close),
)

@Composable
fun PauseScreen(
    onMap: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Classic has its own pause screen (ui/classic/ClassicPause.kt): same options, Chinatown Wars style
    if (LocalClassicTheme.current) {
        sacompanion.pda.ui.classic.ClassicPauseScreen(onMap, onStats, onSettings, onQuit, modifier)
        return
    }
    val bg = rememberAssetImage("pause/bg.webp")
    val picture = rememberAssetImage("waiting/art.webp")
    val mapIcon = rememberAssetImage("sa/map.webp")
    val statsIcon = rememberAssetImage("sa/stats.webp")
    val fonts = LocalPdaFonts.current
    var selected by rememberSaveable { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            // the screen under it is not touchable while this one is up
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val bannerW = minOf(maxWidth * 0.82f, maxHeight * 0.50f * BannerAspect)
        val bannerH = bannerW / BannerAspect
        val screenH = maxHeight // copied here: inside the Column the outer maxHeight cannot be reached directly

        // the dark map behind everything, fading to black at the bottom
        if (bg != null) {
            Image(bitmap = bg, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to Color(0x22000000), 0.5f to Color(0x99000000), 0.85f to Color.Black)),
        )

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "ROCKSTAR GAMES PRESENTS",
                color = Color(0xFFB8B8B8),
                fontSize = (bannerW.value * 0.0115f).sp,
                letterSpacing = (bannerW.value * 0.004f).sp,
                fontFamily = fonts.futura,
                fontWeight = fonts.futuraWeight,
            )
            Spacer(Modifier.height(screenH * 0.03f))
            if (picture != null) Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(bannerW, bannerH),
            ) else Spacer(Modifier.size(bannerW, bannerH))
            Spacer(Modifier.height(screenH * 0.035f))
            PauseButtons(
                selected = selected,
                onSelect = { selected = it },
                onActivate = {
                    when (it) {
                        0 -> onMap()
                        1 -> onStats()
                        2 -> onSettings()
                        else -> onQuit()
                    }
                },
                rowW = bannerW,
                rowH = bannerH * 0.27f,
                mapIcon = mapIcon,
                statsIcon = statsIcon,
            )
            Spacer(Modifier.height(screenH * 0.03f))
            Box(Modifier.height(bannerH * 0.1f), contentAlignment = Alignment.Center) {
                Crossfade(targetState = selected, animationSpec = tween(180), label = "pauseTitle") { index ->
                    HudText(
                        Items[index].label,
                        (bannerW.value * 0.041f).sp,
                        outline = bannerW * 0.002f,
                        gothic = true,
                        capHeight = bannerW * 0.027f,
                    )
                }
            }
        }
    }
}

/** Card width and the distance between neighbouring card centres, for a row of this size. */
private fun cardMetrics(size: Size): Pair<Float, Float> {
    val cardW = min(size.height * 1.6f, size.width / 3.2f)
    return cardW to cardW * 0.95f
}

/** Sideways position of a card [d] places away from the chosen one; cards further out are packed closer. */
private fun xFor(d: Float, spacing: Float): Float {
    val ad = abs(d)
    val dist = spacing * min(ad, 1f) + spacing * 0.8f * maxOf(ad - 1f, 0f)
    return if (d < 0f) -dist else dist
}

/** The row of buttons: the chosen one is big in the middle with a white border, the others are smaller and slanted. */
@Composable
private fun PauseButtons(
    selected: Int,
    onSelect: (Int) -> Unit,
    onActivate: (Int) -> Unit,
    rowW: Dp,
    rowH: Dp,
    mapIcon: ImageBitmap?,
    statsIcon: ImageBitmap?,
) {
    val pos = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pos.animateTo(selected.toFloat(), tween(260, easing = FastOutSlowInEasing)) }
    val selNow by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val activate by rememberUpdatedState(onActivate)

    Canvas(
        Modifier
            .size(rowW, rowH)
            // tap a side card to bring it to the middle, tap the middle card to use it
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val (cardW, spacing) = cardMetrics(Size(size.width.toFloat(), size.height.toFloat()))
                    val c = size.width / 2f
                    var best = -1
                    var bestDist = Float.MAX_VALUE
                    for (i in Items.indices) {
                        val dd = abs(p.x - (c + xFor(i - pos.value, spacing)))
                        if (dd < bestDist) {
                            bestDist = dd
                            best = i
                        }
                    }
                    if (best >= 0 && bestDist < cardW * 0.6f) {
                        if (best == selNow) activate(best) else select(best)
                    }
                }
            }
            // swipe sideways to go to the next / previous button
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
                        select((selNow - 1).coerceAtLeast(0))
                        acc = 0f
                    } else if (acc < -threshold) {
                        select((selNow + 1).coerceAtMost(Items.lastIndex))
                        acc = 0f
                    }
                }
            },
    ) {
        val (cardW, spacing) = cardMetrics(size)
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val p = pos.value
        // far cards first, so the chosen one is drawn on top
        for (i in Items.indices.sortedByDescending { abs(it - p) }) {
            val d = i - p
            val ad = abs(d)
            if (ad > 2.6f) continue
            val near = 1f - min(ad, 1f) // 1 = the chosen card
            val scale = if (ad <= 1f) lerp(1f, 0.78f, ad) else 0.78f - 0.07f * (ad - 1f)
            val cx = centerX + xFor(d, spacing)
            val w = cardW * scale
            val hh = size.height * 0.86f * scale
            val s = d.coerceIn(-1f, 1f)
            val leftH = hh * (1f + 0.07f * s)  // the edge towards the middle is taller, like the game's curved row
            val rightH = hh * (1f - 0.07f * s)
            val card = Path().apply {
                moveTo(cx - w / 2f, centerY - leftH / 2f)
                lineTo(cx + w / 2f, centerY - rightH / 2f)
                lineTo(cx + w / 2f, centerY + rightH / 2f)
                lineTo(cx - w / 2f, centerY + leftH / 2f)
                close()
            }
            val fadeOut = if (ad > 1f) (1f - (ad - 1f) / 1.6f).coerceIn(0f, 1f) else 1f
            val topY = centerY - hh / 2f
            val botY = centerY + hh / 2f
            drawPath(
                card,
                Brush.verticalGradient(
                    listOf(lerp(Color(0xFF1B1B1B), Color(0xFF303030), near), lerp(Color(0xFF0A0A0A), Color(0xFF0E0E0E), near)),
                    startY = topY,
                    endY = botY,
                ),
                alpha = fadeOut,
            )
            drawPath(
                card,
                lerp(Color(0xFF555555), Color.White, near),
                alpha = fadeOut,
                style = Stroke(width = lerp(w * 0.008f, w * 0.022f, near), join = StrokeJoin.Round),
            )
            val iconSize = hh * 0.5f
            val iconColor = lerp(Color(0xFF8C8C8C), Color.White, near).copy(alpha = fadeOut)
            val c = Offset(cx, centerY)
            when (Items[i].icon) {
                PauseIcon.Gear -> drawGear(c, iconSize * 0.52f, iconColor)
                PauseIcon.Close -> {
                    val r = iconSize * 0.42f
                    drawLine(iconColor, Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r), strokeWidth = iconSize * 0.2f, cap = StrokeCap.Round)
                    drawLine(iconColor, Offset(c.x - r, c.y + r), Offset(c.x + r, c.y - r), strokeWidth = iconSize * 0.2f, cap = StrokeCap.Round)
                }
                PauseIcon.Map -> drawIcon(mapIcon, c, iconSize, lerp(0.55f, 1f, near) * fadeOut)
                PauseIcon.Stats -> drawIcon(statsIcon, c, iconSize, lerp(0.55f, 1f, near) * fadeOut)
            }
        }
    }
}

private fun DrawScope.drawIcon(img: ImageBitmap?, c: Offset, sz: Float, alpha: Float) {
    if (img == null) return
    drawImage(
        img,
        dstOffset = IntOffset((c.x - sz / 2f).roundToInt(), (c.y - sz / 2f).roundToInt()),
        dstSize = IntSize(sz.roundToInt(), sz.roundToInt()),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

private fun DrawScope.drawGear(c: Offset, r: Float, color: Color) {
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

/** The Activity behind a Context (Compose gives a wrapper), or null. */
internal fun android.content.Context.findActivity(): android.app.Activity? {
    var c: android.content.Context = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}
