package sacompanion.pda.data

import sacompanion.pda.AppGraph
import sacompanion.pda.domain.DataMode
import sacompanion.pda.domain.PROTECTED_DATA_DIR
import java.io.File

/**
 * Where the files shared with the game plugin live (state.bin, blips.bin, hud.bin, autolaunch.txt, pda_log.txt ...).
 *   Unprotected : <bridge folder>/pda   (cleo/pda inside the unprotected game folder)
 *   Protected   : /storage/emulated/0/PDA   (created by the app; the game folder is out of reach)
 * In protected mode the plugin learns about the folder at game start from the marker file PDA/protected.flag
 * (see [syncLocation]), so a changed choice takes effect at the next game start.
 */
object BridgePaths {
    const val SUBFOLDER = "pda"
    const val MARKER = "protected.flag"

    fun protectedDir(): File = File(PROTECTED_DATA_DIR)

    fun dataDir(bridgeDir: String): File {
        val st = try { AppGraph.settingsStore.settings.value } catch (e: Exception) { null }
        val isProtected = st?.dataMode == DataMode.Protected
        val dir = if (isProtected) protectedDir() else File(bridgeDir, SUBFOLDER)
        try {
            val parentOk = if (isProtected) true else File(bridgeDir).isDirectory
            if (!dir.exists() && parentOk) dir.mkdirs()
        } catch (e: Exception) {
            // no folder access yet
        }
        return dir
    }

    /** One line in pda_log.txt: which folder the app reads and whether state.bin is there (so a mismatch shows up in the log). */
    fun logReadFolder(bridgeDir: String) {
        try {
            val dir = dataDir(bridgeDir)
            if (dir.isDirectory) File(dir, "pda_log.txt").appendText("[app] ${java.util.Date()}  app reads ${dir.path}  state.bin present: ${File(dir, "state.bin").isFile}\n")
        } catch (e: Exception) {
        }
    }

    /**
     * Tells the plugin which folder to use at its next start: in protected mode the PDA folder is created and holds the
     * marker file; in unprotected mode the marker is removed. Needs "All files access".
     */
    fun syncLocation(bridgeDir: String, mode: DataMode) {
        try {
            val dir = protectedDir()
            if (mode == DataMode.Protected) {
                dir.mkdirs()
                val marker = File(dir, MARKER)
                if (!marker.exists()) marker.writeText("1\n")
            } else {
                File(dir, MARKER).takeIf { it.exists() }?.delete()
            }
            // leftovers of earlier steps: the old pointer and marker in the cleo folder, the pointer inside the game folder, the PdaBridge folder
            File("/storage/emulated/0/cleo", "pda_location.txt").takeIf { it.exists() }?.delete()
            File("/storage/emulated/0/cleo", "pda_public").takeIf { it.exists() }?.delete()
            File(bridgeDir, "pda_location.txt").takeIf { it.exists() }?.delete()
            val old = File("/storage/emulated/0/PdaBridge")
            File(old, "enabled").takeIf { it.exists() }?.delete()
            if (old.isDirectory && old.list().isNullOrEmpty()) old.delete()
        } catch (e: Exception) {
            // no access: tried again the next time the setting changes
        }
    }
}
