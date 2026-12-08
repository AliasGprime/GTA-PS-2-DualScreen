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
// Look taken from the game's own pause menu: a banner of six slanted panels with the logo on it, a row of buttons that
// slides sideways, and the name of the chosen button under it. The pictures are in assets/pause/ (s1..s4 _bg and _fg, logo, mask, bg).
// ---------------------------------------------------------------------------------------------------------------------

/** Which side of its picture the person stands on: the picture slides out that way when it leaves (1 = right, -1 = left). */
private val ExitDir = floatArrayOf(1f, -1f, 1f, 1f)
private const val ArtCount = 4

// Each picture is drawn on a "stage": the banner plus a margin all round, so heads and hands can poke out past the panels.
// s1_bg..s4_bg are the pictures (shown through the panels), s1_fg..s4_fg are the people cut out (they may stick out past the panels).
private const val StageW = 1540f
private const val StageH = 831f
private const val StageBX = 220f   // where the banner sits on the stage
private const val StageBY = 119f
private const val StageBW = 1100f
private const val StageBH = 593f
private const val ChangeEveryMs = 10_000L
private const val FadeMs = 1600
private const val Strips = 28

// Banner shape: assets/pause/mask.webp (your panel outline, cropped). Width / height of the banner:
private const val BannerAspect = StageBW / StageBH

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
    val logo = rememberAssetImage("pause/logo.webp")
    val mask = rememberAssetImage("pause/mask.webp")
    val bg1 = rememberAssetImage("pause/s1_bg.webp")
    val fg1 = rememberAssetImage("pause/s1_fg.webp")
    val bg2 = rememberAssetImage("pause/s2_bg.webp")
    val fg2 = rememberAssetImage("pause/s2_fg.webp")
    val bg3 = rememberAssetImage("pause/s3_bg.webp")
    val fg3 = rememberAssetImage("pause/s3_fg.webp")
    val bg4 = rememberAssetImage("pause/s4_bg.webp")
    val fg4 = rememberAssetImage("pause/s4_fg.webp")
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
            Spacer(Modifier.height(screenH * 0.04f))   // room for heads that poke out above the banner
            PauseBanner(listOf(bg1 to fg1, bg2 to fg2, bg3 to fg3, bg4 to fg4), logo, mask, bannerW, bannerH)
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

/**
 * The six-panel banner. A new picture every [ChangeEveryMs]: it fades in strip by strip, sweeping across the banner the way
 * the old picture's person is facing out of the frame (left to right if they stand on the right), while the old picture slides away.
 * The people are drawn a second time on top, cut out, so heads, hands and guns can stick out past the panels.
 */
@Composable
private fun PauseBanner(arts: List<Pair<ImageBitmap?, ImageBitmap?>>, logo: ImageBitmap?, mask: ImageBitmap?, bannerW: Dp, bannerH: Dp) {
    var current by remember { mutableIntStateOf(0) }
    var previous by remember { mutableIntStateOf(0) }
    val t = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(ChangeEveryMs)
            previous = current
            current = (current + 1) % ArtCount
            t.snapTo(0f)
            t.animateTo(1f, tween(FadeMs, easing = FastOutSlowInEasing))
        }
    }
    val stageW = bannerW * (StageW / StageBW)
    val stageH = bannerH * (StageH / StageBH)
    Box(Modifier.size(bannerW, bannerH)) {
        Canvas(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(stageW, stageH)
                .offset(x = -bannerW * (StageBX / StageBW), y = -bannerH * (StageBY / StageBH))
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            if (mask == null) return@Canvas
            val f = size.width / StageW            // stage pixels -> screen pixels
            val tt = t.value
            val dir = ExitDir[previous]            // +1: the sweep runs left to right
            val slide = 0.12f * StageBW * f
            val prev = arts.getOrNull(previous)
            val cur = arts.getOrNull(current)

            // 1. the pictures, only inside the panels
            if (tt < 1f) drawStage(prev?.first, dir * slide * tt, 1f)
            drawFaded(cur?.first, tt, dir, ExitDir[current] * slide * (1f - tt), f)
            val mx = (StageBX * f).roundToInt()
            val my = (StageBY * f).roundToInt()
            val mw = (StageBW * f).roundToInt()
            val mh = (StageBH * f).roundToInt()
            // the mask only acts inside its own rectangle, so first wipe everything around that rectangle ...
            val sw = size.width
            val sh = size.height
            drawRect(Color.Transparent, Offset(0f, 0f), Size(sw, my.toFloat()), blendMode = BlendMode.Clear)
            drawRect(Color.Transparent, Offset(0f, (my + mh).toFloat()), Size(sw, sh - (my + mh)), blendMode = BlendMode.Clear)
            drawRect(Color.Transparent, Offset(0f, my.toFloat()), Size(mx.toFloat(), mh.toFloat()), blendMode = BlendMode.Clear)
            drawRect(Color.Transparent, Offset((mx + mw).toFloat(), my.toFloat()), Size(sw - (mx + mw), mh.toFloat()), blendMode = BlendMode.Clear)
            // ... then keep only the panels inside it
            drawImage(
                mask,
                dstOffset = IntOffset(mx, my),
                dstSize = IntSize(mw, mh),
                blendMode = BlendMode.DstIn,
            )
            // 2. the people on top (cut out, nothing inside the banner shape so the dark seams stay over them)
            if (tt < 1f) drawStage(prev?.second, dir * slide * tt, 1f - tt)
            drawFaded(cur?.second, tt, dir, ExitDir[current] * slide * (1f - tt), f)
        }
        if (logo != null) {
            Image(
                bitmap = logo,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .offset(x = bannerW * 0.0824f, y = bannerH * 0.20f)
                    .width(bannerW * 0.35f),
            )
        }
    }
}

/** A whole stage picture, moved sideways by [dx] pixels. */
private fun DrawScope.drawStage(img: ImageBitmap?, dx: Float, alpha: Float) {
    if (img == null || alpha <= 0.001f) return
    drawImage(
        img,
        dstOffset = IntOffset(dx.roundToInt(), 0),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

/** The new picture, fading in strip by strip along a sweep from one side to the other ([dir] 1 = left to right). */
private fun DrawScope.drawFaded(img: ImageBitmap?, tt: Float, dir: Float, dx: Float, f: Float) {
    if (img == null) return
    if (tt >= 1f) {
        drawStage(img, 0f, 1f)
        return
    }
    val feather = 0.5f
    val stripW = size.width / Strips
    for (i in 0 until Strips) {
        val centre = (i + 0.5f) * stripW
        // 0 at the banner's left edge .. 1 at its right edge (the stage margins go a little below 0 and above 1)
        var u = (centre / f - StageBX) / StageBW
        if (dir < 0f) u = 1f - u
        val a = ((tt * (1f + feather + 0.4f) - (u + 0.2f)) / feather).coerceIn(0f, 1f)
        if (a <= 0.001f) continue
        clipRect(left = i * stripW, top = 0f, right = (i + 1) * stripW + 1f, bottom = size.height) {
            drawStage(img, dx, a)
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
