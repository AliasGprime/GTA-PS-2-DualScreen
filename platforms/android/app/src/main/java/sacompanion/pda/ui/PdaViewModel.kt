package sacompanion.pda.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sacompanion.pda.AppGraph
import sacompanion.pda.domain.AppSettings
import sacompanion.pda.domain.GameCommands
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.GameStateSource
import sacompanion.pda.domain.LinkStatus
import sacompanion.pda.domain.SettingsStore
import sacompanion.pda.domain.Waypoint
import sacompanion.pda.domain.WaypointStore
import sacompanion.pda.ui.map.MapCameraState
import sacompanion.pda.data.HudSetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class PdaViewModel(
    source: GameStateSource = AppGraph.gameStateSource,
    private val waypoints: WaypointStore = AppGraph.waypointStore,
    private val settingsStore: SettingsStore = AppGraph.settingsStore,
    private val commands: GameCommands = AppGraph.gameCommands,
) : ViewModel() {

    val gameState: StateFlow<GameState> = source.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GameState(),
    )

    val waypoint: StateFlow<Waypoint?> = waypoints.waypoint
    val settings: StateFlow<AppSettings> = settingsStore.settings
    val linkStatus: StateFlow<LinkStatus> = AppGraph.liveSource.status

    /** Camera for the small radar on the home screen. Lives here so it survives tab switches. */
    val camera = MapCameraState()

    /** Camera for the full-screen map: starts zoomed in on the player (pinch to zoom, drag to look around). */
    val bigMapCamera = MapCameraState().apply { zoom = 6f }

    init {
        // hud.bin follows the "Game HUD Opacity" setting (and is written again at every app start)
        // ... and is put back within two seconds if anything deletes it (the plugin and the swipe-away clean-up leave it alone)
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                kotlinx.coroutines.delay(2_000)
                val s = settingsStore.settings.value
                HudSetting.restoreIfMissing(s.bridgeDir, s.gameWidgetOpacity)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.settings.map { it.bridgeDir to it.gameWidgetOpacity }.distinctUntilChanged().collect { (dir, opacity) ->
                HudSetting.write(dir, opacity)
            }
        }
    }

    /** Sends a drafted game HUD opacity to the game right away (the real setting is only changed by APPLY). */
    fun previewHud(opacityPercent: Int) {
        val dir = settingsStore.settings.value.bridgeDir
        viewModelScope.launch(Dispatchers.IO) { HudSetting.write(dir, opacityPercent) }
    }

    fun setWaypoint(x: Float, y: Float) {
        waypoints.set(Waypoint(x, y))
        commands.setWaypoint(x, y) // also show it in the game
    }

    fun clearWaypoint() {
        waypoints.clear()
        commands.clearWaypoint()
    }
    fun selectWeapon(id: Int) = commands.selectWeapon(id)
    fun setRadio(station: Int) = commands.setRadioStation(station)
    fun cheat(code: Int) = commands.sendCheat(code)
    fun cheatText(text: String) = commands.sendCheatText(text)
    fun updateSettings(change: (AppSettings) -> AppSettings) = settingsStore.update(change)
}
