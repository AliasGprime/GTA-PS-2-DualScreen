package sacompanion.pda.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sacompanion.pda.domain.WeaponSlot
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private val WheelBlack = Color(0xFF101010)
private val WheelLine = Color(0xFF4A4A4A)
private val WheelSelected = Color(0xFFF2F2F2)

/** The hole in the middle, as a fraction of the wheel's radius. */
private const val INNER = 0.46f

/**
 * Radial weapon picker drawn over the home screen: an opaque black ring split into one wedge per
 * weapon, first wedge at 12 o'clock going clockwise. The weapon in hand is the white wedge, and its
 * name and ammo are shown in the middle. Tap a wedge to pick it; tap the middle, outside the ring
 * or press back to close. The [title] is no longer shown (kept so callers do not change).
 */
@Composable
fun WeaponWheel(
    title: String,
    items: List<WeaponSlot>,
    currentId: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (items.isEmpty()) return@BoxWithConstraints
        val n = items.size
        val big = n > 4
        val disc = minOf(maxWidth, maxHeight) * (if (big) 0.96f else 0.70f)
        val radius = disc / 2f
        val ringMid = radius * (1f + INNER) / 2f
        val ringWidth = radius * (1f - INNER)
        val arcLength = (2f * Math.PI.toFloat() * ringMid.value / n).dp * 0.9f
        val iconSize = minOf(ringWidth, arcLength) * 0.72f
        val shown = items.firstOrNull { it.id == currentId } ?: items.first()

        Box(
            Modifier
                .size(disc)
                .pointerInput(items) {
                    detectTapGestures { tap ->
                        val dx = tap.x - size.width / 2f
                        val dy = tap.y - size.height / 2f
                        val dist = sqrt(dx * dx + dy * dy)
                        val r = size.width / 2f
                        if (dist < r * INNER || dist > r) {
                            onDismiss()
                        } else {
                            val wedge = 360f / n
                            val deg = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                            // wedge 0 is centred on 12 o'clock (-90 degrees)
                            val rel = ((deg + 90f + wedge / 2f) % 360f + 360f) % 360f
                            val index = floor(rel / wedge).toInt().coerceIn(0, n - 1)
                            onSelect(items[index].id)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                val rIn = r * INNER
                val rMid = (r + rIn) / 2f
                val wedge = 360f / n
                val arcTopLeft = Offset(c.x - rMid, c.y - rMid)
                val arcSize = Size(2f * rMid, 2f * rMid)

                // the middle, as opaque as the ring
                drawCircle(WheelBlack, radius = rIn + 1f, center = c)

                // one wedge per weapon
                items.forEachIndexed { i, weapon ->
                    val start = -90f + wedge * i - wedge / 2f
                    drawArc(
                        color = if (weapon.id == shown.id) WheelSelected else WheelBlack,
                        startAngle = start,
                        sweepAngle = wedge,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = r - rIn),
                    )
                }

                // thin lines between the wedges
                if (n > 1) {
                    for (i in 0 until n) {
                        val a = Math.toRadians((-90f + wedge * i - wedge / 2f).toDouble())
                        val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                        drawLine(WheelLine, c + dir * rIn, c + dir * r, strokeWidth = 2.dp.toPx())
                    }
                }
                drawCircle(WheelLine, radius = r - 1.dp.toPx(), center = c, style = Stroke(width = 2.dp.toPx()))
                drawCircle(WheelLine, radius = rIn, center = c, style = Stroke(width = 2.dp.toPx()))
            }

            // the pictures, one in the middle of each wedge
            items.forEachIndexed { i, weapon ->
                val a = Math.toRadians(-90.0 + 360.0 * i / n)
                WeaponIcon(
                    kind = weapon.info.kind,
                    weaponId = weapon.id,
                    modifier = Modifier
                        .size(iconSize)
                        .offset(x = ringMid * cos(a).toFloat(), y = ringMid * sin(a).toFloat()),
                    tint = Color.White,
                )
            }

            // name and ammo of the highlighted weapon, in the middle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    shown.info.name,
                    color = Color.White,
                    fontSize = (disc.value * 0.05f).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.width(radius * INNER * 1.7f),
                )
                val ammo = wheelAmmo(shown)
                if (ammo.isNotEmpty()) {
                    Text(
                        ammo,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = (disc.value * 0.044f).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** "17 / 100" = rounds in the magazine / rounds in reserve. Just the total for one-shot weapons; empty for fists and melee. */
private fun wheelAmmo(weapon: WeaponSlot): String {
    val info = weapon.info
    if (!info.usesAmmo) return ""
    if (info.clipSize <= 1) return weapon.ammoTotal.toString()
    val clip = weapon.ammoInClip.coerceIn(0, weapon.ammoTotal)
    return "$clip / ${weapon.ammoTotal - clip}"
}
