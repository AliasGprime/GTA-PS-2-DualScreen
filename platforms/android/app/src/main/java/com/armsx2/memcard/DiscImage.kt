package com.armsx2.memcard

import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Random access to the bytes of a disc image file, wherever it lives. */
interface ByteSource : Closeable {
    val size: Long

    /** Reads up to [len] bytes at [pos] into [dst]; fewer only at the end of the file. */
    fun read(pos: Long, dst: ByteArray, off: Int, len: Int): Int

    fun read(pos: Long, len: Int): ByteArray {
        val b = ByteArray(len.coerceAtMost((size - pos).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()).coerceAtLeast(0))
        val n = read(pos, b, 0, b.size)
        return if (n == b.size) b else b.copyOf(n)
    }
}

/** A file opened through a channel: a local file, or a content URI's descriptor. */
class ChannelSource(private val channel: FileChannel, private val onClose: () -> Unit = {}) : ByteSource {
    override val size: Long = channel.size()

    override fun read(pos: Long, dst: ByteArray, off: Int, len: Int): Int {
        val buf = ByteBuffer.wrap(dst, off, len)
        var done = 0
        while (done < len) {
            val n = channel.read(buf, pos + done)
            if (n <= 0) break
            done += n
        }
        return done
    }

    override fun close() {
        runCatching { channel.close() }
        onClose()
    }
}

/**
 * A PS2 disc's 2048-byte data sectors, from whatever container holds them: a plain ISO, a raw
 * 2352-byte BIN, a CHD, or a CSO / ZSO. Only reading, and only what is asked for.
 */
interface DiscImage : Closeable {
    val sectorCount: Long

    /** [count] sectors from [lba], shorter at the end of the disc. */
    fun read(lba: Long, count: Int): ByteArray

    /** Bytes read from storage so far (compressed bytes, for a CHD). */
    val bytesRead: Long

    /** [length] bytes of the disc starting at byte [pos] (the pos of a file, say, plus an offset). */
    fun readBytes(pos: Long, length: Int): ByteArray {
        if (length <= 0) return ByteArray(0)
        val first = pos / SECTOR
        val last = (pos + length - 1) / SECTOR
        val data = read(first, (last - first + 1).toInt())
        val start = (pos - first * SECTOR).toInt()
        val end = (start + length).coerceAtMost(data.size)
        return if (start >= end) ByteArray(0) else data.copyOfRange(start, end)
    }

    companion object {
        const val SECTOR = 2048

        /** The disc in [source], or null when it is neither a CHD nor an ISO9660 image. Takes
         *  ownership of [source]: closing the disc closes it. */
        fun open(source: ByteSource): DiscImage? {
            val head = source.read(0, 8)
            val magic = if (head.size == 8) String(head, Charsets.ISO_8859_1) else ""
            val disc = when {
                magic == "MComprHD" -> ChdDisc.open(source)
                magic.startsWith("CISO") || magic.startsWith("ZISO") -> CsoDisc.open(source)
                else -> IsoDisc.open(source)
            }
            if (disc == null) source.close()
            return disc
        }

        /** Where a disc's data sector sits in a CD-sized frame: the offset "CD001" (the ISO9660
         *  volume descriptor at sector 16) turns up at. Cooked 2048-byte sectors have it at 0,
         *  raw Mode 1 at 16, raw Mode 2 (the PS2's CD games) at 24. */
        internal fun dataOffsetOf(frame16: ByteArray, frameStart: Int = 0): Int? =
            intArrayOf(0, 24, 16).firstOrNull { o ->
                val p = frameStart + o
                p + 6 <= frame16.size && frame16[p] == 1.toByte() &&
                    String(frame16, p + 1, 5, Charsets.ISO_8859_1) == "CD001"
            }
    }
}

/** A plain ISO (2048-byte sectors) or a raw BIN (2352-byte sectors, Mode 1 or Mode 2). */
class IsoDisc private constructor(
    private val src: ByteSource,
    private val stride: Int,
    private val dataOffset: Int,
) : DiscImage {
    override val sectorCount: Long = src.size / stride
    override var bytesRead = 0L
        private set

    override fun read(lba: Long, count: Int): ByteArray {
        val n = count.toLong().coerceAtMost(sectorCount - lba).coerceAtLeast(0).toInt()
        if (stride == DiscImage.SECTOR) return src.read(lba * stride, n * stride).also { bytesRead += it.size }
        val raw = src.read(lba * stride, n * stride).also { bytesRead += it.size }
        val out = ByteArray(n * DiscImage.SECTOR)
        for (i in 0 until n) {
            val from = i * stride + dataOffset
            if (from + DiscImage.SECTOR <= raw.size) System.arraycopy(raw, from, out, i * DiscImage.SECTOR, DiscImage.SECTOR)
        }
        return out
    }

    override fun close() = src.close()

    companion object {
        fun open(src: ByteSource): IsoDisc? {
            for (stride in intArrayOf(DiscImage.SECTOR, 2352)) {
                val frame = src.read(16L * stride, stride)
                val offset = DiscImage.dataOffsetOf(frame) ?: continue
                if (stride == DiscImage.SECTOR && offset != 0) continue
                return IsoDisc(src, stride, offset)
            }
            return null
        }
    }
}

/**
 * A CSO (CISO: blocks of raw Deflate) or ZSO (ZISO: blocks of LZ4) image, the compressed ISOs PSP and PS2
 * players keep their discs in. A 24-byte header ("CISO" or "ZISO", header size, total bytes, block size, version,
 * index shift), then one index entry per block plus one: the block's offset >> shift, the top bit set when it is
 * stored as it is. As PPSSPP's and PCSX2's readers.
 */
class CsoDisc private constructor(
    private val src: ByteSource,
    private val lz4: Boolean,
    private val blockSize: Int,
    private val shift: Int,
    private val index: IntArray,
    total: Long,
) : DiscImage {
    override val sectorCount: Long = total / DiscImage.SECTOR
    override var bytesRead = 0L
        private set
    private var lastBlock = -1
    private var last = ByteArray(0)

    private fun block(n: Int): ByteArray {
        if (n == lastBlock) return last
        val a = index[n].toLong() and 0xFFFFFFFFL
        val b = index[n + 1].toLong() and 0xFFFFFFFFL
        val start = (a and 0x7FFFFFFFL) shl shift
        val end = (b and 0x7FFFFFFFL) shl shift
        val raw = src.read(start, (end - start).toInt()).also { bytesRead += it.size }
        val data = when {
            // stored (the index's top bit; a ZSO writer may also just store a block that did not shrink)
            a and 0x80000000L != 0L || (lz4 && raw.size == blockSize) -> raw.copyOf(blockSize)
            lz4 -> lz4Block(raw, blockSize)
            else -> ByteArray(blockSize).also { out ->
                val inf = java.util.zip.Inflater(true)
                try { inf.setInput(raw); inf.inflate(out) } finally { inf.end() }
            }
        }
        lastBlock = n
        last = data
        return data
    }

    override fun read(lba: Long, count: Int): ByteArray {
        val n = count.toLong().coerceAtMost(sectorCount - lba).coerceAtLeast(0).toInt()
        val out = ByteArray(n * DiscImage.SECTOR)
        var pos = lba * DiscImage.SECTOR
        var done = 0
        while (done < out.size) {
            val blk = (pos / blockSize).toInt()
            if (blk + 1 >= index.size) break
            val from = (pos % blockSize).toInt()
            val len = minOf(blockSize - from, out.size - done)
            System.arraycopy(block(blk), from, out, done, len)
            done += len
            pos += len
        }
        return out
    }

    override fun close() = src.close()

    companion object {
        fun open(src: ByteSource): CsoDisc? = runCatching {
            val h = src.read(0, 24)
            if (h.size < 24) return null
            val bb = ByteBuffer.wrap(h).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val lz4 = String(h, 0, 4, Charsets.ISO_8859_1) == "ZISO"
            val total = bb.getLong(8)
            val blockSize = bb.getInt(16)
            val shift = h[21].toInt() and 0xFF
            if (blockSize <= 0 || blockSize > (1 shl 24) || total <= 0) return null
            val blocks = ((total + blockSize - 1) / blockSize).toInt()
            val idx = src.read(24, (blocks + 1) * 4)
            if (idx.size < (blocks + 1) * 4) return null
            val ib = ByteBuffer.wrap(idx).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            CsoDisc(src, lz4, blockSize, shift, IntArray(blocks + 1) { ib.getInt(it * 4) }, total)
        }.getOrNull()

        /** One LZ4 block (no frame), decoded to [size] bytes. */
        internal fun lz4Block(src: ByteArray, size: Int): ByteArray {
            val out = ByteArray(size)
            var i = 0
            var o = 0
            while (i < src.size && o < size) {
                val token = src[i++].toInt() and 0xFF
                var lit = token ushr 4
                if (lit == 15) { var b: Int; do { b = src[i++].toInt() and 0xFF; lit += b } while (b == 255) }
                val n = minOf(lit, size - o, src.size - i)
                System.arraycopy(src, i, out, o, n)
                i += lit; o += n
                if (i >= src.size || o >= size) break
                val back = (src[i].toInt() and 0xFF) or ((src[i + 1].toInt() and 0xFF) shl 8)
                i += 2
                var len = token and 15
                if (len == 15) { var b: Int; do { b = src[i++].toInt() and 0xFF; len += b } while (b == 255) }
                len += 4
                var from = o - back
                repeat(minOf(len, size - o)) { out[o++] = out[from++] }
            }
            return out
        }
    }
}
