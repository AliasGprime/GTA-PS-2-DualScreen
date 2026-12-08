package sacompanion.pda.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Share of the home area taken by the sky + skyline; the rest is the grey strip at the bottom. */
const val SKY_SHARE = 0.9447f

private val CalmTop = Color(67, 67, 67)
private val CalmMid = Color(52, 52, 52)
private val BlueTop = Color(75, 100, 148)
private val BlueMid = Color(88, 118, 173)
private val RedTop = Color(222, 70, 28)
private val RedMid = Color(253, 82, 33)

/**
 * The home background: a sky gradient behind the city skyline picture (assets/skyline.webp, transparent).
 * Calm grey normally. While the player has a wanted level the sky cuts between blue and red, like police lights.
 * [dim] darkens the sky (0 = none, 1 = black), as on the Stats screen.
 */
@Composable
fun SkyBackground(chasing: Boolean, modifier: Modifier = Modifier, dim: Float = 0f) {
    var redPhase by remember { mutableStateOf(false) }
    LaunchedEffect(chasing) {
        redPhase = false
        while (chasing) {
            delay(470)
            redPhase = !redPhase
        }
    }
    val top = if (!chasing) CalmTop else if (redPhase) RedTop else BlueTop
    val mid = if (!chasing) CalmMid else if (redPhase) RedMid else BlueMid
    val skyline = rememberAssetImage("skyline.webp")
    val classic = LocalClassicTheme.current

    if (classic) {
        // Classic: one flat picture for sky + skyline (assets/classic/bg.webp), with the navy bar laid over its bottom edge
        val classicBg = rememberAssetImage("classic/bg.webp")
        Box(modifier) {
            if (classicBg != null) {
                Image(bitmap = classicBg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().ditheredGradient(0f to Color(0xFF383838), 0.35f to Color(0xFF2F2F2F), 1f to Color(0xFF171717)))
            }
            // police lights: the picture is solid, so the blue / red cut is a see-through wash over it
            if (chasing) Box(Modifier.fillMaxSize().background((if (redPhase) RedTop else BlueTop).copy(alpha = 0.30f)))
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.weight(0.935f))
                // flush with the left, right and bottom edges so none of the picture shows around it
                val barShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                Box(
                    Modifier
                        .weight(0.065f)
                        .fillMaxWidth()
                        .clip(barShape)
                        .ditheredGradient(0f to Color(0xFF233B65), 0.25f to Color(0xFF1D3050), 0.5f to Color(0xFF111E38), 1f to Color(0xFF111E38))
                        .border(2.dp, Color.Black, barShape),
                )
            }
        }
    } else Column(modifier) {
        Box(
            Modifier
                .weight(SKY_SHARE)
                .fillMaxWidth()
                .ditheredGradient(0f to top, 0.45f to mid, 1f to mid),
        ) {
            if (skyline != null) {
                Image(
                    bitmap = skyline,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.3f).background(Color.Black))
            }
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        }
        // the bottom bar: the same rounded, black-edged bar as Classic, in grey
        Box(
            Modifier
                .weight(1f - SKY_SHARE)
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val barShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(barShape)
                    .ditheredGradient(0f to Color(0xFF393939), 0.25f to Color(0xFF2E2E2E), 0.5f to Color(0xFF1D1D1D), 1f to Color(0xFF1D1D1D))
                    .border(2.dp, Color.Black, barShape),
            )
        }
    }
}
