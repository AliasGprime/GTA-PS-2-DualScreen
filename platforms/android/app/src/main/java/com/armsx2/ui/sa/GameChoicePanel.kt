package com.armsx2.ui.sa

import android.app.Presentation
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * On a two-screen device (the AYN Thor), the bottom screen describes the game under the focus of the game choice
 * screen. A [Presentation] that never takes the focus, so the pad keeps driving the choice on the top screen.
 */
object GameChoicePanel {
    /** The game under the focus, as an index in [GtaGames.all]; the choice screen keeps it up to date. */
    val pick = mutableIntStateOf(0)
    private var panel: Presentation? = null

    fun show(context: Context) {
        if (panel != null) return
        val activity = context.findActivity() ?: return
        val display = activity.getSystemService(android.hardware.display.DisplayManager::class.java)
            ?.displays?.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY } ?: return
        panel = runCatching { Panel(activity, display).also { it.show() } }.getOrNull()
    }

    fun hide() {
        runCatching { panel?.dismiss() }
        panel = null
    }

    private fun Context.findActivity(): ComponentActivity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is ComponentActivity) return c
            c = c.baseContext
        }
        return null
    }

    private class Panel(private val activity: ComponentActivity, display: Display) : Presentation(activity, display) {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
            setCancelable(false)
            // Compose in a dialog needs the activity's owners on the window
            window?.decorView?.let {
                it.setViewTreeLifecycleOwner(activity)
                it.setViewTreeViewModelStoreOwner(activity)
                it.setViewTreeSavedStateRegistryOwner(activity)
            }
            setContentView(ComposeView(context).apply {
                setViewTreeLifecycleOwner(activity)
                setViewTreeViewModelStoreOwner(activity)
                setViewTreeSavedStateRegistryOwner(activity)
                setContent { GameDescription(GtaGames.all.getOrElse(pick.intValue) { GtaGames.all[0] }) }
            })
        }
    }
}

/** What the bottom screen says about each game. */
private class GameText(
    val year: String,
    val setting: String,
    val hero: String,
    val story: String,
    val playFr: String,
    val playEn: String,
)

@Composable
private fun gameText(g: GtaGame): GameText = when (g.id) {
    "vc" -> GameText(
        year = "2002",
        setting = tr("Vice City, 1986 — inspirée de Miami", "Vice City, 1986 — inspired by Miami"),
        hero = "Tommy Vercetti",
        story = tr(
            "Tout juste sorti de quinze ans de prison, Tommy Vercetti est envoyé par la famille Forelli à Vice City " +
                "pour une transaction de drogue. L'échange tourne à l'embuscade : la marchandise et l'argent " +
                "disparaissent. Pour rembourser ses patrons, Tommy remonte la piste et, de service en trahison, " +
                "bâtit son propre empire dans une ville de néons, de plages et de voitures de sport.",
            "Fresh out of fifteen years in prison, Tommy Vercetti is sent by the Forelli family to Vice City for a " +
                "drug deal. The exchange turns into an ambush: the goods and the money vanish. To pay his bosses " +
                "back, Tommy follows the trail and, favour after betrayal, builds his own empire in a city of neon, " +
                "beaches and sports cars.",
        ),
        playFr = "Achète des commerces qui te rapportent de l'argent, conduis motos, hélicos et bateaux, et roule au son des années 80 sur la radio.",
        playEn = "Buy businesses that earn you money, ride bikes, helicopters and boats, and cruise to the sound of the 80s on the radio.",
    )
    else -> GameText(
        year = "2004",
        setting = tr("L'État de San Andreas, 1992 — trois villes et leurs campagnes", "The state of San Andreas, 1992 — three cities and their countryside"),
        hero = "Carl « CJ » Johnson",
        story = tr(
            "Après cinq ans à Liberty City, CJ revient à Los Santos pour l'enterrement de sa mère. Son quartier de " +
                "Grove Street est en ruine, son gang divisé, et des policiers corrompus le tiennent à leur merci. " +
                "Pour sauver sa famille et reprendre la rue, il traversera tout l'État, de Los Santos à San Fierro " +
                "et Las Venturas.",
            "After five years in Liberty City, CJ comes home to Los Santos for his mother's funeral. His Grove Street " +
                "neighbourhood is falling apart, his gang is split, and corrupt cops have him under their thumb. To " +
                "save his family and take the streets back, he will cross the whole state, from Los Santos to San " +
                "Fierro and Las Venturas.",
        ),
        playFr = "Fais grandir CJ (muscles, endurance, conduite), reprends les territoires des gangs, nage, pilote des avions et explore déserts, forêts et montagnes.",
        playEn = "Grow CJ (muscle, stamina, driving), win back gang territory, swim, fly planes and explore deserts, forests and mountains.",
    )
}

private val PanelAccent = Color(0xFFF2B33D)

@Composable
private fun GameDescription(g: GtaGame) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val back = remember(g.background) {
        runCatching { context.assets.open(g.background).use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()
    }
    val logo = remember(g.logo) {
        runCatching { context.assets.open(g.logo).use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()
    }
    val text = gameText(g)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // laid out for a 480 x 418 dp screen, then scaled to the real one (the Thor's bottom screen is dense)
        val k = minOf(maxWidth.value / 480f, maxHeight.value / 418f)
        val d = { v: Float -> (v * k).dp }
        val t = { v: Float -> (v * k).sp }
        if (back != null) Image(back, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.35f)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0xE6000000)))))
        Column(Modifier.fillMaxSize().padding(horizontal = d(26f), vertical = d(18f))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (logo != null) Image(logo, g.fullTitle, Modifier.height(d(84f)), contentScale = ContentScale.Fit)
                Spacer(Modifier.width(d(16f)))
                Column {
                    Text("GRAND THEFT AUTO", color = Color.White.copy(alpha = 0.8f), fontSize = t(10f), fontWeight = FontWeight.Bold, letterSpacing = t(3f))
                    Text(g.title, color = PanelAccent, fontSize = t(28f), fontWeight = FontWeight.Black)
                    Text("PlayStation 2 · ${text.year} · Rockstar North", color = Color.White.copy(alpha = 0.7f), fontSize = t(10f))
                }
            }
            Spacer(Modifier.height(d(12f)))
            Row(horizontalArrangement = Arrangement.spacedBy(d(8f))) {
                Chip(tr("Lieu", "Setting"), text.setting, k, Modifier.weight(1f, fill = false))
                Chip(tr("Héros", "Hero"), text.hero, k)
            }
            Spacer(Modifier.height(d(12f)))
            Text(tr("L'HISTOIRE", "THE STORY"), color = PanelAccent, fontSize = t(10f), fontWeight = FontWeight.Bold, letterSpacing = t(2f))
            Spacer(Modifier.height(d(3f)))
            Text(text.story, color = Color.White, fontSize = t(12f), lineHeight = t(17f))
            Spacer(Modifier.height(d(10f)))
            Text(tr("À FAIRE", "WHAT YOU DO"), color = PanelAccent, fontSize = t(10f), fontWeight = FontWeight.Bold, letterSpacing = t(2f))
            Spacer(Modifier.height(d(3f)))
            Text(tr(text.playFr, text.playEn), color = Color.White, fontSize = t(12f), lineHeight = t(17f))
            Spacer(Modifier.weight(1f))
            Text(
                tr("Version prise en charge : USA ${g.version} (${g.serial})", "Supported version: USA ${g.version} (${g.serial})") +
                    (if (g.pda) tr("  ·  PDA sur l'écran du bas", "  ·  PDA on the bottom screen") else ""),
                color = Color.White.copy(alpha = 0.6f), fontSize = t(9f),
            )
        }
    }
}

@Composable
private fun Chip(label: String, value: String, k: Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape((6 * k).dp)
    Column(
        modifier.background(Color(0xCC1B0F24), shape).border(1.dp, PanelAccent.copy(alpha = 0.6f), shape)
            .padding(horizontal = (9 * k).dp, vertical = (5 * k).dp),
    ) {
        Text(label.uppercase(), color = PanelAccent, fontSize = (8 * k).sp, fontWeight = FontWeight.Bold, letterSpacing = (1.5f * k).sp)
        Text(value, color = Color.White, fontSize = (11 * k).sp, fontWeight = FontWeight.SemiBold)
    }
}
