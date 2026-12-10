package com.armsx2.ui.sa

import android.app.ActivityManager
import android.content.Context
import java.io.File

/**
 * The AYN Thor's recommended settings for the built-in PPSSPP (the PSP versions), beside ARMSX2's ([ThorPreset]).
 * Written in its own files on its memory stick (PSP/SYSTEM), which it reads when it starts:
 *  - the face buttons as ARMSX2's (controls.ini, [ControlMapping]: device 10, the pad, and Android's key codes);
 *  - the internal resolution at 3x ([Graphics] InternalResolution);
 *  - no on-screen messages ([General] NotificationPos = -1, "None") and no touch buttons ([Control] ShowTouchControls,
 *    the pause button included; the pad's L2 still opens its menu).
 */
object PpssppPreset {
    // Cross on Android's B, Circle on A, Square on Y, Triangle on X, as ThorPreset's ARMSX2 buttons
    private val BUTTONS = linkedMapOf("Cross" to "10-97", "Circle" to "10-96", "Square" to "10-100", "Triangle" to "10-99")
    private const val RESOLUTION = "3"

    /** PPSSPP's own mapping for a pad (its defaults on Android), with the Thor's face buttons: for a first start. */
    private val DEFAULT_CONTROLS = listOf(
        "[ControlMapping]",
        "Up = 10-4033,10-19", "Down = 10-4032,10-20", "Left = 10-4031,10-21", "Right = 10-4030,10-22",
        "Circle = 10-96", "Cross = 10-97", "Square = 10-100", "Triangle = 10-99",
        "Start = 10-108", "Select = 10-109", "L = 10-102", "R = 10-103",
        "An.Up = 10-4003", "An.Down = 10-4002", "An.Left = 10-4001", "An.Right = 10-4000",
        "Fast-forward = 10-4036,10-105,10-4044", "Pause = 10-4034,10-104,10-4046",
    )

    private fun system(context: Context) = File(PspVersion.memstick(context), "SYSTEM")
    private fun controls(context: Context) = File(system(context), "controls.ini")
    private fun config(context: Context) = File(system(context), "ppsspp.ini")

    data class Check(val buttons: Boolean, val upscale: Boolean, val osdOff: Boolean)

    fun check(context: Context): Check {
        val c = Ini.read(controls(context))
        val p = Ini.read(config(context))
        return Check(
            buttons = BUTTONS.all { (k, v) -> Ini.get(c, "ControlMapping", k) == v },
            upscale = Ini.get(p, "Graphics", "InternalResolution") == RESOLUTION,
            osdOff = Ini.get(p, "General", "NotificationPos") == "-1" &&
                Ini.get(p, "Control", "ShowTouchControls").equals("False", ignoreCase = true),
        )
    }

    /** Writes what [done] says is missing. PPSSPP writes its files back when it shuts down: a copy still alive in the
     *  background would put its old settings back, so it is closed first. */
    fun apply(context: Context, done: Check? = null) {
        if (done?.buttons == true && done.upscale && done.osdOff) return
        stopPsp(context)
        runCatching {
            system(context).mkdirs()
            if (done?.buttons != true) {
                val file = controls(context)
                val lines = Ini.read(file).ifEmpty { DEFAULT_CONTROLS.toMutableList() }
                for ((k, v) in BUTTONS) Ini.set(lines, "ControlMapping", k, v)
                Ini.write(file, lines)
            }
            if (done?.upscale != true || done.osdOff != true) {
                val file = config(context)
                val lines = Ini.read(file)
                if (done?.upscale != true) Ini.set(lines, "Graphics", "InternalResolution", RESOLUTION)
                if (done?.osdOff != true) {
                    Ini.set(lines, "General", "NotificationPos", "-1")
                    Ini.set(lines, "Control", "ShowTouchControls", "False")
                }
                Ini.write(file, lines)
            }
        }
    }

    // ---- Per game: the launcher's "Recommended settings" for the PSP version ----
    // In PPSSPP's game configs (SYSTEM/<serial>_ppsspp.ini), which it loads over its settings when that game starts.
    // A game config has its own button mapping too (without one the game gets PPSSPP's default buttons): a new one
    // starts with the global mapping and the Thor's face buttons.

    private fun gameConfig(context: Context, serial: String) = File(system(context), "${serial}_ppsspp.ini")

    /** Whether each of [settings] is in the game configs there are of [serials] (the player's copy has one release:
     *  the other's config, written with it, may be missing). */
    fun gameSettingsSet(context: Context, serials: List<String>, settings: List<PspSetting>): List<Boolean> {
        val configs = serials.map { Ini.read(gameConfig(context, it)) }.filter { it.isNotEmpty() }
        val stick = PspVersion.memstick(context)
        return settings.map { st ->
            configs.isNotEmpty() && configs.all { c -> st.values.all { (s, k, v) -> Ini.get(c, s, k) == v } } &&
                st.files.all { (_, path) -> File(stick, path).length() > 0 }
        }
    }

    /** Puts the ticked [settings] in [serials]' game configs and takes the others out. A game config left with no
     *  setting of its own (only the buttons) is removed: the game follows PPSSPP's settings again. */
    fun setGameSettings(context: Context, serials: List<String>, settings: List<PspSetting>, choice: List<Boolean>): Int {
        stopPsp(context)
        system(context).mkdirs()
        val on = settings.filterIndexed { i, _ -> choice.getOrElse(i) { true } }
        // what a ticked setting needs on the memory stick, from the app (a failed copy leaves it unticked)
        val missing = on.filter { st -> st.files.any { (asset, path) -> !copyAsset(context, asset, File(PspVersion.memstick(context), path)) } }
        if (missing.isNotEmpty()) return setGameSettings(context, serials, settings, settings.map { it in on && it !in missing })
        for (serial in serials) {
            val file = gameConfig(context, serial)
            val lines = Ini.read(file)
            if (lines.isEmpty() && on.isEmpty()) continue
            if (lines.isEmpty()) {
                lines += Ini.read(controls(context)).ifEmpty { DEFAULT_CONTROLS.toMutableList() }
                for ((k, v) in BUTTONS) Ini.set(lines, "ControlMapping", k, v)
            }
            for (st in settings) if (st in on) for ((s, k, v) in st.values) Ini.set(lines, s, k, v)
            else {
                for ((s, k, _) in st.values) Ini.remove(lines, s, k)
                for ((s, k, v) in st.off) Ini.set(lines, s, k, v)
            }
            if (Ini.onlyButtons(lines)) file.delete() else Ini.write(file, lines)
        }
        return on.size
    }

    /** The app's [asset] into [file] (written again each time: an update of the app brings its new copy). */
    private fun copyAsset(context: Context, asset: String, file: File): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".part")
        context.assets.open(asset).use { input -> tmp.outputStream().use { input.copyTo(it) } }
        require(tmp.length() > 0)
        if (!tmp.renameTo(file)) { file.delete(); require(tmp.renameTo(file)) }
        true
    }.getOrDefault(false)

    /** PPSSPP's on-screen messages: on at the top centre (its default), off = "None". */
    fun osdOn(context: Context): Boolean = Ini.get(Ini.read(config(context)), "General", "NotificationPos")?.let { it != "-1" } ?: true

    fun setOsd(context: Context, on: Boolean): Boolean {
        stopPsp(context)
        runCatching {
            system(context).mkdirs()
            val lines = Ini.read(config(context))
            Ini.set(lines, "General", "NotificationPos", if (on) "4" else "-1")
            Ini.write(config(context), lines)
        }
        return osdOn(context)
    }

    /** Its pause menu's "Exit to menu" becomes "Exit": PPSSPP closes and the launcher is back. A setting it reads
     *  but never saves (DONT_SAVE), so its own save at shutdown drops it: written before each start. */
    fun exitToLauncher(context: Context) {
        runCatching {
            system(context).mkdirs()
            val lines = Ini.read(config(context))
            Ini.set(lines, "General", "PauseMenuExitsEmulator", "True")
            Ini.write(config(context), lines)
        }
    }

    /** Ends PPSSPP's process (":psp", the same app) if it still runs. */
    fun stopPsp(context: Context) {
        val am = context.getSystemService(ActivityManager::class.java) ?: return
        am.runningAppProcesses?.filter { it.processName.endsWith(":psp") }?.forEach { android.os.Process.killProcess(it.pid) }
    }

    /** PPSSPP's ini files as lines: "[Section]" and "Key = Value", UTF-8 with a BOM. */
    private object Ini {
        private const val BOM = "\uFEFF"

        fun read(file: File): MutableList<String> =
            if (!file.isFile) mutableListOf()
            else runCatching { file.readText().removePrefix(BOM).lines().toMutableList() }.getOrDefault(mutableListOf())

        fun write(file: File, lines: List<String>) {
            val text = lines.joinToString("\n").trimEnd('\n') + "\n"
            file.writeText(BOM + text)
        }

        private fun sectionAt(lines: List<String>, section: String) = lines.indexOfFirst { it.trim() == "[$section]" }

        private fun keyAt(lines: List<String>, start: Int, key: String): Int {
            var i = start + 1
            while (i < lines.size && !lines[i].trim().startsWith("[")) {
                if (lines[i].substringBefore('=').trim() == key) return i
                i++
            }
            return -1
        }

        fun get(lines: List<String>, section: String, key: String): String? {
            val s = sectionAt(lines, section)
            if (s < 0) return null
            val k = keyAt(lines, s, key)
            return if (k < 0) null else lines[k].substringAfter('=').trim()
        }

        fun remove(lines: MutableList<String>, section: String, key: String) {
            val s = sectionAt(lines, section)
            if (s < 0) return
            val k = keyAt(lines, s, key)
            if (k >= 0) lines.removeAt(k)
        }

        /** Nothing but the button mapping (and comments, empty sections). */
        fun onlyButtons(lines: List<String>): Boolean {
            var section = ""
            for (line in lines) {
                val t = line.trim()
                if (t.startsWith("[")) section = t
                else if (t.contains('=') && !t.startsWith("#") && !t.startsWith(";") && section != "[ControlMapping]") return false
            }
            return true
        }

        fun set(lines: MutableList<String>, section: String, key: String, value: String) {
            var s = sectionAt(lines, section)
            if (s < 0) {
                if (lines.isNotEmpty() && lines.last().isNotBlank()) lines.add("")
                lines.add("[$section]")
                s = lines.size - 1
            }
            val k = keyAt(lines, s, key)
            if (k >= 0) lines[k] = "$key = $value" else lines.add(s + 1, "$key = $value")
        }
    }
}
