package sacompanion.pda.domain

/**
 * The game's gang war state, copied by the bridge mod into gangwar.bin.
 * [state] 0 = no war; 1..4 = a war is being prepared or fought. [hasZone] says the zone box is valid.
 */
class GangWar(
    val state: Int,
    val gang1: Int,
    val gang2: Int,
    val hasZone: Boolean,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val attackX: Float,
    val attackY: Float,
) {
    /** True while the game itself would flash the zone red on its map. */
    val flashing: Boolean get() = state in FLASH_STATES

    companion object {
        const val FILE_NAME = "gangwar.bin"
        const val MAGIC = 0x31564450 // 'P' 'D' 'V' '1'
        const val BYTES = 56

        /** Which states flash the zone. Observed in a real war: 1, 2, 3 and 4; 0 = none. Change here if the game flashes only some. */
        val FLASH_STATES = 1..4

        fun parse(bytes: ByteArray): GangWar? {
            if (bytes.size < BYTES) return null
            val bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            if (bb.getInt(0) != MAGIC) return null
            val flags = bb.getInt(20)
            fun f(i: Int) = bb.getFloat(i * 4).let { if (it.isFinite()) it else 0f }
            return GangWar(
                state = bb.getInt(8),
                gang1 = bb.getInt(12),
                gang2 = bb.getInt(16),
                hasZone = flags and 1 != 0,
                x1 = f(6), y1 = f(7), x2 = f(8), y2 = f(9),
                attackX = f(10), attackY = f(11),
            )
        }
    }
}
