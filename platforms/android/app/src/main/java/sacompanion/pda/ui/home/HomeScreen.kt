package sacompanion.pda.ui.home

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.RadioStations
import sacompanion.pda.domain.WeaponSlot
import sacompanion.pda.domain.wheelWeapons
import sacompanion.pda.domain.Waypoint
import sacompanion.pda.ui.HudText
import sacompanion.pda.ui.LocalClassicTheme
import sacompanion.pda.ui.SkyBackground
import sacompanion.pda.ui.AREA_ASPECT
import sacompanion.pda.ui.TOP_BAR_SHARE
import sacompanion.pda.ui.WantedStars
import sacompanion.pda.ui.map.MapCameraState
import sacompanion.pda.ui.map.MapControls
import sacompanion.pda.ui.map.MapScreen
import sacompanion.pda.ui.rememberAssetImage
import kotlin.math.roundToInt

private enum class WheelKind { Weapons }

private val MoneyGreen = Color(0xFF2E7D32)

/** Which side of a wide screen a part of the HUD sticks to. On a screen shaped like the concept it makes no difference. */
private enum class HudAnchor { Left, Right }

/**
 * Places a child by its centre, using fractions of the concept art (aspect = width / height of the child).
 * The concept is laid onto the biggest area of its own shape that fits the screen; on a wider screen the
 * left parts stick to the left edge and the right parts to the right edge, on a taller one it sits in the middle.
 */
private fun Modifier.hudAt(
    cx: Float,
    cy: Float,
    width: Float,
    aspect: Float,
    anchor: HudAnchor = HudAnchor.Right,
): Modifier = layout { measurable, c ->
    val parentW = c.maxWidth
    val parentH = c.maxHeight
    val stageW = minOf(parentW.toFloat(), parentH * AREA_ASPECT)
    val stageH = stageW / AREA_ASPECT
    val w = (width * stageW).roundToInt().coerceAtLeast(1)
    val h = (w / aspect).roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    // The home area starts below the top bar, so turn a screen fraction into a fraction of the area.
    val areaY = (cy - TOP_BAR_SHARE) / (1f - TOP_BAR_SHARE)
    val stageLeft = if (anchor == HudAnchor.Left) 0f else parentW - stageW
    val stageTop = (parentH - stageH) / 2f
    layout(parentW, parentH) {
        placeable.place(
            (stageLeft + cx * stageW - w / 2f).roundToInt(),
            (stageTop + areaY * stageH - h / 2f).roundToInt(),
        )
    }
}

/**
 * The main screen, laid out like the concept art: radar on the left; money, wanted stars, the weapon in hand
 * and the chosen grenade on the right; Stats and Map at the bottom right; the car radio bottom left while in a car.
 * Tap the weapon (or the grenade) to open its wheel and pick another one.
 * The sky blinks blue / red while the police are after you.
 */
@Composable
fun HomeScreen(
    state: GameState,
    waypoint: Waypoint?,
    camera: MapCameraState,
    rotateRadar: Boolean,
    onSetWaypoint: (Float, Float) -> Unit,
    onClearWaypoint: () -> Unit,
    onSelectWeapon: (Int) -> Unit,
    onDetonate: () -> Unit = {},
    onSetWanted: ((Int) -> Unit)? = null, // null: the stars only show the level (cheats off)
    onSetRadio: (Int) -> Unit,
    onOpenStats: () -> Unit,
    onOpenMap: () -> Unit,
    cheatsEnabled: Boolean,
    onOpenCheats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var wheel by remember { mutableStateOf<WheelKind?>(null) }
    BackHandler(enabled = wheel != null) { wheel = null }

    val inHand = state.currentWeapon
    // Explosives are ordinary weapons on the wheel. Anything the game hands out because of the weapon in hand
    // (the detonator after a satchel charge) goes in the lower slot instead.
    val byproduct = state.weapons.firstOrNull { it.info.isByproduct }
    // Fists are selectable so you can put a weapon away, unless the game has no room for them (all slots full).
    val weaponItems = wheelWeapons(state.weapons, state.currentWeaponId)

    val classic = LocalClassicTheme.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        // text and icon sizes follow the stage (the biggest concept-shaped area that fits), not the raw width
        val w = minOf(maxWidth.value, maxHeight.value * AREA_ASPECT)
        SkyBackground(chasing = state.wantedLevel > 0, modifier = Modifier.fillMaxSize())

        // "my position" button, drawn first so the radar covers its lower part (like the concept art).
        // Dark while the map already sits on the player, bright once the map has been moved away.
        val onPlayer = camera.follow
        val recenterPicture = rememberAssetImage(if (onPlayer) "ui/recenter_off.webp" else "ui/recenter.webp")
        if (recenterPicture != null) {
            Image(
                bitmap = recenterPicture,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.hudAt(0.1163f, 0.2171f, 0.1755f, 573f / 592f, HudAnchor.Left),
            )
        }

        // radar
        Box(Modifier.hudAt(0.313f, 0.485f, 0.60f, 1f, HudAnchor.Left)) {
            MapScreen(
                state = state,
                waypoint = waypoint,
                camera = camera,
                onSetWaypoint = onSetWaypoint,
                onClearWaypoint = onClearWaypoint,
                rotateWithPlayer = rotateRadar,
                controls = MapControls.Compact,
            )
        }

        // the touch area of the button: on top of the radar's square (which would otherwise take the touch), only over the red circle
        Box(
            Modifier
                .hudAt(0.0899f, 0.1849f, 0.0867f, 1f, HudAnchor.Left)
                .clip(CircleShape)
                .clickable(enabled = !onPlayer) { camera.recenter() },
        )

        // money and wanted stars
        Box(Modifier.hudAt(0.826f, 0.130f, 0.31f, 3.4f), contentAlignment = Alignment.CenterEnd) {
            HudText("$${state.money}", (w * 0.075f).sp, color = if (classic) Color.White else MoneyGreen, outline = 3.dp)
        }
        // tapping a star sets that many; tapping the last lit one clears them
        WantedStars(
            state.wantedLevel,
            Modifier.hudAt(0.839f, 0.208f, 0.294f, 5.8f).then(
                if (onSetWanted == null) Modifier else Modifier.pointerInput(state.wantedLevel, onSetWanted) {
                    detectTapGestures { p ->
                        val star = (p.x / size.width * 6).toInt().coerceIn(0, 5) + 1
                        onSetWanted(if (star == state.wantedLevel) 0 else star)
                    }
                },
            ),
        )

        // weapon in hand, with its ammo
        val weapon = inHand
        WeaponIcon(
            kind = weapon?.info?.kind ?: sacompanion.pda.domain.WeaponKind.Unarmed,
            weaponId = weapon?.id ?: 0,
            modifier = Modifier.hudAt(0.79f, 0.37f, 0.15f, 1f).clickable { wheel = WheelKind.Weapons },
        )
        val ammo = weapon?.hudAmmo.orEmpty()
        if (ammo.isNotEmpty()) {
            Box(Modifier.hudAt(0.785f, 0.53f, 0.24f, 4.5f), contentAlignment = Alignment.Center) {
                HudText(ammo, (w * 0.047f).sp, outline = 2.5.dp)
            }
        }

        // lower slot: whatever the weapon in hand left behind. A detonator says "Detonate" in red and sets the charges off.
        // Size and place follow the reference picture (icon about 10% of the width, letters 2.8% tall).
        if (byproduct != null) {
            WeaponIcon(
                kind = byproduct.info.kind,
                weaponId = byproduct.id,
                modifier = Modifier.hudAt(0.78f, 0.640f, 0.10f, 1f).clickable(onClick = onDetonate),
            )
            Box(
                Modifier.hudAt(0.783f, 0.731f, 0.19f, 5f).clickable(onClick = onDetonate),
                contentAlignment = Alignment.Center,
            ) {
                HudText(
                    "Detonate",
                    (w * 0.04f).sp,
                    color = Color(0xFFD01818),
                    outline = 1.5.dp,
                    futura = true,
                    capHeight = (w * 0.0277f).dp,
                )
            }
        }

        // Stats, Map and Cheats: picture icons without labels (assets/classic/ or assets/sa/), placed like the concept art.
        // With Cheats off, the two icons that are left move to the right.
        if (!sacompanion.pda.PdaGame.fromDisc) PictureIcon(
            asset = if (classic) "classic/stats.webp" else "sa/stats.webp",
            description = "Stats",
            onClick = onOpenStats,
            modifier = if (classic) {
                Modifier.hudAt(if (cheatsEnabled) 0.668f else 0.721f, 0.850f, 0.1032f, 1.074f)
            } else {
                Modifier.hudAt(if (cheatsEnabled) 0.669f else 0.721f, 0.844f, 0.0889f, 1f)
            },
        )
        PictureIcon(
            asset = if (classic) "classic/globe.webp" else "sa/map.webp",
            description = "Map",
            onClick = onOpenMap,
            modifier = if (classic) {
                Modifier.hudAt(if (cheatsEnabled) 0.791f else 0.8647f, 0.8445f, 0.0968f, 1f)
            } else {
                Modifier.hudAt(if (cheatsEnabled) 0.7935f else 0.8647f, 0.8448f, 0.0910f, 1f)
            },
        )
        if (cheatsEnabled) {
            PictureIcon(
                asset = if (classic) "classic/list.webp" else "sa/cheats.webp",
                description = "Cheats",
                onClick = onOpenCheats,
                modifier = if (classic) Modifier.hudAt(0.920f, 0.847f, 0.0922f, 1.019f) else Modifier.hudAt(0.9185f, 0.8413f, 0.0888f, 1f),
            )
        }

        // the altimeter the game's HUD shows in aircraft and on the jetpack: the height in metres above the sea, and a bar
        if (state.showsAltimeter) {
            Altimeter(state.playerZ, w, Modifier.hudAt(0.665f, 0.47f, 0.085f, 0.085f / 0.40f))
        }

        // car radio (not on bikes), the same picture in both themes
        if (state.vehicleHasRadio) {
            RadioWidget(
                station = state.radioStation,
                widthDp = w,
                onSetRadio = onSetRadio,
                scanner = state.vehicleHasScanner,
                flashing = state.scannerFlashing,
                modifier = Modifier.hudAt(0.2153f, 0.886f, 0.4305f, RADIO_ASPECT, HudAnchor.Left),
            )
        }

        when (wheel) {
            WheelKind.Weapons -> WeaponWheel(
                title = "WEAPONS",
                items = weaponItems,
                currentId = state.currentWeaponId,
                onSelect = { id ->
                    onSelectWeapon(id)
                    wheel = null
                },
                onDismiss = { wheel = null },
            )
            null -> Unit
        }
    }
}

/** The bar fills up to this height (the planes' ceiling is about 1000 m). */
private const val ALTIMETER_TOP = 1000f

/** The altitude in metres over a vertical bar that fills with it, as the game's HUD altimeter. */
@Composable
private fun Altimeter(z: Float, widthDp: Float, modifier: Modifier = Modifier) {
    val fill = (z / ALTIMETER_TOP).coerceIn(0f, 1f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HudText("${z.roundToInt().coerceAtLeast(0)}", (widthDp * 0.04f).sp, outline = 2.dp)
        HudText("m", (widthDp * 0.03f).sp, outline = 1.5.dp)
        Spacer(Modifier.size((widthDp * 0.008f).dp))
        Canvas(Modifier.fillMaxWidth(0.45f).weight(1f)) {
            val stroke = size.width * 0.12f
            drawRect(Color(0x99000000))
            val h = (size.height - 2 * stroke) * fill
            drawRect(
                Color(0xFF7FB2E5),
                topLeft = androidx.compose.ui.geometry.Offset(stroke, size.height - stroke - h),
                size = androidx.compose.ui.geometry.Size(size.width - 2 * stroke, h),
            )
            drawRect(Color.Black, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        }
    }
}

/** A picture icon (assets/classic/ or assets/sa/) that opens a screen. */
@Composable
private fun PictureIcon(asset: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val picture = rememberAssetImage(asset)
    Box(modifier.clickable(onClick = onClick)) {
        if (picture != null) {
            Image(bitmap = picture, contentDescription = description, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}
