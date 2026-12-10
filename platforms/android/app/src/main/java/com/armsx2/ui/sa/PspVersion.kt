package com.armsx2.ui.sa

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.armsx2.runtime.MainActivityRuntime
import java.io.File

/**
 * The PSP versions of the Stories games, run by the PPSSPP built into the app (its own module, process and data
 * folder, apart from ARMSX2 and from any PPSSPP app installed). Prototype: PPSSPP's own screens and settings, no PDA.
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
    fun find(context: Context, game: GtaGame): String? {
        val words = hints[game.id] ?: return null
        return MainActivityRuntime.romsDirs.value.mapNotNull { pathOf(it) }.distinct().asSequence()
            .mapNotNull { File(it).listFiles()?.toList() }
            .flatten()
            .filter { f -> f.isFile && isPspFile(f.name) && words.any { f.name.lowercase().contains(it) } }
            .firstOrNull { isPspDisc(it) }
            ?.absolutePath
    }

    /**
     * Whether [file] is a PSP disc: its ISO 9660 system identifier (sector 16, byte 8) is "PSP GAME" (a PS2 disc's is
     * "PLAYSTATION"). Reads plain .iso and CISO-compressed .cso images; anything else (.chd) is taken on its name.
     */
    private fun isPspDisc(file: File): Boolean = runCatching {
        val name = file.name.lowercase()
        val pvd = when {
            name.endsWith(".iso") -> java.io.RandomAccessFile(file, "r").use { f -> ByteArray(40).also { f.seek(0x8000); f.readFully(it) } }
            name.endsWith(".cso") -> csoRead(file, 0x8000, 40)
            else -> return true
        }
        String(pvd, 8, 32, Charsets.US_ASCII).trim().startsWith("PSP GAME")
    }.getOrDefault(false)

    /** [length] bytes at [offset] of a CISO image (blocks of raw deflate, or stored when the index's top bit is set). */
    private fun csoRead(file: File, offset: Long, length: Int): ByteArray = java.io.RandomAccessFile(file, "r").use { f ->
        val head = ByteArray(24).also { f.readFully(it) }
        require(String(head, 0, 4, Charsets.US_ASCII) == "CISO")
        val le = java.nio.ByteBuffer.wrap(head).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val blockSize = le.getInt(16)
        val align = head[21].toInt() and 0xFF
        val block = (offset / blockSize).toInt()
        val idx = ByteArray(8).also { f.seek(24L + block * 4L); f.readFully(it) }
        val ib = java.nio.ByteBuffer.wrap(idx).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val a = ib.getInt(0).toLong() and 0xFFFFFFFFL
        val b = ib.getInt(4).toLong() and 0xFFFFFFFFL
        val start = (a and 0x7FFFFFFFL) shl align
        val end = (b and 0x7FFFFFFFL) shl align
        val raw = ByteArray((end - start).toInt()).also { f.seek(start); f.readFully(it) }
        val data = if (a and 0x80000000L != 0L) raw else ByteArray(blockSize).also { out ->
            java.util.zip.Inflater(true).run { setInput(raw); inflate(out); end() }
        }
        data.copyOfRange((offset % blockSize).toInt(), (offset % blockSize).toInt() + length)
    }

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
