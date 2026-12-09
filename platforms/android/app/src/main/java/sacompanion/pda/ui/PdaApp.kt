package sacompanion.pda.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import sacompanion.pda.domain.ThemeKind
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import sacompanion.pda.domain.AppSettings
import sacompanion.pda.ui.map.MapCameraState
import sacompanion.pda.ui.settings.ConfirmApply
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sacompanion.pda.ui.cheats.CheatsScreen
import sacompanion.pda.ui.classic.ClassicGpsScreen
import sacompanion.pda.ui.home.HomeScreen
import sacompanion.pda.ui.map.MapControls
import sacompanion.pda.ui.map.MapScreen
import sacompanion.pda.ui.settings.SettingsScreen
import sacompanion.pda.ui.stats.StatsScreen

/** The top bar's share of the screen height (taken from the concept art). */
const val TOP_BAR_SHARE = 0.0753f

/** Width / height of the concept art. HUD sizes come from the biggest area of this shape that fits the screen. */
const val DESIGN_ASPECT = 1.1484f

/** Width / height of the area under the top bar in the concept art. */
const val AREA_ASPECT = DESIGN_ASPECT / (1f - TOP_BAR_SHARE)

enum class Screen { Home, Stats, Map, Cheats, Settings, Setup }

/**
 * Companion shell: rounded dark frame, top bar (day/clock, SET) and one screen at a time.
 * Home is the concept-style HUD; STATS / MAP open from it; SET opens settings; back returns home.
 */
@Composable
fun PdaApp(viewModel: PdaViewModel = viewModel()) {
    val state by viewModel.gameState.collectAsStateWithLifecycle()
    val waypoint by viewModel.waypoint.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val link by viewModel.linkStatus.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    val classic = settings.theme == ThemeKind.Classic

    // Waiting screen: while the game has not written any data yet (NO LINK because the file does not exist) Home shows the
    // waiting picture instead; when data arrives it fades out. The clock and day are hidden on it and on Setup.
    val waiting = settings.useLiveData && link is sacompanion.pda.domain.LinkStatus.NoFile
    var overlayShown by remember { mutableStateOf(false) }
    var overlayLeaving by remember { mutableStateOf(false) }
    LaunchedEffect(waiting) {
        if (waiting) {
            overlayLeaving = false
            overlayShown = true
        } else if (overlayShown) {
            overlayLeaving = true
        }
    }
    // the fade only plays on Home: when another screen is open it is simply over
    LaunchedEffect(screen, overlayLeaving) {
        if (overlayLeaving && screen != Screen.Home) {
            overlayShown = false
            overlayLeaving = false
        }
    }
    // No link (NO LINK badge: no file, no permission or unreadable data): the day and clock are gone on every screen.
    // Live and PAUSED keep them; DEMO keeps them too.
    val noLink = settings.useLiveData && link !is sacompanion.pda.domain.LinkStatus.Live && link !is sacompanion.pda.domain.LinkStatus.Stale
    val hideClock = noLink || (screen == Screen.Home && overlayShown && !overlayLeaving)

    val context = LocalContext.current
    // One line in pda_log.txt: which folder the PDA reads
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { sacompanion.pda.data.BridgePaths.logReadFolder(settings.bridgeDir) }
    }

    // Settings changes are only drafted until APPLY is pressed: the changes wait in [pending] (each one is applied on
    // top of the real settings, so what the Setup screen saves in between is not overwritten) and the radar zoom
    // is tried out on [draftCamera]. Nothing touches the real settings until the player says Yes.
    val pending = remember { mutableStateListOf<(AppSettings) -> AppSettings>() }
    val draftCamera = remember { MapCameraState() }
    var confirming by remember { mutableStateOf(false) }
    val shownSettings = pending.fold(settings) { s, change -> change(s) }
    val dirty = screen == Screen.Settings &&
        (shownSettings != settings || kotlin.math.abs(draftCamera.zoom - viewModel.camera.zoom) > 0.001f)

    // The game HUD opacity is tried out live while Settings is open: the game follows the drafted value, and goes back to
    // the real one as soon as the draft is applied, discarded or Settings is left.
    val previewOpacity = if (screen == Screen.Settings) shownSettings.gameWidgetOpacity else settings.gameWidgetOpacity
    LaunchedEffect(previewOpacity, settings.bridgeDir) { viewModel.previewHud(previewOpacity) }

    fun discardDraft() {
        pending.clear()
        draftCamera.zoom = viewModel.camera.zoom
        confirming = false
    }

    BackHandler(enabled = screen != Screen.Home) {
        if (confirming) confirming = false else { discardDraft(); screen = Screen.Home }
    }

    // Pause screen: while the game is paused (its data file has stopped changing) the pause menu covers Home, top bar included.
    val paused = settings.useLiveData && link is sacompanion.pda.domain.LinkStatus.Stale
    val showPause = paused && screen == Screen.Home && !confirming
    val pauseScope = rememberCoroutineScope()
    val pauseActivity = remember(context) { context.findActivity() }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val homeScreen: @Composable () -> Unit = {
        HomeScreen(
            state = state,
            waypoint = waypoint,
            camera = viewModel.camera,
            rotateRadar = settings.radarRotates,
            onSetWaypoint = viewModel::setWaypoint,
            onClearWaypoint = viewModel::clearWaypoint,
            onSelectWeapon = viewModel::selectWeapon,
            onDetonate = { viewModel.cheat(sacompanion.pda.data.BridgeProtocol.DETONATE_COMMAND) },
            // changing the stars is a cheat: only with "Enable Cheats" on
            onSetWanted = if (settings.enableCheats) {
                { viewModel.cheat(sacompanion.pda.data.BridgeProtocol.WANTED_COMMAND_BASE + it) }
            } else null,
            onSetRadio = viewModel::setRadio,
            onOpenStats = { screen = Screen.Stats },
            onOpenMap = { screen = Screen.Map },
            cheatsEnabled = settings.enableCheats,
            onOpenCheats = { screen = Screen.Cheats },
        )
    }

    CompositionLocalProvider(LocalClassicTheme provides classic) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = PdaColors.Case,
        contentColor = PdaColors.TextMain,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // On a wider or taller screen than the concept the HUD keeps its proportions instead of stretching.
            val stageWidth = minOf(maxWidth, maxHeight * DESIGN_ASPECT)
            val barHeight = stageWidth / DESIGN_ASPECT * TOP_BAR_SHARE
            Column(Modifier.fillMaxSize()) {
                PdaTopBar(
                    state = state,
                    screen = screen,
                    badge = linkBadge(settings.useLiveData, link),
                    onBack = { screen = Screen.Home },
                    onSettings = { if (screen != Screen.Settings) { discardDraft(); screen = Screen.Settings } },
                    stageWidth = stageWidth,
                    showClock = !hideClock,
                    modifier = Modifier.height(barHeight),
                    applyPending = dirty,
                    onApply = { confirming = true },
                    setupFromSettings = false,
                )
                // Home paints its own sky; the other screens sit on the dark gradient.
                val screenBackground = if (screen == Screen.Home) {
                    Modifier
                } else {
                    Modifier.ditheredGradient(0f to PdaColors.PanelTop, 1f to PdaColors.Panel)
                }
                Box(Modifier.weight(1f).fillMaxWidth().then(screenBackground)) {
                    Crossfade(targetState = screen, label = "screen") { current ->
                        when (current) {
                            Screen.Home -> Box(Modifier.fillMaxSize()) {
                                homeScreen()
                                if (overlayShown) {
                                    WaitingOverlay(
                                        leaving = overlayLeaving,
                                        onGone = { overlayShown = false; overlayLeaving = false },
                                    )
                                }
                            }
                            Screen.Stats -> StatsScreen(state.stats)
                            Screen.Cheats -> Box(Modifier.fillMaxSize()) {
                                homeScreen()
                                CheatsScreen(onSubmit = viewModel::cheatText)
                            }
                            Screen.Setup -> Unit
                            Screen.Map -> if (LocalClassicTheme.current) {
                                // Classic has its own GPS (ui/classic/ClassicGps.kt)
                                ClassicGpsScreen(
                                    state = state,
                                    waypoint = waypoint,
                                    camera = viewModel.bigMapCamera,
                                    onSetWaypoint = viewModel::setWaypoint,
                                    onClearWaypoint = viewModel::clearWaypoint,
                                )
                            } else {
                                MapScreen(
                                    state = state,
                                    waypoint = waypoint,
                                    camera = viewModel.bigMapCamera,
                                    onSetWaypoint = viewModel::setWaypoint,
                                    onClearWaypoint = viewModel::clearWaypoint,
                                    rotateWithPlayer = false,
                                    controls = MapControls.Full,
                                )
                            }
                            Screen.Settings -> SettingsScreen(
                                settings = shownSettings,
                                onChange = { change -> pending.add(change) },
                                camera = draftCamera,
                                linkStatus = link,
                            )
                        }
                    }
                }
            }
            if (confirming) {
                ConfirmApply(
                    onYes = {
                        pending.toList().forEach { viewModel.updateSettings(it) }
                        viewModel.camera.zoom = draftCamera.zoom
                        pending.clear()
                        confirming = false
                        screen = Screen.Home
                    },
                    onNo = { discardDraft() },
                )
            }
            AnimatedVisibility(visible = showPause, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
                PauseScreen(
                    onMap = { screen = Screen.Map },
                    onStats = { screen = Screen.Stats },
                    onSettings = { discardDraft(); screen = Screen.Settings },
                    onQuit = { pauseActivity?.let { act -> sacompanion.pda.PdaHost.quitAll(act) } },
                    // Classic keeps its top bar (with the PDA tag) uncovered; San Andreas covers everything
                    modifier = if (classic) Modifier.padding(top = barHeight) else Modifier,
                )
            }
        }
    }
    }
}
