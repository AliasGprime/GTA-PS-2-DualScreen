package sacompanion.pda.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale

/**
 * The screen shown on Home while there is no game data yet (the game is not started, or no game has been loaded):
 * the three-panel picture with the logo on black and a Rockstar logo that shines now and then.
 * When data arrives ([leaving] = true) the picture fades into the black, then the black fades away.
 * Pictures: assets/waiting/art.webp and assets/waiting/rockstar.webp (a white shape; the app tints it).
 */
@Composable
fun WaitingOverlay(leaving: Boolean, onGone: () -> Unit, modifier: Modifier = Modifier) {
    val art = rememberAssetImage("waiting/art.webp")
    val star = rememberAssetImage("waiting/rockstar.webp")
    val artAlpha = remember { Animatable(1f) }
    val bgAlpha = remember { Animatable(1f) }
    val shownAt = remember { System.currentTimeMillis() }

    LaunchedEffect(leaving) {
        if (leaving) {
            // data already there a moment after the app started: do not make the player sit through a long fade
            val quick = System.currentTimeMillis() - shownAt < 700
            artAlpha.animateTo(0f, tween(if (quick) 120 else 550))
            bgAlpha.animateTo(0f, tween(if (quick) 200 else 700))
            onGone()
        } else {
            artAlpha.snapTo(1f)
            bgAlpha.snapTo(1f)
        }
    }

    val shine = rememberInfiniteTransition(label = "shine").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "shineT",
    )

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer { alpha = bgAlpha.value }
            .background(Color.Black)
            // the screen under it is not touchable while this one is up
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val aspect = art?.let { it.width.toFloat() / it.height } ?: 1.618f
        val artWidth = minOf(maxWidth * 0.68f, maxHeight * 0.55f * aspect)
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .align(BiasAlignment(0f, -0.18f))
                    .width(artWidth)
                    .graphicsLayer { alpha = artAlpha.value },
            )
        }
        if (star != null) {
            val starHeight = maxHeight * 0.11f
            Image(
                bitmap = star,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(Color(0xFF5C5C5C)),
                modifier = Modifier
                    .align(BiasAlignment(0f, 0.68f))
                    .height(starHeight)
                    .width(starHeight * star.width / star.height)
                    .graphicsLayer {
                        alpha = artAlpha.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        // a bright band slides over the logo (only where the logo is drawn), then it rests for a while
                        val p = (shine.value / 0.5f).coerceAtMost(1f)
                        if (p < 1f) {
                            val band = size.width * 0.55f
                            val x = -band + (size.width + band * 2f) * p
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color(0xFFF2F2F2), Color.Transparent),
                                    start = Offset(x, 0f),
                                    end = Offset(x + band, size.height * 0.45f),
                                ),
                                blendMode = BlendMode.SrcAtop,
                            )
                        }
                    },
            )
        }
    }
}
