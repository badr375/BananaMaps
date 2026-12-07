package app.bananamaps.glass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Continuous-curvature rounded rectangle.
 *
 * Each corner is a quadrant of the Lamé curve |x/e|^n + |y/e|^n = 1 with n = [LAME_N] and
 * extent e = [LAME_EXTENT] · r. For n > 2 the curve's curvature vanishes where it meets the
 * straight edges, giving G2 continuity (no visible "kink" in reflections), as opposed to
 * a circular arc whose curvature jumps from 0 to 1/r.
 *
 * The (n, e) pair is chosen so that the corner's inset along the 45° diagonal equals that of a
 * circular corner of radius r:
 *     √2·e·(1 − 2^(−1/n)) = (√2 − 1)·r
 * With e = 1.28·r this gives n ≈ 2.67. This is a design estimate, not Apple's constant.
 *
 * The same parameters are passed to the AGSL shader so the optics and the clip agree exactly.
 */
class ContinuousRoundedShape(
    private val radius: Dp,
    private val n: Float = LAME_N,
    private val extent: Float = LAME_EXTENT,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        return Outline.Generic(continuousRectPath(size, r, n, extent))
    }

    override fun equals(other: Any?) =
        other is ContinuousRoundedShape && other.radius == radius && other.n == n && other.extent == extent

    override fun hashCode() = (radius.hashCode() * 31 + n.hashCode()) * 31 + extent.hashCode()

    companion object {
        const val LAME_N = 2.67f
        const val LAME_EXTENT = 1.28f
        val Capsule = ContinuousRoundedShape(1000.dp)
    }
}

/** Builds the outline; [segments] points per corner (24 is visually exact at 3× density). */
fun continuousRectPath(size: Size, radius: Float, n: Float, extent: Float, segments: Int = 24): Path {
    val path = Path()
    val w = size.width
    val h = size.height
    val e = minOf(radius * extent, w / 2f, h / 2f)
    if (e <= 0f) {
        path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h)); return path
    }
    // Corner centres, walking clockwise from top-right. Angles in standard math orientation
    // with y pointing down.
    val corners = listOf(
        Triple(w - e, e, -PI / 2),      // top-right: from -90° to 0°
        Triple(w - e, h - e, 0.0),      // bottom-right: 0° to 90°
        Triple(e, h - e, PI / 2),       // bottom-left: 90° to 180°
        Triple(e, e, PI),               // top-left: 180° to 270°
    )
    var first = true
    for ((cx, cy, start) in corners) {
        for (i in 0..segments) {
            val t = start + (PI / 2) * i / segments
            val (x, y) = lamePoint(t, e, n)
            val px = cx + x
            val py = cy + y
            if (first) { path.moveTo(px, py); first = false } else path.lineTo(px, py)
        }
    }
    path.close()
    return path
}

/** Parametric Lamé curve point: (e·sgn(cos t)|cos t|^(2/n), e·sgn(sin t)|sin t|^(2/n)). */
fun lamePoint(t: Double, e: Float, n: Float): Pair<Float, Float> {
    val c = cos(t)
    val s = sin(t)
    val k = 2.0 / n
    val x = e * sign(c) * abs(c).pow(k)
    val y = e * sign(s) * abs(s).pow(k)
    return x.toFloat() to y.toFloat()
}
