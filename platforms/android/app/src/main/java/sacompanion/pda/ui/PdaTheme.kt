package sacompanion.pda.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** Palette taken from the concept art: charcoal panels, white text, red accents. */
object PdaColors {
    val Case = Color(0xFF000000)        // outer shell behind the frame
    val PanelTop = Color(0xFF34363A)    // top of the screen gradient
    val Panel = Color(0xFF232427)       // bottom of the screen gradient
    val PanelRaised = Color(0xFF3A3D41)
    val Border = Color(0xFF55595E)
    val Red = Color(0xFFC62828)         // tags, selection, switches
    val Player = Color(0xFFFFFFFF)      // player arrow on the radar
    val Health = Color(0xFF4A9E57)      // left half of the map ring
    val Armor = Color(0xFF4A9BFF)       // right half of the map ring
    val GaugeEmpty = Color(0xFF4E4E55)  // unfilled part of the ring (gray)
    val Gold = Color(0xFFE8C55A)        // wanted stars, respect
    val TextMain = Color(0xFFF2F2F2)
    val TextDim = Color(0xFF9A9EA3)
}

@Composable
fun PdaTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPdaFonts provides rememberPdaFonts()) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = PdaColors.Red,
            background = PdaColors.Panel,
            surface = PdaColors.Panel,
            onSurface = PdaColors.TextMain,
        ),
        content = content,
    )
    }
}
