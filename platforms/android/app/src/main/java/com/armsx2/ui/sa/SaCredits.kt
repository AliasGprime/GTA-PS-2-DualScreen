package com.armsx2.ui.sa

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CreditsAccent = Color(0xFFF2B33D)
private val CreditsPanel = Color(0xF20E0A12)

/** Pad stops on the credits page: each link, then the legal notices. */
val SaCreditsStops: Int get() = SaCredits.list.size + 1

/** One credited project: its name, what it is, and its link (the pad can open it). */
class SaCredit(val name: String, val text: () -> String, val url: String)

object SaCredits {
    val list = listOf(
        SaCredit("ARMSX2", {
            tr("L'émulateur PlayStation 2 pour Android sur lequel GTA - PS 2 DualScreen est construit : GTA - PS 2 DualScreen en est une version modifiée. Licence GPL-3.0.",
                "The PlayStation 2 emulator for Android that GTA - PS 2 DualScreen is built on: GTA - PS 2 DualScreen is a modified version of it. GPL-3.0 licence.")
        }, "https://armsx2.net/"),
        SaCredit("PCSX2", {
            tr("L'émulateur PlayStation 2 libre dont ARMSX2 est l'adaptation pour Android. Licence GPL-3.0.",
                "The free PlayStation 2 emulator ARMSX2 is adapted from. GPL-3.0 licence.")
        }, "https://pcsx2.net/"),
        SaCredit("SA Companion · Gamersmood", {
            tr("Le PDA de l'écran du bas : carte, radar, territoires des gangs, statistiques, armes, radio et codes. Utilisé avec la permission de son auteur, sous licence MIT.",
                "The bottom screen's PDA: map, radar, gang turf, stats, weapons, radio and cheats. Used with its author's permission, under the MIT licence.")
        }, "https://github.com/Gamersmood/SA-Companion"),
        SaCredit("PPSSPP · Henrik Rydgård", {
            tr("L'émulateur PSP libre intégré à l'application pour les versions PSP de Liberty City Stories et Vice City Stories (v1.20.4, sans modification). Licence GPL-2.0 ou ultérieure.",
                "The free PSP emulator built into the app for the PSP versions of Liberty City Stories and Vice City Stories (v1.20.4, unmodified). GPL-2.0-or-later licence.")
        }, "https://www.ppsspp.org/"),
        SaCredit("GTA Remastered · Freakler", {
            tr("Le plugin PPSSPP qui met la caméra au joystick droit dans les versions PSP de LCS et VCS, adapté de RemasteredControls de TheFloW (avec Unknown W. Brackets). Inclus sans modification, licence GPL-3.0.",
                "The PPSSPP plugin that puts the camera on the right stick in the PSP versions of LCS and VCS, adapted from TheFloW's RemasteredControls (with Unknown W. Brackets). Included unchanged, GPL-3.0 licence.")
        }, "https://github.com/Freakler/ppsspp-GTARemastered"),
        SaCredit("RemasteredControls · TheFloW", {
            tr("Les plugins d'origine qui ajoutent le second joystick aux jeux PSP. Licence GPL-3.0.",
                "The original plugins that add the second stick to PSP games. GPL-3.0 licence.")
        }, "https://github.com/TheOfficialFloW/RemasteredControls"),
        SaCredit("GTA - PS 2 DualScreen", {
            tr("Le code source de cette application (le launcher, le pont entre le jeu et le PDA), sous licence GPL-3.0.",
                "This app's source code (the launcher, the bridge between the game and the PDA), under the GPL-3.0 licence.")
        }, "https://github.com/AliasGprime/GTA-PS-2-DualScreen"),
    )

    fun open(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** The bottom-left "Credits" button of the launcher. */
@Composable
fun SaCreditsButton(focused: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        tr("Crédits", "Credits"),
        color = if (focused) Color(0xFF1B0F24) else Color.White.copy(alpha = 0.85f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .background(if (focused) CreditsAccent else Color(0xCC0E0A12), shape)
            .border(1.dp, CreditsAccent.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/**
 * The credits page: who made what this app is built from, with their links, and the legal notices.
 * Pad: up / down picks a link, A opens it, B closes the page.
 */
@Composable
fun SaCreditsScreen(focusedLink: Int, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(
        Modifier.fillMaxSize().background(Color(0xE6000000)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(760.dp).padding(vertical = 20.dp)
                .background(CreditsPanel, RoundedCornerShape(16.dp))
                .border(1.dp, CreditsAccent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("CRÉDITS", "CREDITS"), color = CreditsAccent, fontSize = 22.sp, fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp, modifier = Modifier.weight(1f))
                Text(tr("B · Retour", "B · Back"), color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(6.dp))
            }
            SaCredits.list.forEachIndexed { i, credit ->
                val focused = i == focusedLink
                val inView = remember { BringIntoViewRequester() }
                LaunchedEffect(focused) { if (focused) inView.bringIntoView() }
                val shape = RoundedCornerShape(10.dp)
                Column(
                    Modifier.fillMaxWidth()
                        .bringIntoViewRequester(inView)
                        .background(if (focused) CreditsAccent.copy(alpha = 0.18f) else Color.Transparent, shape)
                        .border(2.dp, if (focused) CreditsAccent else Color.White.copy(alpha = 0.12f), shape)
                        .clickable { SaCredits.open(context, credit.url) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(credit.name, color = if (focused) CreditsAccent else Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(credit.text(), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                    Text(credit.url, color = Color(0xFF8CC8FF), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            // the pad's last stop (after the links): scrolls the notices into view
            val legalInView = remember { BringIntoViewRequester() }
            LaunchedEffect(focusedLink) { if (focusedLink == SaCredits.list.size) legalInView.bringIntoView() }
            Column(Modifier.bringIntoViewRequester(legalInView), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("MENTIONS LÉGALES", "LEGAL NOTICES"), color = CreditsAccent, fontSize = 15.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            val legal = listOf(
                tr("GTA - PS 2 DualScreen est un projet de fan gratuit et non officiel. Son auteur ne revendique aucun des éléments utilisés dans cette application : ils appartiennent à leurs auteurs et propriétaires respectifs, cités ci-dessus.",
                    "GTA - PS 2 DualScreen is a free, unofficial fan project. Its author claims no credit for anything used in this app: it all belongs to its respective authors and owners, credited above."),
                tr("Grand Theft Auto, San Andreas et Rockstar Games sont des marques de Take-Two Interactive Software. Ce projet n'est ni affilié à Rockstar Games ou Take-Two Interactive, ni approuvé ou soutenu par eux. Les noms, cartes et icônes du jeu restent leur propriété.",
                    "Grand Theft Auto, San Andreas and Rockstar Games are trademarks of Take-Two Interactive Software. This project is not affiliated with, endorsed or sponsored by Rockstar Games or Take-Two Interactive. The game's names, maps and icons remain their property."),
                tr("PlayStation et PS2 sont des marques de Sony Interactive Entertainment. AYN et Thor sont des marques de leur propriétaire. Aucun lien avec ces sociétés.",
                    "PlayStation and PS2 are trademarks of Sony Interactive Entertainment. AYN and Thor are trademarks of their owner. No connection with these companies."),
                tr("Aucun jeu ni BIOS n'est fourni. Utilise uniquement une copie du jeu et un BIOS provenant de ta propre console.",
                    "No game or BIOS is included. Only use a copy of the game and a BIOS taken from your own console."),
                tr("Ce logiciel est distribué sous licence GPL-3.0 (SA Companion : MIT ; PPSSPP : GPL-2.0 ou ultérieure), « tel quel », sans aucune garantie.",
                    "This software is distributed under the GPL-3.0 licence (SA Companion: MIT; PPSSPP: GPL-2.0 or later), \"as is\", without any warranty."),
            )
            for (line in legal) Text(line, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
    }
}
