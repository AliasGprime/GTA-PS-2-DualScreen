package sacompanion.pda.data

import sacompanion.pda.domain.GameCommands
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.GameStateSource
import sacompanion.pda.domain.SettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Demo or live data, switched by the "Use live game data" setting without restarting the app. */
@OptIn(ExperimentalCoroutinesApi::class)
class SelectableGameSource(
    private val settings: SettingsStore,
    private val demo: FakeGameStateSource,
    private val live: FileGameStateSource,
) : GameStateSource, GameCommands {

    override val state: Flow<GameState> = settings.settings
        .map { it.useLiveData }
        .distinctUntilChanged()
        .flatMapLatest { useLive -> if (useLive) live.state else demo.state }

    override fun selectWeapon(id: Int) {
        if (settings.settings.value.useLiveData) live.selectWeapon(id) else demo.selectWeapon(id)
    }

    override fun setRadioStation(station: Int) {
        if (settings.settings.value.useLiveData) live.setRadioStation(station) else demo.setRadioStation(station)
    }

    override fun setWaypoint(x: Float, y: Float) {
        if (settings.settings.value.useLiveData) live.setWaypoint(x, y) else demo.setWaypoint(x, y)
    }

    override fun clearWaypoint() {
        if (settings.settings.value.useLiveData) live.clearWaypoint() else demo.clearWaypoint()
    }

    override fun sendCheatText(text: String) {
        if (settings.settings.value.useLiveData) live.sendCheatText(text)
    }

    override fun sendCheat(code: Int) {
        if (settings.settings.value.useLiveData) live.sendCheat(code) // the demo has no game to cheat in
    }
}
