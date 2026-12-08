package sacompanion.pda.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.LinkStatus

/** Text and colour of the top-left tag, which shows where the data is coming from. */
data class LinkBadge(val label: String, val color: Color)

fun linkBadge(useLiveData: Boolean, status: LinkStatus): LinkBadge = when {
    !useLiveData -> LinkBadge("DEMO", Color(0xFFD62020))
    status is LinkStatus.Live -> LinkBadge("LIVE", Color(0xFF14B514))
    status is LinkStatus.Stale -> LinkBadge("PAUSED", Color(0xFFE0922A))
    else -> LinkBadge("NO LINK", Color(0xFF7A7E85))
}

private val ClassicRed = Color(0xFFE01E1E)
private val ClassicRedTop = Color(0xFFB4302B)
private val ClassicRedBottom = Color(0xFF7E1917)

private val DayNames = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
private val WeatherNames = listOf("SUNNY", "CLOUDY", "RAIN", "FOG", "SUNNY", "STORM")

/** Top strip: green LIVE tag (or BACK), day and clock in the middle, red SET on the right. */
@Composable
fun PdaTopBar(
    state: GameState,
    screen: Screen,
    badge: LinkBadge,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    stageWidth: Dp,
    modifier: Modifier = Modifier,
    showClock: Boolean = true, // false on the waiting screen and on Setup: the day and clock are left out
    applyPending: Boolean = false, // Settings with unapplied changes: the BACK tag becomes APPLY
    onApply: () -> Unit = {},
    setupFromSettings: Boolean = false, // Setup opened from Settings keeps its BACK tag; first run and updates show a bare bar
) {
    val classic = LocalClassicTheme.current
    val clockAlpha by animateFloatAsState(if (showClock) 1f else 0f, tween(if (showClock) 600 else 120), label = "clockAlpha")
    val barBrush = if (classic) {
        Brush.verticalGradient(0f to Color(0xFF293C5A), 0.30f to Color(0xFF253753), 0.36f to Color(0xFF132034), 0.7f to Color(0xFF0C1630), 1f to Color(0xFF0A1428))
    } else {
        // San Andreas: the same bar as Classic, in grey
        Brush.verticalGradient(0f to Color(0xFF3A3A3A), 0.30f to Color(0xFF353535), 0.36f to Color(0xFF1E1E1E), 0.7f to Color(0xFF161616), 1f to Color(0xFF131313))
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(barBrush),
    ) {
        // everything is sized from the stage width, not the window width, so the bar keeps its look on any screen shape
        val w = stageWidth
        val textSize = (w.value * 0.042f).sp
        // letter heights and outline taken from the concept art (2058 px wide)
        val tagCap = w * 0.027f
        val tagOutline = w * 0.0032f
        val gap = w * 0.006f
        val tagWidth = w * 0.118f

        // Setup (and "New Update Detected") shows the bare bar: no buttons on it
        if (screen == Screen.Setup && !setupFromSettings) {
            // nothing
        } else if (screen == Screen.Home) {
            // Home shows only "PDA" (no LIVE / NO LINK / PAUSED any more); tapping it opens Settings
            Tag("PDA", ClassicRed, textSize, tagCap, tagOutline, w * 0.012f, Modifier.align(Alignment.CenterStart).padding(start = gap).defaultMinSize(minWidth = tagWidth), onSettings, top = ClassicRedTop, bottom = ClassicRedBottom)
        } else {
            if (applyPending) {
                Tag("APPLY", Color(0xFF14B514), textSize, tagCap, tagOutline, w * 0.012f, Modifier.align(Alignment.CenterStart).padding(start = gap).defaultMinSize(minWidth = tagWidth), onApply)
            } else {
                Tag("BACK", ClassicRed, textSize, tagCap, tagOutline, w * 0.012f, Modifier.align(Alignment.CenterStart).padding(start = gap).defaultMinSize(minWidth = tagWidth), onBack, top = ClassicRedTop, bottom = ClassicRedBottom)
            }
        }

        // top right: Classic has its signal bars and red slashes, San Andreas its antenna and pager (placed like the concept art)
        val topIcon = rememberAssetImage(if (classic) "ui/top_classic.webp" else "ui/top_sa.webp")
        if (topIcon != null && !(screen == Screen.Setup && !setupFromSettings)) {
            Image(
                bitmap = topIcon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterEnd,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = w * 0.0235f)
                    .width(w * 0.142f)
                    .fillMaxHeight(0.82f),
            )
        }

        // the day, left of the clock like the concept (not composed at all once faded out)
        if (showClock || clockAlpha > 0f) Box(
            // Vice City's weather words are longer than a day: right-aligned against the clock instead of centred
            Modifier.align(Alignment.Center).offset(x = if (sacompanion.pda.PdaGame.isViceCity) -w * 0.207f else -w * 0.15f).width(w * 0.2f).alpha(clockAlpha),
            contentAlignment = if (sacompanion.pda.PdaGame.isViceCity) Alignment.CenterEnd else Alignment.Center,
        ) {
            HudText(
                // Vice City has no days: its weather goes here instead
                text = if (sacompanion.pda.PdaGame.isViceCity) WeatherNames.getOrElse(state.weather) { "" } else DayNames[state.gameDay.coerceIn(0, 6)],
                size = (w.value * 0.04f).sp,
                outline = tagOutline,
                futura = true,
                capHeight = w * 0.026f,
            )
        }

        if (showClock || clockAlpha > 0f) Box(
            Modifier
                .align(Alignment.Center)
                .alpha(clockAlpha)
                .offset(x = w * 0.0005f)
                .width(w * 0.189f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(if (classic) listOf(Color(0xFF2E4A80), Color(0xFF1E3566)) else listOf(Color(0xFF484848), Color(0xFF343434))))
                .border(2.dp, if (classic) Color(0xFF3E5E96) else Color(0xFF5B5B5B), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            HudText("%d:%02d".format(state.gameHour, state.gameMinute), (w.value * 0.052f).sp, outline = tagOutline * 1.2f, capHeight = w * 0.039f)
        }

    }
}

/**
 * A glossy rounded tag with a black border, like the LIVE / SET tags in the concept.
 * It is at least [minWidth] wide and stretches to fit a longer label such as PAUSED.
 */
@Composable
private fun Tag(
    label: String,
    color: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    capHeight: Dp,
    outline: Dp,
    sidePadding: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    top: Color? = null,
    bottom: Color? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    val tap = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier
            .fillMaxHeight(0.88f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top ?: lerp(color, Color.White, 0.22f), bottom ?: lerp(color, Color.Black, 0.4f))))
            .border(2.5.dp, Color.Black, shape)
            .then(tap)
            .padding(horizontal = sidePadding),
        contentAlignment = Alignment.Center,
    ) {
        HudText(label, textSize, outline = outline, futura = true, capHeight = capHeight)
    }
}
