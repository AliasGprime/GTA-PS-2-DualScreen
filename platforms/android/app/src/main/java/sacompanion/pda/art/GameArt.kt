package sacompanion.pda.art

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/**
 * The game's own pictures (map, icons), taken once from the player's disc image and kept in the app's
 * private storage: the app ships none of them. Files end up in files/gameart/<game>/.
 */
object GameArt {
    private const val TAG = "GameArt"
    private const val DONE = "done.v8" // v2: + zones.txt, v3: + weapons, radio logos, v4: GTA III's radio logos in station order, v5: LCS radio logos, v6: LCS zones, v7: Vice City Stories, v8: its weapon numbers from 28 on
    /** Discs already looked at in this process (the check reads the disc, so once is enough). */
    private val seen = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun dir(context: Context, game: String) = File(context.filesDir, "gameart/$game")

    fun ready(context: Context, game: String) = File(dir(context, game), DONE).exists()

    /** A picture taken from the disc ("map.png", "icons/radar_north.png"), or null if not extracted yet. */
    fun file(context: Context, game: String, name: String): File? =
        File(dir(context, game), name).takeIf { ready(context, game) && it.isFile }

    /**
     * Vice City Stories' station logos are not readable from the disc: the bridge copies them from memory the first
     * time the pause menu is up (PDA/radio_logos.bin, see CopyRadioLogos in SACompanion.cpp). Turns that file into
     * radio/<station>.png once the disc art is ready. Returns whether the logos are there.
     */
    fun importVcsRadioLogos(context: Context): Boolean {
        val target = dir(context, GameDiscs.VCS)
        if (!ready(context, GameDiscs.VCS)) return false
        if (File(target, "radio/8.png").isFile) return true
        val src = File(sacompanion.pda.domain.PROTECTED_DATA_DIR, "radio_logos.bin")
        val b = runCatching { src.readBytes() }.getOrNull() ?: return false
        if (b.size < 8 || le32(b, 0) != 0x4C525356) return false
        val count = le32(b, 4)
        var at = 8
        val tmp = File(target, "radio.tmp")
        tmp.deleteRecursively()
        tmp.mkdirs()
        repeat(count) {
            if (at + 16 > b.size) return false
            val station = le32(b, at); val w = le32(b, at + 4); val h = le32(b, at + 8); val d = le32(b, at + 12)
            at += 16
            val bytes = w * h * d / 8 + if (d == 8) 1024 else 64
            if ((d != 4 && d != 8) || w !in 1..256 || h !in 1..256 || at + bytes > b.size) return false
            val flags = Integer.numberOfTrailingZeros(w) or (Integer.numberOfTrailingZeros(h) shl 6) or (d shl 12)
            val pic = LeedsTex.decode(b, LeedsTex.Tex("radio_$station", at, flags))
            val bmp = Bitmap.createBitmap(pic.argb, pic.width, pic.height, Bitmap.Config.ARGB_8888)
            File(tmp, "$station.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            at += bytes
        }
        File(target, "radio").deleteRecursively()
        return tmp.renameTo(File(target, "radio"))
    }

    /** Extracts [path]'s pictures on a background thread if it is a disc we know and that isn't done yet. */
    fun prepareAsync(context: Context, path: String?) {
        if (path.isNullOrEmpty()) return
        val app = context.applicationContext
        if (!seen.add(path)) return
        Thread({
            try { extract(app, path) } catch (e: Throwable) { seen.remove(path); Log.w(TAG, "extraction failed", e) }
        }, "GameArt").start()
    }

    /** Blocking. Returns the game id when its pictures are ready, or null if [path] isn't a disc we know. */
    fun extract(context: Context, path: String): String? = open(context, path).use { disc ->
        val iso = runCatching { IsoFs(disc) }.getOrNull() ?: return null
        val game = GameDiscs.gameOf(iso) ?: return null
        if (ready(context, game)) return game
        val t0 = System.currentTimeMillis()
        val pictures = GameDiscs.extract(iso, game)
        if (pictures.isEmpty()) return null
        val target = dir(context, game)
        val tmp = File(target.parentFile, "$game.tmp")
        tmp.deleteRecursively()
        for ((name, pic) in pictures) {
            val f = File(tmp, name)
            f.parentFile?.mkdirs()
            val bmp = Bitmap.createBitmap(pic.argb, pic.width, pic.height, Bitmap.Config.ARGB_8888)
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
        }
        for ((name, text) in GameDiscs.extractText(iso, game)) File(tmp, name).writeText(text)
        File(tmp, DONE).writeText("${pictures.size}\n")
        target.deleteRecursively()
        if (!tmp.renameTo(target)) { tmp.deleteRecursively(); return null }
        Log.i(TAG, "$game: ${pictures.size} pictures in ${System.currentTimeMillis() - t0} ms")
        game
    }

    private class OpenDisc(context: Context, path: String) : DiscReader, java.io.Closeable {
        private val pfd = if (path.startsWith("/")) null else context.contentResolver.openFileDescriptor(Uri.parse(path), "r")
        private val raf = if (path.startsWith("/")) RandomAccessFile(path, "r") else null
        private val channel = raf?.channel ?: FileInputStream(pfd!!.fileDescriptor).channel
        // the disc's 2048-byte sectors from a plain .iso, a raw .bin, a .cso / .zso or a .chd
        private val disc = com.armsx2.memcard.DiscImage.open(com.armsx2.memcard.ChannelSource(channel))

        override fun read(offset: Long, size: Int): ByteArray = disc?.readBytes(offset, size)?.copyOf(size) ?: ByteArray(size)

        override fun close() {
            runCatching { disc?.close() }
            runCatching { channel.close() }
            runCatching { raf?.close() }
            runCatching { pfd?.close() }
        }
    }

    private fun open(context: Context, path: String) = OpenDisc(context, path)
}
