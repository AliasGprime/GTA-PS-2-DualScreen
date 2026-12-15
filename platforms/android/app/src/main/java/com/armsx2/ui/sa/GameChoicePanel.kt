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
    /** The game under the focus, as an index in [GtaGames.choice]; the choice screen keeps it up to date. */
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
                setContent { GameDescription(GtaGames.choice.getOrElse(pick.intValue) { GtaGames.choice[0] }) }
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
    val studio: String = "Rockstar North",
)

@Composable
private fun gameText(g: GtaGame): GameText = when (g.id) {
    "iii" -> GameText(
        year = "2001",
        setting = tr("Liberty City, 2001 — inspirée de New York", "Liberty City, 2001 — inspired by New York"),
        hero = "Claude",
        story = tr(
            "Pendant un braquage de banque, Claude est trahi et laissé pour mort par sa complice et petite amie, " +
                "Catalina. Arrêté puis libéré lors de l'attaque de son convoi de prisonniers, il se retrouve seul " +
                "à Liberty City. De la Mafia aux Yakuzas, il travaille pour qui paie, d'un quartier à l'autre, " +
                "jusqu'à retrouver Catalina.",
            "During a bank robbery, Claude is betrayed and left for dead by his partner and girlfriend, Catalina. " +
                "Arrested, then freed when his prison convoy is attacked, he finds himself alone in Liberty City. " +
                "From the Mafia to the Yakuza, he works for whoever pays, district after district, until he finds " +
                "Catalina again.",
        ),
        playFr = "Le premier GTA en 3D : trois îles à ouvrir une à une, des missions pour les gangs de la ville, et la radio de Liberty City.",
        playEn = "The first 3D GTA: three islands to open one by one, jobs for the city's gangs, and Liberty City's radio.",
    )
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
    "lcs" -> GameText(
        year = "2006",
        setting = tr("Liberty City, 1998 — trois ans avant GTA III", "Liberty City, 1998 — three years before GTA III"),
        hero = "Toni Cipriani",
        story = tr(
            "Après des années à se cacher pour avoir tué un homme d'une autre famille, Toni Cipriani revient à " +
                "Liberty City et se remet au service de Salvatore Leone. La guerre éclate entre les familles de la " +
                "Mafia, et Toni doit faire ses preuves auprès du Don, et de sa mère, pour monter dans la famille.",
            "After years in hiding for killing a made man, Toni Cipriani comes back to Liberty City and goes back to " +
                "work for Salvatore Leone. War breaks out between the Mafia families, and Toni has to prove himself " +
                "to the Don, and to his mother, to rise in the family.",
        ),
        playFr = "Retrouve les trois îles de GTA III avant leurs changements, avec des motos, des missions pour la famille Leone et une nouvelle radio.",
        playEn = "Find GTA III's three islands as they were before, with bikes, jobs for the Leone family and new radio stations.",
        studio = "Rockstar Leeds",
    )
    "vcs" -> GameText(
        year = "2007",
        setting = tr("Vice City, 1984 — deux ans avant Vice City", "Vice City, 1984 — two years before Vice City"),
        hero = "Victor Vance",
        story = tr(
            "Soldat à Fort Baxter, Victor Vance est renvoyé de l'armée après avoir été entraîné par son sergent " +
                "dans un trafic. Seul dans Vice City avec son frère Lance, il se lance dans les affaires et bâtit " +
                "un empire criminel, entre gangs rivaux et trafiquants.",
            "A soldier at Fort Baxter, Victor Vance is thrown out of the army after his sergeant drags him into a " +
                "smuggling deal. Alone in Vice City with his brother Lance, he goes into business and builds a " +
                "criminal empire among rival gangs and traffickers.",
        ),
        playFr = "Prends les commerces de la ville pour bâtir ton empire, vole en hélico, file en jet-ski et roule au son des années 80.",
        playEn = "Take over the city's businesses to build your empire, fly helicopters, ride jet skis and cruise to the sound of the 80s.",
        studio = "Rockstar Leeds",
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
                    Text("PlayStation 2 · ${text.year} · ${text.studio}", color = Color.White.copy(alpha = 0.7f), fontSize = t(10f))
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
                if (g.upcoming) tr("Bientôt dans GTA - PS 2 DualScreen", "Coming later to GTA - PS 2 DualScreen")
                else tr("Versions prises en charge : ${SaLauncher.versionLabels(g)}", "Supported versions: ${SaLauncher.versionLabels(g)}") +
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
