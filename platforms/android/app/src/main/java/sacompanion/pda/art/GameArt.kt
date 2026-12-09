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
    private const val DONE = "done.v6" // v2: + zones.txt, v3: + weapons, radio logos, v4: GTA III's radio logos in station order, v5: LCS radio logos, v6: LCS zones
    /** Discs already looked at in this process (the check reads the disc, so once is enough). */
    private val seen = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun dir(context: Context, game: String) = File(context.filesDir, "gameart/$game")

    fun ready(context: Context, game: String) = File(dir(context, game), DONE).exists()

    /** A picture taken from the disc ("map.png", "icons/radar_north.png"), or null if not extracted yet. */
    fun file(context: Context, game: String, name: String): File? =
        File(dir(context, game), name).takeIf { ready(context, game) && it.isFile }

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

        override fun read(offset: Long, size: Int): ByteArray {
            val buf = ByteBuffer.allocate(size)
            var pos = offset
            while (buf.hasRemaining()) {
                val n = channel.read(buf, pos)
                if (n <= 0) break
                pos += n
            }
            return buf.array()
        }

        override fun close() {
            runCatching { channel.close() }
            runCatching { raf?.close() }
            runCatching { pfd?.close() }
        }
    }

    private fun open(context: Context, path: String) = OpenDisc(context, path)
}
