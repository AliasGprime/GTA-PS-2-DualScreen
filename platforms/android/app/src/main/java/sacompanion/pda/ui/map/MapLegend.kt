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

/** What each map icon is called in the legend: the game the PDA is showing. */
internal val LegendNames: Map<Int, String>
    get() = if (sacompanion.pda.PdaGame.isGta3) Gta3LegendNames else if (sacompanion.pda.PdaGame.isLcs) LcsLegendNames else if (sacompanion.pda.PdaGame.isVcs) VcsLegendNames else if (sacompanion.pda.PdaGame.isViceCity) ViceCityLegendNames else SanAndreasLegendNames

/** The order the legend lists things in, for the game the PDA is showing. */
internal val LegendOrder: List<Int>
    get() = if (sacompanion.pda.PdaGame.isGta3) Gta3LegendOrder else if (sacompanion.pda.PdaGame.isLcs) LcsLegendOrder else if (sacompanion.pda.PdaGame.isVcs) VcsLegendOrder else if (sacompanion.pda.PdaGame.isViceCity) ViceCityLegendOrder else SanAndreasLegendOrder

/** GTA III's radar icons (CRadar's sprite numbers; el, ice and liz are the three payphones). */
private val Gta3LegendNames: Map<Int, String> = mapOf(
    LEGEND_PLAYER to "PLAYER POSITION",
    1 to "ASUKA", 2 to "BOMB SHOP", 3 to "CATALINA", 5 to "POLICE", 6 to "DONALD LOVE", 7 to "8-BALL",
    8 to "EL BURRO", 9 to "D-ICE", 10 to "JOEY", 11 to "KENJI", 12 to "PHONE", 13 to "LUIGI", 15 to "RAY",
    16 to "SALVATORE", 17 to "SAVE HOUSE", 18 to "PAY 'N' SPRAY", 19 to "TONI", 20 to "AMMU-NATION",
)

private val Gta3LegendOrder: List<Int> = listOf(
    17, 18, 20, 2, 5,
    LEGEND_PLAYER,
    13, 10, 19, 7, 16, 8, 11, 1, 3, 9, 12, 15, 6,
)

/** Liberty City Stories' radar icons (CRadar's sprite numbers, see PdaGame's LCS_ICONS). */
private val LcsLegendNames: Map<Int, String> = mapOf(
    LEGEND_PLAYER to "PLAYER POSITION",
    16 to "AMMU-NATION", 19 to "SAVE HOUSE", 25 to "PROPERTY", 27 to "PAY 'N' SPRAY", 30 to "PHONE",
    31 to "8-BALL", 32 to "BURNER", 33 to "MA CIPRIANI", 34 to "DONALD LOVE", 35 to "JD O'TOOLE", 36 to "SALVATORE",
    37 to "MARIA", 38 to "MCRAY", 39 to "TOSHIKO", 40 to "VINCENZO", 41 to "BOMB SHOP", 42 to "CLOTHES",
    43 to "PROPERTY", 44 to "RACE", 45 to "POWER-UP",
)

private val LcsLegendOrder: List<Int> = listOf(
    19, 27, 16, 41, 42, 25, 43, 44, 45, 30,
    LEGEND_PLAYER,
    40, 35, 36, 37, 33, 32, 38, 34, 39, 31,
)

/** Vice City Stories' radar icons (CRadar's sprite numbers, see PdaGame's VCS_ICONS). */
private val VcsLegendNames: Map<Int, String> = mapOf(
    LEGEND_PLAYER to "PLAYER POSITION",
    4 to "AMMU-NATION", 5 to "HARDWARE", 6 to "SAVE HOUSE", 7 to "PROPERTY", 8 to "PAY 'N' SPRAY", 9 to "PHONE",
    10 to "BOMB SHOP", 11 to "CLOTHES", 12 to "POWER-UP", 29 to "EMPIRE SITE", 30 to "EMPIRE (DAMAGED)",
    31 to "EMPIRE (BUILDING)", 35 to "BRYAN", 36 to "GONZALEZ", 37 to "LANCE", 38 to "LOUISE", 39 to "MARTY",
    40 to "PHIL", 41 to "RENI", 42 to "DIAZ", 43 to "JERRY", 44 to "MENDEZ", 45 to "UMBERTO", 46 to "PLANE",
    47 to "GUN SHOP", 48 to "STUNT JUMP", 49 to "RAMPAGE", 50 to "BALLOON",
)

private val VcsLegendOrder: List<Int> = listOf(
    6, 8, 4, 47, 5, 10, 11, 7, 29, 30, 31, 12, 48, 49, 50, 46, 9,
    LEGEND_PLAYER,
    37, 38, 39, 40, 41, 42, 43, 44, 45, 35, 36,
)

/** Vice City's radar icons (CRadar's sprite numbers). */
private val ViceCityLegendNames: Map<Int, String> = mapOf(
    LEGEND_PLAYER to "PLAYER POSITION",
    4 to "AVERY", 5 to "MITCH BAKER", 6 to "CORTEZ", 7 to "DIAZ", 8 to "KENT PAUL", 9 to "ROSENBERG",
    10 to "PHIL", 11 to "BIKERS", 12 to "BOATYARD", 13 to "MALIBU CLUB", 14 to "CUBANS", 15 to "FILM STUDIO",
    16 to "AMMU-NATION", 17 to "HAITIANS", 18 to "HARDWARE", 19 to "SAVE HOUSE", 20 to "STRIP CLUB",
    21 to "ICE CREAM", 22 to "KAUFMAN CABS", 23 to "LOVE FIST", 24 to "PRINT WORKS", 25 to "PROPERTY",
    26 to "SUNSHINE AUTOS", 27 to "PAY 'N' SPRAY", 28 to "CLOTHES", 29 to "TOMMY", 30 to "PHONE",
)

private val ViceCityLegendOrder: List<Int> = listOf(
    19, 27, 16, 18, 28, 25, 21, 22, 24, 26, 12, 13, 15, 20, 23, 11, 14, 17, 30,
    LEGEND_PLAYER,
    29, 4, 5, 6, 7, 8, 9, 10,
)

private val SanAndreasLegendNames: Map<Int, String> = mapOf(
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
private val SanAndreasLegendOrder: List<Int> = listOf(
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
