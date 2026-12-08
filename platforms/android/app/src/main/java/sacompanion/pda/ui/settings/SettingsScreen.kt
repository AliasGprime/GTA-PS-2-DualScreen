package sacompanion.pda.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.animation.Crossfade
import kotlin.math.roundToInt
import sacompanion.pda.data.HudSetting
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.AppSettings
import sacompanion.pda.domain.DEFAULT_BRIDGE_DIR
import sacompanion.pda.domain.LinkStatus
import sacompanion.pda.domain.ThemeKind
import sacompanion.pda.ui.LocalClassicTheme
import sacompanion.pda.ui.HudText
import sacompanion.pda.ui.LocalPdaFonts
import sacompanion.pda.ui.map.MapCameraState
import sacompanion.pda.ui.rememberAssetImageSampled
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState

private val GreenFill = Color(0xFF97CC97)
private val ClassicBlue = Color(0xFF6FA8FF)
private val TrackColor = Color(0xFFD2D2D2)

/**
 * The "SET" screen, in the look of the game's own options menus: a title, plain wide white rows with the chosen row
 * lit up, green sliders, and a picture panel on the left that changes every few seconds (tap it to change it yourself).
 * Everything is measured in "virtual pixels" of a 1080 px tall screen, so it keeps its look at any size.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    camera: MapCameraState,
    linkStatus: LinkStatus,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // "All files access" is granted on a system screen, so keep checking while we're visible.
    var fileAccess by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    val activity = context as? ComponentActivity
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) fileAccess = Environment.isExternalStorageManager()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    val classic = LocalClassicTheme.current
    val accent = if (classic) ClassicBlue else GreenFill

    fun openFileAccessSettings() {
        val appScreen = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        try {
            context.startActivity(appScreen)
        } catch (e: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    var selected by remember { mutableIntStateOf(0) }

    val map = rememberAssetImageSampled("sa_map.png", 1024)

    // Classic has its own look (settings/ClassicSettings.kt)
    if (classic) {
        ClassicSettings(
            settings = settings,
            onChange = onChange,
            camera = camera,
            linkStatus = linkStatus,
            fileAccess = fileAccess,
            onGrantFileAccess = { openFileAccessSettings() },
            modifier = modifier,
        )
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val u: Dp = maxHeight / 1080f          // one virtual pixel
        val virtualWidth: Float = maxWidth / u // the screen's width in virtual pixels

        // where the text column and the picture panel go (measured on the game's own screenshots)
        val columnLeft = 440f + maxOf(0f, (virtualWidth - 1240f) * 0.515f)
        val columnRight = minOf(virtualWidth - 25f, columnLeft + 842f)
        val artRight = columnLeft - 45f

        // background: near black, with the map very faintly behind, like the game
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0E0B0E), Color(0xFF050505)))),
        )
        if (map != null) {
            Image(
                bitmap = map,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.09f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 3f
                        scaleY = 3f
                        transformOrigin = TransformOrigin(0.78f, 0.72f)
                    },
            )
        }

        ArtPanel(
            Modifier
                .offset(x = u * (artRight - 445f), y = u * 38f)
                .size(u * 445f, u * 1000f),
            fadeLeft = artRight - 445f > 4f,
        )

        val fonts = LocalPdaFonts.current
        val rowText = TextStyle(
            fontFamily = fonts.menu,
            fontWeight = fonts.menuWeight,
            fontSize = with(LocalDensity.current) { (u * 29f).toSp() },
            letterSpacing = 0.1.em,
            color = Color.White,
        )
        val rowHeight = u * 90f

        Column(
            Modifier
                .offset(x = u * columnLeft)
                .width(u * (columnRight - columnLeft))
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = u * 62f, bottom = u * 40f),
        ) {
            Box(Modifier.padding(start = u * 10f)) {
                HudText("Settings", (u.value * 62f).sp, outline = u * 3f, gothic = true, capHeight = u * 56f)
            }
            Spacer(Modifier.height(u * 26f))

            MenuRow("RADAR ROTATES", rowText, rowHeight, u, selected == 0, onClick = {
                selected = 0
                onChange { it.copy(radarRotates = !it.radarRotates) }
            }, value = if (settings.radarRotates) "ON" else "OFF")

            MenuRow("KEEP SCREEN ON", rowText, rowHeight, u, selected == 1, onClick = {
                selected = 1
                onChange { it.copy(keepScreenOn = !it.keepScreenOn) }
            }, value = if (settings.keepScreenOn) "ON" else "OFF")

            // The PS2 game can only show or hide its HUD (no fading): an On / Off switch
            MenuRow("GAME HUD", rowText, rowHeight, u, selected == 11, onClick = {
                selected = 11
                onChange { it.copy(gameWidgetOpacity = if (it.gameWidgetOpacity >= HudSetting.SHOW_FROM_PERCENT) 0 else 100) }
            }, value = if (settings.gameWidgetOpacity >= HudSetting.SHOW_FROM_PERCENT) "ON" else "OFF")

            MenuRow("ENABLE CHEATS", rowText, rowHeight, u, selected == 8, onClick = {
                selected = 8
                onChange { it.copy(enableCheats = !it.enableCheats) }
            }, value = if (settings.enableCheats) "ON" else "OFF")

            MenuRow("RADAR ZOOM", rowText, rowHeight, u, selected == 2, onClick = { selected = 2 }) {
                GameSlider(
                    fraction = (camera.zoom - MapCameraState.MIN_ZOOM) / (MapCameraState.MAX_ZOOM - MapCameraState.MIN_ZOOM),
                    label = zoomLabel(camera.zoom),
                    u = u,
                    accent = accent,
                    onFraction = { f ->
                        selected = 2
                        camera.zoom = MapCameraState.MIN_ZOOM + f * (MapCameraState.MAX_ZOOM - MapCameraState.MIN_ZOOM)
                    },
                )
            }

            MenuRow("LINK STATUS", rowText, rowHeight, u, selected == 3, onClick = { selected = 3 },
                value = linkValue(settings.useLiveData, linkStatus))

            MenuRow("FILE ACCESS", rowText, rowHeight, u, selected == 4, onClick = {
                selected = 4
                if (!fileAccess) openFileAccessSettings()
            }, value = if (fileAccess) "GRANTED" else "GRANT")

            MenuRow("THEME", rowText, rowHeight, u, selected == 9, onClick = {
                selected = 9
                onChange {
                    it.copy(theme = if (it.theme == ThemeKind.Classic) ThemeKind.SanAndreas else ThemeKind.Classic)
                }
            }, value = if (settings.theme == ThemeKind.Classic) "CLASSIC" else "SAN ANDREAS")

            Spacer(Modifier.height(u * 40f))
            MenuRow("RESTORE DEFAULTS", rowText, rowHeight, u, selected == 7, onClick = {
                selected = 7
                onChange { it.copy(radarRotates = true, keepScreenOn = true, enableCheats = false, autoLaunch = false, gameWidgetOpacity = 0, theme = ThemeKind.SanAndreas) }
                camera.zoom = MapCameraState.DEFAULT_ZOOM
            })
        }
    }
}

private fun linkValue(useLive: Boolean, status: LinkStatus): String = when {
    !useLive -> "DEMO"
    status is LinkStatus.Live -> "LIVE  ${status.updatesPerSecond}/S"
    status is LinkStatus.Stale -> "PAUSED"
    status is LinkStatus.NoPermission -> "NEEDS FILE ACCESS"
    status is LinkStatus.NoFile -> "WAITING FOR GAME"
    status is LinkStatus.Bad -> "BAD DATA"
    else -> "STARTING"
}

/** One row of the menu: the name on the left; a value (or any content, such as a slider) on the right. */
@Composable
private fun MenuRow(
    label: String,
    textStyle: TextStyle,
    height: Dp,
    u: Dp,
    selected: Boolean,
    onClick: () -> Unit,
    value: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(if (selected) Color.White.copy(alpha = 0.26f) else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Text(label, style = textStyle, maxLines = 1, modifier = Modifier.align(Alignment.CenterStart).padding(start = u * 10f))
        Box(Modifier.align(Alignment.CenterEnd).padding(end = u * 10f)) {
            if (value != null) Text(value, style = textStyle, maxLines = 1)
            content?.invoke()
        }
    }
}

private fun zoomLabel(zoom: Float): String {
    val whole = Math.round(zoom)
    return if (kotlin.math.abs(zoom - whole) < 0.05f) "${whole}x" else "%.1fx".format(zoom)
}

/**
 * The game's slider (as in its own Analog Sensitivity row): a dark pill with a light edge, the fill growing from the
 * left up to the white knob, and the value written inside the pill. The value sits on the right in white; once the
 * knob gets close to it (about three quarters of the way) it hops to the left, inside the fill, in dark letters.
 * Tap or drag to set it.
 */
@Composable
private fun GameSlider(fraction: Float, label: String, u: Dp, accent: Color, onFraction: (Float) -> Unit) {
    val f = fraction.coerceIn(0f, 1f)
    // the gesture blocks below live across recompositions: they must call the newest callback, not the first one
    val latestOnFraction by rememberUpdatedState(onFraction)
    val track = u * 34f
    val knob = u * 42f
    val fonts = LocalPdaFonts.current
    val labelOnLeft = f > 0.72f
    BoxWithConstraints(
        Modifier
            .width(u * 302f)
            .height(knob)
            .pointerInput(knob) {
                // the knob's centre follows the finger, so the two ends of the travel are 0% and 100%
                val half = knob.toPx() / 2f
                fun at(x: Float) = ((x - half) / (size.width - 2f * half)).coerceIn(0f, 1f)
                detectTapGestures { p -> latestOnFraction(at(p.x)) }
            }
            .pointerInput(knob) {
                val half = knob.toPx() / 2f
                fun at(x: Float) = ((x - half) / (size.width - 2f * half)).coerceIn(0f, 1f)
                detectHorizontalDragGestures { change, _ -> latestOnFraction(at(change.position.x)) }
            },
    ) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(track)
                .clip(CircleShape)
                .background(Color(0xFF090909))
                .border(u * 1.5f, Color(0xFFC4C4C4), CircleShape),
        )
        // the fill reaches the middle of the knob
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .width((maxWidth - knob) * f + knob / 2f)
                .height(track)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            label,
            color = if (labelOnLeft) Color(0xFF16301A) else Color.White,
            fontFamily = fonts.menu,
            fontWeight = fonts.menuWeight,
            fontSize = with(LocalDensity.current) { (u * 20f).toSp() },
            maxLines = 1,
            modifier = Modifier
                .align(if (labelOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(start = u * 16f, end = u * 14f),
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth - knob) * f)
                .size(knob)
                .clip(CircleShape)
                .background(Color.White)
                .border(u * 3f, Color.Black, CircleShape),
        )
    }
}

/*
 * Picture panel timing, measured from the reference video: the three panels fade to the next
 * picture one after another, left, then middle, then right. Each fade is linear and takes
 * 0.75 s, and each starts 1 s after the one before. The black dividers never move.
 */
private const val ART_FADE_MS = 750f
private const val ART_STEP_MS = 1000f
private const val ART_TOTAL_MS = ART_STEP_MS * 2f + ART_FADE_MS
private const val ART_HOLD_MS = 6000L

/*
 * The two black dividers between the three panels, in picture pixels (pictures are 1010 px tall),
 * measured as the distance from the picture's RIGHT edge at the top (y = 0) and at the bottom
 * (y = 1010). Right-edge based because the panel aligns pictures to the right.
 * If new artwork has its dividers somewhere else, change these four numbers.
 */
private const val ART_PIC_H = 1010f
private const val ART_GAP1_TOP = 199.9f
private const val ART_GAP1_BOT = 199.9f
private const val ART_GAP2_TOP = 129.8f
private const val ART_GAP2_BOT = 129.8f

/** The picture panel: the pictures in assets/settings_art (1.webp, 2.webp ... transparent; .png and .jpg also work) take turns, panel by panel; tap to skip to the next. */
@Composable
private fun ArtPanel(modifier: Modifier, fadeLeft: Boolean) {
    val context = LocalContext.current
    // decode the pictures off the UI thread so opening Settings doesn't hitch
    val pictures by produceState(initialValue = emptyList<ImageBitmap>(), context) {
        value = withContext(Dispatchers.IO) { loadArt(context) }
    }
    if (pictures.isEmpty()) return
    var from by remember { mutableIntStateOf(0) }
    var to by remember { mutableIntStateOf(0) }
    // fade clock in milliseconds; a plain state so it is reset in the same step that picks the next picture
    var clockMs by remember { mutableFloatStateOf(ART_TOTAL_MS) }
    val advance = {
        clockMs = 0f
        to = (to + 1) % pictures.size
    }
    LaunchedEffect(to) {
        if (to != from) {
            // real-time clock (unaffected by the system animation-speed setting)
            val start = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val elapsed = (now - start) / 1_000_000f
                if (elapsed >= ART_TOTAL_MS) break
                clockMs = elapsed
            }
            clockMs = ART_TOTAL_MS
            from = to
        }
        if (pictures.size > 1) {
            delay(ART_HOLD_MS)
            advance()
        }
    }
    Canvas(
        modifier = modifier
            .clipToBounds()
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { if (to == from && pictures.size > 1) advance() },
    ) {
        val w = size.width
        val h = size.height
        val sc = h / ART_PIC_H
        // x of a divider at picture row y (panel pixels), measured from the right edge
        fun gapX(top: Float, bot: Float, y: Float): Float = w - sc * (top + (bot - top) * (y / h))
        fun drawArt(img: ImageBitmap, alpha: Float) {
            val k = h / img.height
            val dw = (img.width * k).roundToInt()
            drawImage(
                image = img,
                dstOffset = IntOffset(w.roundToInt() - dw, 0),
                dstSize = IntSize(dw, h.roundToInt()),
                alpha = alpha,
            )
        }
        drawArt(pictures[from], 1f)
        if (to != from) {
            val t = clockMs
            val pLeft = (t / ART_FADE_MS).coerceIn(0f, 1f)
            val pMid = ((t - ART_STEP_MS) / ART_FADE_MS).coerceIn(0f, 1f)
            val pRight = ((t - ART_STEP_MS * 2f) / ART_FADE_MS).coerceIn(0f, 1f)
            val g1t = gapX(ART_GAP1_TOP, ART_GAP1_BOT, 0f)
            val g1b = gapX(ART_GAP1_TOP, ART_GAP1_BOT, h)
            val g2t = gapX(ART_GAP2_TOP, ART_GAP2_BOT, 0f)
            val g2b = gapX(ART_GAP2_TOP, ART_GAP2_BOT, h)
            // each panel is cut out along the middle of the dividers beside it
            if (pLeft > 0f) {
                val left = Path().apply {
                    moveTo(0f, 0f); lineTo(g1t, 0f); lineTo(g1b, h); lineTo(0f, h); close()
                }
                clipPath(left) { drawArt(pictures[to], pLeft) }
            }
            if (pMid > 0f) {
                val mid = Path().apply {
                    moveTo(g1t, 0f); lineTo(g2t, 0f); lineTo(g2b, h); lineTo(g1b, h); close()
                }
                clipPath(mid) { drawArt(pictures[to], pMid) }
            }
            if (pRight > 0f) {
                val right = Path().apply {
                    moveTo(g2t, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(g2b, h); close()
                }
                clipPath(right) { drawArt(pictures[to], pRight) }
            }
        }
    }
}

private fun loadArt(context: android.content.Context): List<ImageBitmap> {
    val list = ArrayList<ImageBitmap>()
    for (n in 1..12) {
        var bitmap: android.graphics.Bitmap? = null
        for (ext in arrayOf("webp", "png", "jpg")) {
            try {
                bitmap = context.assets.open("settings_art/$n.$ext").use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) {
                bitmap = null
            }
            if (bitmap != null) break
        }
        if (bitmap == null) break
        list.add(bitmap.asImageBitmap())
    }
    return list
}
