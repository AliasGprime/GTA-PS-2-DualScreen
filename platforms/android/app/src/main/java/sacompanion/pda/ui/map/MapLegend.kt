package sacompanion.pda.ui.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.ui.HudText

/** Icon number used for the player's own arrow (the game has no blip for it). */
internal const val LEGEND_PLAYER = -1

/** What each map icon is called in the legend. */
internal val LegendNames: Map<Int, String> = mapOf(
    LEGEND_PLAYER to "PLAYER POSITION",
    5 to "AIRSTRIP", 6 to "AMMU-NATION", 7 to "BARBER", 8 to "BIG SMOKE", 9 to "BOATYARD",
    10 to "BURGER SHOT", 11 to "QUARRY", 12 to "CATALINA", 13 to "CESAR", 14 to "CLUCKIN' BELL",
    15 to "CJ", 16 to "CRASH", 17 to "DINER", 18 to "EMMET", 19 to "ENEMY ATTACK", 20 to "FIRE",
    21 to "GIRLFRIEND", 22 to "HOSPITAL", 23 to "LOCO SYNDICATE", 24 to "MADD DOGG", 25 to "CASINO",
    26 to "MCSTRAP", 27 to "MOD GARAGE", 28 to "OG LOC", 29 to "PIZZA", 30 to "POLICE",
    31 to "PROPERTY FOR SALE", 32 to "PROPERTY NOT AVAILABLE", 33 to "RACE", 34 to "RYDER",
    35 to "SAFE HOUSE", 36 to "SCHOOL", 37 to "MYSTERY", 38 to "SWEET", 39 to "TATTOO",
    40 to "THE TRUTH", 41 to "WAYPOINT", 42 to "TORENO", 43 to "TRIADS", 44 to "TRIADS CASINO",
    45 to "CLOTHES", 46 to "WOOZIE", 47 to "ZERO", 48 to "DISCO", 49 to "BAR", 50 to "RESTAURANT",
    51 to "TRUCKING", 52 to "CASH", 53 to "CHECKPOINT", 54 to "GYM", 55 to "IMPOUND",
    57 to "RUNWAY", 58 to "GANG", 59 to "GANG", 60 to "GANG", 61 to "GANG", 62 to "GANG",
    63 to "PAY 'N' SPRAY",
)

/** The order the legend lists things in: places first, then the player, then people and the waypoint. */
internal val LegendOrder: List<Int> = listOf(
    33, 35, 63, 31, 32, 22, 30, 6, 7, 39, 27, 45, 54, 10, 14, 29, 17, 48, 49, 50, 21, 36, 51, 52,
    53, 55, 57, 5, 9, 11, 25, 44, 37, 58, 59, 60, 61, 62, 19, 20, 16,
    LEGEND_PLAYER,
    15, 8, 12, 13, 18, 23, 24, 26, 28, 34, 38, 40, 42, 43, 46, 47, 41,
)

/** At most this many entries are listed: two columns of seven. Only icons that are really on the map are listed. */
internal const val LEGEND_MAX = 14

/** Entries per column. */
internal const val LEGEND_COLUMN = 7

/**
 * The map legend: the icons that are on the part of the map you are looking at, with their names,
 * in columns of seven. [unit] is the stage width, so the legend scales with the screen.
 */
@Composable
internal fun MapLegend(
    entries: List<Int>,
    icons: Map<Int, ImageBitmap>,
    unit: Dp,
    modifier: Modifier = Modifier,
) {
    val classic = sacompanion.pda.ui.LocalClassicTheme.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(unit * 0.035f), verticalAlignment = Alignment.Bottom) {
        entries.chunked(LEGEND_COLUMN).forEach { column ->
            Column(verticalArrangement = Arrangement.spacedBy(unit * 0.006f)) {
                column.forEach { id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = icons[id]
                        if (icon != null) {
                            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(unit * 0.03f))
                        } else {
                            Spacer(Modifier.size(unit * 0.03f))
                        }
                        Spacer(Modifier.width(unit * 0.008f))
                        HudText(
                            text = LegendNames[id].orEmpty(),
                            size = (unit.value * 0.017f).sp,
                            color = if (classic) Color(0xFF8FBBFF) else Color(0xFFDCE3FF),
                            outline = unit * 0.0026f,
                            menu = true,
                            capHeight = unit * 0.0145f,
                        )
                    }
                }
            }
        }
    }
}
