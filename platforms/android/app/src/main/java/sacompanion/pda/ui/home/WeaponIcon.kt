package sacompanion.pda.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import sacompanion.pda.domain.WeaponKind
import sacompanion.pda.ui.rememberAssetImage

/**
 * A weapon picture. If the file assets/weapons/<weaponId>.webp exists it is used (the game's own HUD icons);
 * otherwise a simple drawn silhouette for the weapon family is shown, white with a black outline.
 * Each drawn icon is laid out on a 100 x 60 grid, scaled to fit and centred.
 */
@Composable
fun WeaponIcon(
    kind: WeaponKind,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    weaponId: Int? = null,
) {
    val picture = when {
        weaponId == null -> null
        // Vice City: its own HUD icons, taken from the player's disc
        sacompanion.pda.PdaGame.isViceCity -> androidx.compose.runtime.remember(weaponId) { sacompanion.pda.PdaGame.viceCityImage("weapons/$weaponId.png") }
        else -> rememberAssetImage("weapons/$weaponId.webp")
    }
    if (picture != null) {
        Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
        return
    }
    Canvas(modifier) {
        val s = minOf(size.width / 108f, size.height / 68f)
        val ox = (size.width - 100f * s) / 2f
        val oy = (size.height - 60f * s) / 2f
        drawIcon(kind, s, ox, oy, Color.Black, 3.5f)
        drawIcon(kind, s, ox, oy, tint, 0f)
    }
}

/** Draws the icon in [color]; [grow] fattens every shape (used for the black outline pass). */
private fun DrawScope.drawIcon(kind: WeaponKind, s: Float, ox: Float, oy: Float, color: Color, grow: Float) {
    fun pt(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)

    fun rect(l: Float, t: Float, r: Float, b: Float) {
        drawRect(color, topLeft = pt(l - grow, t - grow), size = Size((r - l + 2 * grow) * s, (b - t + 2 * grow) * s))
    }

    fun poly(vararg points: Pair<Float, Float>) {
        val path = Path()
        points.forEachIndexed { i, p ->
            val o = pt(p.first, p.second)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        path.close()
        drawPath(path, color)
        if (grow > 0f) drawPath(path, color, style = Stroke(width = 2 * grow * s, join = StrokeJoin.Round))
    }

    fun disc(x: Float, y: Float, radius: Float) {
        drawCircle(color, radius = (radius + grow) * s, center = pt(x, y))
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
        drawLine(color, pt(x1, y1), pt(x2, y2), strokeWidth = (width + 2 * grow) * s, cap = StrokeCap.Round)
    }

    when (kind) {
        WeaponKind.Unarmed -> {
            rect(28f, 24f, 68f, 48f)
            repeat(4) { i -> disc(33f + i * 10f, 24f, 5f) }
            rect(64f, 32f, 80f, 40f)
        }
        WeaponKind.Melee -> {
            line(10f, 52f, 48f, 32f, 4f)
            line(48f, 32f, 88f, 10f, 11f)
        }
        WeaponKind.Pistol -> {
            rect(10f, 14f, 82f, 30f)
            poly(14f to 30f, 38f to 30f, 31f to 56f, 15f to 56f)
            rect(40f, 30f, 54f, 34f)
        }
        WeaponKind.Smg -> {
            rect(16f, 16f, 80f, 32f)
            rect(80f, 20f, 98f, 25f)
            rect(36f, 32f, 46f, 56f)
            poly(18f to 32f, 30f to 32f, 26f to 50f, 16f to 50f)
            rect(4f, 18f, 16f, 22f)
        }
        WeaponKind.Shotgun -> {
            rect(32f, 17f, 98f, 23f)
            rect(24f, 21f, 56f, 33f)
            rect(58f, 23f, 80f, 29f)
            poly(2f to 28f, 24f to 22f, 24f to 36f, 6f to 42f)
        }
        WeaponKind.Rifle -> {
            rect(20f, 18f, 72f, 28f)
            rect(72f, 20f, 98f, 25f)
            rect(34f, 13f, 64f, 18f)
            poly(40f to 28f, 52f to 28f, 56f to 50f, 44f to 52f)
            poly(2f to 22f, 20f to 19f, 20f to 31f, 6f to 36f)
            rect(26f, 28f, 34f, 44f)
        }
        WeaponKind.Sniper -> {
            rect(40f, 22f, 98f, 26f)
            rect(18f, 20f, 48f, 31f)
            rect(26f, 9f, 62f, 16f)
            rect(36f, 16f, 40f, 20f)
            rect(52f, 16f, 56f, 20f)
            poly(2f to 27f, 18f to 22f, 18f to 36f, 4f to 40f)
        }
        WeaponKind.Heavy -> {
            rect(8f, 20f, 86f, 32f)
            poly(84f to 15f, 98f to 10f, 98f to 42f, 84f to 37f)
            rect(36f, 32f, 44f, 50f)
        }
        WeaponKind.Thrown -> {
            disc(48f, 36f, 17f)
            rect(42f, 10f, 54f, 22f)
            rect(54f, 10f, 72f, 15f)
        }
        WeaponKind.Molotov -> {
            rect(40f, 22f, 60f, 56f)
            rect(46f, 6f, 54f, 22f)
        }
        WeaponKind.Spray -> {
            rect(38f, 20f, 62f, 56f)
            rect(44f, 10f, 56f, 20f)
            rect(56f, 12f, 66f, 16f)
        }
        WeaponKind.Other -> {
            rect(30f, 18f, 70f, 48f)
        }
    }
}
