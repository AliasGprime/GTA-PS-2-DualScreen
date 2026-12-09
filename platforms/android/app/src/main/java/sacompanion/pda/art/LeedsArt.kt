package sacompanion.pda.art

/**
 * Textures of Rockstar Leeds' PS2 games (Liberty City Stories, Vice City Stories): no RenderWare chunks but
 * relocatable blocks whose pointers are offsets from the block's start. A texture record is: raster pointer,
 * dictionary pointer, two links, name[32]; a raster is: pixel pointer, flags (Vice City Stories puts 8 more bytes
 * before them). Flags: width 1 << (f & 63), height 1 << ((f >> 6) & 63), depth (f >> 12) & 63 (4 or 8), swizzled
 * when (f >> 20) & 0x10 (Vice City Stories' are not). The palette (RGBA, alpha 0-128) follows the pixels.
 */
internal object LeedsTex {
    class Tex(val name: String, val data: Int, val flags: Int) {
        val width get() = 1 shl (flags and 63)
        val height get() = 1 shl ((flags ushr 6) and 63)
        val depth get() = (flags ushr 12) and 63
    }

    private fun nameChar(c: Int, first: Boolean) =
        c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || (!first && (c in '0'.code..'9'.code || c == '_'.code || c == '-'.code))

    /** The texture records of the block [base, end) of [b]. */
    fun textures(b: ByteArray, base: Int = 0, end: Int = b.size): List<Tex> {
        val out = ArrayList<Tex>()
        var p = base + 16
        while (p + 2 < end) {
            if (!nameChar(b[p].toInt() and 0xFF, true)) { p += 4; continue }
            var n = 1
            while (n < 32 && p + n < end && nameChar(b[p + n].toInt() and 0xFF, false)) n++
            if (n < 2 || p + n >= end || b[p + n].toInt() != 0) { p += 4; continue }
            val r = le32(b, p - 16)
            val d = le32(b, p - 12)
            val size = end - base
            if (r in 1 until size - 16 && d in 1 until size) {
                // Liberty City Stories' raster, else Vice City Stories' (8 bytes further)
                for (at in intArrayOf(r, r + 8)) {
                    val data = le32(b, base + at)
                    val fl = le32(b, base + at + 4)
                    val w = 1 shl (fl and 63)
                    val h = 1 shl ((fl ushr 6) and 63)
                    val dp = (fl ushr 12) and 63
                    if ((dp == 4 || dp == 8) && (fl and 63) <= 10 && ((fl ushr 6) and 63) <= 10 && data in 1 until size &&
                        data.toLong() + w.toLong() * h * dp / 8 + (if (dp == 4) 64 else 1024) <= size) {
                        out.add(Tex(String(b, p, n, Charsets.US_ASCII), base + data, fl))
                        break
                    }
                }
            }
            p += 4
        }
        return out
    }

    fun decode(b: ByteArray, t: Tex): Picture {
        val w = t.width
        val h = t.height
        val d = t.depth
        val colours = if (d == 4) 16 else 256
        val pixLen = w * h * d / 8
        val pal = IntArray(colours) { i ->
            // 8-bit palettes are stored in the GS's CSM1 order: swap bits 3 and 4 of the index
            val k = if (d == 8) (i and 0x18.inv()) or ((i and 8) shl 1) or ((i and 16) shr 1) else i
            val c = le32(b, t.data + pixLen + 4 * k)
            val a = minOf(255, ((c ushr 24) and 0xFF) * 2)
            (a shl 24) or ((c and 0xFF) shl 16) or (c and 0xFF00) or ((c ushr 16) and 0xFF)
        }
        val argb = IntArray(w * h)
        if ((t.flags ushr 20) and 0x10 != 0) {
            // swizzled: uploaded as half-size 16-bit (4-bit pictures) or 32-bit (8-bit) data, read back in the picture's format
            val gs = Gs()
            gs.upload(if (d == 4) 16 else 32, 0, maxOf(1, w / 128), maxOf(1, w / 2), maxOf(1, h / 2), b, t.data, 0, 0)
            val bw = maxOf(1, w / 64)
            for (y in 0 until h) for (x in 0 until w) argb[y * w + x] = pal[gs.get(d, 0, bw, x, y)]
        } else {
            for (i in 0 until w * h) {
                val v = if (d == 4) {
                    val c = b[t.data + (i shr 1)].toInt()
                    if (i and 1 == 1) (c shr 4) and 15 else c and 15
                } else b[t.data + i].toInt() and 0xFF
                argb[i] = pal[v]
            }
        }
        return Picture(t.name, w, h, argb)
    }
}
