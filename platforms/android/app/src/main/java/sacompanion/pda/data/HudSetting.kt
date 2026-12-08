package sacompanion.pda.data

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * hud.bin (app -> game): whether the game's own HUD is drawn on the top screen.
 * Three little-endian 32-bit values: magic 'PDH1', then 1 = show / 0 = hide (radar, clock and the rest of the HUD),
 * then the opacity of the on-screen gauges and buttons in percent (0..100). An older 8-byte file (no opacity) is still
 * understood by the plugin. The plugin hides everything when the file is missing, so the HUD stays off until the app
 * has said otherwise.
 */
object HudSetting {
    const val FILE = "hud.bin"
    /** The radar, clock, money and the rest of the HUD cannot be faded, so they come on from this opacity. */
    const val SHOW_FROM_PERCENT = 50
    private const val MAGIC = 0x31484450 // bytes 'P' 'D' 'H' '1'

    /** The app remembers the setting itself; this puts hud.bin back whenever it has gone missing. */
    fun restoreIfMissing(bridgeDir: String, opacityPercent: Int) {
        try {
            val dir = BridgePaths.dataDir(bridgeDir)
            if (dir.isDirectory && !File(dir, FILE).exists()) write(bridgeDir, opacityPercent)
        } catch (e: Exception) {
            // no folder access yet
        }
    }

    fun write(bridgeDir: String, opacityPercent: Int) {
        val show = opacityPercent >= SHOW_FROM_PERCENT
        try {
            val dir = BridgePaths.dataDir(bridgeDir)
            if (!dir.isDirectory) return
            val bytes = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).putInt(MAGIC).putInt(if (show) 1 else 0).putInt(opacityPercent.coerceIn(0, 100)).array()
            val tmp = File(dir, "hud.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(File(dir, FILE))) File(dir, FILE).writeBytes(bytes)
        } catch (e: Exception) {
            // no folder access yet: tried again the next time the setting or the folder changes
        }
    }
}
