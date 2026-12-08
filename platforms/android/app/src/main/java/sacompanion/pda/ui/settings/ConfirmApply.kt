package sacompanion.pda.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import sacompanion.pda.ui.LocalPdaFonts

/**
 * The game's own "Are you sure you want to apply these changes?" screen: all black, the question in the menu font and
 * Yes / No under it. Covers the whole PDA (the top bar too) until one of them is tapped.
 */
@Composable
fun ConfirmApply(onYes: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    val fonts = LocalPdaFonts.current
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            // swallow touches so nothing underneath can be pressed
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        val u = maxHeight / 1080f // one virtual pixel
        val style = TextStyle(
            fontFamily = fonts.menu,
            fontWeight = fonts.menuWeight,
            fontSize = with(LocalDensity.current) { (u * 46f).toSp() },
            letterSpacing = 0.1.em,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = u * 60f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Are you sure you want to apply these changes?", style = style, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(u * 70f))
            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.width(u * 380f).height(u * 100f).clickable(onClick = onYes), contentAlignment = Alignment.Center) {
                    Text("Yes", style = style)
                }
                Box(Modifier.width(u * 380f).height(u * 100f).clickable(onClick = onNo), contentAlignment = Alignment.Center) {
                    Text("No", style = style)
                }
            }
        }
    }
}
