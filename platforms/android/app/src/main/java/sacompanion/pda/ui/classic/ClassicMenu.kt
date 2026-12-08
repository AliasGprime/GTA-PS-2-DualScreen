package sacompanion.pda.ui.classic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sacompanion.pda.domain.CjStats
import sacompanion.pda.ui.LocalPdaFonts
import sacompanion.pda.ui.PdaFontSet
import sacompanion.pda.ui.ditheredGradient
import java.util.Locale

// Colours measured on the Classic stats concept
private val RowDark = Color(0xFF000000)
private val RowLight = Color(0xFF111111)
private val ButtonTop = Color(0xFFC43A33)
private val ButtonMid = Color(0xFF8E1B17)
private val ButtonBottom = Color(0xFF6A0F0D)

/** One row of a Classic menu: the name on the left and whatever goes on the right (a value, a button ...). */
class ClassicRow(
    val label: String,
    val onClick: (() -> Unit)? = null,
    val leading: (@Composable () -> Unit)? = null,
    val trailing: @Composable () -> Unit = {},
)

/** Sizes the rows and their controls share, handed down by [ClassicMenuScreen]. */
class ClassicMenuMetrics(val rowHeight: Dp, val valueStyle: TextStyle)

internal val LocalClassicMenu = compositionLocalOf<ClassicMenuMetrics?> { null }

// Shares of the available height (measured on the Classic concepts)
internal const val CLASSIC_BAND = 0.1335f
internal const val CLASSIC_LINE = 0.012f
internal const val CLASSIC_STRIP = 0.03f
internal const val CLASSIC_ROW = 0.1846f

/** Text in URW Gothic Demi whose capital letters are [cap] tall, with the drop shadow of the concepts. */
internal fun classicStyle(fonts: PdaFontSet, density: Density, cap: Dp, shadowBase: Dp): TextStyle = with(density) {
    TextStyle(
        fontFamily = fonts.urw,
        fontWeight = fonts.urwWeight,
        fontSize = (cap / fonts.urwCap).toSp(),
        color = Color.White,
        shadow = Shadow(Color.Black, Offset((shadowBase * 0.0035f).toPx(), (shadowBase * 0.0035f).toPx()), 0f),
    )
}

/**
 * The Classic look of the Stats and Settings screens (assets/fonts/urw.otf, URW Gothic Demi): a blue title band
 * under the top bar, then plain black / dark-grey rows that scroll, a red scroll bar, and a navy strip at the bottom.
 * Every size is a share of the available height, so it keeps its look on any screen.
 */
@Composable
fun ClassicMenuScreen(title: String, rows: List<ClassicRow>, modifier: Modifier = Modifier) {
    val fonts = LocalPdaFonts.current
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val h = maxHeight
        val w = maxWidth
        val rowHeight = h * CLASSIC_ROW
        val labelStyle = classicStyle(fonts, density, rowHeight * 0.23f, h)
        val titleStyle = classicStyle(fonts, density, h * CLASSIC_BAND * 0.46f, h)
        CompositionLocalProvider(LocalClassicMenu provides ClassicMenuMetrics(rowHeight, labelStyle)) {
            Column(Modifier.fillMaxSize()) {
                ClassicTitleBand(title, h * CLASSIC_BAND, titleStyle)
                ClassicBandLine(h * CLASSIC_LINE)
                ClassicRowList(rows, rowHeight, labelStyle, w, Modifier.weight(1f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(h * CLASSIC_STRIP)
                        .background(Brush.verticalGradient(listOf(Color(0xFF262F40), Color(0xFF1F2543), Color(0xFF090832)))),
                )
            }
        }
    }
}

/** The blue title band: a lighter top half that fades up from deep blue, a flat blue lower half; [action] sits on top of it. */
@Composable
internal fun ClassicTitleBand(title: String, bandHeight: Dp, titleStyle: TextStyle, modifier: Modifier = Modifier, titleDrop: Dp = bandHeight * 0.07f, action: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.fillMaxWidth().height(bandHeight)) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(0.51f)
                    .ditheredGradient(0f to Color(0xFF062F62), 1f to Color(0xFF345E8D)),
            )
            Box(Modifier.fillMaxWidth().weight(0.49f).background(Color(0xFF174071)))
        }
        Text(title, style = titleStyle, maxLines = 1, modifier = Modifier.align(Alignment.Center).offset(y = titleDrop))
        action()
    }
}

/** The thin dark line under the title band. */
@Composable
internal fun ClassicBandLine(height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(listOf(Color(0xFF020923), Color(0xFF0C0C0F)))),
    )
}

/** The scrolling rows with their red scroll bar. [listWidth] is the width of this list, for the side margins. */
@Composable
internal fun ClassicRowList(rows: List<ClassicRow>, rowHeight: Dp, labelStyle: TextStyle, listWidth: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            rows.forEachIndexed { i, row ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .background(if (i % 2 == 0) RowDark else RowLight)
                        .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier),
                ) {
                    Row(
                        Modifier.align(Alignment.CenterStart).padding(start = listWidth * 0.035f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val leading = row.leading
                        if (leading != null) {
                            leading()
                            Spacer(Modifier.width(rowHeight * 0.18f))
                        }
                        Text(
                            row.label,
                            style = labelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = listWidth * 0.5f),
                        )
                    }
                    Box(Modifier.align(Alignment.CenterEnd).padding(end = listWidth * 0.10f)) { row.trailing() }
                }
            }
        }
        // scroll bar, only when the list is longer than the screen
        if (scroll.maxValue > 0) {
            val total = with(density) { scroll.maxValue.toDp() } + viewport
            val thumb = viewport * (viewport / total)
            val travel = viewport - thumb
            val frac = scroll.value.toFloat() / scroll.maxValue
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = listWidth * 0.006f)
                    .width(listWidth * 0.014f)
                    .height(viewport)
                    .background(Color(0xFF1A1A1A)),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = listWidth * 0.006f)
                    .offset(y = travel * frac)
                    .width(listWidth * 0.014f)
                    .height(thumb)
                    .background(Brush.horizontalGradient(listOf(ButtonTop, ButtonBottom))),
            )
        }
    }
}

/** The blue triangle that marks a row which opens a list. */
@Composable
fun ClassicArrowRight(extent: Dp) {
    Canvas(Modifier.size(extent)) {
        val p = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(0f, size.height)
            close()
        }
        drawPath(p, Color(0xFF4A72D8))
    }
}

/** Plain white text on the right of a row (a stat, a status). */
@Composable
fun ClassicValueText(text: String) {
    val m = LocalClassicMenu.current ?: return
    Text(text, style = m.valueStyle, maxLines = 1)
}

/** The red rounded button of the game's own settings (ON / OFF, OPEN ...). */
@Composable
fun ClassicButton(text: String, onClick: () -> Unit) {
    val m = LocalClassicMenu.current ?: return
    val shape = RoundedCornerShape(m.rowHeight * 0.06f)
    Box(
        Modifier
            .height(m.rowHeight * 0.5f)
            .widthIn(min = m.rowHeight * 0.95f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ButtonTop, ButtonMid, ButtonBottom)))
            .border(2.dp, Color.Black, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = m.rowHeight * 0.12f),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = m.valueStyle, maxLines = 1)
    }
}

/** Minus, a value and plus, like the game's Microphone Sensitivity row. */
@Composable
fun ClassicStepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val m = LocalClassicMenu.current ?: return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(m.rowHeight * 0.2f)) {
        ClassicRoundButton(m.rowHeight * 0.46f, plus = false, onClick = onMinus)
        Box(Modifier.widthIn(min = m.rowHeight * 0.55f), contentAlignment = Alignment.Center) {
            Text(value, style = m.valueStyle, maxLines = 1)
        }
        ClassicRoundButton(m.rowHeight * 0.46f, plus = true, onClick = onPlus)
    }
}

@Composable
fun ClassicRoundButton(diameter: Dp, plus: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(ButtonTop, ButtonMid, ButtonBottom)))
            .border(2.dp, Color.Black, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension * 0.22f
            val sw = size.minDimension * 0.11f
            drawLine(Color.White, Offset(c.x - r, c.y), Offset(c.x + r, c.y), sw, StrokeCap.Round)
            if (plus) drawLine(Color.White, Offset(c.x, c.y - r), Offset(c.x, c.y + r), sw, StrokeCap.Round)
        }
    }
}

/** Classic Stats: the six stats and the four skills as plain rows with a percentage, like the concept ("--" only when the game does not send the skills). */
@Composable
fun ClassicStats(stats: CjStats, modifier: Modifier = Modifier) {
    fun pct(v: Float?) = if (v == null) "--" else String.format(Locale.US, "%.1f%%", v)
    val rows = listOf<Pair<String, Float?>>(
        "Respect" to stats.respect,
        "Stamina" to stats.stamina,
        "Muscle" to stats.muscle,
        "Fat" to stats.fat,
        "Sex Appeal" to stats.sexAppeal,
        "Lung Capacity" to stats.lungCapacity,
        "Driving Skill" to stats.drivingSkill,
        "Flying Skill" to stats.flyingSkill,
        "Bike Skill" to stats.bikeSkill,
        "Cycling Skill" to stats.cyclingSkill,
    ).map { (label, value) -> ClassicRow(label) { ClassicValueText(pct(value)) } }
    ClassicMenuScreen("Stats", rows, modifier)
}
