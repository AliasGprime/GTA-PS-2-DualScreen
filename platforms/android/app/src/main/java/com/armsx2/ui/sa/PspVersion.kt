package com.armsx2.ui.sa

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.armsx2.runtime.MainActivityRuntime
import java.io.File

/**
 * The PSP versions of the Stories games, run by the PPSSPP built into the app (its own module, process and data
 * folder, apart from ARMSX2 and from any PPSSPP app installed), with the PDA through pspbridge.
 */
object PspVersion {
    /** The games with a PSP version, by id, and lower-case pieces of its file name (the European and US releases). */
    private val hints = mapOf(
        "lcs" to listOf("liberty city stories", "ules-00151", "ulus-10041", "ules00151", "ulus10041"),
        "vcs" to listOf("vice city stories", "ules-00502", "ulus-10160", "ules00502", "ulus10160"),
    )

    fun has(game: GtaGame) = game.id in hints

    /** The copy's region and version, from its file name ("Europe v3.00"), for the launcher's Game line. */
    fun label(path: String): String {
        val name = File(path).name
        val region = Regex("\\((USA|Europe|Japan|Asia|Korea)").find(name)?.groupValues?.get(1) ?: ""
        val version = Regex("\\(v(\\d+\\.\\d+)\\)").find(name)?.groupValues?.get(1)?.let { "v$it" } ?: ""
        return listOf(region, version).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** PPSSPP's home screen, its Settings a tap away (global ones, since no game is open). Not its --gamesettings
     *  start: its activity also sends what it was started with as a file to boot (onCreate's local shortcutParam
     *  hides the field Initialize clears), so the option came up as "Could not load game". A copy still in the
     *  background is closed first, for a fresh start. */
    fun openSettings(context: Context) {
        PpssppPreset.stopPsp(context)
        runCatching {
            val stick = memstick(context).apply { mkdirs() }
            File(context.filesDir, "memstick_dir.txt").writeText(stick.absolutePath)
        }
        context.startActivity(
            Intent(context, org.ppsspp.ppsspp.PpssppActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** The PSP bridge (pspbridge) feeds the PDA: Liberty City Stories so far. */
    fun hasPda(game: GtaGame) = game.id == GtaGames.LCS.id || game.id == GtaGames.VCS.id

    private fun isPspFile(name: String) = name.lowercase().let { it.endsWith(".cso") || it.endsWith(".iso") || it.endsWith(".chd") }

    /**
     * The game's PSP copy, in the games folders chosen at setup only (beside the PS2 discs, told apart by reading
     * the disc). Only paths on storage the app reads directly. Blocking.
     */
    fun find(context: Context, game: GtaGame): String? = findAll(context, game).firstOrNull()

    /** Every PSP copy of the game in those folders (its versions), by file name. Blocking. */
    fun findAll(context: Context, game: GtaGame): List<String> {
        val words = hints[game.id] ?: return emptyList()
        return MainActivityRuntime.romsDirs.value.mapNotNull { pathOf(it) }.distinct()
            .mapNotNull { File(it).listFiles()?.toList() }
            .flatten()
            .filter { f -> f.isFile && isPspFile(f.name) && words.any { f.name.lowercase().contains(it) } }
            .filter { isPspDisc(it) }
            .map { it.absolutePath }
            .distinct()
            .sortedBy { File(it).name.lowercase() }
    }

    /**
     * Whether [file] is a PSP disc: its ISO 9660 system identifier (sector 16, byte 8) is "PSP GAME" (a PS2 disc's is
     * "PLAYSTATION"). Reads .iso, .cso / .zso and .chd images (the app's disc reader).
     */
    private fun isPspDisc(file: File): Boolean = runCatching {
        val raf = java.io.RandomAccessFile(file, "r")
        val disc = com.armsx2.memcard.DiscImage.open(com.armsx2.memcard.ChannelSource(raf.channel) { raf.close() }) ?: return false
        disc.use { String(it.readBytes(0x8000, 40), 8, 32, Charsets.US_ASCII).trim().startsWith("PSP GAME") }
    }.getOrDefault(false)

    private fun pathOf(dir: String): String? {
        val uri = runCatching { Uri.parse(dir) }.getOrNull() ?: return null
        if (uri.scheme == null || uri.scheme == "file") return uri.path ?: dir
        // a folder picked through Android's picker: its path on the storage, when it is a plain volume
        return runCatching {
            val id = android.provider.DocumentsContract.getTreeDocumentId(uri)
            val (volume, rel) = id.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val root = if (volume.equals("primary", true)) android.os.Environment.getExternalStorageDirectory().absolutePath else "/storage/$volume"
            File(root, rel).absolutePath
        }.getOrNull()
    }

    /** PPSSPP's memory stick (its settings, saves, states): a PSP folder in the emulator's data folder. */
    fun memstick(context: Context): File = File(MainActivityRuntime.assetCopyRoot(context), "PSP")

    /** Starts the PSP game in PPSSPP, on its own screen above the launcher. */
    fun play(context: Context, path: String) {
        // PPSSPP reads where its memory stick is from memstick_dir.txt in the app's files (its own folder, set before
        // its first start so it never asks)
        runCatching {
            val stick = memstick(context).apply { mkdirs() }
            File(context.filesDir, "memstick_dir.txt").writeText(stick.absolutePath)
        }
        // a fresh start, so it reads the exit setting (a copy left in the background would keep its old config)
        PpssppPreset.stopPsp(context)
        PpssppPreset.exitToLauncher(context)
        context.startActivity(
            Intent(context, org.ppsspp.ppsspp.PpssppActivity::class.java)
                .putExtra(org.ppsspp.ppsspp.PpssppActivity.SHORTCUT_EXTRA_KEY, path)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
