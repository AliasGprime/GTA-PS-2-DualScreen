package sacompanion.pda.data

import android.content.Context
import sacompanion.pda.domain.AppSettings
import sacompanion.pda.domain.DEFAULT_BRIDGE_DIR
import sacompanion.pda.domain.SettingsStore
import sacompanion.pda.domain.ThemeKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings kept in SharedPreferences so they survive app restarts. */
class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("pda_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        AppSettings(
            radarRotates = prefs.getBoolean(KEY_ROTATE, true),
            keepScreenOn = prefs.getBoolean(KEY_AWAKE, true),
            enableCheats = prefs.getBoolean(KEY_CHEATS, false),
            useLiveData = true, // always live data; the demo option was removed
            // an earlier build accepted the storage root as the "game folder" when the cleo folder was picked: forget that
            bridgeDir = (prefs.getString(KEY_BRIDGE, DEFAULT_BRIDGE_DIR) ?: DEFAULT_BRIDGE_DIR).let { if (it.trimEnd('/') == "/storage/emulated/0/cleo") DEFAULT_BRIDGE_DIR else it },
            gameDir = (prefs.getString(KEY_GAME, "") ?: "").let { if (it.trimEnd('/') == "/storage/emulated/0") "" else it },
            setupDone = true, // GTA - PS 2 DualScreen: nothing to set up, the emulator writes to the PDA folder
            dataMode = sacompanion.pda.domain.DataMode.Protected,
            theme = if (prefs.getString(KEY_THEME, "") == "classic") ThemeKind.Classic else ThemeKind.SanAndreas,
            gameWidgetOpacity = prefs.getInt(KEY_WIDGET_OPACITY, 0).coerceIn(0, 100),
            autoLaunch = prefs.getBoolean(KEY_AUTO_LAUNCH, false),
        )
    )
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(change: (AppSettings) -> AppSettings) {
        val next = change(_settings.value)
        prefs.edit()
            .putBoolean(KEY_ROTATE, next.radarRotates)
            .putBoolean(KEY_AWAKE, next.keepScreenOn)
            .putBoolean(KEY_CHEATS, next.enableCheats)
            .putBoolean(KEY_LIVE, next.useLiveData)
            .putString(KEY_BRIDGE, next.bridgeDir)
            .putString(KEY_GAME, next.gameDir)
            .putBoolean(KEY_SETUP, next.setupDone)
            .putString(KEY_DATA_MODE, if (next.dataMode == sacompanion.pda.domain.DataMode.Protected) "protected" else "unprotected")
            .putString(KEY_THEME, if (next.theme == ThemeKind.Classic) "classic" else "sa")
            .putInt(KEY_WIDGET_OPACITY, next.gameWidgetOpacity.coerceIn(0, 100))
            .putBoolean(KEY_AUTO_LAUNCH, next.autoLaunch)
            .apply()
        _settings.value = next
    }

    private companion object {
        const val KEY_ROTATE = "radar_rotates"
        const val KEY_AWAKE = "keep_screen_on"
        const val KEY_CHEATS = "enable_cheats"
        const val KEY_LIVE = "use_live_data"
        const val KEY_BRIDGE = "bridge_dir"
        const val KEY_GAME = "game_dir"
        const val KEY_SETUP = "setup_done"
        const val KEY_DATA_MODE = "data_mode"
        const val KEY_THEME = "theme"
        const val KEY_WIDGET_OPACITY = "game_widget_opacity"
        const val KEY_AUTO_LAUNCH = "auto_launch"
    }
}
