package sacompanion.pda.ui.stats

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.CjStats
import sacompanion.pda.ui.HudText
import sacompanion.pda.ui.LocalClassicTheme
import sacompanion.pda.ui.classic.ClassicStats
import sacompanion.pda.ui.rememberAssetImage
import kotlin.math.roundToInt

private val BarTrack = Color(0xFF0B0B0B)
private val BarOutline = Color(0xFFE8E8E8)
private val BarFill = Color(0xFF8ECB8E)

/**
 * Carl's stats like the new concept: the dark map behind, the "Stats" title, then one row per stat with its name on the
 * left and a pill-shaped bar with the percentage on the right. The rows are laid out over the whole area, in the same
 * proportions as the concept.
 * The four skills (driving, flying, bike, cycling) come from the game and show 0% when the game reports 0; "--" only
 * when the game does not send them (old plugin).
 */
@Composable
fun StatsScreen(stats: CjStats, modifier: Modifier = Modifier) {
    // Classic has its own plain list (ui/classic/ClassicMenu.kt)
    if (LocalClassicTheme.current) {
        ClassicStats(stats, modifier)
        return
    }
    // the order and the spelling of the concept; null = the game does not send this value (shows "--")
    val rows: List<Pair<String, Float?>> = listOf(
        "FAT" to stats.fat,
        "STAMINA" to stats.stamina,
        "Respect" to stats.respect,
        "Lung Capacity" to stats.lungCapacity,
        "Sex Appeal" to stats.sexAppeal,
        "Muscle" to stats.muscle,
        "Driving Skill" to stats.drivingSkill,
        "Flying Skill" to stats.flyingSkill,
        "Bike Skill" to stats.bikeSkill,
        "Cycling Skill" to stats.cyclingSkill,
    )
    val map = rememberAssetImage("pause/bg.webp")
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val w = maxWidth
        val h = maxHeight

        // the dark map, fading to black at the bottom
        if (map != null) {
            Image(bitmap = map, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to Color(0x66000000), 0.65f to Color(0x99000000), 0.92f to Color.Black)),
        )

        val rowGap = h * 0.071f          // distance between the rows
        val labelX = w * 0.11f
        val barW = w * 0.30f
        val barX = w * 0.90f - barW
        val barH = rowGap * 0.40f
        val outline = barH * 0.07f
        val pill = RoundedCornerShape(percent = 50)
        val flatEnd = RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50, topEndPercent = 0, bottomEndPercent = 0)

        Box(Modifier.offset(x = labelX, y = h * 0.103f - rowGap * 0.46f)) {
            HudText("Stats", (w.value * 0.1f).sp, outline = w * 0.002f, gothic = true, capHeight = rowGap * 0.9f)
        }

        rows.forEachIndexed { i, (label, value) ->
            val centreY = h * 0.197f + rowGap * i
            val labelW = barX - labelX - w * 0.02f
            Box(
                Modifier
                    .offset(x = labelX, y = centreY - rowGap / 2)
                    .size(labelW, rowGap),
                contentAlignment = Alignment.CenterStart,
            ) {
                HudText(label, 16.sp, outline = 0.5.dp, menu = true, capHeight = rowGap * 0.33f, maxWidth = labelW)
            }
            Box(
                Modifier
                    .offset(x = barX, y = centreY - barH / 2)
                    .size(barW, barH)
                    .clip(pill)
                    .background(BarTrack)
                    .border(outline, BarOutline, pill),
            ) {
                if (value != null) {
                    Box(Modifier.fillMaxSize().padding(outline)) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                                .clip(flatEnd)
                                .background(BarFill),
                        )
                    }
                }
                Box(Modifier.fillMaxSize().padding(end = barH * 0.35f), contentAlignment = Alignment.CenterEnd) {
                    HudText(
                        if (value != null) "${value.roundToInt()}%" else "--",
                        12.sp,
                        outline = 0.5.dp,
                        futura = true,
                        capHeight = barH * 0.55f,
                    )
                }
            }
        }
    }
}
