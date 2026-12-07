package app.bananamaps

import app.bananamaps.motion.SpringSpec
import app.bananamaps.motion.lerp
import app.bananamaps.motion.projectMomentum
import app.bananamaps.motion.rubberBand
import app.bananamaps.motion.selectDetent
import app.bananamaps.motion.smoothstep
import app.bananamaps.motion.springDisplacement
import app.bananamaps.motion.springSettleTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class PhysicsTest {

    @Test fun springParametersMatchUnitMassOscillator() {
        val s = SpringSpec(response = 0.5f, dampingFraction = 1f)
        val w0 = 2 * PI / 0.5
        assertEquals(w0 * w0, s.stiffness.toDouble(), 1e-3)
        assertEquals(2 * w0, s.damping.toDouble(), 1e-3)
    }

    @Test fun closedFormSpringStartsAtInitialConditions() {
        val s = SpringSpec.Sheet
        assertEquals(100.0, springDisplacement(s, 100.0, 0.0, 0.0), 1e-9)
        // Numerical derivative at t = 0 equals v0.
        val h = 1e-6
        val v = (springDisplacement(s, 0.0, 250.0, h) - springDisplacement(s, 0.0, 250.0, 0.0)) / h
        assertEquals(250.0, v, 1e-2)
    }

    @Test fun closedFormSpringSatisfiesOde() {
        // x'' + c x' + k x = 0, checked by central differences for all damping regimes.
        for (z in listOf(0.5f, 1.0f, 1.6f)) {
            val s = SpringSpec(0.4f, z)
            val k = s.stiffness.toDouble(); val c = s.damping.toDouble()
            val h = 1e-4
            for (t in listOf(0.05, 0.2, 0.5)) {
                val x0 = springDisplacement(s, 80.0, -300.0, t - h)
                val x1 = springDisplacement(s, 80.0, -300.0, t)
                val x2 = springDisplacement(s, 80.0, -300.0, t + h)
                val xd = (x2 - x0) / (2 * h)
                val xdd = (x2 - 2 * x1 + x0) / (h * h)
                assertEquals("zeta=$z t=$t", 0.0, xdd + c * xd + k * x1, 0.5)
            }
        }
    }

    @Test fun springSettlesWithinEstimate() {
        val s = SpringSpec.Sheet
        val t = springSettleTime(s, 0.001)
        assertTrue(abs(springDisplacement(s, 1.0, 0.0, t * 1.2)) < 0.002)
        assertTrue("sheet spring should settle in well under a second, was $t", t < 0.9)
    }

    @Test fun momentumProjectionMatchesGeometricSeries() {
        // v = 1000 px/s, rate 0.998/ms → 1 px/ms · 0.998/0.002 = 499 px.
        assertEquals(499f, projectMomentum(1000f, 0.998f), 0.01f)
        assertEquals(0f, projectMomentum(0f), 0f)
    }

    @Test fun rubberBandIsMonotoneAndBounded() {
        val d = 600f
        var prev = 0f
        for (x in 1..5000 step 50) {
            val r = rubberBand(x.toFloat(), d)
            assertTrue(r > prev); assertTrue(r < d); prev = r
        }
        // Initial slope ≈ coefficient.
        assertEquals(0.55f, rubberBand(0.1f, d) / 0.1f, 0.01f)
        assertEquals(-rubberBand(120f, d), rubberBand(-120f, d), 1e-4f)
    }

    @Test fun detentSelectionUsesProjectedRestPoint() {
        val detents = listOf(200f, 900f, 2000f)
        // Slow release near medium stays at medium.
        assertEquals(1, selectDetent(950f, 0f, detents))
        // Upward flick from medium goes to large.
        assertEquals(2, selectDetent(950f, 3500f, detents))
        // Downward flick from medium goes to collapsed.
        assertEquals(0, selectDetent(950f, -3500f, detents))
        // A huge flick from collapsed only advances one detent.
        assertEquals(1, selectDetent(210f, 20000f, detents))
    }

    @Test fun smoothstepHasFlatEnds() {
        assertEquals(0f, smoothstep(0f, 1f, -1f), 0f)
        assertEquals(1f, smoothstep(0f, 1f, 2f), 0f)
        assertEquals(0.5f, smoothstep(0f, 1f, 0.5f), 1e-6f)
        val e = 1e-3f
        assertTrue(smoothstep(0f, 1f, e) / e < 0.01f)
        assertEquals(5f, lerp(0f, 10f, 0.5f), 0f)
    }
}
