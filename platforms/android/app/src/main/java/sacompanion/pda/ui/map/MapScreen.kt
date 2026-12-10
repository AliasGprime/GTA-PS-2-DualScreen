package sacompanion.pda.ui.map

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import sacompanion.pda.domain.zoneNameAt
import sacompanion.pda.ui.AREA_ASPECT
import sacompanion.pda.ui.HudText
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import sacompanion.pda.AppGraph
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.MapBlip
import sacompanion.pda.domain.Mover
import sacompanion.pda.domain.Waypoint
import sacompanion.pda.ui.PdaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val WaypointColor = Color(0xFFFFB74D)

// The colour of the sea at the edge of the map picture, so outside the map blends in with it.
private val MapOceanColor = Color(0xFF738AAF)

// How quickly the shown position / heading catches up with the game's (seconds; smaller = snappier).
private const val POSITION_TAU = 0.05f
private const val HEADING_TAU = 0.07f

/**
 * The position and heading the radar actually draws. The game sends new values about 20 times a second;
 * this eases towards them on every screen frame so the radar glides instead of stepping.
 */
private class SmoothedPose(startX: Float, startY: Float, startHeading: Float) {
    var x by mutableFloatStateOf(startX)
    var y by mutableFloatStateOf(startY)
    var heading by mutableFloatStateOf(startHeading)

    /** Moves a little towards the target. [dt] is the time since the last frame, in seconds. */
    fun step(targetX: Float, targetY: Float, targetHeading: Float, dt: Float) {
        val dx = targetX - x
        val dy = targetY - y
        if (dx * dx + dy * dy > 200f * 200f) {
            // Teleport, respawn or first value: jump, don't glide across the map.
            x = targetX
            y = targetY
        } else {
            val a = 1f - exp(-dt / POSITION_TAU)
            x += dx * a
            y += dy * a
        }
        // Turn the short way round (e.g. 359 -> 1 is +2 degrees, not -358).
        val diff = ((targetHeading - heading) % 360f + 540f) % 360f - 180f
        val h = 1f - exp(-dt / HEADING_TAU)
        heading = ((heading + diff * h) % 360f + 360f) % 360f
    }
}

/** Which on-screen buttons the map shows. */
enum class MapControls {
    None,    // gestures only
    Compact, // small chips, only when needed (home radar)
    Full,    // big labelled buttons (full-screen map)
    Gps,     // the big map as a plain rectangle, no overlays (the Classic GPS screen draws its own buttons)
}

/**
 * Circular map: drag to pan, pinch to zoom, tap to put a waypoint down, tap again to remove it.
 * With [rotateWithPlayer] the map turns so the player's heading points up (like the in-game radar).
 * The camera state is owned by the caller (the ViewModel) so it survives tab switches.
 */
@Composable
fun MapScreen(
    state: GameState,
    waypoint: Waypoint?,
    camera: MapCameraState,
    onSetWaypoint: (Float, Float) -> Unit,
    onClearWaypoint: () -> Unit,
    modifier: Modifier = Modifier,
    rotateWithPlayer: Boolean = false,
    controls: MapControls = MapControls.Full,
    background: MapBackground = AppGraph.mapBackground,
) {
    val textMeasurer = rememberTextMeasurer()
    val blipLabels = remember { mutableMapOf<String, TextLayoutResult>() }
    val context = LocalContext.current
    // the game's own map icons (assets/blips/<icon number>.webp); an icon with no picture falls back to a badge.
    // Loaded again when the launcher's game changes: each game numbers its icons its own way.
    val game = com.armsx2.ui.sa.SaLauncher.game.value
    val blipIcons = remember(game) { loadBlipIcons(context) }
    // the waypoint's picture: San Andreas' own; in the other games number 41 is another icon (LCS: the bomb shop),
    // so they get the ring
    val waypointIcon = if (sacompanion.pda.PdaGame.fromDisc) null else blipIcons[MapBlip.SPRITE_WAYPOINT]
    // Full = the big map: it fills the whole screen (a rectangle) instead of the round radar
    val fullScreen = controls == MapControls.Full || controls == MapControls.Gps
    val insetPx = if (fullScreen) 0f else with(LocalDensity.current) { 16.dp.toPx() } // room for the ring + N marker
    val latestState by rememberUpdatedState(state)
    val latestRotate by rememberUpdatedState(rotateWithPlayer)
    val latestOnSetWaypoint by rememberUpdatedState(onSetWaypoint)
    val latestOnClearWaypoint by rememberUpdatedState(onClearWaypoint)
    val latestWaypoint by rememberUpdatedState(waypoint)
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val pose = remember { SmoothedPose(state.playerX, state.playerY, state.headingDegrees) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
            last = now
            val s = latestState
            pose.step(s.playerX, s.playerY, s.headingDegrees, dt)
        }
    }
    val scope = rememberCoroutineScope()
    var recenterJob by remember { mutableStateOf<Job?>(null) }

    // gang turf: one small picture (one pixel per grid cell), rebuilt only when the game writes a new grid
    // (both themes: Classic shows the gang colours over its black and white map)
    val classic = sacompanion.pda.ui.LocalClassicTheme.current
    val gangImage = remember(state.gangGrid) { state.gangGrid?.let { buildGangImage(it) } }
    // gang war: the attacked zone pulses slowly red, like the game's own map (about 1.6 s per pulse)
    val warTransition = rememberInfiniteTransition(label = "gangwar")
    val warPulse by warTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.60f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "gangwarPulse",
    )
    // Classic theme uses its own black and white map (the sea stays blue); a custom map file is shown as it is
    val shownBackground = if (classic && background is MapBackground.Asset && background.name == "sa_map.png") MapBackground.Asset("sa_map_bw.png") else background
    val image by produceState<ImageBitmap?>(initialValue = null, shownBackground) {
        value = when (shownBackground) {
            is MapBackground.FileImage -> withContext(Dispatchers.IO) { decodeMapImage(shownBackground.path) }
            is MapBackground.Asset -> withContext(Dispatchers.IO) { decodeMapAsset(context, shownBackground.name) }
            MapBackground.Placeholder -> null
        }
    }

    fun playerWorld() = Offset(pose.x, pose.y)
    fun viewport(size: Size) =
        buildViewport(size, insetPx, camera, playerWorld(), pose.heading, latestRotate)

    fun stopRecenter() {
        recenterJob?.cancel()
        recenterJob = null
    }

    /** Smoothly slides the camera onto the player; optionally switches follow mode on at the end. */
    fun glideToPlayer(thenFollow: Boolean) {
        stopRecenter()
        val start = viewport(canvasSize.toSize()).cameraWorld
        camera.center = start
        camera.follow = false
        recenterJob = scope.launch {
            Animatable(0f).animateTo(1f, tween(300)) {
                camera.center = lerp(start, playerWorld(), value)
            }
            if (thenFollow) camera.follow = true
        }
    }

    // Anything that asks for "back to my position" (Home button, Classic GPS buttons) lands here, so every recentering glides.
    LaunchedEffect(camera.recenterRequest) {
        if (camera.recenterRequest != camera.recenterHandled) {
            snapshotFlow { canvasSize }.first { it.width > 0 && it.height > 0 }
            camera.recenterHandled = camera.recenterRequest
            glideToPlayer(thenFollow = true)
        }
    }

    // the name of the area under the crosshair (the middle of the screen)
    val zoneName by remember {
        derivedStateOf {
            val c = if (camera.follow) Offset(pose.x, pose.y) else camera.center
            zoneNameAt(c.x, c.y)
        }
    }
    // the icons on the part of the map being looked at (big map only)
    val legend by remember {
        derivedStateOf {
            val area = canvasSize.toSize()
            if (!fullScreen || area.width <= 0f) {
                emptyList<Int>()
            } else {
                val vp = viewport(area)
                val seen = HashSet<Int>()
                for (b in latestState.blips) {
                    if (b.sprite !in LegendNames) continue
                    val p = vp.worldToScreen(b.x, b.y)
                    if (p.x in 0f..area.width && p.y in 0f..area.height) seen.add(b.sprite)
                }
                seen.add(LEGEND_PLAYER)
                LegendOrder.filter { it in seen }.take(LEGEND_MAX)
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectMapGestures(
                        isInside = { p ->
                            val vp = viewport(canvasSize.toSize())
                            fullScreen || (p - vp.viewCenterPx).getDistance() <= vp.radiusPx
                        },
                        onTransform = { pivot, pan, zoom ->
                            stopRecenter()
                            if (camera.follow) {
                                camera.center = playerWorld()
                                camera.follow = false
                            }
                            camera.applyTransform(viewport(canvasSize.toSize()), pivot, pan, zoom)
                        },
                        onTap = { p ->
                            // A tap toggles the waypoint, the moment the finger lifts: no waypoint yet = put one down,
                            // a waypoint already there = take it away.
                            if (latestWaypoint != null) {
                                latestOnClearWaypoint()
                            } else {
                                val vp = viewport(canvasSize.toSize())
                                // on the big map the waypoint goes where the crosshair is, wherever the tap landed
                                val w = vp.screenToWorld(if (fullScreen) vp.viewCenterPx else p)
                                if (w.x in WORLD_MIN..WORLD_MAX && w.y in WORLD_MIN..WORLD_MAX) {
                                    latestOnSetWaypoint(w.x, w.y)
                                }
                            }
                        },
                    )
                },
        ) {
            val vp = viewport(size)
            val shape = Path().apply {
                if (fullScreen) addRect(Rect(Offset.Zero, size)) else addOval(Rect(center = vp.viewCenterPx, radius = vp.radiusPx))
            }
            // how far from the middle things are still worth drawing (the whole screen when it is a rectangle)
            val reach = if (fullScreen) kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat() / 2f else vp.radiusPx

            clipPath(shape) {
                if (fullScreen) drawRect(MapOceanColor) else drawCircle(MapOceanColor, radius = vp.radiusPx, center = vp.viewCenterPx)

                // The map picture turns as a whole around the middle of the circle.
                rotate(vp.rotationDeg, pivot = vp.viewCenterPx) {
                    translate(vp.origin.x, vp.origin.y) {
                        val img = image
                        if (img != null) {
                            val side = vp.mapSizePx.roundToInt()
                            drawImage(img, dstSize = IntSize(side, side))
                        } else {
                            drawPlaceholderMap(vp.mapSizePx, textMeasurer)
                        }
                        // gang turf, tinted over the map (smooth edges)
                        val gangs = gangImage
                        if (gangs != null) {
                            drawImage(
                                gangs,
                                dstSize = IntSize(vp.mapSizePx.roundToInt(), vp.mapSizePx.roundToInt()),
                                filterQuality = FilterQuality.None,
                            )
                        }
                        // gang war: pulsing red over the zone being fought over
                        val war = state.gangWar
                        if (war != null && war.flashing && war.hasZone) {
                            val a = worldToMap(war.x1, war.y2, vp.mapSizePx) // top-left (north-west)
                            val b = worldToMap(war.x2, war.y1, vp.mapSizePx) // bottom-right (south-east)
                            drawRect(
                                color = androidx.compose.ui.graphics.Color(0xFFE02020).copy(alpha = warPulse),
                                topLeft = a,
                                size = Size(b.x - a.x, b.y - a.y),
                            )
                        }
                    }
                }

                // The game's own map markers (mission icons, races, properties, its waypoint, mission objectives).
                // Icons shrink as you zoom out so they do not pile up; important ones that are off the circle are drawn on the rim below.
                // (the big map starts at half the radar's zoom, so it counts double to keep the same icon size)
                val iconScale = blipScale(if (fullScreen) vp.zoom * 2f else vp.zoom)
                for (blip in state.blips) {
                    val p = vp.worldToScreen(blip.x, blip.y)
                    val d = (p - vp.viewCenterPx).getDistance()
                    if (d > reach + 20.dp.toPx()) continue
                    if (!fullScreen && d > vp.radiusPx && isImportantBlip(blip)) continue
                    if (blip.isWaypoint) {
                        drawWaypointMarker(p, WaypointColor, waypointIcon, 32.dp.toPx() * maxOf(iconScale, 0.65f))
                        continue
                    }
                    val icon = blipIcons[blip.sprite]
                    if (icon != null) {
                        drawIcon(icon, p, 28.dp.toPx() * iconScale)
                    } else {
                        drawBlip(p, blipLook(blip), textMeasurer, blipLabels)
                    }
                }

                // Moving markers (enemies, gang members, targets): red = hostile, blue = ally, fades in when it appears,
                // triangle up / down = above / below the player.
                for (m in state.movers) {
                    val p = vp.worldToScreen(m.x, m.y)
                    if ((p - vp.viewCenterPx).getDistance() > reach + 20.dp.toPx()) continue
                    val alpha = m.fadeIn
                    drawMover(p, m, state.playerZ, alpha)
                }

                // Markers use worldToScreen (which includes the rotation) so they stay upright.
                waypoint?.let {
                    drawWaypointMarker(vp.worldToScreen(it.x, it.y), WaypointColor, waypointIcon, 32.dp.toPx() * maxOf(iconScale, 0.65f))
                }

                val player = vp.worldToScreen(pose.x, pose.y)
                val playerIcon = blipIcons[LEGEND_PLAYER]
                if (fullScreen && playerIcon != null) {
                    // the big map shows the game's own player arrow
                    rotate(pose.heading + vp.rotationDeg, pivot = player) { drawIcon(playerIcon, player, 40.dp.toPx()) }
                } else {
                    drawCircle(PdaColors.Player.copy(alpha = 0.22f), radius = 22.dp.toPx(), center = player)
                    drawArrow(player, pose.heading + vp.rotationDeg, 14.dp.toPx(), PdaColors.Player)
                }
            }

            if (fullScreen) {
                // crosshair in the middle of the screen: the area name is for this spot
                val c = vp.viewCenterPx
                val arm = 9.dp.toPx()
                drawLine(Color.Black, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = 3.5.dp.toPx())
                drawLine(Color.Black, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), strokeWidth = 3.5.dp.toPx())
                drawLine(Color.White, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = 1.5.dp.toPx())
                drawLine(Color.White, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), strokeWidth = 1.5.dp.toPx())
            } else {
            drawStatusRing(vp.viewCenterPx, vp.radiusPx, state.health, state.maxHealth, state.armor)
            drawNorthMarker(vp, textMeasurer)

            // Important markers (waypoint, mission contacts and objectives) that are off the circle sit on the rim,
            // like the real radar, at a fixed size so they stay easy to see.
            val rimInset = 11.dp.toPx()
            val rimSize = 22.dp.toPx()
            for (blip in state.blips) {
                if (!isImportantBlip(blip)) continue
                val offset = vp.worldToScreen(blip.x, blip.y) - vp.viewCenterPx
                val dist = offset.getDistance()
                if (dist <= vp.radiusPx || dist == 0f) continue
                val rim = vp.viewCenterPx + offset / dist * (vp.radiusPx - rimInset)
                val rimIcon = blipIcons[blip.sprite]
                if (rimIcon != null) drawIcon(rimIcon, rim, rimSize) else drawBlip(rim, blipLook(blip), textMeasurer, blipLabels)
            }
            // The waypoint set from the app, when the game has not reported its own copy yet.
            waypoint?.let { wp ->
                if (state.blips.none { it.isWaypoint }) {
                    val offset = vp.worldToScreen(wp.x, wp.y) - vp.viewCenterPx
                    val dist = offset.getDistance()
                    if (dist > vp.radiusPx && dist > 0f) {
                        val rim = vp.viewCenterPx + offset / dist * (vp.radiusPx - rimInset)
                        val wpIcon = waypointIcon
                        if (wpIcon != null) drawIcon(wpIcon, rim, rimSize) else drawArrow(rim, Math.toDegrees(atan2(offset.x, -offset.y).toDouble()).toFloat(), 9.dp.toPx(), WaypointColor)
                    }
                }
            }
            }
        }

        when (controls) {
            // Compact (Home radar): its "my position" button now lives on the Home screen, behind the radar
            MapControls.None, MapControls.Gps, MapControls.Compact -> Unit

            MapControls.Full -> BoxWithConstraints(Modifier.fillMaxSize()) {
                // sizes follow the stage (the biggest concept-shaped area that fits), so the HUD keeps its look on any screen
                val unit = minOf(maxWidth, maxHeight * AREA_ASPECT)
                val margin = unit * 0.02f
                // a soft black fade along the bottom so the legend and area name are easy to read over any map colour
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(unit * (0.036f * minOf(legend.size, LEGEND_COLUMN).coerceAtLeast(2) + 0.07f))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))),
                )
                MapLegend(
                    entries = legend,
                    icons = blipIcons,
                    unit = unit,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = margin, bottom = margin),
                )
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(end = margin, bottom = margin),
                    verticalArrangement = Arrangement.spacedBy(unit * 0.01f),
                    horizontalAlignment = Alignment.End,
                ) {
                    if (!camera.follow) {
                        // plain blackletter text with a black outline, no border or background; same touch area as the old button
                        Box(
                            Modifier
                                .size(width = 150.dp, height = 48.dp)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { glideToPlayer(thenFollow = true) },
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            HudText("Recenter", 28.sp, outline = 2.dp, gothic = true, maxWidth = 150.dp)
                        }
                    }
                    if (zoneName.isNotEmpty()) {
                        HudText(zoneName, (unit.value * 0.04f).sp, outline = unit * 0.003f, capHeight = unit * 0.024f, maxWidth = unit * 0.5f)
                    }
                }
            }
        }
    }
}

private fun buildViewport(
    size: Size,
    insetPx: Float,
    camera: MapCameraState,
    player: Offset,
    headingDegrees: Float,
    rotates: Boolean,
): MapViewport {
    val diameter = (min(size.width, size.height) - 2 * insetPx).coerceAtLeast(1f)
    return MapViewport(
        viewCenterPx = Offset(size.width / 2f, size.height / 2f),
        diameterPx = diameter,
        zoom = camera.zoom,
        cameraWorld = if (camera.follow) player else camera.center,
        rotationDeg = camera.rotationFor(headingDegrees, rotates),
    )
}

/** Same as [decodeMapImage] but for a picture bundled in the app's assets. Returns null if it is missing. */
/** One pixel per grid cell, tinted with the owning gang's colour at about 45% opacity; empty cells are clear. */
private fun buildGangImage(grid: sacompanion.pda.domain.GangGrid): ImageBitmap {
    val bmp = android.graphics.Bitmap.createBitmap(grid.cols, grid.rows, android.graphics.Bitmap.Config.ARGB_8888)
    for (r in 0 until grid.rows) {
        for (c in 0 until grid.cols) {
            val g = grid.cells[r * grid.cols + c].toInt()
            val argb = if (g in 0..2) { // only Ballas, Grove and Vagos are drawn, like the game's own map
                (sacompanion.pda.domain.GangTerritory.COLORS[g] and 0x00FFFFFF) or (0x73 shl 24)
            } else {
                0
            }
            bmp.setPixel(c, r, argb)
        }
    }
    return bmp.asImageBitmap()
}

/** The last decoded map picture. A soft reference: Android may drop it if memory runs low, and it is then decoded again. */
private object MapAssetCache {
    @Volatile private var entry: java.lang.ref.SoftReference<Pair<String, ImageBitmap>>? = null
    fun get(name: String): ImageBitmap? = entry?.get()?.takeIf { it.first == name }?.second
    fun put(name: String, image: ImageBitmap) { entry = java.lang.ref.SoftReference(name to image) }
}

private fun decodeMapAsset(context: Context, name: String): ImageBitmap? {
    MapAssetCache.get(name)?.let { return it }
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(name).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 4096) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.assets.open(name).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            ?.also { MapAssetCache.put(name, it) }
    } catch (e: Exception) {
        null
    }
}

/** Decodes the map picture, halving its size until it fits in 4096 px (big bitmaps crash the GPU). */
private fun decodeMapImage(path: String): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 4096) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}

@Composable
private fun MapButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .widthIn(min = 120.dp)
            .heightIn(min = 56.dp) // finger / stylus friendly
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) PdaColors.Red.copy(alpha = 0.35f) else PdaColors.PanelRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = PdaColors.TextMain,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun MapChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PdaColors.PanelRaised.copy(alpha = 0.92f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = PdaColors.TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Arrow pointing along [headingDegrees] (0 = up, clockwise), [r] px long from centre to tip. */
private fun DrawScope.drawArrow(center: Offset, headingDegrees: Float, r: Float, color: Color) {
    rotate(degrees = headingDegrees, pivot = center) {
        val arrow = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r * 0.7f, center.y + r * 0.8f)
            lineTo(center.x, center.y + r * 0.4f)
            lineTo(center.x - r * 0.7f, center.y + r * 0.8f)
            close()
        }
        drawPath(arrow, color)
        drawPath(arrow, Color.Black, style = Stroke(width = 2.dp.toPx()))
    }
}

/** Small "N" badge sitting on the ring at the screen position of true north. */
private fun DrawScope.drawNorthMarker(vp: MapViewport, textMeasurer: TextMeasurer) {
    val a = Math.toRadians(vp.rotationDeg.toDouble())
    val towardsNorth = Offset(sin(a).toFloat(), -cos(a).toFloat())
    val pos = vp.viewCenterPx + towardsNorth * (vp.radiusPx + 3.dp.toPx())
    drawCircle(Color(0xFF111111), radius = 8.dp.toPx(), center = pos)
    drawCircle(PdaColors.TextMain, radius = 8.dp.toPx(), center = pos, style = Stroke(width = 1.5.dp.toPx()))
    val label = textMeasurer.measure(
        "N",
        TextStyle(color = PdaColors.TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
    drawText(label, topLeft = pos - Offset(label.size.width / 2f, label.size.height / 2f))
}

/**
 * The ring around the map is a status gauge: left half = health (green),
 * right half = armor (blue). Both fill upward from the bottom; the unfilled part,
 * or the whole armor half when armor is 0, is gray.
 * Compose angles: 0 = 3 o'clock, positive = clockwise, so 90 = bottom and 270 = top.
 */
private fun DrawScope.drawStatusRing(center: Offset, mapRadius: Float, health: Int, maxHealth: Int, armor: Int) {
    val stroke = 9.dp.toPx()
    val r = mapRadius + stroke / 2f // sits just outside the map
    val topLeft = Offset(center.x - r, center.y - r)
    val arcSize = Size(2 * r, 2 * r)
    val gap = 0f // no gap: the two halves meet at the top and bottom
    val span = 180f - 2 * gap
    // GTA - PS 2 DualScreen: the health half is the health bar itself, out of CJ's max health right now (100 at the start,
    // more as the max-health stat goes up), so full health always fills it.
    val h = (health / maxHealth.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val a = (armor / 100f).coerceIn(0f, 1f)
    val style = Stroke(width = stroke)

    // black outline around the whole ring
    drawCircle(Color.Black, radius = r, center = center, style = Stroke(width = stroke + 5.dp.toPx()))

    // Left half: health, bottom -> top going clockwise.
    drawArc(PdaColors.GaugeEmpty, startAngle = 90f + gap, sweepAngle = span, useCenter = false, topLeft = topLeft, size = arcSize, style = style) // empty
    drawArc(PdaColors.Health, startAngle = 90f + gap, sweepAngle = span * h, useCenter = false, topLeft = topLeft, size = arcSize, style = style)

    // Right half: armor, bottom -> top going counter-clockwise.
    drawArc(PdaColors.GaugeEmpty, startAngle = 90f - gap, sweepAngle = -span, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
    drawArc(PdaColors.Armor, startAngle = 90f - gap, sweepAngle = -span * a, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
}

private const val HEIGHT_TRIGGER = 4f // world units above / below the player before a triangle is shown

private fun moverColor(m: Mover): Color = when {
    m.isHostile -> Color(0xFFE53935)
    m.isAlly -> Color(0xFF42A5F5)
    m.gameColorArgb != null -> Color(m.gameColorArgb!!) // an exact colour from the game, e.g. the purple of Ballas in a gang war
    m.color == 1 -> Color(0xFF66BB6A)
    m.color == 2 -> Color(0xFF42A5F5)
    m.color == 3 -> Color(0xFFFFFFFF)
    m.color == 4 -> Color(0xFFFFD54F)
    m.color == 5 -> Color(0xFFAB47BC)
    m.color == 6 -> Color(0xFF26C6DA)
    else -> Color(0xFFFFD54F)
}

private fun DrawScope.drawMover(center: Offset, m: Mover, playerZ: Float, alpha: Float) {
    val color = moverColor(m).copy(alpha = alpha)
    val outline = Color(0xFF111111).copy(alpha = alpha)
    val dz = m.z - playerZ
    val r = (if (m.kind == 1) 6.dp else 5.dp).toPx()
    if (dz > HEIGHT_TRIGGER || dz < -HEIGHT_TRIGGER) {
        val up = dz > 0
        val dir = if (up) -1f else 1f // screen y grows downwards
        val tri = Path().apply {
            moveTo(center.x, center.y + dir * r * 1.2f)
            lineTo(center.x - r * 1.1f, center.y - dir * r * 0.8f)
            lineTo(center.x + r * 1.1f, center.y - dir * r * 0.8f)
            close()
        }
        drawPath(tri, outline, style = Stroke(width = 3.dp.toPx()))
        drawPath(tri, color)
    } else {
        drawCircle(outline, radius = r + 1.5.dp.toPx(), center = center)
        drawCircle(color, radius = r, center = center)
    }
}

/** Loads the game's map icons from assets/blips/1.webp ... 63.webp. Missing files are simply left out. */
private fun loadBlipIcons(context: android.content.Context): Map<Int, ImageBitmap> {
    val icons = HashMap<Int, ImageBitmap>()
    if (sacompanion.pda.PdaGame.fromDisc) icons.putAll(sacompanion.pda.PdaGame.viceCityIcons(context))
    else for (sprite in 1..63) {
        try {
            val bitmap = context.assets.open("blips/$sprite.webp").use { BitmapFactory.decodeStream(it) }
            if (bitmap != null) icons[sprite] = bitmap.asImageBitmap()
        } catch (e: Exception) {
            // no picture for this icon number
        }
    }
    // the player's own arrow for the big map
    try {
        val arrow = context.assets.open("blips/player.webp").use { BitmapFactory.decodeStream(it) }
        if (arrow != null) icons[LEGEND_PLAYER] = arrow.asImageBitmap()
    } catch (e: Exception) {
        // no picture: the big map draws the plain arrow instead
    }
    return icons
}

private class BlipLook(val label: String, val color: Color)

// San Andreas' icon numbers for the people / places that start missions (15 = CJ's own, e.g. the Grove Street one at the start; Sweet, Ryder, Big Smoke, ...).
// The other games number their icons otherwise (Vice City Stories' 8 is the Pay 'n' Spray).
private val MissionContactSprites = setOf(8, 12, 13, 15, 23, 24, 25, 28, 34, 38, 40, 42, 43, 44, 46, 47)

/** Fallback for an icon with no picture in assets/blips: a small coloured badge with a letter. */
private fun blipLook(b: MapBlip): BlipLook = when {
    b.sprite == 0 -> BlipLook(
        "",
        when (b.color) { // mission objective dot: the game's colour numbers
            0 -> Color(0xFFEF5350)
            1 -> Color(0xFF66BB6A)
            2 -> Color(0xFF42A5F5)
            3 -> Color(0xFFFFFFFF)
            5 -> Color(0xFFAB47BC)
            6 -> Color(0xFF26C6DA)
            else -> Color(0xFFFFD54F)
        },
    )
    b.sprite == 31 -> BlipLook("P", Color(0xFF66BB6A))
    b.sprite == 32 -> BlipLook("P", Color(0xFFEF5350))
    b.sprite == 33 -> BlipLook("R", Color(0xFFFFA726))
    b.sprite == 63 -> BlipLook("S", Color(0xFF29B6F6))
    b.sprite in MissionContactSprites && !sacompanion.pda.PdaGame.fromDisc -> BlipLook("!", Color(0xFFFFD54F))
    else -> BlipLook("", Color(0xFFB0BEC5))
}

private fun DrawScope.drawBlip(
    center: Offset,
    look: BlipLook,
    textMeasurer: TextMeasurer,
    cache: MutableMap<String, TextLayoutResult>,
) {
    val r = 7.dp.toPx()
    drawCircle(Color(0xFF111111), radius = r + 1.5.dp.toPx(), center = center)
    drawCircle(look.color, radius = r, center = center)
    if (look.label.isNotEmpty()) {
        val text = cache.getOrPut(look.label) {
            textMeasurer.measure(
                look.label,
                TextStyle(color = Color(0xFF111111), fontSize = 8.sp, fontWeight = FontWeight.Bold),
            )
        }
        drawText(text, topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f))
    }
}

/** Icon size factor for the zoom: full size at the default zoom, smaller (down to 40%) when zoomed out. */
private fun blipScale(zoom: Float): Float =
    Math.pow((zoom / MapCameraState.DEFAULT_ZOOM).toDouble(), 0.35).toFloat().coerceIn(0.4f, 1f)

/** Markers that matter even when far away: the waypoint, people who start missions and mission objectives (not races). */
private fun isImportantBlip(b: MapBlip): Boolean =
    b.sprite == MapBlip.SPRITE_WAYPOINT ||
        b.sprite == 26 ||
        (b.sprite in MissionContactSprites && !sacompanion.pda.PdaGame.fromDisc) ||
        (b.sprite == 0 && (b.type == 4 || b.type == 5))

private fun DrawScope.drawIcon(icon: ImageBitmap, center: Offset, sidePx: Float) {
    val side = sidePx.toInt().coerceAtLeast(4)
    drawImage(
        icon,
        dstOffset = IntOffset((center.x - side / 2f).toInt(), (center.y - side / 2f).toInt()),
        dstSize = IntSize(side, side),
        filterQuality = FilterQuality.Medium,
    )
}

/** The waypoint: the game's own waypoint icon (assets/blips/41.webp), or a ring if that picture is missing. */
private fun DrawScope.drawWaypointMarker(center: Offset, color: Color, icon: ImageBitmap?, sidePx: Float) {
    if (icon != null) {
        drawIcon(icon, center, sidePx)
    } else {
        drawCircle(color, radius = 11.dp.toPx(), center = center, style = Stroke(width = 3.dp.toPx()))
        drawCircle(color, radius = 3.dp.toPx(), center = center)
    }
}
