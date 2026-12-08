package sacompanion.pda.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import sacompanion.pda.domain.AppSettings
import sacompanion.pda.domain.LinkStatus
import sacompanion.pda.domain.ThemeKind
import sacompanion.pda.ui.classic.ClassicButton
import sacompanion.pda.ui.classic.ClassicMenuScreen
import sacompanion.pda.ui.classic.ClassicRow
import sacompanion.pda.ui.classic.ClassicStepper
import sacompanion.pda.ui.classic.ClassicValueText
import sacompanion.pda.ui.map.MapCameraState

/**
 * The Classic look of the Settings screen, in the style of the game's own options menu: plain rows, a red ON / OFF
 * button for each switch and a minus / plus stepper for the radar zoom.
 */
@Composable
fun ClassicSettings(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    camera: MapCameraState,
    linkStatus: LinkStatus,
    fileAccess: Boolean,
    onGrantFileAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    fun zoomText(zoom: Float): String {
        val whole = Math.round(zoom)
        return if (kotlin.math.abs(zoom - whole) < 0.05f) "${whole}x" else "%.1fx".format(zoom)
    }
    fun stepZoom(delta: Float) {
        // whole steps; from an in-between value the first step lands on the next whole number
        val target = if (delta > 0) kotlin.math.floor(camera.zoom + 0.001f) + 1f else kotlin.math.ceil(camera.zoom - 0.001f) - 1f
        camera.zoom = target.coerceIn(MapCameraState.MIN_ZOOM, MapCameraState.MAX_ZOOM)
    }
    val link = when {
        !settings.useLiveData -> "Demo"
        linkStatus is LinkStatus.Live -> "Live  ${linkStatus.updatesPerSecond}/s"
        linkStatus is LinkStatus.Stale -> "Paused"
        linkStatus is LinkStatus.NoPermission -> "Needs file access"
        linkStatus is LinkStatus.NoFile -> "Waiting for game"
        linkStatus is LinkStatus.Bad -> "Bad data"
        else -> "Starting"
    }
    val rows = listOf(
        ClassicRow("Radar Rotates") {
            ClassicButton(if (settings.radarRotates) "ON" else "OFF") { onChange { it.copy(radarRotates = !it.radarRotates) } }
        },
        ClassicRow("Keep Screen On") {
            ClassicButton(if (settings.keepScreenOn) "ON" else "OFF") { onChange { it.copy(keepScreenOn = !it.keepScreenOn) } }
        },
        ClassicRow("Game HUD") {
            val on = settings.gameWidgetOpacity >= sacompanion.pda.data.HudSetting.SHOW_FROM_PERCENT
            ClassicButton(if (on) "ON" else "OFF") { onChange { it.copy(gameWidgetOpacity = if (on) 0 else 100) } }
        },
        ClassicRow("Enable Cheats") {
            ClassicButton(if (settings.enableCheats) "ON" else "OFF") { onChange { it.copy(enableCheats = !it.enableCheats) } }
        },
        ClassicRow("Radar Zoom") {
            ClassicStepper(zoomText(camera.zoom), onMinus = { stepZoom(-1f) }, onPlus = { stepZoom(1f) })
        },
        ClassicRow("Link Status") { ClassicValueText(link) },
        ClassicRow("File Access") {
            ClassicButton(if (fileAccess) "GRANTED" else "GRANT") { if (!fileAccess) onGrantFileAccess() }
        },
        ClassicRow("Theme") {
            ClassicButton(if (settings.theme == ThemeKind.Classic) "CLASSIC" else "SAN ANDREAS") {
                onChange { it.copy(theme = if (it.theme == ThemeKind.Classic) ThemeKind.SanAndreas else ThemeKind.Classic) }
            }
        },
        ClassicRow("Restore Defaults") {
            ClassicButton("RESET") {
                onChange { it.copy(radarRotates = true, keepScreenOn = true, enableCheats = false, autoLaunch = false, gameWidgetOpacity = 0, theme = ThemeKind.SanAndreas) }
                camera.zoom = MapCameraState.DEFAULT_ZOOM
            }
        },
    )
    ClassicMenuScreen("Settings", rows, modifier)
}
