package sacompanion.pda.domain

import kotlinx.coroutines.flow.StateFlow

/** Where the game side writes state.bin unless the user points the app somewhere else. */
const val DEFAULT_BRIDGE_DIR = "/storage/emulated/0/Android_unprotected/data/com.rockstargames.gtasa/cleo"

/** PROTECTED mode: the folder the app creates in the storage root for every .bin and log file shared with the game. */
const val PROTECTED_DATA_DIR = "/storage/emulated/0/PDA"

/**
 * Setup mode.
 * Unprotected = the app installs the mod and the scripts in the game folder the user picked (cleo/pda inside it holds the data).
 * Protected   = the game folder cannot be reached: the user puts the files there by hand; all data goes in PROTECTED_DATA_DIR.
 */
enum class DataMode { Unprotected, Protected }

/** The two looks of the PDA. */
enum class ThemeKind { SanAndreas, Classic }

/** Companion-app settings (the "SET" screen). */
data class AppSettings(
    val radarRotates: Boolean = true,
    val keepScreenOn: Boolean = true,
    val enableCheats: Boolean = false, // shows the Cheats button on Home
    val useLiveData: Boolean = false, // false = demo data
    val bridgeDir: String = DEFAULT_BRIDGE_DIR, // always <gameDir>/cleo once setup has run
    val gameDir: String = "",                    // the com.rockstargames.gtasa folder chosen in the setup screen
    val setupDone: Boolean = false,
    val dataMode: DataMode = DataMode.Unprotected, // Unprotected or Protected install, chosen in Setup
    val theme: ThemeKind = ThemeKind.SanAndreas,
    val autoLaunch: Boolean = false,  // opens the PDA by itself on the second screen when the game starts (off until switched on)
    val gameWidgetOpacity: Int = 0,   // percent, 0..100: opacity of the game's HUD on the top screen: gauges and buttons fade, the radar, clock and money switch on from 50%; 0 = all hidden
)

interface SettingsStore {
    val settings: StateFlow<AppSettings>
    fun update(change: (AppSettings) -> AppSettings)
}
