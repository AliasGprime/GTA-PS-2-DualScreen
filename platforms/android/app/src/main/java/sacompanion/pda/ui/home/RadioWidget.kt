package sacompanion.pda.ui.home

import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.RadioStations
import sacompanion.pda.ui.HudText
import sacompanion.pda.ui.rememberAssetImage

/** Width / height of assets/ui/radio_frame.webp. */
const val RADIO_ASPECT = 2.5f

// Where the parts sit in radio_frame.webp, as fractions of its width and height (measured on the picture)
private const val HOLE_CX = 0.2029f
private const val HOLE_CY = 0.4972f
private const val HOLE_D = 0.3020f      // diameter, as a fraction of the width
private const val LEFT_CX = 0.4982f
private const val LEFT_CY = 0.7112f
private const val RIGHT_CX = 0.8695f
private const val RIGHT_CY = 0.6994f
private const val BUTTON_R = 0.085f     // tap radius, as a fraction of the width

/**
 * The car radio, used by both themes: the picture assets/ui/radio_frame.webp (a ring on the left, a panel with a red
 * previous / next button on either side of a little radio) with the station logo showing through the ring.
 * Give it [RADIO_ASPECT] as its shape (see HomeScreen).
 */
@Composable
fun RadioWidget(
    station: Int,
    widthDp: Float,
    onSetRadio: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scanner: Boolean = false,
    flashing: Boolean = false,
) {
    val frame = rememberAssetImage("ui/radio_frame.webp")
    val picture = if (sacompanion.pda.PdaGame.isViceCity && !scanner)
        androidx.compose.runtime.remember(station) { sacompanion.pda.PdaGame.viceCityImage("radio/$station.png") }
    else rememberAssetImage(if (scanner) "radio/police.webp" else "radio/$station.webp")
    // siren on: the scanner icon's background cuts between blue and red at the same speed as the wanted-level sky (SkyBackground)
    var redPhase by remember { mutableStateOf(false) }
    LaunchedEffect(flashing) {
        redPhase = false
        while (flashing) {
            delay(470)
            redPhase = !redPhase
        }
    }
    val flash = if (flashing) (if (redPhase) Color(0xFFE01818) else Color(0xFF1840E0)) else Color.Black
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight

        // the station logo, in the ring's hole (the ring is drawn on top of it)
        val holeD = w * HOLE_D
        Box(
            Modifier
                .offset(w * HOLE_CX - holeD / 2, h * HOLE_CY - holeD / 2)
                .size(holeD)
                .clip(CircleShape)
                .background(flash),
            contentAlignment = Alignment.Center,
        ) {
            if (picture != null && scanner) {
                // the scanner icon is white on black: tint it so the flash colour shows through
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = if (flashing) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                        1f, 0f, 0f, 0f, 0f,
                        0f, 1f, 0f, 0f, 0f,
                        0f, 0f, 1f, 0f, 0f,
                        1f, 1f, 1f, 0f, 0f, // alpha = brightness, so the black background of the icon turns see-through
                    ))) else null,
                )
            } else if (picture != null) {
                // Fit (not Crop) so the whole logo shows; the shrink keeps the corners of wide logos inside the circle
                Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.8f))
            } else {
                Box(
                    Modifier.fillMaxSize(0.92f).clip(CircleShape).background(Color(0xFF2F8FD8)),
                    contentAlignment = Alignment.Center,
                ) {
                    HudText(stationInitials(station), (widthDp * 0.05f).sp, outline = 2.dp)
                }
            }
        }

        if (frame != null) {
            Image(bitmap = frame, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        }

        // tap zones over the two red buttons
        val r = w * BUTTON_R
        Box(
            Modifier
                .offset(w * LEFT_CX - r, h * LEFT_CY - r)
                .size(r * 2)
                .clip(CircleShape)
                .clickable { onSetRadio(RadioStations.previous(station)) },
        )
        Box(
            Modifier
                .offset(w * RIGHT_CX - r, h * RIGHT_CY - r)
                .size(r * 2)
                .clip(CircleShape)
                .clickable { onSetRadio(RadioStations.next(station)) },
        )
    }
}

private fun stationInitials(station: Int): String {
    val name = RadioStations.name(station)
    if (station == 12) return "OFF"
    val letters = name.split(' ', '-').filter { it.isNotEmpty() }.map { it.first().uppercaseChar() }
    return letters.take(3).joinToString("").ifEmpty { "?" }
}
