package sacompanion.pda.art

/*
 * Reads pictures out of the player's own PS2 game disc, so the app ships none of the game's art:
 * an ISO 9660 reader, the GTA .IMG/.DIR archive, and a decoder for RenderWare PS2 texture
 * dictionaries (.TXD), which uploads each texture into an emulated GS local memory and reads it
 * back in its real pixel format (the GS swizzle tables come from PCSX2's GSTables.cpp).
 * Pure Kotlin, no Android classes, so it runs in a JVM unit test too.
 */

/** Random access to a disc image. */
fun interface DiscReader {
    fun read(offset: Long, size: Int): ByteArray
}

internal fun le32(b: ByteArray, o: Int): Int =
    (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
        ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

internal fun le64(b: ByteArray, o: Int): Long =
    (le32(b, o).toLong() and 0xFFFFFFFFL) or (le32(b, o + 4).toLong() shl 32)

/** ISO 9660 with 2048-byte sectors: finds a file by its full path ("/MODELS/GTA3.IMG"). */
class IsoFs(private val disc: DiscReader) {
    class Entry(val lba: Long, val size: Int)

    private val root: Entry

    init {
        val pvd = disc.read(16 * SECTOR, SECTOR.toInt())
        require(String(pvd, 1, 5, Charsets.US_ASCII) == "CD001") { "not an ISO 9660 image" }
        root = Entry(le32(pvd, 158).toLong() and 0xFFFFFFFFL, le32(pvd, 166))
    }

    fun find(path: String): Entry? {
        var dir = root
        val parts = path.trim('/').split('/')
        for ((i, part) in parts.withIndex()) {
            dir = lookup(dir, part, last = i == parts.lastIndex) ?: return null
        }
        return dir
    }

    fun readFile(e: Entry): ByteArray = disc.read(e.lba * SECTOR, e.size)

    fun read(e: Entry, offset: Long, size: Int): ByteArray = disc.read(e.lba * SECTOR + offset, size)

    private fun lookup(dir: Entry, name: String, last: Boolean): Entry? {
        val data = disc.read(dir.lba * SECTOR, dir.size)
        var o = 0
        while (o < data.size) {
            val len = data[o].toInt() and 0xFF
            if (len == 0) { o = (o / SECTOR.toInt() + 1) * SECTOR.toInt(); continue }
            val isDir = data[o + 25].toInt() and 2 != 0
            val n = data[o + 32].toInt() and 0xFF
            val id = String(data, o + 33, n, Charsets.US_ASCII).substringBefore(';')
            if (id.equals(name, ignoreCase = true) && isDir != last)
                return Entry(le32(data, o + 2).toLong() and 0xFFFFFFFFL, le32(data, o + 10))
            o += len
        }
        return null
    }

    companion object { const val SECTOR = 2048L }
}

/** A GTA III/VC archive: [dir] lists (offset, size) in 2048-byte sectors and a name for each file of [img]. */
class GtaImg(private val iso: IsoFs, dir: IsoFs.Entry, private val img: IsoFs.Entry) {
    private val entries = HashMap<String, Pair<Long, Int>>()

    init {
        val d = iso.readFile(dir)
        var o = 0
        while (o + 32 <= d.size) {
            val name = String(d, o + 8, 24, Charsets.US_ASCII).substringBefore('\u0000').lowercase()
            entries[name] = (le32(d, o).toLong() and 0xFFFFFFFFL) to le32(d, o + 4)
            o += 32
        }
    }

    fun read(name: String): ByteArray? {
        val (off, size) = entries[name.lowercase()] ?: return null
        return iso.read(img, off * IsoFs.SECTOR, size * IsoFs.SECTOR.toInt())
    }
}

/** A decoded texture: [argb] holds width*height pixels, row by row. */
class Picture(val name: String, val width: Int, val height: Int, val argb: IntArray)

/** RenderWare PS2 texture dictionaries. */
object Ps2Txd {
    private class Chunk(val type: Int, val start: Int, val size: Int)

    private fun chunks(b: ByteArray, from: Int, to: Int): List<Chunk> {
        val out = ArrayList<Chunk>()
        var p = from
        while (p + 12 <= to) {
            val size = le32(b, p + 4)
            if (size < 0 || p + 12 + size > to) break
            out += Chunk(le32(b, p), p + 12, size)
            p += 12 + size
        }
        return out
    }

    /** Every texture of [txd] that decodes; others are skipped. */
    fun decode(txd: ByteArray): List<Picture> {
        val out = ArrayList<Picture>()
        val gs = Gs()
        for (dict in chunks(txd, 0, txd.size)) {
            if (dict.type != 0x16) continue
            for (tex in chunks(txd, dict.start, dict.start + dict.size)) {
                if (tex.type != 0x15) continue
                runCatching { texture(txd, tex, gs) }.getOrNull()?.let { out += it }
            }
        }
        return out
    }

    private class Upload(val dx: Int, val dy: Int, val w: Int, val h: Int, val from: Int, val size: Int)

    private fun texture(b: ByteArray, tex: Chunk, gs: Gs): Picture? {
        val parts = chunks(b, tex.start, tex.start + tex.size)
        if (parts.size < 4) return null
        val name = String(b, parts[1].start, parts[1].size, Charsets.US_ASCII).substringBefore('\u0000')
        val raster = chunks(b, parts[3].start, parts[3].start + parts[3].size)
        if (raster.size < 2) return null
        val hp = raster[0].start
        val w = le32(b, hp)
        val h = le32(b, hp + 4)
        val tex0 = le64(b, hp + 16)
        fun f(shift: Int, bits: Int) = ((tex0 ushr shift) and ((1L shl bits) - 1)).toInt()
        val tbp = f(0, 14)
        val tbw = f(14, 6)
        val psm = f(20, 6)
        if (w <= 0 || h <= 0 || w > 2048 || h > 2048) return null

        // the GIF packets: register writes (TRXPOS / TRXREG) then IMAGE data, for the pixels and the palette
        val ups = ArrayList<Upload>()
        var trxpos = 0L
        var trxreg = 0L
        var p = raster[1].start
        val end = raster[1].start + raster[1].size
        while (p + 16 <= end) {
            val lo = le64(b, p)
            p += 16
            val nloop = (lo and 0x7FFF).toInt()
            when (((lo ushr 58) and 3).toInt()) {
                0 -> repeat(nloop) {
                    val d = le64(b, p)
                    when ((le64(b, p + 8) and 0xFF).toInt()) { 0x51 -> trxpos = d; 0x52 -> trxreg = d }
                    p += 16
                }
                2 -> {
                    ups += Upload(((trxpos ushr 32) and 0x7FF).toInt(), ((trxpos ushr 48) and 0x7FF).toInt(),
                        (trxreg and 0xFFF).toInt(), ((trxreg ushr 32) and 0xFFF).toInt(), p, nloop * 16)
                    p += nloop * 16
                }
                else -> p = end
            }
        }
        if (ups.isEmpty()) return null
        val pix = ups[0]
        val palettized = psm == PSMT4 || psm == PSMT8
        val pal = if (palettized && ups.size > 1) ups.last() else null

        val colors = IntArray(256)
        if (pal != null) {
            val n = minOf(if (psm == PSMT4) 16 else 256, pal.size / 4)
            val raw = IntArray(256) { if (it < n) le32(b, pal.from + it * 4) else 0 }
            for (i in 0 until (if (psm == PSMT4) 16 else 256)) {
                // 256-colour CLUTs are stored with entries 8-15 and 16-23 of each 32 swapped (CSM1)
                val src = if (psm == PSMT8) (i and 0x18.inv()) or ((i and 8) shl 1) or ((i and 16) shr 1) else i
                colors[i] = abgrToArgb(raw[src])
            }
        }

        // the upload format: from how many bytes cover the TRXREG rectangle
        val area = pix.w * pix.h
        var upsm: Int? = if (area > 0) when (pix.size / area) { 1 -> 8; 2 -> 16; 4 -> 32; else -> null } else null
        if (pix.size * 2 == area) upsm = 4
        if (pix.size == area && psm == PSMT8) upsm = 8
        val readBits = when (psm) { PSMT4 -> 4; PSMT8 -> 8; PSMCT32 -> 32; else -> return null }
        val swizzled = palettized && upsm != null && upsm != readBits

        val out = IntArray(w * h)
        if (swizzled) {
            val bw = if (upsm == 32) maxOf(1, (pix.w + 63) / 64) else maxOf(1, pix.w / 64)
            gs.upload(upsm!!, tbp, bw, pix.w, pix.h, b, pix.from, pix.dx, pix.dy)
            for (y in 0 until h) for (x in 0 until w) out[y * w + x] = colors[gs.get(readBits, tbp, tbw, x, y)]
        } else {
            for (i in 0 until w * h) {
                out[i] = when (psm) {
                    PSMT4 -> { val v = b[pix.from + (i shr 1)].toInt(); colors[if (i and 1 == 1) (v shr 4) and 15 else v and 15] }
                    PSMT8 -> colors[b[pix.from + i].toInt() and 0xFF]
                    else -> abgrToArgb(le32(b, pix.from + i * 4))
                }
            }
        }
        return Picture(name, w, h, out)
    }

    /** GS colour (R in the low byte, alpha 0..128) to Android ARGB. */
    private fun abgrToArgb(c: Int): Int {
        val a = minOf(255, ((c ushr 24) and 0xFF) * 2)
        return (a shl 24) or ((c and 0xFF) shl 16) or (c and 0xFF00) or ((c ushr 16) and 0xFF)
    }

    private const val PSMCT32 = 0x00
    private const val PSMT8 = 0x13
    private const val PSMT4 = 0x14
}

/** GS local memory (4 MB), addressed in the swizzled layouts of the 32/16/8/4-bit formats. */
internal class Gs {
    private val m = ByteArray(4 * 1024 * 1024)

    private val B32 = arrayOf(intArrayOf(0,1,4,5,16,17,20,21), intArrayOf(2,3,6,7,18,19,22,23), intArrayOf(8,9,12,13,24,25,28,29), intArrayOf(10,11,14,15,26,27,30,31))
    private val B16 = arrayOf(intArrayOf(0,2,8,10), intArrayOf(1,3,9,11), intArrayOf(4,6,12,14), intArrayOf(5,7,13,15), intArrayOf(16,18,24,26), intArrayOf(17,19,25,27), intArrayOf(20,22,28,30), intArrayOf(21,23,29,31))
    private val B8 = arrayOf(intArrayOf(0,1,4,5,16,17,20,21), intArrayOf(2,3,6,7,18,19,22,23), intArrayOf(8,9,12,13,24,25,28,29), intArrayOf(10,11,14,15,26,27,30,31))
    private val B4 = arrayOf(intArrayOf(0,2,8,10), intArrayOf(1,3,9,11), intArrayOf(4,6,12,14), intArrayOf(5,7,13,15), intArrayOf(16,18,24,26), intArrayOf(17,19,25,27), intArrayOf(20,22,28,30), intArrayOf(21,23,29,31))
    private val C32 = arrayOf(intArrayOf(0,1,4,5,8,9,12,13), intArrayOf(2,3,6,7,10,11,14,15), intArrayOf(16,17,20,21,24,25,28,29), intArrayOf(18,19,22,23,26,27,30,31), intArrayOf(32,33,36,37,40,41,44,45), intArrayOf(34,35,38,39,42,43,46,47), intArrayOf(48,49,52,53,56,57,60,61), intArrayOf(50,51,54,55,58,59,62,63))
    private val C16 = arrayOf(intArrayOf(0,2,8,10,16,18,24,26,1,3,9,11,17,19,25,27), intArrayOf(4,6,12,14,20,22,28,30,5,7,13,15,21,23,29,31), intArrayOf(32,34,40,42,48,50,56,58,33,35,41,43,49,51,57,59), intArrayOf(36,38,44,46,52,54,60,62,37,39,45,47,53,55,61,63), intArrayOf(64,66,72,74,80,82,88,90,65,67,73,75,81,83,89,91), intArrayOf(68,70,76,78,84,86,92,94,69,71,77,79,85,87,93,95), intArrayOf(96,98,104,106,112,114,120,122,97,99,105,107,113,115,121,123), intArrayOf(100,102,108,110,116,118,124,126,101,103,109,111,117,119,125,127))
    private val C8 = arrayOf(intArrayOf(0,4,16,20,32,36,48,52,2,6,18,22,34,38,50,54), intArrayOf(8,12,24,28,40,44,56,60,10,14,26,30,42,46,58,62), intArrayOf(33,37,49,53,1,5,17,21,35,39,51,55,3,7,19,23), intArrayOf(41,45,57,61,9,13,25,29,43,47,59,63,11,15,27,31), intArrayOf(96,100,112,116,64,68,80,84,98,102,114,118,66,70,82,86), intArrayOf(104,108,120,124,72,76,88,92,106,110,122,126,74,78,90,94), intArrayOf(65,69,81,85,97,101,113,117,67,71,83,87,99,103,115,119), intArrayOf(73,77,89,93,105,109,121,125,75,79,91,95,107,111,123,127), intArrayOf(128,132,144,148,160,164,176,180,130,134,146,150,162,166,178,182), intArrayOf(136,140,152,156,168,172,184,188,138,142,154,158,170,174,186,190), intArrayOf(161,165,177,181,129,133,145,149,163,167,179,183,131,135,147,151), intArrayOf(169,173,185,189,137,141,153,157,171,175,187,191,139,143,155,159), intArrayOf(224,228,240,244,192,196,208,212,226,230,242,246,194,198,210,214), intArrayOf(232,236,248,252,200,204,216,220,234,238,250,254,202,206,218,222), intArrayOf(193,197,209,213,225,229,241,245,195,199,211,215,227,231,243,247), intArrayOf(201,205,217,221,233,237,249,253,203,207,219,223,235,239,251,255))
    private val C4 = arrayOf(intArrayOf(0,8,32,40,64,72,96,104,2,10,34,42,66,74,98,106,4,12,36,44,68,76,100,108,6,14,38,46,70,78,102,110), intArrayOf(16,24,48,56,80,88,112,120,18,26,50,58,82,90,114,122,20,28,52,60,84,92,116,124,22,30,54,62,86,94,118,126), intArrayOf(65,73,97,105,1,9,33,41,67,75,99,107,3,11,35,43,69,77,101,109,5,13,37,45,71,79,103,111,7,15,39,47), intArrayOf(81,89,113,121,17,25,49,57,83,91,115,123,19,27,51,59,85,93,117,125,21,29,53,61,87,95,119,127,23,31,55,63), intArrayOf(192,200,224,232,128,136,160,168,194,202,226,234,130,138,162,170,196,204,228,236,132,140,164,172,198,206,230,238,134,142,166,174), intArrayOf(208,216,240,248,144,152,176,184,210,218,242,250,146,154,178,186,212,220,244,252,148,156,180,188,214,222,246,254,150,158,182,190), intArrayOf(129,137,161,169,193,201,225,233,131,139,163,171,195,203,227,235,133,141,165,173,197,205,229,237,135,143,167,175,199,207,231,239), intArrayOf(145,153,177,185,209,217,241,249,147,155,179,187,211,219,243,251,149,157,181,189,213,221,245,253,151,159,183,191,215,223,247,255), intArrayOf(256,264,288,296,320,328,352,360,258,266,290,298,322,330,354,362,260,268,292,300,324,332,356,364,262,270,294,302,326,334,358,366), intArrayOf(272,280,304,312,336,344,368,376,274,282,306,314,338,346,370,378,276,284,308,316,340,348,372,380,278,286,310,318,342,350,374,382), intArrayOf(321,329,353,361,257,265,289,297,323,331,355,363,259,267,291,299,325,333,357,365,261,269,293,301,327,335,359,367,263,271,295,303), intArrayOf(337,345,369,377,273,281,305,313,339,347,371,379,275,283,307,315,341,349,373,381,277,285,309,317,343,351,375,383,279,287,311,319), intArrayOf(448,456,480,488,384,392,416,424,450,458,482,490,386,394,418,426,452,460,484,492,388,396,420,428,454,462,486,494,390,398,422,430), intArrayOf(464,472,496,504,400,408,432,440,466,474,498,506,402,410,434,442,468,476,500,508,404,412,436,444,470,478,502,510,406,414,438,446), intArrayOf(385,393,417,425,449,457,481,489,387,395,419,427,451,459,483,491,389,397,421,429,453,461,485,493,391,399,423,431,455,463,487,495), intArrayOf(401,409,433,441,465,473,497,505,403,411,435,443,467,475,499,507,405,413,437,445,469,477,501,509,407,415,439,447,471,479,503,511))

    private fun tables(bits: Int) = when (bits) { 32 -> B32 to C32; 16 -> B16 to C16; 8 -> B8 to C8; else -> B4 to C4 }

    /** Address of pixel ([x], [y]) in units of the pixel size. */
    private fun addr(bits: Int, bp: Int, bw: Int, x: Int, y: Int): Int {
        val (bt, ct) = tables(bits)
        val bh = ct.size
        val bwid = ct[0].size
        val pw = bt[0].size * bwid
        val ph = bt.size * bh
        val pagesPerRow = maxOf(1, bw * 64 / pw)
        val page = (y / ph) * pagesPerRow + x / pw
        val blk = bt[(y % ph) / bh][(x % pw) / bwid]
        val off = ct[y % bh][x % bwid]
        return (bp + page * 32 + blk) * (2048 / bits) + off
    }

    fun get(bits: Int, bp: Int, bw: Int, x: Int, y: Int): Int {
        val a = addr(bits, bp, bw, x, y)
        return when (bits) {
            32 -> le32(m, (a * 4) and (m.size - 1))
            16 -> { val i = (a * 2) and (m.size - 1); (m[i].toInt() and 0xFF) or ((m[i + 1].toInt() and 0xFF) shl 8) }
            8 -> m[a and (m.size - 1)].toInt() and 0xFF
            else -> { val v = m[(a shr 1) and (m.size - 1)].toInt(); if (a and 1 == 1) (v shr 4) and 15 else v and 15 }
        }
    }

    private fun put(bits: Int, bp: Int, bw: Int, x: Int, y: Int, v: Int) {
        val a = addr(bits, bp, bw, x, y)
        when (bits) {
            32 -> { val i = (a * 4) and (m.size - 1); for (k in 0..3) m[i + k] = (v ushr (8 * k)).toByte() }
            16 -> { val i = (a * 2) and (m.size - 1); m[i] = v.toByte(); m[i + 1] = (v ushr 8).toByte() }
            8 -> m[a and (m.size - 1)] = v.toByte()
            else -> {
                val i = (a shr 1) and (m.size - 1)
                val old = m[i].toInt()
                m[i] = (if (a and 1 == 0) (old and 0xF0) or v else (old and 0x0F) or (v shl 4)).toByte()
            }
        }
    }

    fun upload(bits: Int, bp: Int, bw: Int, w: Int, h: Int, src: ByteArray, from: Int, dx: Int, dy: Int) {
        var i = 0
        for (y in 0 until h) for (x in 0 until w) {
            val v = when (bits) {
                32 -> le32(src, from + i * 4)
                16 -> (src[from + i * 2].toInt() and 0xFF) or ((src[from + i * 2 + 1].toInt() and 0xFF) shl 8)
                8 -> src[from + i].toInt() and 0xFF
                else -> { val c = src[from + (i shr 1)].toInt(); if (i and 1 == 1) (c shr 4) and 15 else c and 15 }
            }
            put(bits, bp, bw, dx + x, dy + y, v)
            i++
        }
    }
}
