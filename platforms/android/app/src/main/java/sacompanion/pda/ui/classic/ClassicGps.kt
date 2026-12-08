package sacompanion.pda.ui.classic

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sacompanion.pda.domain.GameState
import sacompanion.pda.domain.MapBlip
import sacompanion.pda.domain.Waypoint
import sacompanion.pda.domain.zoneNameAt
import sacompanion.pda.ui.LocalPdaFonts
import sacompanion.pda.ui.map.LegendNames
import sacompanion.pda.ui.map.LegendOrder
import sacompanion.pda.ui.map.MapCameraState
import sacompanion.pda.ui.map.MapControls
import sacompanion.pda.ui.map.MapScreen
import sacompanion.pda.ui.rememberAssetImage
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The pages of the Classic GPS: the map and the three lists the left buttons open. */
private enum class GpsPage { Map, Contacts, Categories, Category, Favorites }

// People on the map (the game's character icons): the Contacts list
private val ContactSprites = setOf(8, 12, 13, 18, 21, 23, 24, 26, 28, 34, 38, 40, 42, 43, 46, 47)

// Icons that are not places worth listing under Points Of Interest
private val NotPlaces = ContactSprites + setOf(15, 16, 19, 20, 37, 41, 52, 53, 58, 59, 60, 61, 62)

private const val FEET_PER_UNIT = 3.28084f

/** One saved spot of the Favorites list. */
private data class Favorite(val name: String, val x: Float, val y: Float)

/** The favourites, kept on the device (SharedPreferences) so they stay after the app is closed. */
private class FavoriteStore(context: Context) {
    private val prefs = context.getSharedPreferences("gps_favorites", Context.MODE_PRIVATE)
    val items = mutableStateListOf<Favorite>().apply { addAll(load()) }

    fun add(f: Favorite) {
        if (items.size >= 50) return
        items.add(f)
        save()
    }

    fun remove(f: Favorite) {
        items.remove(f)
        save()
    }

    private fun save() {
        prefs.edit().putString("list", items.joinToString("\n") { "${it.name.replace('|', ' ')}|${it.x}|${it.y}" }).apply()
    }

    private fun load(): List<Favorite> =
        (prefs.getString("list", "") ?: "").lines().mapNotNull { line ->
            val p = line.split('|')
            val x = p.getOrNull(1)?.toFloatOrNull()
            val y = p.getOrNull(2)?.toFloatOrNull()
            if (p.size == 3 && x != null && y != null) Favorite(p[0], x, y) else null
        }
}

private val NameOverrides = mapOf(15 to "CJ", 26 to "McStrap", 28 to "OG Loc")

/** "PAY 'N' SPRAY" -> "Pay 'n' Spray" */
private fun prettyName(sprite: Int): String {
    NameOverrides[sprite]?.let { return it }
    val raw = LegendNames[sprite] ?: return "Place"
    return Regex("(^|[ -])([a-z])").replace(raw.lowercase()) { it.groupValues[1] + it.groupValues[2].uppercase() }
}

private fun distanceText(feet: Int): String =
    if (feet < 10000) "${feet}ft" else String.format(Locale.US, "%.1fmi", feet / 5280f)

/** A little map icon of the game, drawn at the left of a row. */
@Composable
private fun BlipIcon(sprite: Int, size: Dp) {
    val icon = rememberAssetImage("blips/$sprite.webp")
    if (icon != null) Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(size)) else Spacer(Modifier.size(size))
}

/**
 * The Classic theme's GPS: a blue "GPS" title band, the map to the right of a column of red buttons, and the lists those
 * buttons open (Contacts, Points Of Interest, Favorites), in the style of the Chinatown Wars GPS.
 *  - person: the people on the map, nearest first
 *  - magnifier: the places on the map, grouped (Safe Houses, Pay 'n' Spray ...), nearest first
 *  - star: saved spots
 *  - globe (bottom): back to my position
 *  - arrow (top right): turn the map with the player's heading
 * Picking an entry puts the map on it and sets the waypoint there.
 */
@Composable
fun ClassicGpsScreen(
    state: GameState,
    waypoint: Waypoint?,
    camera: MapCameraState,
    onSetWaypoint: (Float, Float) -> Unit,
    onClearWaypoint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fonts = LocalPdaFonts.current
    val density = LocalDensity.current
    val context = LocalContext.current
    var page by remember { mutableStateOf(GpsPage.Map) }
    var category by remember { mutableIntStateOf(0) }
    val rotate = false // the top-right arrow is now the "my position" button, so the map no longer turns with the player
    val favorites = remember { FavoriteStore(context) }

    // the lists only need to be rebuilt when the blips change or the player has moved a little
    val gridX = (state.playerX / 20f).toInt()
    val gridY = (state.playerY / 20f).toInt()
    fun feetTo(x: Float, y: Float): Int = (hypot(x - state.playerX, y - state.playerY) * FEET_PER_UNIT).roundToInt()
    val contacts = remember(state.blips, gridX, gridY) {
        state.blips.filter { it.sprite in ContactSprites }.sortedBy { feetTo(it.x, it.y) }
    }
    val categories = remember(state.blips) {
        state.blips.map { it.sprite }.filter { it !in NotPlaces && it in LegendNames }.distinct()
            .sortedBy { LegendOrder.indexOf(it).let { i -> if (i < 0) 999 else i } }
    }
    val inCategory = remember(state.blips, category, gridX, gridY) {
        state.blips.filter { it.sprite == category }.sortedBy { feetTo(it.x, it.y) }
    }

    fun goTo(x: Float, y: Float) {
        camera.follow = false
        camera.center = Offset(x, y)
        onSetWaypoint(x, y)
        page = GpsPage.Map
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val h = maxHeight
        val w = maxWidth
        val rowHeight = h * 0.114f
        val sidebarWidth = w * 0.127f
        val separator = w * 0.004f
        val listWidth = w - sidebarWidth - separator
        val labelStyle = classicStyle(fonts, density, rowHeight * 0.23f, h)
        val titleStyle = classicStyle(fonts, density, h * CLASSIC_BAND * 0.46f, h)
        val title = when (page) {
            GpsPage.Map -> "GPS"
            GpsPage.Contacts -> "Contacts"
            GpsPage.Categories -> "Points Of Interest"
            GpsPage.Category -> prettyName(category)
            GpsPage.Favorites -> "Favorites"
        }

        CompositionLocalProvider(LocalClassicMenu provides ClassicMenuMetrics(rowHeight, labelStyle)) {
            Column(Modifier.fillMaxSize()) {
                ClassicTitleBand(title, h * CLASSIC_BAND, titleStyle) {
                    if (page == GpsPage.Map) {
                        // top right: "my position". Dark while the map is on the player, bright red once it has been scrolled away; a tap brings it back
                        val shape = RoundedCornerShape(8.dp)
                        val colors = if (!camera.follow) listOf(Color(0xFFB8352C), Color(0xFF8E1B17), Color(0xFF5B0E0F)) else listOf(Color(0xFF6B1310), Color(0xFF4A0A08), Color(0xFF2E0504))
                        Box(
                            Modifier
                                .offset(x = w * 0.8523f, y = h * 0.0231f)
                                .size(w * 0.103f, h * 0.0926f)
                                .clip(shape)
                                .background(Brush.verticalGradient(colors))
                                .border(2.dp, Color.Black, shape)
                                .clickable {
                                    camera.recenter()
                                    page = GpsPage.Map
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val arrow = rememberAssetImage("classic/gps_arrow.webp")
                            if (arrow != null) Image(bitmap = arrow, contentDescription = "My position", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.55f))
                        }
                    }
                }
                ClassicBandLine(h * CLASSIC_LINE)

                Row(Modifier.weight(1f).fillMaxWidth()) {
                    // ---- the column of red buttons
                    Box(Modifier.width(sidebarWidth).fillMaxHeight().background(Color(0xFF173761))) {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .fillMaxHeight(0.1844f)
                                .background(Brush.verticalGradient(0f to Color(0xFF07122D), 0.35f to Color(0xFF24324C), 0.75f to Color(0xFF000521), 1f to Color(0xFF010729))),
                        )
                        val bx = w * 0.0074f
                        val bw = w * 0.1106f
                        val bh = h * 0.1526f
                        // the button of the open list turns into a "back" arrow, like the game
                        SidebarButton(
                            Modifier.offset(bx, h * 0.0225f).size(bw, bh),
                            "classic/gps_person.webp",
                            back = page == GpsPage.Contacts,
                        ) { page = if (page == GpsPage.Contacts) GpsPage.Map else GpsPage.Contacts }
                        SidebarButton(
                            Modifier.offset(bx, h * 0.2002f).size(bw, bh),
                            "classic/gps_search.webp",
                            back = page == GpsPage.Categories || page == GpsPage.Category,
                        ) {
                            page = when (page) {
                                GpsPage.Category -> GpsPage.Categories
                                GpsPage.Categories -> GpsPage.Map
                                else -> GpsPage.Categories
                            }
                        }
                        SidebarButton(
                            Modifier.offset(bx, h * 0.3780f).size(bw, bh),
                            "classic/gps_star.webp",
                            back = page == GpsPage.Favorites,
                        ) { page = if (page == GpsPage.Favorites) GpsPage.Map else GpsPage.Favorites }

                        // bottom: back to my position (turns yellow while pressed)
                        val globeSource = remember { MutableInteractionSource() }
                        val pressed by globeSource.collectIsPressedAsState()
                        val globeD = w * 0.078f
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = w * 0.0625f - globeD / 2, y = -(h * 0.0815f - globeD / 2))
                                .size(globeD)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        if (pressed) listOf(Color(0xFFD9B93A), Color(0xFF8A7414)) else listOf(Color(0xFF8A1D19), Color(0xFF4A0808)),
                                    ),
                                )
                                .border(2.dp, Color.Black, CircleShape)
                                .clickable(interactionSource = globeSource, indication = null) {
                                    camera.recenter()
                                    page = GpsPage.Map
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val globe = rememberAssetImage("classic/gps_globe.webp")
                            if (globe != null) Image(bitmap = globe, contentDescription = "My position", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.66f))
                        }
                    }
                    Box(Modifier.width(separator).fillMaxHeight().background(Color.Black))

                    // ---- the page
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when (page) {
                            GpsPage.Map -> {
                                MapScreen(
                                    state = state,
                                    waypoint = waypoint,
                                    camera = camera,
                                    onSetWaypoint = onSetWaypoint,
                                    onClearWaypoint = onClearWaypoint,
                                    rotateWithPlayer = rotate,
                                    controls = MapControls.Gps,
                                )
                            }

                            GpsPage.Contacts -> ClassicRowList(
                                rows = contacts.map { b ->
                                    ClassicRow(
                                        label = prettyName(b.sprite),
                                        onClick = { goTo(b.x, b.y) },
                                        leading = { BlipIcon(b.sprite, rowHeight * 0.5f) },
                                        trailing = { ClassicButton(distanceText(feetTo(b.x, b.y))) { goTo(b.x, b.y) } },
                                    )
                                }.ifEmpty { listOf(ClassicRow("Nobody on the map")) },
                                rowHeight = rowHeight,
                                labelStyle = labelStyle,
                                listWidth = listWidth,
                                modifier = Modifier.fillMaxSize(),
                            )

                            GpsPage.Categories -> ClassicRowList(
                                rows = categories.map { sprite ->
                                    ClassicRow(
                                        label = prettyName(sprite),
                                        onClick = {
                                            category = sprite
                                            page = GpsPage.Category
                                        },
                                        leading = { BlipIcon(sprite, rowHeight * 0.5f) },
                                        trailing = { ClassicArrowRight(rowHeight * 0.3f) },
                                    )
                                }.ifEmpty { listOf(ClassicRow("Nothing on the map")) },
                                rowHeight = rowHeight,
                                labelStyle = labelStyle,
                                listWidth = listWidth,
                                modifier = Modifier.fillMaxSize(),
                            )

                            GpsPage.Category -> ClassicRowList(
                                rows = inCategory.map { b ->
                                    ClassicRow(
                                        label = zoneNameAt(b.x, b.y).ifEmpty { prettyName(b.sprite) },
                                        onClick = { goTo(b.x, b.y) },
                                        leading = { BlipIcon(b.sprite, rowHeight * 0.5f) },
                                        trailing = { ClassicButton(distanceText(feetTo(b.x, b.y))) { goTo(b.x, b.y) } },
                                    )
                                }.ifEmpty { listOf(ClassicRow("None left")) },
                                rowHeight = rowHeight,
                                labelStyle = labelStyle,
                                listWidth = listWidth,
                                modifier = Modifier.fillMaxSize(),
                            )

                            GpsPage.Favorites -> {
                                val saveRow = ClassicRow(
                                    label = "Save This Spot",
                                    trailing = {
                                        ClassicRoundButton(rowHeight * 0.46f, plus = true) {
                                            // the crosshair spot: where the map is looking (my position while following)
                                            val at = if (camera.follow) Offset(state.playerX, state.playerY) else camera.center
                                            favorites.add(Favorite(zoneNameAt(at.x, at.y).ifEmpty { "Saved Spot" }, at.x, at.y))
                                        }
                                    },
                                )
                                val saved = favorites.items.map { f ->
                                    ClassicRow(
                                        label = f.name,
                                        onClick = { goTo(f.x, f.y) },
                                        leading = {
                                            val star = rememberAssetImage("classic/gps_star.webp")
                                            if (star != null) Image(bitmap = star, contentDescription = null, modifier = Modifier.size(rowHeight * 0.4f)) else Spacer(Modifier.size(rowHeight * 0.4f))
                                        },
                                        trailing = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(rowHeight * 0.15f)) {
                                                ClassicButton(distanceText(feetTo(f.x, f.y))) { goTo(f.x, f.y) }
                                                ClassicRoundButton(rowHeight * 0.46f, plus = false) { favorites.remove(f) }
                                            }
                                        },
                                    )
                                }
                                ClassicRowList(
                                    rows = listOf(saveRow) + saved,
                                    rowHeight = rowHeight,
                                    labelStyle = labelStyle,
                                    listWidth = listWidth,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One of the three red buttons on the left. When [back] it shows a dark "back" arrow instead of its icon. */
@Composable
private fun SidebarButton(modifier: Modifier, asset: String, back: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val colors = if (back) listOf(Color(0xFF3A0B0A), Color(0xFF1E0504)) else listOf(Color(0xFFA52F26), Color(0xFF8A1D19), Color(0xFF5B0E0F))
    val icon = rememberAssetImage(asset)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(colors))
            .border(2.dp, Color.Black, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (back) {
            Canvas(Modifier.fillMaxSize(0.34f)) {
                val p = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(0f, size.height / 2f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(p, Color.White)
            }
        } else if (icon != null) {
            Image(bitmap = icon, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.62f))
        }
    }
}
