package app.bananamaps

import app.bananamaps.glass.ContinuousRoundedShape
import app.bananamaps.glass.lamePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

class GeometryTest {
    private val n = ContinuousRoundedShape.LAME_N
    private val ext = ContinuousRoundedShape.LAME_EXTENT

    @Test fun lamePointsLieOnTheCurve() {
        val e = 50f
        for (i in 0..32) {
            val t = (PI / 2) * i / 32
            val (x, y) = lamePoint(t, e, n)
            val lhs = (abs(x) / e).toDouble().pow(n.toDouble()) + (abs(y) / e).toDouble().pow(n.toDouble())
            assertEquals(1.0, lhs, 1e-4)
        }
    }

    @Test fun diagonalInsetMatchesCircularCorner() {
        // Corner inset along 45° must equal (√2 − 1)·r, the design constraint for (n, extent).
        val r = 1.0
        val e = ext * r
        val inset = sqrt(2.0) * e * (1 - 2.0.pow(-1.0 / n))
        assertEquals(sqrt(2.0) - 1, inset, 0.01)
    }

    @Test fun curvatureVanishesAtTangentPoints() {
        // For n > 2 the Lamé curve has zero curvature where it meets the straight edge (G2 join).
        // Curvature of y = e(1 − (x/e)^n)^(1/n) near x = 0: estimate via finite differences.
        val e = 1.0
        fun y(x: Double) = e * (1 - (x / e).pow(n.toDouble())).pow(1.0 / n)
        val h = 1e-3
        val x = 1e-3
        val ypp = (y(x + h) - 2 * y(x) + y(x - h).let { if (x - h < 0) y(abs(x - h)) else it }) / (h * h)
        assertTrue("curvature near the tangent point should vanish, was $ypp", abs(ypp) < 0.05)
        // Compare a circle (n = 2) which has curvature 1/e there.
        fun yc(x: Double) = sqrt(e * e - x * x)
        val yccpp = (yc(x + h) - 2 * yc(x) + yc(x - h)) / (h * h)
        assertEquals(-1.0, yccpp, 0.01)
    }
}
