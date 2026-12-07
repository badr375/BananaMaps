package app.bananamaps.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Motion physics used by the sheet, controls and glass.
 *
 * All formulas are documented in docs/MOTION_AND_MATH.md. Parameters are ESTIMATES tuned
 * against public material (WWDC "Designing Fluid Interfaces", 2018, and SwiftUI's public
 * spring API); none of them are Apple's proprietary constants.
 */

/**
 * A damped harmonic oscillator  m·x'' + c·x' + k·x = 0  with m = 1, parameterised the way
 * SwiftUI exposes springs publicly: by its perceptual `response` (the undamped period, s)
 * and its `dampingFraction` (ζ, the damping ratio).
 *
 *   ω₀ = 2π / response          k = ω₀²          c = 2ζω₀
 */
data class SpringSpec(val response: Float, val dampingFraction: Float) {
    init {
        require(response > 0f) { "response must be > 0" }
        require(dampingFraction > 0f) { "dampingFraction must be > 0" }
    }

    val omega0: Float get() = (2.0 * PI / response).toFloat()

    /** k for a unit mass. Compose's `spring(stiffness = …)` uses the same convention. */
    val stiffness: Float get() = omega0 * omega0

    /** c for a unit mass. */
    val damping: Float get() = 2f * dampingFraction * omega0

    companion object {
        /** Sheet detent snapping: fast, nearly critically damped, a hint of overshoot on flicks. */
        val Sheet = SpringSpec(response = 0.42f, dampingFraction = 0.86f)

        /** Glass press "squish" and release. Under-damped so the material wobbles once. */
        val GlassPress = SpringSpec(response = 0.30f, dampingFraction = 0.62f)

        /** Control show/hide while the sheet moves. */
        val Fade = SpringSpec(response = 0.30f, dampingFraction = 1.0f)
    }
}

/**
 * Closed-form solution of the unit-mass damped spring released at displacement [x0]
 * (from its rest point) with velocity [v0]. Returns displacement at time [t] seconds.
 * Used by unit tests and by the settle-time estimate; Compose integrates the same ODE at runtime.
 */
fun springDisplacement(spec: SpringSpec, x0: Double, v0: Double, t: Double): Double {
    val w0 = spec.omega0.toDouble()
    val z = spec.dampingFraction.toDouble()
    return when {
        z < 1.0 -> {
            val wd = w0 * sqrt(1 - z * z)
            val a = x0
            val b = (v0 + z * w0 * x0) / wd
            exp(-z * w0 * t) * (a * kotlin.math.cos(wd * t) + b * kotlin.math.sin(wd * t))
        }
        z == 1.0 -> exp(-w0 * t) * (x0 + (v0 + w0 * x0) * t)
        else -> {
            val s = w0 * sqrt(z * z - 1)
            val r1 = -z * w0 + s
            val r2 = -z * w0 - s
            val c2 = (v0 - r1 * x0) / (r2 - r1)
            val c1 = x0 - c2
            c1 * exp(r1 * t) + c2 * exp(r2 * t)
        }
    }
}

/** Time for the envelope of a released spring to decay below [epsilon] of the initial amplitude. */
fun springSettleTime(spec: SpringSpec, epsilon: Double = 0.001): Double {
    val decayRate = spec.dampingFraction.coerceAtMost(1f) * spec.omega0
    return ln(1.0 / epsilon) / decayRate
}

/**
 * Momentum projection: where a flick would come to rest under exponential deceleration.
 *
 * A UIScrollView-style deceleration multiplies velocity by `rate` every millisecond, so the
 * total distance is the geometric series  v·(1 ms)·rate/(1 − rate). This is the formula Apple
 * presented publicly at WWDC 2018 (session 803) for choosing the destination of a gesture.
 *
 * @param velocity in px/s
 * @param decelerationRate per-millisecond multiplier (0.998 = "normal", 0.99 = "fast")
 */
fun projectMomentum(velocity: Float, decelerationRate: Float = 0.998f): Float =
    (velocity / 1000f) * decelerationRate / (1f - decelerationRate)

/**
 * Rubber-band resistance applied when dragging past a limit.
 *
 *   f(x) = (1 − 1/(x·c/d + 1)) · d
 *
 * f is monotone, f'(0) = c (so the first pixels feel ~55 % of the finger) and f → d
 * asymptotically, so the content can never be pulled further than [dimension].
 * The constant c = 0.55 is the widely used community estimate of UIKit's feel, not an Apple value.
 */
fun rubberBand(overshoot: Float, dimension: Float, coefficient: Float = 0.55f): Float {
    if (overshoot == 0f || dimension <= 0f) return 0f
    val x = abs(overshoot)
    val r = (1f - 1f / (x * coefficient / dimension + 1f)) * dimension
    return if (overshoot < 0) -r else r
}

/**
 * Pick the detent a sheet should settle into after a release.
 *
 * Positions are measured as visible sheet height in px (larger = more expanded). The release
 * position is projected with [projectMomentum] (velocity is positive when the finger moves UP,
 * i.e. when the sheet grows) and the closest detent to that projected rest point wins. A very
 * fast flick never skips more than one detent at a time unless it is truly large, which matches
 * observed Maps behaviour; this is enforced by [maxSkip].
 */
fun selectDetent(
    currentHeight: Float,
    velocityUp: Float,
    detents: List<Float>,
    decelerationRate: Float = 0.995f,
    maxSkip: Int = 1,
): Int {
    require(detents.isNotEmpty())
    val sorted = detents.withIndex().sortedBy { it.value }
    val projected = currentHeight + projectMomentum(velocityUp, decelerationRate)
    val nearestToProjection = sorted.minBy { abs(it.value - projected) }
    val nearestToCurrent = sorted.minBy { abs(it.value - currentHeight) }

    val iProj = sorted.indexOf(nearestToProjection)
    val iCur = sorted.indexOf(nearestToCurrent)
    val clamped = iProj.coerceIn(iCur - maxSkip, iCur + maxSkip)
    return sorted[clamped].index
}

/** Hermite smoothstep, used for every cross-fade so derivatives are continuous at both ends. */
fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge0 == edge1) return if (x < edge0) 0f else 1f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
