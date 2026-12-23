// SPDX-FileCopyrightText: 2026 ARMSX2 Contributors
// SPDX-License-Identifier: GPL-3.0+

package com.armsx2.ui.sa

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.armsx2.DiscIdentity
import com.armsx2.EmuState
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.SettingsCategory
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * The San Andreas build: the app is a launcher for GTA San Andreas (PS2, USA v1.03) and the SA
 * Companion bridge, not a library. Its home screen replaces the library and the drawer; the settings
 * keep only the tabs that matter for one game, and the in-game menu loses the per-game tinkering tabs.
 */
object SaLauncher {
    const val ENABLED = true
    const val SERIAL = "SLUS-20946"

    const val PREFS = "ARMSX2"
    private const val KEY_CURRENT = "launcher.game"
    /** The last game started with PLAY: the game choice opens on it. */
    private const val KEY_LAST_PLAYED = "launcher.lastPlayed"
    fun keyOf(g: GtaGame) = "${g.id}.gamePath"
    /** The CRC of the version chosen for the game (its disc at [keyOf]). */
    private fun crcKey(g: GtaGame) = "${g.id}.gameCrc"
    /** Every disc of the game found in the games folders, as "CRC|path". */
    private fun versionsKey(g: GtaGame) = "${g.id}.versions"
    /** The disc files the last scan saw, to scan again when one is added or removed. */
    private const val KEY_SCANNED = "launcher.scannedFiles"

    /** [g] in the version chosen for it (its first version when none was). */
    fun chosenVersion(context: Context, g: GtaGame): GtaGame {
        val crc = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(crcKey(g), null)
        return GtaGames.versionsOf(g).firstOrNull { it.crc.equals(crc, ignoreCase = true) }?.let { g.inVersion(it) } ?: GtaGames.byId(g.id)
    }

    /** Every version of [g] found in the games folders, with its disc, in the order the app knows them. */
    fun versionsFound(context: Context, g: GtaGame): List<Pair<DiscVersion, String>> {
        val entries = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(versionsKey(g), null).orEmpty()
        val known = GtaGames.versionsOf(g)
        return entries.mapNotNull { e ->
            val crc = e.substringBefore('|'); val path = e.substringAfter('|')
            val v = known.firstOrNull { it.crc.equals(crc, ignoreCase = true) } ?: return@mapNotNull null
            if (path.startsWith("/") && !File(path).isFile) null else v to path
        }.sortedWith(compareBy({ known.indexOf(it.first) }, { it.second }))
    }

    /** Bumped when the versions found change, for the screens that list them. */
    val versionsChanged = androidx.compose.runtime.mutableIntStateOf(0)

    /** Plays [g] in version [v] from now on, with the disc at [path] when given. */
    fun useVersion(context: Context, v: DiscVersion, path: String? = null) {
        val g = game.value.inVersion(v)
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(crcKey(g), v.crc)
        if (path != null) edit.putString(keyOf(g), path)
        edit.apply()
        game.value = g
        if (path != null && path != gamePath.value) {
            gamePath.value = path
            sacompanion.pda.art.GameArt.prepareAsync(context, path)
        }
    }

    /** The settings tabs this build shows, in order. */
    val SETTINGS = listOf(
        SettingsCategory.Graphics,
        SettingsCategory.Performance,
        SettingsCategory.Audio,
        SettingsCategory.Controls,
        SettingsCategory.Hotkeys,
    )

    /** The game the launcher is on (San Andreas, Vice City...), and the disc chosen for it. */
    val game = mutableStateOf(GtaGames.SA)
    val gamePath = mutableStateOf<String?>(null)
    private var loaded = false

    fun load(context: Context) {
        if (!loaded) {
            loaded = true
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            game.value = chosenVersion(context, GtaGames.byId(prefs.getString(KEY_CURRENT, null)))
            gamePath.value = prefs.getString(keyOf(game.value), null)
        }
        // the game's own map and icons, read once from the player's disc (the app ships none)
        sacompanion.pda.art.GameArt.prepareAsync(context, gamePath.value)
    }

    fun setGame(context: Context, path: String?) {
        gamePath.value = path
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(keyOf(game.value), path).apply()
        sacompanion.pda.art.GameArt.prepareAsync(context, path)
    }

    /** Moves the launcher to [g], with the disc chosen for it before (or none yet). */
    fun selectGame(context: Context, g: GtaGame) {
        load(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        game.value = chosenVersion(context, g)
        gamePath.value = prefs.getString(keyOf(g), null)
        prefs.edit().putString(KEY_CURRENT, g.id).apply()
        sacompanion.pda.art.GameArt.prepareAsync(context, gamePath.value)
    }

    /** Remembers [g] as the last game played (kept when the app closes). */
    fun markPlayed(context: Context, g: GtaGame) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LAST_PLAYED, g.id).apply()

    /** The last game played, else the one the launcher was on. */
    fun lastPlayed(context: Context): GtaGame =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_PLAYED, null)
            ?.let { GtaGames.byId(it) } ?: game.value

    /** A picked document as the path the core opens best: a file path for shared storage (All files
     *  access is held), else the content Uri itself. */
    fun pathOfPicked(uri: Uri): String {
        runCatching {
            if (uri.authority == "com.android.externalstorage.documents") {
                val id = DocumentsContract.getDocumentId(uri)
                val (volume, rel) = id.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                val root = if (volume.equals("primary", ignoreCase = true))
                    Environment.getExternalStorageDirectory().absolutePath
                else "/storage/$volume"
                val f = File(root, rel)
                if (f.isFile && f.canRead()) return f.absolutePath
            }
        }
        return uri.toString()
    }

    private fun looksLikeIt(name: String): Boolean {
        val n = name.lowercase()
        val disc = n.endsWith(".iso") || n.endsWith(".chd") || n.endsWith(".bin") || n.endsWith(".cso") || n.endsWith(".zso") || n.endsWith(".gz")
        return disc && game.value.nameHints.any { n.contains(it) }
    }

    /** Whether [disc] is one of the versions of the launcher's game the app knows (by serial and the CRC of its program). */
    fun isSupported(disc: DiscIdentity.Id?): Boolean = isSupportedFor(game.value, disc)

    /**
     * Which disc [path] is: read from the image itself (.iso, .bin, .cso, .zso, .chd; no emulator needed, so it
     * works in the setup wizard before the core is up), else asked of the core. Blocking.
     */
    fun identify(context: Context, path: String): DiscIdentity.Id? =
        runCatching { IsoReader.identify(context, path) }.getOrNull()
            ?: runCatching { DiscIdentity.of(path) }.getOrNull()

    /** Turns ARMSX2's on-screen messages on or off (global setting, as the Overlay tab does). Returns the new state. */
    fun setOsdMessages(on: Boolean): Boolean {
        val overlay = com.armsx2.ui.InGameOverlay
        overlay.currentSerial.value = null
        overlay.settingsScope.value = com.armsx2.config.SettingsScope.Global
        val global = com.armsx2.config.ConfigStore.loadGlobal()
        overlay.settingsState.value = global
        overlay.saveSettings(global.copy(osd = global.osd.copy(osdShowMessages = on)))
        return on
    }

    /** A line saying whether [disc] is the supported game, for the screens that check it. */
    fun verdict(name: String, disc: DiscIdentity.Id?): String {
        val g = game.value
        val v = GtaGames.versionOf(g, disc?.serial, disc?.crc)
        val all = versionLabels(g)
        return when {
        v != null -> "$name · GTA ${g.title} ${v.region} ${v.version} ✓"
        GtaGames.versionsOf(g).any { it.serial == disc?.serial } -> tr(
            "$name : GTA ${g.title}, mais une version non prise en charge (CRC ${disc?.crc ?: "?"}). Versions prises en charge : $all",
            "$name: GTA ${g.title}, but a version not supported (CRC ${disc?.crc ?: "?"}). Supported versions: $all")
        disc?.serial != null -> tr("$name : c'est ${disc.serial}, pas GTA ${g.title} ($all)",
            "$name: this is ${disc.serial}, not GTA ${g.title} ($all)")
        else -> tr("$name : pas une image de disque PS2 lisible", "$name: not a readable PS2 disc image")
        }
    }

    /** Whether [disc] is one of [g]'s versions the app knows. */
    fun isSupportedFor(g: GtaGame, disc: DiscIdentity.Id?): Boolean = GtaGames.versionOf(g, disc?.serial, disc?.crc) != null

    /** [g]'s versions, for the messages ("USA v1.03, Europe v1.03"). */
    fun versionLabels(g: GtaGame) = GtaGames.versionsOf(g).joinToString(", ") { "${it.region} ${it.version}" }

    private fun isDiscFile(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".iso") || n.endsWith(".chd") || n.endsWith(".bin") || n.endsWith(".cso") || n.endsWith(".zso") || n.endsWith(".gz")
    }

    /** The disc images in [folder] (a tree Uri or a path), as paths the core opens. Blocking. */
    private fun discsIn(context: Context, folder: String): List<String> {
        val uri = runCatching { Uri.parse(folder) }.getOrNull() ?: return emptyList()
        if (uri.scheme == null || uri.scheme == "file")
            return File(uri.path ?: folder).listFiles()?.filter { it.isFile && isDiscFile(it.name) }?.map { it.absolutePath }.orEmpty()
        val tree = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() ?: return emptyList()
        return runCatching { tree.listFiles().filter { it.isFile && isDiscFile(it.name ?: "") }.map { pathOfPicked(it.uri) } }
            .getOrDefault(emptyList())
    }

    /**
     * Looks through [folder] for every version of each game (read from the discs, whatever their names) and keeps the
     * ones found: each game keeps the version chosen before when its disc is still there, else its first version
     * found. Returns each game's id with its chosen disc's path, or null when none is there. Blocking.
     */
    fun scanFolder(context: Context, folder: String): Map<String, String?> = scanDiscs(context, discsIn(context, folder))

    /** [scanFolder] over every disc of the games folders chosen at setup. Blocking. */
    fun scanGameFolders(context: Context): Map<String, String?> =
        scanDiscs(context, MainActivityRuntime.romsDirs.value.flatMap { discsIn(context, it) }.distinct())

    private fun discNames(discs: List<String>) = discs.map(::displayName).sorted().joinToString("\n")

    private fun scanDiscs(context: Context, discs: List<String>): Map<String, String?> {
        val ids = HashMap<String, DiscIdentity.Id?>()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        val found = GtaGames.all.associate { g ->
            val versions = GtaGames.versionsOf(g)
            // a disc not named like any of the games is read too: the names don't matter
            val matches = discs.mapNotNull { p ->
                val id = ids.getOrPut(p) { identify(context, p) }
                GtaGames.versionOf(g, id?.serial, id?.crc)?.let { it to p }
            }.sortedWith(compareBy({ versions.indexOf(it.first) }, { it.second }))
            edit.putStringSet(versionsKey(g), matches.map { "${it.first.crc}|${it.second}" }.toSet())
            val before = prefs.getString(keyOf(g), null)
            val chosen = matches.firstOrNull { it.second == before } ?: matches.firstOrNull()
            if (chosen != null) edit.putString(keyOf(g), chosen.second).putString(crcKey(g), chosen.first.crc)
            g.id to chosen
        }
        edit.putString(KEY_SCANNED, discNames(discs)).apply()
        for (g in GtaGames.all) available[g.id] = found[g.id] != null
        found[game.value.id]?.let { (v, path) ->
            game.value = game.value.inVersion(v)
            gamePath.value = path
        }
        versionsChanged.intValue++
        return found.mapValues { it.value?.second }
    }

    /** Which games have their supported disc, by id; the game choice greys out the others. */
    val available = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    /** Checks each game's disc again (the one kept for it, else the games folders). Blocking. */
    fun refreshAvailable(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // a disc added to or taken from the games folders (another version of a game...): read them all again
        val discs = MainActivityRuntime.romsDirs.value.flatMap { discsIn(context, it) }.distinct()
        if (discs.isNotEmpty() && discNames(discs) != prefs.getString(KEY_SCANNED, null)) scanDiscs(context, discs)
        val missing = GtaGames.all.filter { g ->
            val path = prefs.getString(keyOf(g), null)
            val ok = path != null && runCatching { isSupportedFor(g, identify(context, path)) }.getOrDefault(false)
            available[g.id] = ok
            !ok
        }
        // a Stories game with only its PSP copy can be played too (its page then shows the PSP version)
        for (g in missing) if (PspVersion.has(g) && runCatching { PspVersion.find(context, g) }.getOrNull() != null) available[g.id] = true
        if (missing.isNotEmpty()) for (dir in MainActivityRuntime.romsDirs.value) {
            scanFolder(context, dir)
            if (GtaGames.all.all { available[it.id] == true }) break
        }
    }

    /** The game in the games folders chosen at setup: the files named like it, v1.03 first. Blocking. */
    fun findInGameFolders(context: Context): String? {
        val candidates = mutableListOf<String>()
        // the games folders, and the folders of the discs chosen for the other games
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val siblings = GtaGames.all.mapNotNull { prefs.getString(keyOf(it), null) }
            .filter { it.startsWith("/") }.mapNotNull { File(it).parent }
        for (dir in (MainActivityRuntime.romsDirs.value + siblings).distinct()) {
            val uri = runCatching { Uri.parse(dir) }.getOrNull() ?: continue
            if (uri.scheme == null || uri.scheme == "file") {
                File(uri.path ?: dir).listFiles()?.filter { it.isFile && looksLikeIt(it.name) }
                    ?.forEach { candidates.add(it.absolutePath) }
                continue
            }
            val tree = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() ?: continue
            runCatching { tree.listFiles().filter { it.isFile && looksLikeIt(it.name ?: "") } }.getOrNull()
                ?.forEach { candidates.add(pathOfPicked(it.uri)) }
        }
        return candidates.firstOrNull { runCatching { isSupported(identify(context, it)) }.getOrDefault(false) }
            ?: candidates.firstOrNull()
    }

    fun displayName(path: String): String =
        Uri.decode(path).substringAfterLast('/').substringAfterLast(':')

    /** The bridge's loading turbo (unlimited speed during loading screens): off unless PDA/ps2_turbo_on exists. */
    private val turboOnFile get() = File(File(Environment.getExternalStorageDirectory(), "PDA"), "ps2_turbo_on")

    fun loadingTurbo(): Boolean = turboOnFile.exists()

    /** Turns the loading turbo on or off (read by the bridge when a game starts). Returns the new state. */
    fun setLoadingTurbo(on: Boolean): Boolean {
        runCatching {
            if (on) { turboOnFile.parentFile?.mkdirs(); turboOnFile.writeText("on") } else turboOnFile.delete()
        }
        return loadingTurbo()
    }

    // PDA - Companion on/off: off is the file PDA/ps2_pda_off (read by the bridge at each game start)
    private val pdaOffFile = File(Environment.getExternalStorageDirectory(), "PDA/ps2_pda_off")
    fun pdaEnabled(): Boolean = !pdaOffFile.exists()
    fun setPdaEnabled(on: Boolean): Boolean {
        runCatching {
            if (on) pdaOffFile.delete() else { pdaOffFile.parentFile?.mkdirs(); pdaOffFile.writeText("off") }
        }
        return pdaEnabled()
    }

    fun companionFolderReady(): Boolean =
        File(Environment.getExternalStorageDirectory(), "PDA").isDirectory

    // ---- The PDA (SA Companion by Gamersmood, MIT licence) is built in: sacompanion.pda.PdaActivity ----
    const val COMPANION_REPO = "Gamersmood/SA-Companion"

    /** Downloads an APK into the cache folder the in-app updater's FileProvider shares. */
    suspend fun downloadApk(context: Context, url: String, name: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.externalCacheDir, "updates").apply { mkdirs() }
            val out = File(dir, name)
            val part = File(dir, "$name.part")
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "GTA-PS2-DualScreen")
                if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong
                var read = 0L
                var last = -1
                conn.inputStream.use { input ->
                    part.outputStream().use { sink ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            sink.write(buf, 0, n)
                            read += n
                            if (total > 0) {
                                val pct = ((read * 100) / total).toInt()
                                if (pct != last) { last = pct; withContext(Dispatchers.Main) { onProgress(pct) } }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            out.delete()
            if (!part.renameTo(out)) error("rename")
            out
        }

    /** Hands an APK to Android's installer, which asks the player to confirm. */
    fun openInstaller(context: Context, apk: File) {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.updateprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    /** The Thor's second screen (any display but the main one), or null on a one-screen device. */
    private fun secondScreen(context: Context): Int? =
        context.getSystemService(android.hardware.display.DisplayManager::class.java)
            ?.displays?.firstOrNull { it.displayId != android.view.Display.DEFAULT_DISPLAY }?.displayId

    /**
     * Opens the PDA on the second screen (brought forward if it already runs there), then gives
     * the focus back to the launcher on the main screen, so the pad keeps driving the game; [then] runs
     * once the focus is back (at once on a one-screen device).
     *
     * Taking the focus back re-delivers this activity an intent, which pauses and resumes it: done
     * with a game running, that pause opened ARMSX2's pause menu. So the game starts in [then], after.
     */
    fun openCompanion(context: Context, then: () -> Unit = {}): Boolean {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val display = secondScreen(context)
        // the folder the emulator's bridge writes to and the PDA reads (it made it itself as a separate app)
        runCatching { File(Environment.getExternalStorageDirectory(), "PDA").mkdirs() }
        if (display == null) { then(); return false }
        val launch = Intent(context, sacompanion.pda.PdaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching {
            context.startActivity(launch, android.app.ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle())
        }.isSuccess
        if (!ok) { then(); return false }
        handler.postDelayed({
            runCatching {
                val back = Intent(context, com.armsx2.Main::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(back, android.app.ActivityOptions.makeBasic()
                    .setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY).toBundle())
            }
            handler.postDelayed(then, 400)
        }, 600)
        return true
    }

    /** Quit: closes the PDA on the second screen too, then [then]. */
    fun closeCompanion(context: Context, then: () -> Unit) {
        val wasOpen = sacompanion.pda.PdaHost.isOpen
        sacompanion.pda.PdaHost.close()
        if (wasOpen) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(then, 300) else then()
    }

    /** Closes everything: the PDA, the game and the launcher, and lands on the home screen. */
    fun quitAll(context: Context) {
        closeCompanion(context) { goHome(context); MainActivityRuntime.exitApp() }
    }

    /** Quit lands on the home screen: closing the app alone goes back to the previous task, often recent apps. */
    fun goHome(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                android.app.ActivityOptions.makeBasic().setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY).toBundle(),
            )
        }
    }

    /** The game as the rest of the app knows one: launched with it, the game's own settings (its
     *  patches among them) are the ones that apply. */
    fun gameInfo(path: String): com.armsx2.GameInfo = com.armsx2.GameInfo(
        uri = if (path.startsWith("/")) Uri.fromFile(File(path)) else Uri.parse(path),
        title = game.value.fullTitle,
        serial = game.value.serial,
        extension = path.substringAfterLast('.', "").uppercase(),
    )

    fun play(path: String) {
        val info = gameInfo(path)
        MainActivityRuntime.contextGame.value = info
        MainActivityRuntime.launchGame(path, info)
    }

    /** The patch manager, for this game only: it lists the patches of the game the settings are for. */
    fun openPatches(path: String?) {
        if (path != null) MainActivityRuntime.contextGame.value = gameInfo(path)
        val serial = game.value.serial
        com.armsx2.ui.InGameOverlay.currentSerial.value = serial
        com.armsx2.ui.InGameOverlay.settingsScope.value = com.armsx2.config.SettingsScope.Game
        com.armsx2.ui.InGameOverlay.settingsState.value = com.armsx2.config.ConfigStore.resolveForDisplay(serial)
        UiNavigator.navigate(AppRoute.PatchManager)
    }
}

/**
 * The recommended settings for the AYN Thor, applied in one go from the launcher. Each step is one
 * line of the list the launcher shows; more go here as they are chosen.
 */
object ThorPreset {
    private val buttons = listOf(
        "cross" to KeyEvent.KEYCODE_BUTTON_B,
        "circle" to KeyEvent.KEYCODE_BUTTON_A,
        "square" to KeyEvent.KEYCODE_BUTTON_Y,
        "triangle" to KeyEvent.KEYCODE_BUTTON_X,
    )
    /** ARMSX2's, for all PS2 games: 3x costs 0.5 to 1.8 W more on the Thor. PPSSPP's is 3x ([PpssppPreset]). */
    private const val UPSCALE = 2.0f
    /** Blending Accuracy (EmuCore/GS/accurate_blending_unit): 0 Minimum · 1 Basic · 2 Medium... */
    private const val BLENDING_MEDIUM = 2

    /** ARMSX2's and, where it has the same thing, the built-in PPSSPP's ([PpssppPreset]). */
    val summary get() = listOf(
        tr("Croix → B, Rond → A, Carré → Y, Triangle → X (ARMSX2 et PPSSPP)", "Cross → B, Circle → A, Square → Y, Triangle → X (ARMSX2 and PPSSPP)"),
        tr("Upscale 2x (ARMSX2) et 3x (PPSSPP)", "Upscale 2x (ARMSX2) and 3x (PPSSPP)"),
        tr("Blending Accuracy : Medium (ARMSX2)", "Blending Accuracy: Medium (ARMSX2)"),
        tr("Messages à l'écran désactivés, et les boutons tactiles de PPSSPP", "On-screen messages off, and PPSSPP's touch buttons"),
    )

    private const val KEY_PENDING = "thor.applyPending"

    /** The setup's "Apply": done by the launcher once it is up (the setup's last page may still move the data folder). */
    fun applyLater(context: Context) =
        context.getSharedPreferences(SaLauncher.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PENDING, true).apply()

    /** Applies the settings the setup asked for, once. */
    fun applyPending(context: Context) {
        val prefs = context.getSharedPreferences(SaLauncher.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_PENDING, false)) return
        prefs.edit().putBoolean(KEY_PENDING, false).apply()
        runCatching { apply(context, check(context)) }
    }

    /** Which parts of the preset are already in place: one flag per line of [summary]. */
    data class Check(val buttons: Boolean, val upscale: Boolean, val blending: Boolean, val osdOff: Boolean) {
        val flags get() = listOf(buttons, upscale, blending, osdOff)
        val all get() = flags.all { it }

        companion object {
            fun of(flags: List<Boolean>) = Check(flags[0], flags[1], flags[2], flags[3])
        }
    }

    /** Reads the settings as they are now. */
    fun check(context: Context): Check {
        val mappings = com.armsx2.input.ControllerMappings
        val buttonsSet = buttons.all { (id, key) ->
            mappings.actions.firstOrNull { it.id == id }?.let { mappings.physicalForScope(it, 0, null) == key } == true
        }
        val global = com.armsx2.config.ConfigStore.loadGlobal()
        val upscaleSet = global.output.upscaleFloat == UPSCALE
        val blendingSet = global.graphics.accurateBlendingUnit == BLENDING_MEDIUM
        val osdOff = !global.osd.osdShowMessages
        val psp = PpssppPreset.check(context)
        return Check(buttonsSet && psp.buttons, upscaleSet && psp.upscale, blendingSet, osdOff && psp.osdOff)
    }

    /** Applies the preset, leaving alone what [done] says is already set; PPSSPP's part checks its own files. */
    fun apply(context: Context, done: Check? = null) {
        runCatching { PpssppPreset.apply(context, PpssppPreset.check(context)) }
        armsx2(done)
    }

    private fun armsx2(done: Check?) {
        // Buttons: the global binds, as the Controls tab sets them with no game open
        val mappings = com.armsx2.input.ControllerMappings
        if (done?.buttons != true) for ((id, key) in buttons)
            mappings.actions.firstOrNull { it.id == id }?.let { mappings.bind(it, key) }
        if (done?.upscale == true && done.blending && done.osdOff) return

        // Graphics: the global settings, through the same save the Graphics tab uses
        val overlay = com.armsx2.ui.InGameOverlay
        overlay.currentSerial.value = null
        overlay.settingsScope.value = com.armsx2.config.SettingsScope.Global
        val global = com.armsx2.config.ConfigStore.loadGlobal()
        overlay.settingsState.value = global
        // only what is missing: a setting already right is left as the player has it
        var next = global
        if (done?.upscale != true) next = next.copy(output = next.output.copy(upscaleFloat = UPSCALE))
        if (done?.blending != true) next = next.copy(graphics = next.graphics.copy(accurateBlendingUnit = BLENDING_MEDIUM))
        if (done?.osdOff != true) next = next.copy(osd = next.osd.copy(osdShowMessages = false))
        overlay.saveSettings(next)
        if (done?.upscale != true) MainActivityRuntime.upscale.value = UPSCALE
    }
}

/** The patches advised for each game ("Recommended patches" in the launcher's menu). */
object GamePatches {
    /** Where the install stands, for the window. */
    val status = mutableStateOf<String?>(null)
    /** An install is running: the window stays up until it ends. */
    val busy = mutableStateOf(false)
    /** The window is for the PSP version: its PPSSPP settings ([GtaGame.pspSettings]) instead of the PS2's patches. */
    val psp = mutableStateOf(false)
    private val pspMode get() = psp.value

    /** Whether the menu has a "Recommended settings" line for [game] in this version. */
    fun has(game: GtaGame, psp: Boolean) = if (psp) game.pspSettings.isNotEmpty() else game.recommendedPatches.isNotEmpty()

    /** The menu line's summary. */
    fun summary(game: GtaGame, psp: Boolean) =
        if (psp) game.pspSettings.joinToString(", ") { tr(it.labelFr, it.labelEn).substringBefore(" (") }
        else game.recommendedPatches.joinToString(", ")

    private fun norm(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()

    private val eeLabels = mapOf(-3 to "50%", -2 to "60%", -1 to "75%", 0 to "100%", 1 to "130%", 2 to "180%", 3 to "300%")

    /** All the patches the window offers: the recommended ones, then the optional ones. */
    private fun allPatches(game: GtaGame) = game.recommendedPatches + game.optionalPatches

    /** The window's lines: the patches, then the game's EE overclock if it has one, then its emulator settings. */
    /**
     * Where each kind of line is in the window: the recommended ones (patches, EE overclock, settings), then the
     * optional ones (patches, view distance), under their own heading.
     */
    private class Layout(game: GtaGame) {
        val rec = game.recommendedPatches.size
        val eeAt = rec
        val settingsAt = eeAt + (if (game.recommendedEeCycleRate != null) 1 else 0)
        val optionalAt = settingsAt + game.recommendedSettings.size
        val viewAt = optionalAt + game.optionalPatches.size
        val size = viewAt + (if (game.viewDistance) 1 else 0)
        /** The line of [allPatches]' [p]th patch. */
        fun patchLine(p: Int) = if (p < rec) p else optionalAt + p - rec
    }

    fun lines(game: GtaGame): List<String> = if (pspMode) game.pspSettings.map { tr(it.labelFr, it.labelEn) } else game.recommendedPatches +
        listOfNotNull(game.recommendedEeCycleRate?.let { tr("EE Overclock ${eeLabels[it]} (ce jeu seulement)", "EE Overclock ${eeLabels[it]} (this game only)") }) +
        game.recommendedSettings.map { tr(it.labelFr, it.labelEn) } +
        game.optionalPatches +
        listOfNotNull(tr("Distance de vue en avion et en hélico : arbres et objets x1,5", "View distance in planes and helicopters: trees and objects x1.5").takeIf { game.viewDistance })

    /** The first optional line (the lines' count when there is none). */
    fun optionalFrom(game: GtaGame): Int = if (pspMode) game.pspSettings.size else Layout(game).optionalAt

    /** The warning under each line, or null (aligned with [lines]). */
    fun warnings(game: GtaGame): List<String?> {
        val out = MutableList<String?>(lines(game).size) { null }
        if (pspMode) return out
        val l = Layout(game)
        allPatches(game).forEachIndexed { p, name -> game.patchWarnings[name]?.let { (fr, en) -> out[l.patchLine(p)] = tr(fr, en) } }
        if (game.viewDistance) out[l.viewAt] = tr(
            "Les arbres apparaissent plus loin en vol ; à pied, en voiture et en jetpack, les distances du jeu restent",
            "Trees show up farther away when flying; on foot, in cars and on the jetpack the game's distances stay")
        return out
    }

    // the view distance: a file the bridge reads in game, "far objects" (its factors), gone for the game's own
    private val viewFile = File(Environment.getExternalStorageDirectory(), "PDA/sa_view_distance")
    private fun setViewDistance(on: Boolean) = runCatching {
        if (on) { viewFile.parentFile?.mkdirs(); viewFile.writeText("1 1.5\n") } else viewFile.delete()
    }

    /** The last Apply left something undone (a patch not found, an error): the window stays up to say so. */
    @Volatile var problem = false

    /** Each line ticked when nothing of the game is set yet: everything but the optional patches. */
    fun defaults(game: GtaGame): List<Boolean> = lines(game).indices.map { i -> pspMode || i < Layout(game).optionalAt }

    private val headerRe = Regex("^\\s*\\[([^\\]]+)]")

    /** The game's own settings file (gamesettings/<serial>_<CRC>.ini), where the core keeps its patch switches. */
    private fun gameIni(root: File, g: GtaGame) = File(File(root, "gamesettings"), "${g.serial}_${g.crc}.ini")

    /** The names in the [Patches] Enable list of [g]'s own settings file, or null when it has none. */
    private fun enabledInIni(root: File, g: GtaGame): Set<String>? {
        val file = gameIni(root, g)
        if (!file.isFile) return null
        var inPatches = false
        val out = mutableSetOf<String>()
        var any = false
        for (line in runCatching { file.readLines() }.getOrDefault(emptyList())) {
            val t = line.trim()
            if (t.startsWith("[")) { inPatches = t.equals("[Patches]", ignoreCase = true); continue }
            if (inPatches && t.substringBefore('=').trim().equals("Enable", ignoreCase = true)) {
                any = true
                out += norm(t.substringAfter('='))
            }
        }
        return if (any) out else null
    }

    /** The patch names written (not commented out) in [g]'s patches/<serial>_<CRC>.pnach. */
    private fun installedNames(root: File, g: GtaGame): List<String> {
        val file = File(File(root, "patches"), "${g.serial}_${g.crc}.pnach")
        if (!file.isFile) return emptyList()
        val out = mutableListOf<String>()
        var current: String? = null
        for (line in runCatching { file.readLines() }.getOrDefault(emptyList())) {
            val h = headerRe.find(line)
            if (h != null) current = h.groupValues[1].trim()
            else if (current != null && !line.trimStart().startsWith("//") && com.armsx2.PatchRepo.isPatchCommand(line)) {
                out += current
                current = null
            }
        }
        return out.distinct()
    }

    /**
     * Gives every GTA game its own patch switches before any is changed. Without its own settings file a game's
     * switches go to the global list, matched by name in every game: taking "60 FPS" off one game then took it off
     * the others too. A game without a list of its own gets one with the patches its .pnach holds, which also
     * brings back the ones lost that way.
     */
    private fun ensureOwnLists(context: Context) {
        val root = File(MainActivityRuntime.assetCopyRoot(context))
        val prefs = context.getSharedPreferences(SaLauncher.PREFS, Context.MODE_PRIVATE)
        for (g in GtaGames.all.flatMap { b -> GtaGames.versionsOf(b).map { b.inVersion(it) } }) {
            val ini = gameIni(root, g)
            if (!ini.isFile) runCatching { ini.parentFile?.mkdirs(); ini.writeText("") }
            // done once: after that an empty list is the player's choice (every patch unticked), not a missing one
            if (prefs.getBoolean(ownListKey(g), false)) continue
            if (enabledInIni(root, g) == null) {
                val names = installedNames(root, g).toTypedArray()
                if (names.isNotEmpty())
                    runCatching { kr.co.iefriends.pcsx2.NativeApp.setEnabledPatches(false, names, names, g.serial) }
            }
            prefs.edit().putBoolean(ownListKey(g), true).apply()
        }
    }

    /** The game has its own patch list (made by [ensureOwnLists]): one with no name in it means none is on. */
    private fun ownListKey(g: GtaGame) =
        "own_patch_list_${g.id}" + if (g.crc.equals(GtaGames.byId(g.id).crc, ignoreCase = true)) "" else "_${g.crc}"

    /** [game]'s own settings into its gamesettings file, as the settings screens do: the app keeps them in its store,
     *  the core reads the file (a setting taken out of the store stayed in the file, and in force). */
    private fun writeGameIni(game: GtaGame) = runCatching {
        val store = com.armsx2.config.ConfigStore
        store.resolveForGame(game.serial).writeGameSettingsIni(store.loadGlobal(), game.serial)
    }

    /** Sets [game]'s EE cycle rate in its own settings (the other games keep theirs). */
    private fun setEeCycleRate(game: GtaGame, rate: Int) {
        val store = com.armsx2.config.ConfigStore
        val overrides = store.loadOverrides(game.serial) ?: org.json.JSONObject()
        overrides.put("eeCycleRate", rate)
        store.saveOverrides(game.serial, overrides)
    }

    /** Puts [game]'s recommended settings in its own settings (the other games keep theirs). */
    private fun setRecommendedSettings(game: GtaGame) {
        if (game.recommendedSettings.isEmpty()) return
        val store = com.armsx2.config.ConfigStore
        val overrides = store.loadOverrides(game.serial) ?: org.json.JSONObject()
        for (s in game.recommendedSettings) overrides.put(s.key, s.value)
        store.saveOverrides(game.serial, overrides)
    }

    /** Whether each of [game]'s recommended settings is in force for it. */
    /** Whether each of [game]'s recommended settings is set for it: in its own settings, as Apply puts it (one that
     *  only matches the emulator's default counts as off, so a game nobody has set up has nothing ticked). */
    private fun recommendedSettingsSet(game: GtaGame): List<Boolean> {
        if (game.recommendedSettings.isEmpty()) return emptyList()
        val own = com.armsx2.config.ConfigStore.loadOverrides(game.serial)
        return game.recommendedSettings.map { same(own?.opt(it.key), it.value) }
    }

    /** A stored value against the wanted one: numbers by their value (the settings' JSON keeps 2.0 as 2). */
    private fun same(stored: Any?, want: Any): Boolean = when {
        stored is Number && want is Number -> stored.toDouble() == want.toDouble()
        else -> stored?.toString() == want.toString()
    }

    private fun eeCycleRateSet(game: GtaGame): Boolean = game.recommendedEeCycleRate?.let { want ->
        same(com.armsx2.config.ConfigStore.loadOverrides(game.serial)?.opt("eeCycleRate"), want)
    } ?: true

    /**
     * Installs and turns on [game]'s recommended patches, as the patch manager's Install does for the ones ticked:
     * the patch database's blocks go in patches/<serial>_<CRC>.pnach (the file the core loads for
     * this disc), added to what is already there, and their names in the [Patches] Enable list.
     * Blocking: reads the disc and may download the database's listings.
     */
    suspend fun install(context: Context, gamePath: String, game: GtaGame, choice: List<Boolean> = defaults(game)): String = withContext(Dispatchers.IO) {
        problem = false
        if (pspMode) {
            val n = PpssppPreset.setGameSettings(context, game.pspSerials, game.pspSettings, choice)
            return@withContext tr("$n réglage(s) en place pour ce jeu", "$n setting(s) in place for this game")
        }
        ensureOwnLists(context)
        val all = allPatches(game)
        val l = Layout(game)
        val store = com.armsx2.config.ConfigStore
        // the EE overclock and the emulator settings: in when ticked, out when not
        game.recommendedEeCycleRate?.let { rate ->
            if (choice.getOrElse(l.eeAt) { true }) setEeCycleRate(game, rate)
            else store.loadOverrides(game.serial)?.let { o -> o.remove("eeCycleRate"); store.saveOverrides(game.serial, o) }
        }
        if (game.viewDistance) setViewDistance(choice.getOrElse(l.viewAt) { false })
        val settingsOn = game.recommendedSettings.filterIndexed { i, _ -> choice.getOrElse(l.settingsAt + i) { true } }
        setRecommendedSettings(game.copy(recommendedSettings = settingsOn))
        val settingsOff = game.recommendedSettings - settingsOn.toSet()
        if (settingsOff.isNotEmpty())
            store.loadOverrides(game.serial)?.let { o -> settingsOff.forEach { o.remove(it.key) }; store.saveOverrides(game.serial, o) }
        writeGameIni(game)
        // the unticked patches out of the Enable lists (their blocks stay in the files, unused)
        val off = all.filterIndexed { i, _ -> !choice.getOrElse(l.patchLine(i)) { true } }.toTypedArray()
        if (off.isNotEmpty()) for (cheats in listOf(false, true))
            runCatching { kr.co.iefriends.pcsx2.NativeApp.setEnabledPatches(cheats, off, emptyArray(), game.serial) }
        val ee = game.recommendedEeCycleRate?.takeIf { choice.getOrElse(l.eeAt) { true } }?.let { " · EE ${eeLabels[it]}" } ?: ""
        // the ticked patches not on yet (the others are in place: no need to read the disc or the database)
        val already = check(context, game)
        val patches = all.filterIndexed { i, _ -> choice.getOrElse(l.patchLine(i)) { true } && !already.getOrElse(l.patchLine(i)) { false } }
        if (patches.isEmpty()) return@withContext tr("réglages appliqués", "settings applied") + ee
        problem = true // until the patches are in
        val info = SaLauncher.gameInfo(gamePath)
        val crc = DiscIdentity.crcOf(info.uri) ?: return@withContext tr("patches : CRC du disque illisible", "patches: can't read the disc's CRC")
        val bundled = File(MainActivityRuntime.assetCopyRoot(context), "resources/patches.zip")
        val found = com.armsx2.PatchRepo.fetchForGame(game.serial, crc, bundled)
        val chosen = patches.mapNotNull { want -> found.entries.firstOrNull { norm(it.name) == norm(want) } }
        val missing = patches.filter { want -> chosen.none { norm(it.name) == norm(want) } }
        if (chosen.isEmpty()) return@withContext tr("patches : aucun trouvé (${found.error ?: "liste vide"})", "patches: none found (${found.error ?: "empty list"})")

        val root = File(MainActivityRuntime.assetCopyRoot(context))
        val fileName = "${game.serial}_$crc.pnach"
        // as Install: the database's patches go to patches/, anything else to cheats/
        for ((dirName, entries) in listOf("patches" to chosen.filter { it.source == "patches" },
                                          "cheats" to chosen.filter { it.source != "patches" })) {
            if (entries.isEmpty()) continue
            val file = File(File(root, dirName).apply { mkdirs() }, fileName)
            val old = if (file.isFile) file.readText() else ""
            val headers = Regex("^\\s*\\[([^\\]]+)]", RegexOption.MULTILINE).findAll(old).map { norm(it.groupValues[1]) }.toSet()
            val add = entries.filter { norm(it.name) !in headers }
            if (add.isNotEmpty()) {
                val text = if (old.isBlank()) com.armsx2.PatchRepo.buildPnach(found.gametitle, add)
                else old.trimEnd() + "\n\n" + add.joinToString("") { it.body.trimEnd() + "\n\n" }
                file.writeText(text)
            }
            val names = entries.map { it.name }.distinct().toTypedArray()
            if (dirName == "cheats") {
                // cheats only apply with Enable Cheats on, as Install sets it
                val overlay = com.armsx2.ui.InGameOverlay
                overlay.currentSerial.value = game.serial
                overlay.settingsScope.value = com.armsx2.config.SettingsScope.Game
                val s = com.armsx2.config.ConfigStore.resolveForDisplay(game.serial)
                overlay.settingsState.value = s
                withContext(Dispatchers.Main) {
                    overlay.saveSettings(s.copy(emuCore = s.emuCore.copy(enableCheats = true)))
                }
            }
            runCatching {
                kr.co.iefriends.pcsx2.NativeApp.setEnabledPatches(dirName == "cheats", names, names, game.serial)
            }
        }
        problem = missing.isNotEmpty()
        tr("patches : ${chosen.size} activés", "patches: ${chosen.size} enabled") +
            (if (missing.isEmpty()) "" else tr(", introuvables : ", ", not found: ") + missing.joinToString(", ")) + ee
    }

    /** Which of [game]'s recommended patches are on: installed with their patch lines not commented out. Blocking. */
    fun check(context: Context, game: GtaGame): List<Boolean> {
        if (pspMode) return PpssppPreset.gameSettingsSet(context, game.pspSerials, game.pspSettings)
        ensureOwnLists(context)
        val on = mutableSetOf<String>()
        val root = File(MainActivityRuntime.assetCopyRoot(context))
        val header = Regex("^\\s*\\[([^\\]]+)]")
        for (dir in listOf("patches", "cheats")) {
            val file = File(File(root, dir), "${game.serial}_${game.crc}.pnach")
            if (!file.isFile) continue
            var current: String? = null
            for (line in runCatching { file.readLines() }.getOrDefault(emptyList())) {
                val h = header.find(line)
                if (h != null) current = norm(h.groupValues[1])
                else if (current != null && !line.trimStart().startsWith("//") && com.armsx2.PatchRepo.isPatchCommand(line))
                    on += current
            }
        }
        // and switched on in the game's own list (when it has one: the core reads that list, not the file)
        val enabled = enabledInIni(File(MainActivityRuntime.assetCopyRoot(context)), game)
            ?: emptySet<String>().takeIf { context.getSharedPreferences(SaLauncher.PREFS, Context.MODE_PRIVATE).getBoolean(ownListKey(game), false) }
        val patchOn = allPatches(game).map { norm(it) in on && (enabled == null || norm(it) in enabled) }
        val rec = game.recommendedPatches.size
        return patchOn.take(rec) + listOfNotNull(game.recommendedEeCycleRate?.let { eeCycleRateSet(game) }) +
            recommendedSettingsSet(game) + patchOn.drop(rec) + listOfNotNull(viewFile.exists().takeIf { game.viewDistance })
    }
}

/**
 * Reads a PS2 disc image (ISO 9660, from an .iso, .bin, .cso, .zso or .chd) as the core identifies a disc: the serial from
 * SYSTEM.CNF's BOOT2 line, and the CRC of the program it names, which is the XOR of its 32-bit words
 * (PCSX2's ELF CRC).
 */
private object IsoReader {
    private const val SECTOR = 2048L

    private class Image(context: Context, path: String) : java.io.Closeable {
        private val pfd: android.os.ParcelFileDescriptor? =
            if (path.startsWith("/")) null else context.contentResolver.openFileDescriptor(Uri.parse(path), "r")
        private val raf = if (path.startsWith("/")) java.io.RandomAccessFile(path, "r") else null
        private val channel: java.nio.channels.FileChannel =
            raf?.channel ?: java.io.FileInputStream(pfd!!.fileDescriptor).channel
        // the disc's 2048-byte sectors from a plain .iso, a raw .bin, a .cso / .zso or a .chd
        private val disc = com.armsx2.memcard.DiscImage.open(com.armsx2.memcard.ChannelSource(channel))

        /** [size] bytes of the disc at [offset] (zeros past its end, or when the file is no disc image). */
        fun read(offset: Long, size: Int): ByteArray = disc?.readBytes(offset, size)?.copyOf(size) ?: ByteArray(size)

        override fun close() {
            runCatching { disc?.close() }
            runCatching { channel.close() }
            runCatching { raf?.close() }
            runCatching { pfd?.close() }
        }
    }

    private fun le32(b: ByteArray, o: Int) =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    /** (extent sector, size) of [name] in the root directory, or null. */
    private fun find(img: Image, rootLba: Long, rootSize: Int, name: String): Pair<Long, Int>? {
        val dir = img.read(rootLba * SECTOR, rootSize)
        var o = 0
        while (o < dir.size) {
            val len = dir[o].toInt() and 0xFF
            if (len == 0) {
                // records don't cross sectors: skip to the next one
                o = ((o / SECTOR.toInt()) + 1) * SECTOR.toInt()
                continue
            }
            val nameLen = dir[o + 32].toInt() and 0xFF
            val id = String(dir, o + 33, nameLen, Charsets.US_ASCII).substringBefore(';')
            if (id.equals(name, ignoreCase = true))
                return le32(dir, o + 2).toLong() to le32(dir, o + 10)
            o += len
        }
        return null
    }

    fun identify(context: Context, path: String): DiscIdentity.Id? {
        // Any file: one that isn't a 2048-byte-sector ISO 9660 image has no CD001 and is left to the core
        Image(context, path).use { img ->
            val pvd = img.read(16 * SECTOR, SECTOR.toInt())
            if (String(pvd, 1, 5, Charsets.US_ASCII) != "CD001") return null
            val rootLba = le32(pvd, 156 + 2).toLong()
            val rootSize = le32(pvd, 156 + 10)
            val (cnfLba, cnfSize) = find(img, rootLba, rootSize, "SYSTEM.CNF") ?: return null
            val cnf = String(img.read(cnfLba * SECTOR, cnfSize.coerceAtMost(4096)), Charsets.US_ASCII)
            // BOOT2 = cdrom0:\SLUS_209.46;1
            val boot = Regex("BOOT2\\s*=\\s*cdrom0:\\\\?([^;\\s]+)", RegexOption.IGNORE_CASE).find(cnf)
                ?.groupValues?.get(1)?.substringAfterLast('\\') ?: return null
            val serial = Regex("^([A-Z]{4})_(\\d{3})\\.(\\d{2})$", RegexOption.IGNORE_CASE).find(boot)
                ?.let { "${it.groupValues[1].uppercase()}-${it.groupValues[2]}${it.groupValues[3]}" }
            val (elfLba, elfSize) = find(img, rootLba, rootSize, boot) ?: return DiscIdentity.Id(serial, null)
            var crc = 0
            var done = 0L
            while (done < elfSize) {
                val chunk = img.read(elfLba * SECTOR + done, minOf(1L shl 20, elfSize - done).toInt())
                var i = 0
                while (i + 3 < chunk.size) { crc = crc xor le32(chunk, i); i += 4 }
                done += chunk.size
            }
            return DiscIdentity.Id(serial, "%08X".format(crc))
        }
    }
}

enum class SaButton { UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, LANGUAGE }

/** The pad on the launcher's home screen. The activity offers it every key before its own handling. */
object SaInput {
    private val queue = ConcurrentLinkedQueue<SaButton>()
    fun poll(): SaButton? = queue.poll()

    fun takesPad(): Boolean =
        SaLauncher.ENABLED && UiNavigator.route.value == AppRoute.Home &&
            MainActivityRuntime.eState.value == EmuState.STOPPED &&
            MainActivityRuntime.setupComplete.value &&
            !com.armsx2.ui.common.PadModals.visible

    fun onKey(event: KeyEvent): Boolean {
        if (!takesPad()) return false
        val b = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> SaButton.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> SaButton.DOWN
            KeyEvent.KEYCODE_BUTTON_SELECT -> SaButton.LANGUAGE
            KeyEvent.KEYCODE_DPAD_LEFT -> SaButton.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> SaButton.RIGHT
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> SaButton.CONFIRM
            // Back on the home screen only closes a window (Quit is in the menu); the keys stay ours.
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> SaButton.BACK
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && (event.repeatCount == 0 || (b != SaButton.CONFIRM && b != SaButton.BACK))) queue.add(b)
        return true
    }

    /** A stick or HAT move, as the D-pad's. */
    fun nav(dx: Int, dy: Int) {
        if (dy < 0) queue.add(SaButton.UP) else if (dy > 0) queue.add(SaButton.DOWN)
        else if (dx < 0) queue.add(SaButton.LEFT) else if (dx > 0) queue.add(SaButton.RIGHT)
    }
}

/**
 * GTA - PS 2 DualScreen's own updates, from its GitHub releases (ARMSX2's updater is off in this build: it
 * would install the official ARMSX2, which has no bridge). Checked once each time the app starts; a
 * newer release is offered in a window, installed over this one (same package, same signing key).
 */
object SaUpdater {
    /** This build's version: the release tag is "v" + this. Raise it for each release. */
    const val VERSION = "1.5.0-beta.1"
    const val REPO = "AliasGprime/GTA-PS-2-DualScreen"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"

    sealed interface State {
        data class Available(val version: String, val notes: String, val apkUrl: String) : State
        data class Downloading(val pct: Int) : State
        data class Failed(val message: String) : State
    }

    /** The window's state: null when there is nothing to show. */
    val state = mutableStateOf<State?>(null)
    /** In the offer, which button the pad is on (Install or Later). */
    val installFocused = mutableStateOf(true)
    private var checked = false

    /** Once per run of the app: asks GitHub for the latest release, and offers it when newer. */
    suspend fun checkOnce() {
        if (checked) return
        checked = true
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val conn = java.net.URL(LATEST).openConnection() as java.net.HttpURLConnection
                val text = try {
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    conn.setRequestProperty("User-Agent", "GTA-PS2-DualScreen")
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val rel = org.json.JSONObject(text)
                val tag = rel.getString("tag_name")
                val assets = rel.optJSONArray("assets")
                val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                    .firstOrNull { it.getString("name").endsWith(".apk", ignoreCase = true) }
                    ?.getString("browser_download_url")
                if (apk != null && isNewer(tag, VERSION)) State.Available(tag.removePrefix("v"), cleanNotes(rel.optString("body", "")), apk)
                else null
            }.getOrNull() // offline or GitHub unreachable: say nothing, try again next start
        }
        if (found != null) {
            installFocused.value = true
            state.value = found
        }
    }

    fun install(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
        val offer = state.value as? State.Available ?: return
        state.value = State.Downloading(0)
        scope.launch {
            runCatching {
                val apk = SaLauncher.downloadApk(context, offer.apkUrl, "los-santos-link.apk") { state.value = State.Downloading(it) }
                SaLauncher.openInstaller(context, apk)
            }.onSuccess { state.value = null }
                .onFailure { state.value = State.Failed(it.message ?: it.javaClass.simpleName) }
        }
    }

    /** "1.2.0" > "1.1.9": the dotted numbers, compared one by one. */
    // "1.5.0-beta.1": the numbers before the dash first; for the same numbers, the release is newer than its betas
    internal fun isNewer(tag: String, installed: String): Boolean {
        fun numbers(v: String) = v.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        fun compare(a: List<Int>, b: List<Int>): Int {
            for (k in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(k) { 0 }
                val y = b.getOrElse(k) { 0 }
                if (x != y) return x.compareTo(y)
            }
            return 0
        }
        val r = tag.trim().removePrefix("v")
        val i = installed.trim().removePrefix("v")
        val core = compare(numbers(r.substringBefore('-')), numbers(i.substringBefore('-')))
        if (core != 0) return core > 0
        val rPre = r.substringAfter('-', "")
        val iPre = i.substringAfter('-', "")
        return when {
            rPre.isEmpty() -> iPre.isNotEmpty()
            iPre.isEmpty() -> false
            else -> compare(numbers(rPre.filter { it.isDigit() || it == '.' }.trim('.')), numbers(iPre.filter { it.isDigit() || it == '.' }.trim('.'))) > 0
        }
    }

    /** The release notes as plain text: markdown marks and links' targets dropped, kept short. */
    private fun cleanNotes(md: String): String =
        md.replace(Regex("\\[([^\\]]*)]\\([^)]*\\)"), "$1").replace("**", "").replace("*", "").replace("`", "")
            .lines().joinToString("\n") { it.trimEnd() }.trim().let { if (it.length > 900) it.take(900).trimEnd() + "..." else it }
}

/** Where the launcher's menu stands: main menu or Configurations, and the line chosen. */
private object SaMenu {
    /** The game choice screen: up when the app starts (once the setup is done), and from the menu's Game line. */
    val choosing = mutableStateOf(true)
    /** The game under the pad's focus there, as an index in [GtaGames.choice]. */
    val pick = androidx.compose.runtime.mutableIntStateOf(0)
    val inConfig = mutableStateOf(false)
    val selected = androidx.compose.runtime.mutableIntStateOf(0)
}

private data class SaItem(val title: String, val detail: String = "", val enabled: Boolean = true, val sub: String = "", val action: () -> Unit)

private val Sunset = Brush.verticalGradient(
    listOf(Color(0xFF1B0F24), Color(0xFF3A1730), Color(0xFF8A3A1E), Color(0xFFE08A2E)),
)
private val Accent = Color(0xFFF2B33D)
private val Panel = Color(0xCC0E0A12)

/** The SA build's own texts: French when the app is in French, English otherwise. Read in a
 *  composable, it recomposes on a language switch (it reads [com.armsx2.i18n.I18n.current]). */
fun tr(fr: String, en: String): String = if (com.armsx2.i18n.I18n.current == "fr") fr else en

/** Switches the whole app between French and English (saved; overrides the system language). */
fun toggleLanguage(context: Context) =
    com.armsx2.i18n.I18n.setLanguage(context, if (com.armsx2.i18n.I18n.current == "fr") "en" else "fr")

/** The FR | EN switch, top right of the launcher and the setup. Select on the pad does the same. */
@Composable
fun SaLanguageButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val fr = com.armsx2.i18n.I18n.current == "fr"
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .background(Panel, shape)
            .border(1.dp, Accent.copy(alpha = 0.6f), shape)
            .clickable { toggleLanguage(context) }
            .padding(3.dp),
    ) {
        for ((code, on) in listOf("FR" to fr, "EN" to !fr)) {
            Text(
                code,
                color = if (on) Color(0xFF1B0F24) else Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(if (on) Accent else Color.Transparent, RoundedCornerShape(13.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** The launcher's colours as a Material scheme, so stock screens (the setup) take the same look. */
private val SaColors = androidx.compose.material3.darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1B0F24),
    primaryContainer = Color(0xFF5A2A1A),
    onPrimaryContainer = Color(0xFFFFE0B0),
    secondary = Color(0xFFE08A2E),
    background = Color(0xFF1B0F24),
    onBackground = Color.White,
    surface = Color(0xFF221327),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2E1A2C),
    onSurfaceVariant = Color(0xFFE8D2C4),
    outline = Color(0xFFB07A50),
    outlineVariant = Color(0xFF5A3A40),
    error = Color(0xFFFF7A6B),
)

/** The in-game quick menu's panel: the launcher's sunset, darkened so the rows stay readable. */
val SaPanelBrush: Brush = Brush.verticalGradient(
    listOf(Color(0xF21B0F24), Color(0xF22A1430), Color(0xF23A1A22), Color(0xF25A2A18)),
)

/** The launcher's colours for ARMSX2's own screens (the in-game quick menu); unchanged outside the SA build. */
@Composable
fun SaMenuTheme(content: @Composable () -> Unit) {
    if (!SaLauncher.ENABLED) { content(); return }
    androidx.compose.material3.MaterialTheme(
        colorScheme = SaColors,
        typography = androidx.compose.material3.MaterialTheme.typography,
        shapes = androidx.compose.material3.MaterialTheme.shapes,
        content = content,
    )
}

/** Launcher theme + sunset backdrop, for the setup wizard. */
@Composable
fun SaThemed(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    androidx.compose.material3.MaterialTheme(
        colorScheme = SaColors,
        typography = androidx.compose.material3.MaterialTheme.typography,
        shapes = androidx.compose.material3.MaterialTheme.shapes,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides Color.White,
        ) {
            Box(Modifier.fillMaxSize().background(Sunset)) {
                Box(Modifier.fillMaxSize().navigationBarsPadding(), content = content)
                SaLanguageButton(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 10.dp, end = 14.dp))
            }
        }
    }
}

/** The launcher's title block ("GRAND THEFT AUTO / San Andreas"). */
/** The setup's title: the GTA PS2DS picture (assets/waiting/art.webp). */
@Composable
fun SaSetupLogo(compact: Boolean = false) {
    val context = LocalContext.current
    val art = remember {
        runCatching { context.assets.open("waiting/art.webp").use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()
    } ?: return
    androidx.compose.foundation.Image(
        art, "GTA PS2DS",
        modifier = (if (compact) Modifier.height(44.dp) else Modifier.fillMaxWidth(0.92f))
            .clip(RoundedCornerShape(if (compact) 6.dp else 14.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
    )
}

@Composable
fun SaTitle(compact: Boolean = false) {
    Column(horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally) {
        Text("GRAND THEFT AUTO", color = Color.White.copy(alpha = 0.85f), fontSize = if (compact) 11.sp else 16.sp,
            fontWeight = FontWeight.Bold, letterSpacing = if (compact) 2.sp else 4.sp)
        Text(SaLauncher.game.value.title, color = Accent, fontSize = if (compact) 24.sp else 44.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun SaLauncherScreen() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        SaLauncher.load(context)
        // the setup's "Apply" on the AYN Thor page
        ThorPreset.applyPending(context)
        // which games have their disc (the game choice greys out the others)
        withContext(Dispatchers.IO) { SaLauncher.refreshAvailable(context) }
        // the game choice opens on the last game played (kept when the app closes)
        if (SaMenu.choosing.value) SaMenu.pick.intValue = GtaGames.choice.indexOf(SaLauncher.lastPlayed(context)).coerceAtLeast(0)
    }
    val path = SaLauncher.gamePath.value
    val g = SaLauncher.game.value
    // Two-screen devices: the bottom screen describes the game (the one under the focus on the game choice, then
    // the one chosen) until PLAY opens the PDA there. Back from a game, the PDA closes and the description returns.
    val stopped = MainActivityRuntime.eState.value == EmuState.STOPPED
    androidx.compose.runtime.DisposableEffect(stopped) {
        if (stopped) {
            if (sacompanion.pda.PdaHost.isOpen) sacompanion.pda.PdaHost.close()
            GameChoicePanel.show(context)
        }
        onDispose { GameChoicePanel.hide() }
    }
    val biosPath = MainActivityRuntime.bios.value
    val biosOk = biosPath?.let { File(it).isFile } == true

    // Which disc the chosen file is, read from the disc itself (not booted).
    var disc by remember { mutableStateOf<DiscIdentity.Id?>(null) }
    var checking by remember { mutableStateOf(false) }
    LaunchedEffect(path, g) {
        disc = null
        if (path == null) {
            checking = true
            val found = withContext(Dispatchers.IO) { SaLauncher.findInGameFolders(context) }
            checking = false
            if (found != null) SaLauncher.setGame(context, found)
            return@LaunchedEffect
        }
        checking = true
        disc = withContext(Dispatchers.IO) { SaLauncher.identify(context, path) }
        checking = false
        // a disc picked by hand, or found by name: the launcher follows its version (serial, patches...)
        GtaGames.versionOf(g, disc?.serial, disc?.crc)?.let { v -> if (!v.crc.equals(g.crc, ignoreCase = true)) SaLauncher.useVersion(context, v, path) }
    }
    val gameOk = path != null && SaLauncher.isSupported(disc)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The Thor settings window: null = closed, false = asking, true = applied
    var thorDialog by remember { mutableStateOf<Boolean?>(null) }
    // Credits: the button bottom left (LEFT on the pad reaches it) and its page
    var creditsFocused by remember { mutableStateOf(false) }
    // the Game line on the left, when both versions are there (LEFT on the pad reaches it, A switches)
    var versionFocused by remember { mutableStateOf(false) }
    // the list of the game's versions the Game line opens (null: closed), and the line under the focus in it
    var versionMenu by remember { mutableStateOf(false) }
    var versionSel by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var creditsOpen by remember { mutableStateOf(false) }
    var creditLink by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var thorApplyFocused by remember { mutableStateOf(true) }
    // What is already in place, read when the window opens (null: still reading)
    var thorCheck by remember { mutableStateOf<List<Boolean>?>(null) }
    // the window shows the game's recommended patches (true) or the Thor's emulator settings (false)
    var dialogPatches by remember { mutableStateOf(false) }
    val openThor: () -> Unit = {
        dialogPatches = false
        thorApplyFocused = true
        thorCheck = null
        thorDialog = false
        scope.launch { thorCheck = withContext(Dispatchers.IO) { ThorPreset.check(context).flags } }
    }
    // The patches' window: what the player ticks (null: still reading), and the pad's place in it
    var patchChoice by remember { mutableStateOf<List<Boolean>?>(null) }
    var patchRow by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var patchButton by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val readPatches: suspend (GtaGame) -> Unit = { game ->
        val now = withContext(Dispatchers.IO) { GamePatches.check(context, game) }
        thorCheck = now
        patchChoice = now
    }
    val openPatches: () -> Unit = {
        // the last result belongs to the game it was for
        GamePatches.status.value = null
        dialogPatches = true
        thorApplyFocused = true
        thorCheck = null
        patchChoice = null
        patchRow = 0
        patchButton = 0
        thorDialog = false
        val game = SaLauncher.game.value
        scope.launch { readPatches(game) }
    }
    val applyThor: () -> Unit = applyThor@{
        val flags = thorCheck ?: return@applyThor
        if (!dialogPatches && flags.all { it }) return@applyThor
        if (!dialogPatches) {
            thorDialog = true
            ThorPreset.apply(context, ThorPreset.Check.of(flags))
            return@applyThor
        }
        // read now, not from the screen as it was: the pad loop keeps the first copy of this action
        val game = SaLauncher.game.value
        // the PSP's settings only write PPSSPP's game configs: no PS2 disc to read
        val gamePath = if (GamePatches.psp.value) "" else SaLauncher.gamePath.value
        GamePatches.status.value = if (gamePath == null) tr("Choisis d'abord le jeu", "Choose the game first")
            else if (GamePatches.psp.value) tr("Application...", "Applying...")
            else tr("Recherche des patches...", "Looking for the patches...")
        val choice = patchChoice ?: GamePatches.defaults(game)
        gamePath?.let { p ->
            GamePatches.busy.value = true
            scope.launch {
                GamePatches.status.value = runCatching { GamePatches.install(context, p, game, choice) }
                    .getOrElse { GamePatches.problem = true; tr("patches : erreur (${it.message})", "patches: error (${it.message})") }
                // what is really on now (a patch the database lacks stays off)
                val now = withContext(Dispatchers.IO) { GamePatches.check(context, game) }
                thorCheck = now
                patchChoice = now
                GamePatches.busy.value = false
                // done: the window closes; something undone: it stays up with what happened
                if (!GamePatches.problem) thorDialog = null
            }
        }
    }

    // The game choice's settings (the gear): the ISO folder, the AYN Thor settings
    var gearFocused by remember { mutableStateOf(false) }
    var gearOpen by remember { mutableStateOf(false) }
    var gearSel by remember { mutableStateOf(0) }
    var folderStatus by remember { mutableStateOf<String?>(null) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            MainActivityRuntime.setRomsDirs(listOf(uri.toString()))
            folderStatus = tr("Recherche des jeux...", "Looking for the games...")
            scope.launch {
                val found = withContext(Dispatchers.IO) { SaLauncher.scanFolder(context, uri.toString()) }
                folderStatus = GtaGames.all.joinToString("   ") { g -> g.title + if (found[g.id] != null) " ✓" else " ✕" }
            }
        }
    }
    val gearItems: List<Pair<String, () -> Unit>> = listOf(
        tr("Dossier des ISO", "ISO folder") to { folderPicker.launch(null) },
        tr("Réglages recommandés pour AYN Thor", "Recommended settings for AYN Thor") to { openThor() },
    )

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            SaLauncher.setGame(context, SaLauncher.pathOfPicked(uri))
        }
    }

    val gameDetail = when {
        path == null && checking -> tr("Recherche du jeu dans le dossier de jeux...", "Looking for the game in the games folder...")
        path == null -> tr("Aucun jeu choisi", "No game chosen")
        checking -> tr("Vérification de ${SaLauncher.displayName(path)}...", "Checking ${SaLauncher.displayName(path)}...")
        else -> SaLauncher.verdict(SaLauncher.displayName(path), disc)
    }

    // ARMSX2's notifications (top left in game), read again each time the menu is shown
    var osdOn by remember { mutableStateOf(com.armsx2.config.ConfigStore.loadGlobal().osd.osdShowMessages) }
    LaunchedEffect(SaMenu.inConfig.value) { osdOn = com.armsx2.config.ConfigStore.loadGlobal().osd.osdShowMessages }
    var turboOn by remember { mutableStateOf(SaLauncher.loadingTurbo()) }
    var pdaOn by remember { mutableStateOf(SaLauncher.pdaEnabled()) }
    // the PSP copy of a Stories game, run by the built-in PPSSPP (prototype)
    // PS2 or PSP: the one there when only one is, the player's last choice when both are (kept per game)
    val prefs = remember { context.getSharedPreferences(SaLauncher.PREFS, android.content.Context.MODE_PRIVATE) }
    // every PSP copy found (several versions may be), and the one chosen (kept per game, else the first)
    var pspPaths by remember(g.id) { mutableStateOf<List<String>>(emptyList()) }
    var pspPath by remember(g.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(g.id) {
        pspPaths = if (PspVersion.has(g)) withContext(Dispatchers.IO) { PspVersion.findAll(context, g) } else emptyList()
        pspPath = prefs.getString("pspPath_${g.id}", null)?.takeIf { it in pspPaths } ?: pspPaths.firstOrNull()
    }
    var pspChosen by remember(g.id) { mutableStateOf(prefs.getBoolean("psp_${g.id}", false)) }
    val pspOk = pspPath != null
    // every version found: the PS2 discs of the game, then its PSP copy
    val ps2Found = remember(g.id, SaLauncher.versionsChanged.intValue) { SaLauncher.versionsFound(context, g) }
    val choices = ps2Found.map { (v, p) -> VersionChoice("PS2 · ${v.region} ${discVersion(v.version, p)}", SaLauncher.displayName(p), v, p) } +
        pspPaths.map { VersionChoice("PSP · ${PspVersion.label(it)}", SaLauncher.displayName(it), null, it) }
    val bothVersions = choices.size > 1
    val psp = when {
        gameOk && pspOk -> pspChosen
        pspOk -> !checking
        else -> false
    }
    // the one in use, for the list's focus
    val versionNow = choices.indexOfFirst { c -> if (psp) c.version == null && c.path == pspPath else c.version?.crc.equals(g.crc, ignoreCase = true) && c.path == path }
    val pickVersion: (Int) -> Unit = { i ->
        choices.getOrNull(i)?.let { c ->
            pspChosen = c.version == null
            prefs.edit().putBoolean("psp_${g.id}", pspChosen).apply()
            if (pspChosen) { pspPath = c.path; prefs.edit().putString("pspPath_${g.id}", c.path).apply() }
            c.version?.let { SaLauncher.useVersion(context, it, c.path) }
        }
        versionMenu = false
        SaMenu.inConfig.value = false
        SaMenu.selected.intValue = 0
    }
    val switchVersion: () -> Unit = {
        if (bothVersions) {
            versionSel = versionNow.coerceAtLeast(0)
            versionMenu = true
        }
    }
    val pdaHere = if (psp) PspVersion.hasPda(g) else g.pda
    var pspOsdOn by remember { mutableStateOf(true) }
    LaunchedEffect(SaMenu.inConfig.value, psp) { if (psp) pspOsdOn = withContext(Dispatchers.IO) { PpssppPreset.osdOn(context) } }

    val playPs2 = SaItem(
        tr("JOUER", "PLAY"),
        when {
            !biosOk -> tr("Il manque le BIOS PS2", "The PS2 BIOS is missing")
            !gameOk -> tr("Il faut GTA ${g.title} (${SaLauncher.versionLabels(g)})", "Needs GTA ${g.title} (${SaLauncher.versionLabels(g)})")
            else -> ""
        },
        enabled = biosOk && gameOk,
    ) {
        path?.let {
            SaLauncher.markPlayed(context, g)
            GameChoicePanel.hide()
            // the PDA on the bottom screen, the game on the top one
            if (pdaOn && g.pda) SaLauncher.openCompanion(context) { SaLauncher.play(it) } else SaLauncher.play(it)
        }
    }
    // the PSP copy in the built-in PPSSPP; the PDA on the bottom screen when the PSP bridge knows the game
    val playPsp = SaItem(tr("JOUER", "PLAY")) {
        pspPath?.let { p ->
            SaLauncher.markPlayed(context, g)
            GameChoicePanel.hide()
            if (pdaOn && PspVersion.hasPda(g)) SaLauncher.openCompanion(context) { PspVersion.play(context, p) }
            else PspVersion.play(context, p)
        }
    }
    val items = listOf(if (psp) playPsp else playPs2) +
    // each version its own: the PS2's patches and settings, the PSP's PPSSPP settings (this game only)
    (if (!GamePatches.has(g, psp)) emptyList() else listOf(
        SaItem(tr("Paramètres recommandés", "Recommended settings"), sub = GamePatches.summary(g, psp)) { GamePatches.psp.value = psp; openPatches() },
    )) + (if (if (psp) !PspVersion.hasPda(g) else !g.pda) emptyList() else listOf(
        // the bridges do it (the PS2's, the PSP's), so every game they know has it (one setting for all of them)
        SaItem(
            tr("Chargements rapides", "Fast loading"),
            if (turboOn) tr("Activés", "On") else tr("Désactivés", "Off"),
            sub = tr("Pleine vitesse pendant les écrans de chargement", "Full speed during loading screens"),
        ) { turboOn = SaLauncher.setLoadingTurbo(!turboOn) },
    )) + (if (!pdaHere) emptyList() else listOf(
        SaItem(
            "PDA - Companion",
            if (pdaOn) tr("Activé", "On") else tr("Désactivé", "Off"),
            sub = tr("La carte et le HUD sur l'écran du bas", "The map and HUD on the bottom screen"),
        ) { pdaOn = SaLauncher.setPdaEnabled(!pdaOn) },
    )) + listOf(
        SaItem("Configurations") {
            SaMenu.inConfig.value = true
            SaMenu.selected.intValue = 0
        },
        SaItem(tr("Quitter", "Quit")) { SaLauncher.quitAll(context) },
    )
    // The Configurations submenu; B or Retour goes back to the main menu, on Configurations
    val closeConfig = {
        SaMenu.inConfig.value = false
        SaMenu.selected.intValue = items.indexOfFirst { it.title == "Configurations" }.coerceAtLeast(0)
    }
    // the PSP version's: PPSSPP's settings and messages; the disc, patches, memory cards and BIOS are the PS2 version's
    val configItems = if (psp) listOf(
        SaItem(tr("Réglages recommandés pour AYN Thor", "Recommended settings for AYN Thor"),
            tr("Boutons, image et messages", "Buttons, picture and messages")) { openThor() },
        SaItem(tr("Réglages de l'émulateur", "Emulator Settings"), tr("PPSSPP : son accueil, puis Réglages", "PPSSPP: its home screen, then Settings")) {
            PspVersion.openSettings(context)
        },
        SaItem(
            tr("Messages à l'écran", "On-screen messages"),
            if (pspOsdOn) tr("Activés · les messages de PPSSPP en haut", "On · PPSSPP's messages, at the top") else tr("Désactivés", "Off"),
        ) { pspOsdOn = PpssppPreset.setOsd(context, !pspOsdOn) },
        SaItem(tr("Retour", "Back")) { closeConfig() },
    ) else listOf(
        SaItem(tr("Choisir le jeu", "Choose the game"), gameDetail) { picker.launch(arrayOf("*/*")) },
        SaItem("Patches", if (gameOk) tr("Seulement ceux de GTA ${g.title} (${g.serial})", "Only GTA ${g.title}'s (${g.serial})") else tr("Choisis d'abord le jeu", "Choose the game first"),
            enabled = gameOk) { SaLauncher.openPatches(path) },
        SaItem(tr("Réglages recommandés pour AYN Thor", "Recommended settings for AYN Thor"),
            tr("Boutons, image et messages", "Buttons, picture and messages")) { openThor() },
        // ARMSX2's own settings, opened on the Renderer tab (the others are a tab away)
        SaItem(tr("Réglages de l'émulateur", "Emulator Settings"), tr("Image, manette, son, performances...", "Picture, controller, sound, performance...")) {
            UiNavigator.navigate(AppRoute.Settings(SettingsCategory.Graphics))
        },
        SaItem(
            tr("Messages à l'écran", "On-screen messages"),
            if (osdOn) tr("Activés · les messages d'ARMSX2 en haut à gauche", "On · ARMSX2's messages, top left")
            else tr("Désactivés", "Off"),
        ) { osdOn = SaLauncher.setOsdMessages(!osdOn) },
        SaItem(tr("Cartes mémoire", "Memory cards"), tr("Tes sauvegardes du jeu", "Your game saves")) { UiNavigator.navigate(AppRoute.MemoryCardManager()) },
        SaItem("BIOS", if (biosOk) File(biosPath!!).name else tr("Aucun BIOS", "No BIOS")) { UiNavigator.navigate(AppRoute.BiosManager()) },
        SaItem(tr("Retour", "Back")) { closeConfig() },
    )
    val inConfig = SaMenu.inConfig.value
    val shown = if (inConfig) configItems else items
    val chooseGame: (GtaGame) -> Unit = chooseGame@{
        // a game whose disc is missing stays on the choice screen
        if (it.upcoming || SaLauncher.available[it.id] == false) return@chooseGame
        SaLauncher.selectGame(context, it)
        SaMenu.inConfig.value = false
        SaMenu.selected.intValue = 0
        SaMenu.choosing.value = false
    }

    // Kept outside the screen, so coming back from a settings page lands on the same line
    var selected by SaMenu.selected
    // the PSP version's menu is shorter: back on PLAY if the line chosen is gone
    LaunchedEffect(shown.size) { if (selected > shown.lastIndex) selected = 0 }
    // The pad, read once a frame, on the list as it is now (the game found, the BIOS set...)
    val current by androidx.compose.runtime.rememberUpdatedState(shown)
    // the same for the version switch: the loop below starts once, before the PSP copy is found
    val twoVersions by androidx.compose.runtime.rememberUpdatedState(bothVersions)
    val switchNow by androidx.compose.runtime.rememberUpdatedState(switchVersion)
    val choicesNow by androidx.compose.runtime.rememberUpdatedState(choices)
    val pickNow by androidx.compose.runtime.rememberUpdatedState(pickVersion)
    // A newer GTA - PS 2 DualScreen on GitHub? Asked once per start, quietly when offline.
    LaunchedEffect(Unit) { SaUpdater.checkOnce() }
    LaunchedEffect(Unit) {
        while (true) {
            androidx.compose.runtime.withFrameNanos { }
            while (true) {
                val list = current
                val button = SaInput.poll() ?: break
                // The update window, when up, takes the pad first
                when (SaUpdater.state.value) {
                    is SaUpdater.State.Available -> {
                        when (button) {
                            SaButton.CONFIRM -> if (SaUpdater.installFocused.value) SaUpdater.install(context, scope) else SaUpdater.state.value = null
                            SaButton.BACK -> SaUpdater.state.value = null
                            SaButton.LANGUAGE -> toggleLanguage(context)
                            else -> SaUpdater.installFocused.value = !SaUpdater.installFocused.value
                        }
                        continue
                    }
                    is SaUpdater.State.Failed -> {
                        if (button == SaButton.CONFIRM || button == SaButton.BACK) SaUpdater.state.value = null
                        continue
                    }
                    is SaUpdater.State.Downloading -> continue
                    null -> {}
                }
                // The game choice screen: left and right between the games (no wrap), A picks
                if (SaMenu.choosing.value && thorDialog == null && gearOpen) {
                    when (button) {
                        SaButton.UP -> gearSel = (gearSel - 1).coerceAtLeast(0)
                        SaButton.DOWN -> gearSel = (gearSel + 1).coerceAtMost(gearItems.lastIndex)
                        SaButton.CONFIRM -> gearItems[gearSel].second()
                        SaButton.BACK -> gearOpen = false
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        else -> {}
                    }
                    continue
                }
                if (SaMenu.choosing.value && thorDialog == null) {
                    val games = GtaGames.choice
                    when (button) {
                        // left / right between the games, down to the gear, up back to the games
                        SaButton.LEFT -> { gearFocused = false; SaMenu.pick.intValue = (SaMenu.pick.intValue - 1).coerceAtLeast(0) }
                        SaButton.RIGHT -> { gearFocused = false; SaMenu.pick.intValue = (SaMenu.pick.intValue + 1).coerceAtMost(games.lastIndex) }
                        SaButton.DOWN -> gearFocused = true
                        SaButton.UP -> gearFocused = false
                        SaButton.CONFIRM -> if (gearFocused) { gearSel = 0; folderStatus = null; gearOpen = true }
                            else chooseGame(games[SaMenu.pick.intValue])
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        SaButton.BACK -> {}
                    }
                    continue
                }
                if (creditsOpen) {
                    when (button) {
                        SaButton.UP -> creditLink = (creditLink - 1 + SaCreditsStops) % SaCreditsStops
                        SaButton.DOWN -> creditLink = (creditLink + 1) % SaCreditsStops
                        SaButton.CONFIRM -> SaCredits.list.getOrNull(creditLink)?.let { SaCredits.open(context, it.url) }
                        SaButton.BACK -> creditsOpen = false
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        else -> {}
                    }
                    continue
                }
                if (versionMenu) {
                    when (button) {
                        SaButton.UP -> versionSel = (versionSel - 1).coerceAtLeast(0)
                        SaButton.DOWN -> versionSel = (versionSel + 1).coerceAtMost(choicesNow.lastIndex)
                        SaButton.CONFIRM -> pickNow(versionSel)
                        SaButton.BACK -> versionMenu = false
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        else -> {}
                    }
                    continue
                }
                if (versionFocused && thorDialog == null) {
                    when (button) {
                        SaButton.CONFIRM -> switchNow()
                        SaButton.DOWN -> { versionFocused = false; creditsFocused = true }
                        SaButton.RIGHT, SaButton.BACK -> versionFocused = false
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        else -> {}
                    }
                    continue
                }
                if (creditsFocused && thorDialog == null) {
                    when (button) {
                        SaButton.CONFIRM -> { creditLink = 0; creditsOpen = true }
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        SaButton.LEFT -> {}
                        SaButton.UP -> { creditsFocused = false; if (twoVersions) versionFocused = true }
                        else -> creditsFocused = false
                    }
                    continue
                }
                if (dialogPatches && thorDialog != null) {
                    // The patches' window: up / down through the lines and the buttons' row, A ticks a line or
                    // presses a button, left / right between the buttons
                    val n = GamePatches.lines(SaLauncher.game.value).size
                    val buttons = patchButtons(thorCheck, patchChoice)
                    patchButton = patchButton.coerceIn(0, buttons.lastIndex)
                    when {
                        GamePatches.busy.value -> {}
                        button == SaButton.BACK -> thorDialog = null
                        button == SaButton.UP -> patchRow = (patchRow - 1).coerceAtLeast(0)
                        // down onto the buttons lands on Apply
                        button == SaButton.DOWN -> { if (patchRow == n - 1) patchButton = buttons.lastIndex; patchRow = (patchRow + 1).coerceAtMost(n) }
                        patchRow == n && button == SaButton.LEFT -> patchButton = (patchButton - 1).coerceAtLeast(0)
                        patchRow == n && button == SaButton.RIGHT -> patchButton = (patchButton + 1).coerceAtMost(buttons.lastIndex)
                        button == SaButton.CONFIRM && patchRow < n ->
                            patchChoice = patchChoice?.toMutableList()?.also { it[patchRow] = !it[patchRow] }
                        button == SaButton.CONFIRM -> when (buttons.getOrNull(patchButton)) {
                            PatchButton.CANCEL -> thorDialog = null
                            PatchButton.APPLY -> applyThor()
                            null -> {}
                        }
                        else -> {}
                    }
                    continue
                }
                when (thorDialog) {
                    // Asking: any direction moves between Annuler and Appliquer
                    false -> when {
                        button == SaButton.BACK -> thorDialog = null
                        thorCheck == null -> {}
                        // all already set: only OK
                        GamePatches.busy.value -> {}
                        thorCheck!!.all { it } -> if (button == SaButton.CONFIRM) thorDialog = null
                        button == SaButton.CONFIRM -> if (thorApplyFocused) applyThor() else thorDialog = null
                        else -> thorApplyFocused = !thorApplyFocused
                    }
                    true -> when {
                        GamePatches.busy.value -> {}
                        button == SaButton.BACK -> thorDialog = null
                        button == SaButton.CONFIRM -> thorDialog = null
                    }
                    null -> when (button) {
                        SaButton.UP -> selected = (selected - 1 + list.size) % list.size
                        SaButton.DOWN -> selected = (selected + 1) % list.size
                        SaButton.CONFIRM -> list.getOrNull(selected)?.takeIf { it.enabled }?.action?.invoke()
                        // B: Configurations back to the menu, the menu back to the game choice
                        SaButton.BACK -> if (SaMenu.inConfig.value) closeConfig() else openChooser()
                        SaButton.LANGUAGE -> toggleLanguage(context)
                        // LEFT: the Game line when there are two versions to switch between, otherwise the credits
                        SaButton.LEFT -> if (twoVersions) versionFocused = true else creditsFocused = true
                        else -> {}
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Sunset)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 28.dp)) {
            // Title and status
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Text("GRAND THEFT AUTO", color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                // long titles (Liberty City Stories) take two lines: a smaller size, and a line height that keeps them apart
                val long = g.title.length > 12
                Text(g.title, color = Accent, fontSize = if (long) 44.sp else 52.sp, lineHeight = if (long) 48.sp else 58.sp,
                    fontWeight = FontWeight.Black, maxLines = 2)
                Text((if (psp) "PlayStation Portable  ·  " else "PlayStation 2  ·  ") + (if (g.companion) "SA Companion  ·  " else "") + "v${SaUpdater.VERSION}", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
                Spacer(Modifier.height(28.dp))
                // The version to play: PS2 or PSP, A (or a touch) switches when both are in the games folder
                val ps2Text = when {
                    gameOk -> "${g.region} ${discVersion(g.version, path.orEmpty())}".let { tr("PS2 · $it prêt", "PS2 · $it ready") }
                    GtaGames.versionsOf(g).any { it.serial == disc?.serial } -> tr("version non prise en charge", "unsupported version")
                    else -> tr("à choisir", "to choose")
                }
                val pspText = pspPath?.let { tr("PSP · ${PspVersion.label(it)} prêt", "PSP · ${PspVersion.label(it)} ready") } ?: ""
                VersionStatus(
                    label = tr("Jeu", "Game"),
                    ok = if (psp) pspOk else gameOk,
                    text = if (psp) pspText else ps2Text,
                    other = if (!bothVersions) null else tr("${choices.size} versions", "${choices.size} versions"),
                    focused = versionFocused,
                ) { if (thorDialog == null) { versionFocused = false; switchVersion() } }
                if (!psp) Status("BIOS", biosOk, if (biosOk) tr("prêt", "ready") else tr("manquant", "missing"))
                val filesOk = android.os.Environment.isExternalStorageManager()
                Status("PDA", filesOk && pdaHere, when {
                    !pdaHere -> tr("pas encore pour ${g.title}" + (if (psp) " PSP" else ""), "not yet for ${g.title}" + (if (psp) " PSP" else ""))
                    !filesOk -> tr("autorise l'accès à tous les fichiers", "allow all files access")
                    !pdaOn -> tr("désactivé", "off")
                    else -> tr("intégré · s'ouvre sur l'écran du bas", "built in · opens on the bottom screen")
                })
            }
            // Menu: as tall as its lines (scrolls past the screen's height), centred
            // top: clear of the FR | EN button
            Box(Modifier.fillMaxHeight().padding(top = 30.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // PLAY: a green button of its own above the menu (still line 0 for the pad)
            if (!inConfig) {
                val play = shown[0]
                PlayButton(play, selected == 0 && !creditsFocused && !versionFocused) {
                    if (thorDialog == null) {
                        selected = 0
                        if (play.enabled) play.action()
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth()
                    .background(Panel, RoundedCornerShape(14.dp))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (inConfig) 0.dp else 2.dp),
            ) {
                if (inConfig)
                    Text("CONFIGURATIONS", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp, modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 2.dp))
                shown.forEachIndexed { i, item ->
                    if (!inConfig && i == 0) return@forEachIndexed
                    MenuRow(item, i == selected && !creditsFocused && !versionFocused, big = false, small = inConfig) {
                        if (thorDialog != null) return@MenuRow
                        selected = i
                        if (item.enabled) item.action()
                    }
                }
            }
            }
            }
        }
        if (versionMenu && !SaMenu.choosing.value) VersionDialog(choices, versionSel, versionNow, { pickVersion(it) }) { versionMenu = false }
        if (SaMenu.choosing.value) {
            GameChoice(SaMenu.pick.intValue, { gearFocused = false; SaMenu.pick.intValue = it }, chooseGame)
            GearButton(gearFocused, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp)) {
                gearFocused = true; gearSel = 0; folderStatus = null; gearOpen = true
            }
            if (gearOpen) GearDialog(
                gearItems.map { it.first },
                gearSel,
                tr("Dossier actuel : ", "Current folder: ") +
                    (MainActivityRuntime.romsDirs.value.firstOrNull()?.let(SaLauncher::displayName) ?: tr("aucun", "none")),
                folderStatus,
                onPick = { gearSel = it; gearItems[it].second() },
                onClose = { gearOpen = false },
            )
        }
        SaLanguageButton(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp))
        if (!SaMenu.choosing.value) SaCreditsButton(creditsFocused, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp)) {
            creditsFocused = true
            creditLink = 0
            creditsOpen = true
        }
        if (creditsOpen) SaCreditsScreen(creditLink) { creditsOpen = false }
        SaUpdater.state.value?.let { UpdateDialog(it, SaUpdater.installFocused.value, { SaUpdater.install(context, scope) }) { SaUpdater.state.value = null } }
        if (dialogPatches && thorDialog != null) PatchesDialog(
            lines = GamePatches.lines(g),
            warnings = GamePatches.warnings(g),
            optionalFrom = GamePatches.optionalFrom(g),
            current = thorCheck,
            choice = patchChoice,
            row = patchRow,
            button = patchButton,
            status = GamePatches.status.value,
            busy = GamePatches.busy.value,
            onToggle = { i -> patchRow = i; patchChoice = patchChoice?.toMutableList()?.also { it[i] = !it[i] } },
            onButton = { b ->
                when (b) {
                    PatchButton.CANCEL -> thorDialog = null
                    PatchButton.APPLY -> applyThor()
                }
            },
        ) else thorDialog?.let { applied ->
            ThorDialog(
                lines = ThorPreset.summary,
                applied = applied,
                check = thorCheck,
                applyFocused = thorApplyFocused,
                onApply = applyThor,
                onClose = { thorDialog = null },
            )
        }
    }
}

/** Opens the game choice screen, on the game the launcher is on. */
private fun openChooser() {
    SaMenu.pick.intValue = GtaGames.choice.indexOf(SaLauncher.game.value).coerceAtLeast(0)
    SaMenu.choosing.value = true
}

/**
 * The game choice screen: one slanted panel per game, in release order, each a wallpaper with the game's logo in
 * the middle, split by gold lines. The game under the pad's focus gets a wider panel in full colour; the others
 * fade to grey and their logo shrinks.
 */
@Composable
private fun GameChoice(pick: Int, onFocus: (Int) -> Unit, onChoose: (GtaGame) -> Unit) {
    val context = LocalContext.current
    val games = GtaGames.choice
    fun asset(name: String) = runCatching { context.assets.open(name).use { android.graphics.BitmapFactory.decodeStream(it) } }
        .getOrNull()?.asImageBitmap()
    val backgrounds = remember { games.map { asset(it.background) } }
    val logos = remember { games.map { asset(it.logo) } }
    val spring = androidx.compose.animation.core.tween<Float>(450, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    val weights = games.indices.map { androidx.compose.animation.core.animateFloatAsState(if (it == pick) 1.3f else 1f, spring, label = "w$it").value }
    // a game whose disc is missing (or not the version supported) stays grey, even under the focus
    val missing = games.map { it.upcoming || SaLauncher.available[it.id] == false }
    val fades = games.indices.map { androidx.compose.animation.core.animateFloatAsState(if (it == pick && !missing[it]) 0f else 1f, spring, label = "f$it").value }
    val zooms = games.indices.map { androidx.compose.animation.core.animateFloatAsState(if (it == pick) 1f else 0.82f, spring, label = "z$it").value }
    val total = weights.sum()
    // the bottom screen (two-screen devices) describes the game under the focus
    androidx.compose.runtime.LaunchedEffect(pick) { GameChoicePanel.pick.intValue = pick }
    // x of the line between panel k-1 and k at height y; the outer edges are straight
    fun edge(k: Int, y: Float, w: Float, h: Float): Float = when (k) {
        0 -> 0f
        games.size -> w
        else -> weights.take(k).sum() / total * w + h * 0.06f * (1f - 2f * y / h)
    }
    val gold = Brush.verticalGradient(listOf(Color(0xFFFFE9A8), Color(0xFFF2B33D), Color(0xFFB9781B)))

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(pick, games.size) {
                detectTapGestures { p ->
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val i = games.indices.firstOrNull { p.x < edge(it + 1, p.y, w, h) } ?: games.lastIndex
                    if (i == pick) onChoose(games[i]) else onFocus(i)
                }
            },
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            games.indices.forEach { i ->
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(edge(i, 0f, w, h), 0f); lineTo(edge(i + 1, 0f, w, h), 0f)
                    lineTo(edge(i + 1, h, w, h), h); lineTo(edge(i, h, w, h), h); close()
                }
                val left = minOf(edge(i, 0f, w, h), edge(i, h, w, h))
                val right = maxOf(edge(i + 1, 0f, w, h), edge(i + 1, h, w, h))
                val back = backgrounds[i]
                val logo = logos[i]
                val sat = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                    androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(1f - 0.8f * fades[i]) })
                // the panel's middle at mid height
                val cx = (edge(i, h / 2f, w, h) + edge(i + 1, h / 2f, w, h)) / 2f
                clipPath(path) {
                    if (back != null) {
                        // the wallpaper filling the panel, keeping the side the game says
                        val scale = maxOf((right - left) / back.width, h / back.height)
                        val dw = back.width * scale; val dh = back.height * scale
                        // the character in the panel's middle, without leaving a gap at either side
                        val x = (cx - dw * games[i].backgroundFocusX).coerceIn(right - dw, left)
                        drawImage(
                            back,
                            dstOffset = androidx.compose.ui.unit.IntOffset(x.toInt(), ((h - dh) / 2f).toInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()),
                            colorFilter = sat,
                        )
                    }
                    if (logo != null) {
                        // the logo centred across the panel, low down, its foot just above the banner
                        val maxW = (edge(i + 1, h / 2f, w, h) - edge(i, h / 2f, w, h)) * 0.62f
                        val maxH = h * 0.45f
                        val scale = minOf(maxW / logo.width, maxH / logo.height) * zooms[i]
                        val dw = logo.width * scale; val dh = logo.height * scale
                        drawImage(
                            logo,
                            dstOffset = androidx.compose.ui.unit.IntOffset(((edge(i, h * 0.79f - dh / 2f, w, h) + edge(i + 1, h * 0.79f - dh / 2f, w, h)) / 2f - dw / 2f).toInt(), (h * 0.79f - dh).toInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()),
                            colorFilter = sat,
                        )
                    }
                    drawRect(Color.Black.copy(alpha = 0.5f * fades[i] + if (missing[i]) 0.2f else 0f))
                }
            }
            // a dark foot, so the banner reads on any art
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)), startY = h * 0.78f, endY = h))
            // the gold lines between the panels, on a dark edge
            for (k in 1 until games.size) {
                val top = androidx.compose.ui.geometry.Offset(edge(k, -20f, w, h), -20f)
                val bottom = androidx.compose.ui.geometry.Offset(edge(k, h + 20f, w, h), h + 20f)
                drawLine(Color.Black.copy(alpha = 0.7f), top, bottom, strokeWidth = 18f)
                drawLine(gold, top, bottom, strokeWidth = 8f)
            }
            // a thin gold frame
            drawRect(gold, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f))
        }
        // The banner across the bottom, over the gold line
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val shape = androidx.compose.foundation.shape.CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp)
            Box(
                Modifier
                    .background(Brush.horizontalGradient(listOf(Color(0xE63A1206), Color(0xF26E2A08), Color(0xE63A1206))), shape)
                    .border(3.dp, gold, shape)
                    .padding(horizontal = 34.dp, vertical = 4.dp),
            ) {
                Text(
                    tr("CHOISIS TON JEU", "CHOOSE YOUR GAME"),
                    style = androidx.compose.ui.text.TextStyle(
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF4D2), Color(0xFFF2B33D), Color(0xFFD9861C))),
                        shadow = androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(3f, 4f), 6f),
                    ),
                    fontSize = 28.sp, fontWeight = FontWeight.Black,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, letterSpacing = 3.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (games[pick].upcoming) tr("GTA ${games[pick].title} : bientôt", "GTA ${games[pick].title}: coming later")
                else if (missing[pick]) tr("GTA ${games[pick].title} : ISO introuvable ou pas une version prise en charge (${SaLauncher.versionLabels(games[pick])})",
                    "GTA ${games[pick].title}: ISO not found or not a supported version (${SaLauncher.versionLabels(games[pick])})")
                else "GTA ${games[pick].title} · ${SaLauncher.chosenVersion(LocalContext.current, games[pick]).label}   ·   " + tr("◀ ▶ choisir   A jouer", "◀ ▶ choose   A play"),
                color = if (missing[pick]) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** The AYN Thor settings: what they change, asked before, then what was done. */
/** The game choice's settings button: a gear, bottom left. */
@Composable
private fun GearButton(focused: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.then(Modifier.width(44.dp).height(44.dp))
            .background(if (focused) Accent else Color(0xCC0E0A12), androidx.compose.foundation.shape.CircleShape)
            .border(1.5.dp, Accent.copy(alpha = if (focused) 1f else 0.6f), androidx.compose.foundation.shape.CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (focused) Color(0xFF1B0F24) else Color.White
        androidx.compose.foundation.Canvas(Modifier.width(26.dp).height(26.dp)) {
            val c = center; val r = size.minDimension / 2f
            // eight teeth, a ring, a hole
            for (t in 0 until 8) rotate(t * 45f, c) {
                drawRect(tint, androidx.compose.ui.geometry.Offset(c.x - r * 0.16f, c.y - r), androidx.compose.ui.geometry.Size(r * 0.32f, r * 0.4f))
            }
            drawCircle(tint, r * 0.72f, c)
            drawCircle(if (focused) Accent else Color(0xFF0E0A12), r * 0.3f, c)
        }
    }
}

/** The game choice's settings: the ISO folder (games looked for again once picked) and the AYN Thor settings. */
@Composable
private fun GearDialog(items: List<String>, selected: Int, folder: String, status: String?, onPick: (Int) -> Unit, onClose: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xAA000000)).clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(520.dp)
                .background(Color(0xF21B0F24), RoundedCornerShape(16.dp))
                .border(2.dp, Accent, RoundedCornerShape(16.dp))
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("Paramètres", "Settings"), color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
            items.forEachIndexed { i, label -> DialogButton(label, i == selected, Modifier.fillMaxWidth()) { onPick(i) } }
            Text(folder, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
            status?.let { Text(it, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            Text(tr("B pour fermer", "B to close"), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ThorDialog(lines: List<String>, applied: Boolean, check: List<Boolean>?, applyFocused: Boolean, onApply: () -> Unit, onClose: () -> Unit) {
    val allSet = !applied && check?.all { it } == true
    Box(
        Modifier.fillMaxSize().background(Color(0xAA000000))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(520.dp)
                .background(Color(0xF21B0F24), RoundedCornerShape(16.dp))
                .border(2.dp, Accent, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                when {
                    applied -> tr("Réglages recommandés appliqués", "Recommended settings applied")
                    allSet -> tr("Réglages recommandés déjà appliqués", "Recommended settings already applied")
                    else -> tr("Réglages recommandés pour AYN Thor", "Recommended settings for AYN Thor")
                },
                color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(
                when {
                    applied -> tr("Tout est en place :", "All set:")
                    check == null -> tr("Vérification des réglages actuels...", "Checking the current settings...")
                    allSet -> tr("Tout est déjà en place, rien à changer :", "Everything is already set, nothing to change:")
                    check.any { it } -> tr("✓ déjà en place · • sera appliqué (remplace tes réglages)", "✓ already set · • will be applied (replaces your settings)")
                    else -> tr("Ces réglages remplacent les tiens :", "These settings replace yours:")
                },
                color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
            lines.forEachIndexed { i, line ->
                val set = applied || check?.getOrNull(i) == true
                Text(
                    (if (set) "✓  " else "•  ") + line,
                    color = if (set && !applied) Color(0xFF7BD66B) else Color.White,
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (applied || allSet) {
                    DialogButton("OK", true, Modifier.weight(1f), onClose)
                } else {
                    DialogButton(tr("Annuler", "Cancel"), !applyFocused, Modifier.weight(1f), onClose)
                    DialogButton(if (check == null) "..." else tr("Appliquer", "Apply"), applyFocused, Modifier.weight(1f), onApply)
                }
            }
        }
    }
}

private enum class PatchButton { CANCEL, APPLY }

/** The patches' window buttons: Remove when something is on, Close, and Apply when the ticks differ from what is on. */
@Suppress("UNUSED_PARAMETER")
private fun patchButtons(current: List<Boolean>?, choice: List<Boolean>?): List<PatchButton> = listOf(PatchButton.CANCEL, PatchButton.APPLY)

/**
 * The game's recommended patches and settings, one checkbox each, ticked when it is on. The player ticks or unticks,
 * then Apply turns on what is ticked and off what is not; Cancel leaves everything as it was.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PatchesDialog(
    lines: List<String>, warnings: List<String?>, optionalFrom: Int, current: List<Boolean>?, choice: List<Boolean>?, row: Int, button: Int, status: String?, busy: Boolean,
    onToggle: (Int) -> Unit, onButton: (PatchButton) -> Unit,
) {
    val buttons = patchButtons(current, choice)
    Box(
        Modifier.fillMaxSize().background(Color(0xAA000000))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        // as compact as the Thor's short screen needs: the buttons always show, the lines scroll if they must
        Column(
            Modifier.width(640.dp).heightIn(max = 400.dp)
                .background(Color(0xF21B0F24), RoundedCornerShape(16.dp))
                .border(2.dp, Accent, RoundedCornerShape(16.dp))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                if (busy) tr("Installation des patches...", "Installing the patches...") else tr("Paramètres recommandés", "Recommended settings"),
                color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                when {
                    busy -> tr("Patiente jusqu'à la fin :", "Please wait until it is done:")
                    choice == null -> tr("Vérification des réglages actuels...", "Checking the current settings...")
                    else -> tr("Coché = activé. Coche ou décoche, puis Appliquer :", "Ticked = on. Tick or untick, then Apply:")
                },
                color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            lines.forEachIndexed { i, line ->
                // two headings when the game has optional lines: the recommended ones, then the optional ones
                if (optionalFrom < lines.size && (i == 0 || i == optionalFrom)) Text(
                    if (i == 0) tr("Recommandés", "Recommended") else tr("Optionnels", "Optional"),
                    color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = if (i == 0) 0.dp else 8.dp, bottom = 2.dp))
                val ticked = choice?.getOrNull(i) == true
                val focused = row == i && !busy
                // the pad moves the selection: the list scrolls to keep it on screen
                val inView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                LaunchedEffect(focused) { if (focused) inView.bringIntoView() }
                Row(
                    Modifier.fillMaxWidth()
                        .bringIntoViewRequester(inView)
                        .background(if (focused) Accent.copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(8.dp))
                        .border(1.5.dp, if (focused) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable(enabled = choice != null && !busy) { onToggle(i) }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.width(18.dp).height(18.dp)
                            .background(if (ticked) Accent else Color.Transparent, RoundedCornerShape(4.dp))
                            .border(2.dp, if (ticked) Accent else Color.White.copy(alpha = 0.6f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (ticked) Text("✓", color = Color(0xFF1B0F24), fontSize = 12.sp, fontWeight = FontWeight.Black) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(line, color = Color.White, fontSize = 14.sp, lineHeight = 16.sp)
                        warnings.getOrNull(i)?.let { Text("⚠ $it", color = Color(0xFFFFB74D), fontSize = 11.sp, lineHeight = 13.sp) }
                    }
                }
            }
            }
            if (status != null) Text(status, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (busy) DialogButton("...", false, Modifier.weight(1f)) {}
                else buttons.forEachIndexed { k, b ->
                    val label = when (b) {
                        PatchButton.CANCEL -> tr("Annuler", "Cancel")
                        PatchButton.APPLY -> tr("Appliquer", "Apply")
                    }
                    DialogButton(label, row == lines.size && button.coerceIn(0, buttons.lastIndex) == k, Modifier.weight(1f)) { onButton(b) }
                }
            }
        }
    }
}

/** The update window: the new version and its notes, then the download. Same look as the Thor one. */
@Composable
private fun UpdateDialog(state: SaUpdater.State, installFocused: Boolean, onInstall: () -> Unit, onClose: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xAA000000))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(560.dp)
                .background(Color(0xF21B0F24), RoundedCornerShape(16.dp))
                .border(2.dp, Accent, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state) {
                is SaUpdater.State.Available -> {
                    Text(tr("Mise à jour disponible : v${state.version}", "Update available: v${state.version}"),
                        color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text(tr("Tu as la v${SaUpdater.VERSION}. Tes réglages, ta carte mémoire et ton jeu sont gardés.",
                        "You have v${SaUpdater.VERSION}. Your settings, memory card and game are kept."),
                        color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
                    if (state.notes.isNotBlank())
                        Text(state.notes, color = Color.White, fontSize = 14.sp,
                            modifier = Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState()))
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DialogButton(tr("Plus tard", "Later"), !installFocused, Modifier.weight(1f), onClose)
                        DialogButton(tr("Installer", "Install"), installFocused, Modifier.weight(1f), onInstall)
                    }
                }
                is SaUpdater.State.Downloading -> {
                    Text(tr("Téléchargement de la mise à jour...", "Downloading the update..."),
                        color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Box(Modifier.fillMaxWidth().height(10.dp).background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(5.dp))) {
                        Box(Modifier.fillMaxWidth(state.pct / 100f).height(10.dp).background(Accent, RoundedCornerShape(5.dp)))
                    }
                    Text("${state.pct} %", color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
                }
                is SaUpdater.State.Failed -> {
                    Text(tr("La mise à jour a échoué", "The update failed"), color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(state.message, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
                    DialogButton("OK", true, Modifier.fillMaxWidth(), onClose)
                }
            }
        }
    }
}

@Composable
private fun DialogButton(label: String, focused: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .background(if (focused) Accent else Color.White.copy(alpha = 0.08f), shape)
            .border(2.dp, if (focused) Accent else Color.White.copy(alpha = 0.3f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (focused) Color(0xFF1B0F24) else Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Status(label: String, ok: Boolean, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(10.dp).height(10.dp).background(if (ok) Color(0xFF7BD66B) else Color(0xFFE5564B), RoundedCornerShape(5.dp)))
        Spacer(Modifier.width(10.dp))
        Text(label + tr(" : ", ": "), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(text, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
    }
}

/** The Game line: the version to play, with the other one to switch to (a touch, or A once LEFT has reached it). */
/** One line of the Game line's list: a version found ([version] null for the PSP copy) and its file. */
private data class VersionChoice(val label: String, val file: String, val version: DiscVersion?, val path: String)

/** A version shared by several discs ("v3.00 / v4.00": one program on two pressings): the one the file's name says, when it says one. */
private fun discVersion(version: String, path: String?): String {
    val alternatives = version.split(" / ")
    if (alternatives.size < 2) return version
    val named = Regex("\\((v\\d+\\.\\d+)\\)").find(path.orEmpty().substringAfterLast('/'))?.groupValues?.get(1)
    return alternatives.firstOrNull { it == named } ?: version
}

/** The game's versions found in the games folders: A (or a touch) plays the one chosen from now on. */
@Composable
private fun VersionDialog(choices: List<VersionChoice>, selected: Int, current: Int, onPick: (Int) -> Unit, onClose: () -> Unit) {
    // the list scrolls when the versions don't fit (Vice City has seven), keeping the pad's choice in view
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selected) { if (selected >= 0) list.animateScrollToItem(maxOf(0, selected - 1)) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xAA000000)).clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(620.dp).heightIn(max = maxHeight * 0.92f)
                .background(Color(0xF21B0F24), RoundedCornerShape(16.dp))
                .border(2.dp, Accent, RoundedCornerShape(16.dp))
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("Version du jeu", "Game version"), color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.weight(1f, fill = false), state = list, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(choices.size) { i ->
                val c = choices[i]
                val shape = RoundedCornerShape(10.dp)
                Column(
                    Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = if (i == selected) 0.16f else 0.05f), shape)
                        .border(2.dp, if (i == selected) Color.White else Color.Transparent, shape)
                        .clickable { onPick(i) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text((if (i == current) "✓  " else "") + c.label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(c.file, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
                }
              }
            }
            Text(tr("A pour choisir · B pour fermer", "A to choose · B to close"), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun VersionStatus(label: String, ok: Boolean, text: String, other: String?, focused: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.padding(vertical = 1.dp)
            .border(2.dp, if (focused) Color.White else Color.Transparent, shape)
            .then(if (other != null) Modifier.background(Color.White.copy(alpha = if (focused) 0.14f else 0.06f), shape).clickable(onClick = onClick) else Modifier)
            .padding(horizontal = if (other != null) 8.dp else 0.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(10.dp).height(10.dp).background(if (ok) Color(0xFF7BD66B) else Color(0xFFE5564B), RoundedCornerShape(5.dp)))
        Spacer(Modifier.width(10.dp))
        Text(label + tr(" : ", ": "), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(text, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
        if (other != null) {
            Spacer(Modifier.width(12.dp))
            Text("⇄ $other", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** PLAY: green, above the menu. Grey with the reason under it while the BIOS or the right game is missing. */
@Composable
private fun PlayButton(item: SaItem, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val green = if (selected) Color(0xFF3DBE5A) else Color(0xFF2E9A47)
    Column(
        Modifier.fillMaxWidth()
            .background(if (item.enabled) green else Color(0xFF4A4A4A), shape)
            .border(3.dp, if (selected) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(item.title, color = if (item.enabled) Color.White else Color.White.copy(alpha = 0.5f),
            fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        if (item.detail.isNotEmpty())
            Text(item.detail, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 1)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MenuRow(item: SaItem, selected: Boolean, big: Boolean, small: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    // The pad moves the selection: the list scrolls to keep it on screen
    val inView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) inView.bringIntoView() }
    Column(
        Modifier.fillMaxWidth()
            .bringIntoViewRequester(inView)
            .background(if (selected) Accent.copy(alpha = 0.22f) else Color.Transparent, shape)
            .border(2.dp, if (selected) Accent else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (big) 8.dp else if (small) 2.dp else 3.dp),
    ) {
        val titleColor = when {
            !item.enabled -> Color.White.copy(alpha = 0.35f)
            selected -> Accent
            else -> Color.White
        }
        if (!big) {
            // the description (or the value) on the same line, on the right, so the whole list fits without scrolling
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, color = titleColor, fontSize = if (small) 16.sp else 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (item.detail.isNotEmpty())
                    Text(item.detail, color = Color.White.copy(alpha = 0.55f), fontSize = if (small) 12.sp else 14.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 12.dp))
            }
            if (item.sub.isNotEmpty())
                Text(item.sub, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else {
            Text(
                item.title,
                color = titleColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
            )
            if (item.detail.isNotEmpty())
                Text(item.detail, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
