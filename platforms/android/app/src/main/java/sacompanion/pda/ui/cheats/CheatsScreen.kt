package sacompanion.pda.ui.cheats

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.armsx2.ui.sa.tr
import kotlinx.coroutines.delay
import sacompanion.pda.ui.HudText
import sacompanion.pda.ui.LocalClassicTheme
import sacompanion.pda.ui.LocalPdaFonts

/** One cheat: the word the bridge knows (it holds the matching PS2 button sequence) and what it does. */
private class Cheat(val word: String, val fr: String, val en: String) {
    /** The word shown under the name: San Andreas' PC code; Vice City's internal VC_ words are not shown. */
    val shown: String get() = if (word.startsWith("VC") || word.startsWith("G3") || word.startsWith("LC")) "" else word
}

private class Group(val fr: String, val en: String, val cheats: List<Cheat>)

// Each word must be in the bridge's table (pcsx2/SACompanion.cpp, LoadCheats), which types the PS2 code on pad 1.
private val GROUPS = listOf(
    Group("Joueur", "Player", listOf(
        Cheat("HESOYAM", "Santé, armure et 250 000 \$", "Health, armour and \$250,000"),
        Cheat("BAGUVIX", "Santé infinie", "Infinite health"),
        Cheat("CVWKXAM", "Souffle infini sous l'eau", "Infinite lung capacity"),
        Cheat("BUFFMEUP", "Muscles au maximum", "Max muscle"),
        Cheat("BTCDBCB", "Graisse au maximum", "Max fat"),
        Cheat("KVGYZQK", "Maigre", "Skinny"),
        Cheat("OGXSDAG", "Respect au maximum", "Max respect"),
        Cheat("EHIBXQS", "Sex-appeal au maximum", "Max sex appeal"),
        Cheat("NATURALTALENT", "Conduite et pilotage au maximum", "Max vehicle skills"),
        Cheat("IAVENJQ", "Super coup de poing", "Super punch"),
        Cheat("KANGAROO", "Méga saut", "Mega jump"),
        Cheat("CJPHONEHOME", "Bunny hop géant (vélo)", "Huge bunny hop"),
        Cheat("MUNASEF", "Mode adrénaline", "Adrenaline mode"),
        Cheat("AIYPWZQP", "Parachute", "Parachute"),
        Cheat("YECGAA", "Jetpack", "Jetpack"),
        Cheat("SZCMAWO", "Suicide", "Suicide"),
    )),
    Group("Armes", "Weapons", listOf(
        Cheat("LXGIWYL", "Armes, lot 1 (voyou)", "Weapon set 1 (thug)"),
        Cheat("KJKSZPJ", "Armes, lot 2 (pro)", "Weapon set 2 (professional)"),
        Cheat("UZUMYMW", "Armes, lot 3 (fou furieux)", "Weapon set 3 (nutter)"),
        Cheat("PROFESSIONALKILLER", "Toutes les armes au niveau tueur à gages", "Hitman level for all weapons"),
        Cheat("WANRLTW", "Munitions infinies", "Infinite ammo"),
    )),
    Group("Police", "Wanted level", listOf(
        Cheat("OSRBLHH", "Recherche +2 étoiles", "Wanted level +2 stars"),
        Cheat("ASNAEB", "Effacer la recherche", "Clear wanted level"),
        Cheat("AEZAKMI", "Jamais recherché", "Never wanted"),
        Cheat("LJSPQK", "Six étoiles", "Six stars"),
    )),
    Group("Véhicules", "Vehicles", listOf(
        Cheat("AIWPRTON", "Char Rhino", "Rhino tank"),
        Cheat("JUMPJET", "Avion Hydra", "Hydra jet"),
        Cheat("OHDUDE", "Hélicoptère Hunter", "Hunter helicopter"),
        Cheat("KGGGDKP", "Aéroglisseur Vortex", "Vortex hovercraft"),
        Cheat("URKQSRK", "Avion de voltige", "Stunt plane"),
        Cheat("AGBDLCID", "Monster truck", "Monster truck"),
        Cheat("AKJJYGLC", "Quad", "Quad"),
        Cheat("KRIJEBR", "Limousine Stretch", "Stretch"),
        Cheat("CQZIJMB", "Bloodring Banger", "Bloodring Banger"),
        Cheat("VPJTQWV", "Voiture de course Hotring", "Hotring racer"),
        Cheat("RZHSUEW", "Voiturette de golf", "Caddy"),
        Cheat("AMOMHRER", "Camion-citerne", "Tanker truck"),
        Cheat("EEGCYXT", "Bulldozer", "Dozer"),
        Cheat("AQTBCODX", "Corbillard Romero", "Romero hearse"),
        Cheat("UBHYZHQ", "Camion-poubelle", "Trashmaster"),
        Cheat("CPKTNWT", "Faire exploser toutes les voitures", "Blow up all cars"),
        Cheat("PGGOMOY", "Tenue de route parfaite", "Perfect handling"),
        Cheat("RIPAZHA", "Voitures volantes", "Cars fly"),
        Cheat("AFSNMSMW", "Bateaux volants", "Boats fly"),
        Cheat("WHEELSONLYPLEASE", "Voitures invisibles (roues seules)", "Invisible cars (wheels only)"),
        Cheat("VKYPQCF", "Taxis avec nitro", "Taxis have nitro"),
    )),
    Group("Circulation et piétons", "Traffic and people", listOf(
        Cheat("ZEIIVG", "Feux toujours verts", "All green lights"),
        Cheat("YLTEICZ", "Conducteurs agressifs", "Aggressive drivers"),
        Cheat("LLQPFBN", "Voitures roses", "Pink traffic"),
        Cheat("IOWDLAC", "Voitures noires", "Black traffic"),
        Cheat("STATEOFEMERGENCY", "Émeute", "Riot"),
        Cheat("FOOOXFT", "Piétons armés", "Everyone is armed"),
        Cheat("SJMAHPE", "Recruter n'importe qui (9 mm)", "Recruit anyone (9mm)"),
        Cheat("MROEMZH", "Gangs partout", "Gang members everywhere"),
        Cheat("ASBHGRB", "Des Elvis partout", "Elvis is everywhere"),
        Cheat("CIKGCGX", "Fête à la plage", "Beach party"),
    )),
    Group("Météo et temps", "Weather and time", listOf(
        Cheat("AFZLLQLL", "Ensoleillé", "Sunny"),
        Cheat("ICIKPYH", "Très ensoleillé", "Very sunny"),
        Cheat("ALNSFMZO", "Nuageux", "Overcast"),
        Cheat("AUIFRVQS", "Pluie", "Rain"),
        Cheat("CFVFGMJ", "Brouillard", "Fog"),
        Cheat("CWJXUOC", "Tempête de sable", "Sandstorm"),
        Cheat("XJVSNAJ", "Toujours minuit", "Always midnight"),
        Cheat("OFVIAC", "Ciel orange (21 h)", "Orange sky (9 pm)"),
        Cheat("YSOHNUL", "Horloge plus rapide", "Faster clock"),
        Cheat("SPEEDITUP", "Jeu plus rapide", "Faster gameplay"),
        Cheat("SLOWITDOWN", "Jeu plus lent", "Slower gameplay"),
    )),
)

// Vice City: the bridge types the original PS2 codes (VC... words in its table). The weather has no PS2 code
// in the list used: VCWEATHER<n> makes the bridge set it directly.
// Liberty City Stories: the bridge types the PS2 codes read from the game (LC... words). Weather: LCWEATHER<n>, set directly.
private val LCS_GROUPS = listOf(
    Group("Toni", "Toni", listOf(
        Cheat("LCHEALTH", "Santé au maximum", "Full health"),
        Cheat("LCARMOUR", "Armure au maximum", "Full armour"),
        Cheat("LCMONEY", "Argent (+250 000 \$)", "Money (+\$250,000)"),
    )),
    Group("Armes", "Weapons", listOf(
        Cheat("LCWEAPONS1", "Armes, lot 1", "Weapon set 1"),
        Cheat("LCWEAPONS2", "Armes, lot 2", "Weapon set 2"),
        Cheat("LCWEAPONS3", "Armes, lot 3", "Weapon set 3"),
    )),
    Group("Police", "Police", listOf(
        Cheat("LCWANTEDUP", "Recherche +2 étoiles", "Wanted level +2 stars"),
        Cheat("LCWANTEDDOWN", "Effacer la recherche", "Clear wanted level"),
    )),
    Group("Véhicules", "Vehicles", listOf(
        Cheat("LCTANK", "Char Rhino", "Rhino tank"),
    )),
    Group("Météo", "Weather", listOf(
        Cheat("LCWEATHER0", "Ensoleillé", "Sunny"),
        Cheat("LCWEATHER1", "Nuageux", "Cloudy"),
        Cheat("LCWEATHER2", "Pluie", "Rain"),
        Cheat("LCWEATHER3", "Brouillard", "Fog"),
        Cheat("LCWEATHER4", "Grand soleil", "Extra sunny"),
    )),
)

// Vice City Stories: the bridge types the PS2 codes read from the game (VS... words). Weather: VSWEATHER<n>, set directly.
private val VCS_GROUPS = listOf(
    Group("Vic", "Vic", listOf(
        Cheat("VSHEALTH", "Santé au maximum", "Full health"),
        Cheat("VSARMOUR", "Armure au maximum", "Full armour"),
        Cheat("VSMONEY", "Argent (+250 000 \$)", "Money (+\$250,000)"),
    )),
    Group("Armes", "Weapons", listOf(
        Cheat("VSWEAPONS1", "Armes, lot 1", "Weapon set 1"),
        Cheat("VSWEAPONS2", "Armes, lot 2", "Weapon set 2"),
        Cheat("VSWEAPONS3", "Armes, lot 3", "Weapon set 3"),
    )),
    Group("Police", "Police", listOf(
        Cheat("VSWANTEDUP", "Recherche +2 étoiles", "Wanted level +2 stars"),
        Cheat("VSWANTEDDOWN", "Effacer la recherche", "Clear wanted level"),
    )),
    Group("Véhicules", "Vehicles", listOf(
        Cheat("VSTANK", "Char Rhino", "Rhino tank"),
    )),
    Group("Météo", "Weather", listOf(
        Cheat("VSWEATHER0", "Ensoleillé", "Sunny"),
        Cheat("VSWEATHER1", "Nuageux", "Cloudy"),
        Cheat("VSWEATHER2", "Pluie", "Rain"),
        Cheat("VSWEATHER3", "Brouillard", "Fog"),
        Cheat("VSWEATHER4", "Grand soleil", "Extra sunny"),
    )),
)

private val VICE_CITY_GROUPS = listOf(
    Group("Tommy", "Tommy", listOf(
        Cheat("VCHEALTH", "Santé au maximum", "Full health"),
        Cheat("VCARMOUR", "Armure au maximum", "Full armour"),
        Cheat("VCOUTFIT", "Changer de tenue", "Change outfit"),
        Cheat("VCBIGHEAD", "Grosses têtes", "Big heads"),
        Cheat("VCSUICIDE", "Suicide", "Suicide"),
    )),
    Group("Armes", "Weapons", listOf(
        Cheat("VCWEAPONS1", "Armes, lot 1", "Weapon set 1"),
        Cheat("VCWEAPONS2", "Armes, lot 2", "Weapon set 2"),
        Cheat("VCWEAPONS3", "Armes, lot 3", "Weapon set 3"),
    )),
    Group("Police", "Police", listOf(
        Cheat("VCWANTEDUP", "Recherche +2 étoiles", "Wanted level +2 stars"),
        Cheat("VCWANTEDDOWN", "Effacer la recherche", "Clear wanted level"),
    )),
    Group("Véhicules", "Vehicles", listOf(
        Cheat("VCTANK", "Char Rhino", "Rhino tank"),
        Cheat("VCBLOODRING", "Bloodring Banger", "Bloodring Banger"),
        Cheat("VCBLOODRING2", "Bloodring Banger (autre)", "Bloodring Banger (other)"),
        Cheat("VCSABRETURBO", "Sabre Turbo", "Sabre Turbo"),
        Cheat("VCHOTRING", "Hotring Racer", "Hotring Racer"),
        Cheat("VCHOTRING2", "Hotring Racer (autre)", "Hotring Racer (other)"),
        Cheat("VCHEARSE", "Corbillard Romero", "Romero's hearse"),
        Cheat("VCLIMO", "Limousine Love Fist", "Love Fist limo"),
        Cheat("VCTRASHMASTER", "Camion-poubelle", "Trashmaster"),
        Cheat("VCCADDY", "Voiturette de golf", "Caddy"),
        Cheat("VCBLOWUPCARS", "Faire exploser les voitures", "Blow up all cars"),
        Cheat("VCHANDLING", "Meilleure tenue de route", "Better handling"),
        Cheat("VCFLYINGCARS", "Voitures volantes", "Flying cars"),
        Cheat("VCBOATSDRIVE", "Voitures amphibies", "Cars drive on water"),
        Cheat("VCINVISIBLECARS", "Voitures invisibles", "Invisible cars"),
    )),
    Group("Circulation et piétons", "Traffic and people", listOf(
        Cheat("VCPINKCARS", "Voitures roses", "Pink traffic"),
        Cheat("VCBLACKCARS", "Voitures noires", "Black traffic"),
        Cheat("VCROADRAGE", "Conducteurs agressifs", "Aggressive drivers"),
        Cheat("VCRIOT", "Émeute", "Riot"),
        Cheat("VCHOSTILEPEDS", "Piétons hostiles", "Hostile pedestrians"),
        Cheat("VCARMEDPEDS", "Piétons armés", "Armed pedestrians"),
        Cheat("VCARMEDWOMEN", "Femmes armées", "Armed women"),
    )),
    Group("Apparence de Tommy", "Tommy's look", listOf(
        Cheat("VCRICARDO", "Ricardo Diaz", "Ricardo Diaz"),
        Cheat("VCLANCE", "Lance Vance", "Lance Vance"),
        Cheat("VCKEN", "Ken Rosenberg", "Ken Rosenberg"),
        Cheat("VCHILARY", "Hilary King", "Hilary King"),
        Cheat("VCJEZZ", "Jezz Torent", "Jezz Torent"),
        Cheat("VCDICK", "Dick (Love Fist)", "Dick (Love Fist)"),
        Cheat("VCPHIL", "Phil Cassidy", "Phil Cassidy"),
        Cheat("VCSONNY", "Sonny Forelli", "Sonny Forelli"),
        Cheat("VCMERCEDES", "Mercedes", "Mercedes"),
        Cheat("VCCANDY", "Candy Suxxx", "Candy Suxxx"),
    )),
    Group("Météo et temps", "Weather and time", listOf(
        Cheat("VCWEATHER0", "Ensoleillé", "Sunny"),
        Cheat("VCWEATHER4", "Très ensoleillé", "Very sunny"),
        Cheat("VCWEATHER1", "Nuageux", "Cloudy"),
        Cheat("VCWEATHER2", "Pluie", "Rain"),
        Cheat("VCWEATHER3", "Brouillard", "Fog"),
        Cheat("VCWEATHER5", "Ouragan", "Hurricane"),
        Cheat("VCFASTCLOCK", "Horloge plus rapide", "Faster clock"),
        Cheat("VCSLOWMO", "Jeu plus lent", "Slower gameplay"),
    )),
)

// GTA III: the bridge types the original PS2 codes (G3... words in its table). Weather: G3WEATHER<n>, set directly.
private val GTA3_GROUPS = listOf(
    Group("Claude", "Claude", listOf(
        Cheat("G3HEALTH", "Santé au maximum", "Full health"),
        Cheat("G3ARMOUR", "Armure au maximum", "Full armour"),
        Cheat("G3MONEY", "Argent (+250 000 \$)", "Money (+\$250,000)"),
        Cheat("G3OUTFIT", "Changer d'apparence", "Change look"),
    )),
    Group("Armes", "Weapons", listOf(
        Cheat("G3WEAPONS", "Toutes les armes", "All weapons"),
        Cheat("G3GORE", "Plus de sang", "More gore"),
    )),
    Group("Police", "Police", listOf(
        Cheat("G3WANTEDUP", "Recherche +2 étoiles", "Wanted level +2 stars"),
        Cheat("G3WANTEDDOWN", "Effacer la recherche", "Clear wanted level"),
    )),
    Group("Véhicules", "Vehicles", listOf(
        Cheat("G3TANK", "Char Rhino", "Rhino tank"),
        Cheat("G3BLOWUPCARS", "Faire exploser les voitures", "Blow up all cars"),
        Cheat("G3HANDLING", "Meilleure tenue de route", "Better handling"),
        Cheat("G3FLYINGCARS", "Voitures volantes", "Flying cars"),
        Cheat("G3INVISIBLECARS", "Voitures invisibles", "Invisible cars"),
    )),
    Group("Piétons", "People", listOf(
        Cheat("G3RIOT", "Émeute", "Riot"),
        Cheat("G3HOSTILEPEDS", "Piétons hostiles", "Hostile pedestrians"),
        Cheat("G3ARMEDPEDS", "Piétons armés", "Armed pedestrians"),
    )),
    Group("Météo et temps", "Weather and time", listOf(
        Cheat("G3WEATHER0", "Ensoleillé", "Sunny"),
        Cheat("G3WEATHER1", "Nuageux", "Cloudy"),
        Cheat("G3WEATHER2", "Pluie", "Rain"),
        Cheat("G3WEATHER3", "Brouillard", "Fog"),
        Cheat("G3FASTCLOCK", "Horloge plus rapide", "Faster clock"),
        Cheat("G3FASTGAME", "Jeu plus rapide", "Faster gameplay"),
        Cheat("G3SLOWGAME", "Jeu plus lent", "Slower gameplay"),
    )),
)

private const val REPEAT_BLOCK_MS = 4_000L

private class Feedback(val text: String, val good: Boolean)

/**
 * The Cheats overlay: the home screen dimmed behind the PS2 game's cheat list. Tapping one sends its word to the
 * emulator's bridge, which types the PS2 button sequence on the controller (about 1 to 2 seconds: the pad must be
 * left alone meanwhile). The same cheat is ignored for a few seconds after it was sent. The PDA cannot see whether
 * the game accepted it: the game shows its own "cheat activated" text.
 */
@Composable
fun CheatsScreen(onSubmit: (String) -> Unit, modifier: Modifier = Modifier) {
    val fonts = LocalPdaFonts.current
    val classic = LocalClassicTheme.current
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var lastCode by remember { mutableStateOf("") }
    var lastSentAt by remember { mutableLongStateOf(0L) }

    fun send(cheat: Cheat) {
        val now = SystemClock.elapsedRealtime()
        if (cheat.word == lastCode && now - lastSentAt < REPEAT_BLOCK_MS) {
            feedback = Feedback(tr("DÉJÀ ENVOYÉ", "ALREADY SENT"), false)
            return
        }
        onSubmit(cheat.word)
        lastCode = cheat.word
        lastSentAt = now
        feedback = Feedback(tr("ENVOYÉ : ${cheat.fr.uppercase()} · NE TOUCHE PAS LA MANETTE 2 S",
            "SENT: ${cheat.en.uppercase()} · LEAVE THE PAD ALONE FOR 2 S"), true)
    }

    LaunchedEffect(feedback) {
        if (feedback != null) {
            delay(4_000L)
            feedback = null
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .pointerInput(Unit) { detectTapGestures { } }, // taps on the dimmed home screen do nothing
    ) {
        val u: Dp = maxHeight / 1080f
        val listWidth = maxWidth * 0.96f
        val density = LocalDensity.current
        val font = if (classic) fonts.urw else fonts.menu
        val weight = if (classic) fonts.urwWeight else fonts.menuWeight
        val rowStyle = TextStyle(fontFamily = font, fontWeight = weight, fontSize = with(density) { (u * 46f).toSp() },
            letterSpacing = 0.04.em, color = Color.White)
        val wordStyle = rowStyle.copy(fontSize = with(density) { (u * 30f).toSp() }, color = Color(0xFF9A9A9A))
        val headStyle = rowStyle.copy(fontSize = with(density) { (u * 38f).toSp() }, color = Color(0xFFB4C8E6), letterSpacing = 0.14.em)

        Column(
            Modifier.align(Alignment.TopCenter).width(listWidth).fillMaxSize().padding(top = u * 40f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HudText("Cheats", (u.value * 80f).sp, outline = u * 3f, gothic = !classic, urw = classic, capHeight = u * 60f)
            val note = feedback
            Text(
                note?.text ?: tr("TOUCHE UN CODE POUR L'ACTIVER", "TAP A CHEAT TO USE IT"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = rowStyle.copy(
                    fontSize = with(density) { (u * 32f).toSp() },
                    color = when {
                        note == null -> Color(0xFFBBBBBB)
                        note.good -> Color(0xFF8FD18F)
                        else -> Color(0xFFFF7A7A)
                    },
                ),
                modifier = Modifier.padding(vertical = u * 14f),
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = u * 30f),
                verticalArrangement = Arrangement.spacedBy(u * 14f),
            ) {
                for (group in if (sacompanion.pda.PdaGame.isGta3) GTA3_GROUPS else if (sacompanion.pda.PdaGame.isLcs) LCS_GROUPS else if (sacompanion.pda.PdaGame.isVcs) VCS_GROUPS else if (sacompanion.pda.PdaGame.isViceCity) VICE_CITY_GROUPS else GROUPS) {
                    Text(tr(group.fr, group.en).uppercase(), style = headStyle, modifier = Modifier.padding(top = u * 14f, start = u * 6f))
                    for (pair in group.cheats.chunked(2)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u * 10f)) {
                            for (cheat in pair) {
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .background(Color(0xCC101010))
                                        .border(u * 2f, if (cheat.word == lastCode && note?.good == true) Color(0xFF8FD18F) else Color(0x66FFFFFF))
                                        .clickable { send(cheat) }
                                        .padding(horizontal = u * 26f, vertical = u * 22f),
                                ) {
                                    Text(tr(cheat.fr, cheat.en), style = rowStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (cheat.shown.isNotEmpty()) Text(cheat.shown, style = wordStyle, maxLines = 1)
                                }
                            }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(u * 10f))
            }
        }
    }
}
