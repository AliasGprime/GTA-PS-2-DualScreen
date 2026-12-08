package sacompanion.pda.data

import android.content.Context
import sacompanion.pda.domain.Waypoint
import sacompanion.pda.domain.WaypointStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps one waypoint in SharedPreferences so it survives app restarts. */
class PrefsWaypointStore(context: Context) : WaypointStore {
    private val prefs = context.getSharedPreferences("pda_waypoint", Context.MODE_PRIVATE)
    private val _waypoint = MutableStateFlow(load())
    override val waypoint: StateFlow<Waypoint?> = _waypoint.asStateFlow()

    private fun load(): Waypoint? =
        if (prefs.contains(KEY_X) && prefs.contains(KEY_Y)) {
            Waypoint(prefs.getFloat(KEY_X, 0f), prefs.getFloat(KEY_Y, 0f))
        } else {
            null
        }

    override fun set(waypoint: Waypoint) {
        prefs.edit().putFloat(KEY_X, waypoint.x).putFloat(KEY_Y, waypoint.y).apply()
        _waypoint.value = waypoint
    }

    override fun clear() {
        prefs.edit().remove(KEY_X).remove(KEY_Y).apply()
        _waypoint.value = null
    }

    private companion object {
        const val KEY_X = "x"
        const val KEY_Y = "y"
    }
}
