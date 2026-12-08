package sacompanion.pda

import android.content.Context
import sacompanion.pda.data.FakeGameStateSource
import sacompanion.pda.data.FileGameStateSource
import sacompanion.pda.data.PrefsSettingsStore
import sacompanion.pda.data.PrefsWaypointStore
import sacompanion.pda.data.SelectableGameSource
import sacompanion.pda.domain.GameCommands
import sacompanion.pda.domain.GameStateSource
import sacompanion.pda.domain.SettingsStore
import sacompanion.pda.domain.WaypointStore
import sacompanion.pda.ui.map.MapBackground
import java.io.File

/**
 * The ONE place that decides where data and the map picture come from.
 * Demo vs live data is switched from the SET screen; the folder the game writes to is below.
 */
object AppGraph {
    private val demo = FakeGameStateSource()

    // The map picture: San Andreas's is bundled (assets/sa_map.png), Vice City's taken from the player's disc.
    // (If it is missing the app falls back to the generated placeholder map.)
    private lateinit var appContext: Context
    val mapBackground: MapBackground get() = PdaGame.mapBackground(appContext)

    lateinit var waypointStore: WaypointStore
        private set

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var liveSource: FileGameStateSource
        private set

    lateinit var gameStateSource: GameStateSource
        private set

    lateinit var gameCommands: GameCommands
        private set

    /** Called once from PdaApplication. */
    fun init(context: Context) {
        appContext = context.applicationContext
        PdaGame.init(context)
        waypointStore = PrefsWaypointStore(context.applicationContext)
        settingsStore = PrefsSettingsStore(context.applicationContext)
        liveSource = FileGameStateSource { sacompanion.pda.data.BridgePaths.dataDir(settingsStore.settings.value.bridgeDir) }
        val switcher = SelectableGameSource(settingsStore, demo, liveSource)
        gameStateSource = switcher
        gameCommands = switcher
    }
}
