package sacompanion.pda.domain

/**
 * Gang turf learned by the game script (pda_gangs) and written by the bridge mod to gangs.bin.
 * [cells] holds cols*rows values, row 0 = north, column 0 = west. A value 0..7 is the gang that owns the cell
 * (0 Ballas, 1 Grove, 2 Vagos, 3 SF Rifa, 4 Da Nang, 5 Mafia, 6 Triads, 7 Varrios); 8 = nobody.
 */
class GangGrid(val cols: Int, val rows: Int, val cells: ByteArray)

object GangTerritory {
    const val NONE = 8
    const val FILE_NAME = "gangs.bin"

    /** Map colours (ARGB) per gang. Ballas, Grove and Vagos are checked against the game; the rest are guesses. */
    val COLORS = intArrayOf(
        0xFF9B30D9.toInt(), // 0 Ballas (purple)
        0xFF3CB43C.toInt(), // 1 Grove (green)
        0xFFE6D21E.toInt(), // 2 Vagos (yellow)
        0xFF50A0FF.toInt(), // 3 SF Rifa (light blue) - guess
        0xFFFF8C28.toInt(), // 4 Da Nang (orange) - guess
        0xFFA0A0A0.toInt(), // 5 Mafia (grey) - guess
        0xFFE03C3C.toInt(), // 6 Triads (red) - guess
        0xFF28C8C8.toInt(), // 7 Varrios (teal) - guess
    )

    /**
     * Reads gangs.bin from the bridge mod: four 32-bit values (magic "PDG1", seq, cols, rows), then cols*rows bytes,
     * one per cell (row 0 = north, column 0 = west). Returns null while the file is missing or damaged.
     */
    fun parse(bytes: ByteArray): GangGrid? {
        if (bytes.size < 16) return null
        val bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        if (bb.getInt(0) != 0x31474450) return null
        val cols = bb.getInt(8)
        val rows = bb.getInt(12)
        if (cols !in 1..400 || rows !in 1..400) return null
        if (bytes.size != 16 + cols * rows) return null
        val cells = ByteArray(cols * rows)
        for (i in cells.indices) {
            val v = bytes[16 + i].toInt()
            cells[i] = (if (v in 0..NONE) v else NONE).toByte()
        }
        return GangGrid(cols, rows, cells)
    }
}
