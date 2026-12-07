package app.bananamaps.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import app.bananamaps.motion.SpringSpec
import app.bananamaps.motion.rubberBand
import app.bananamaps.motion.selectDetent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Detent { Collapsed, Medium, Large }

/**
 * Physical state of the bottom sheet, expressed as its visible height in px (distance from the
 * bottom of the screen to the top edge of the sheet).
 *
 *  - While the finger is down the height follows the finger 1:1 inside [min, max] and with
 *    rubber-band resistance outside it.
 *  - On release the momentum-projected rest point picks a detent ([selectDetent]) and a damped
 *    spring ([SpringSpec.Sheet]) carries the sheet there, starting at the release velocity, so
 *    position AND velocity are continuous at the hand-off (no visible "catch").
 */
@Stable
class SheetState(private val scope: CoroutineScope) {
    private val anim = Animatable(0f)
    private var dragging by mutableStateOf(false)
    private var dragHeight by mutableFloatStateOf(0f)
    private var rawDrag = 0f
    private var settleJob: Job? = null

    var detentHeights: List<Float> = listOf(0f, 0f, 0f)
        private set
    private var overscrollDimension = 600f

    var target by mutableIntStateOf(Detent.Collapsed.ordinal)
        private set

    /** Holds the detent height until the first snap lands, so the very first frame is correct. */
    private var pendingSnap by mutableStateOf<Float?>(null)

    val height: Float get() = if (dragging) dragHeight else pendingSnap ?: anim.value
    val isDragging: Boolean get() = dragging
    val targetDetent: Detent get() = Detent.entries[target]

    private val springSpec = spring<Float>(
        dampingRatio = SpringSpec.Sheet.dampingFraction,
        stiffness = SpringSpec.Sheet.stiffness,
        visibilityThreshold = 0.5f,
    )

    fun updateDetents(collapsed: Float, medium: Float, large: Float, screenHeight: Float) {
        val changed = detentHeights != listOf(collapsed, medium, large)
        detentHeights = listOf(collapsed, medium, large)
        overscrollDimension = screenHeight * 0.3f
        if (changed && !dragging) {
            val h = detentHeights[target]
            pendingSnap = h
            scope.launch { anim.snapTo(h); if (pendingSnap == h) pendingSnap = null }
        }
    }

    val min get() = detentHeights.first()
    val max get() = detentHeights.last()

    /** 0 at collapsed, 1 at medium. */
    val toMedium: Float get() = progress(detentHeights[0], detentHeights[1])
    /** 0 at medium, 1 at large. */
    val toLarge: Float get() = progress(detentHeights[1], detentHeights[2])

    private fun progress(a: Float, b: Float): Float = if (b <= a) 0f else ((height - a) / (b - a)).coerceIn(0f, 1f)

    fun startDrag() {
        val h = height
        pendingSnap = null
        settleJob?.cancel()
        scope.launch { anim.stop() }
        rawDrag = h
        dragHeight = rawDrag
        dragging = true
    }

    /** @param deltaUp finger movement in px, positive when moving towards the top of the screen. */
    fun drag(deltaUp: Float) {
        if (!dragging) startDrag()
        rawDrag += deltaUp
        dragHeight = when {
            rawDrag > max -> max + rubberBand(rawDrag - max, overscrollDimension)
            rawDrag < min -> min + rubberBand(rawDrag - min, overscrollDimension)
            else -> rawDrag
        }
    }

    /** @param velocityUp px/s, positive when the finger was moving up at release. */
    fun release(velocityUp: Float) {
        val idx = selectDetent(height, velocityUp, detentHeights)
        settle(idx, velocityUp)
    }

    fun animateTo(detent: Detent) = settle(detent.ordinal, 0f)

    private fun settle(index: Int, velocityUp: Float) {
        val from = height
        pendingSnap = null
        dragging = false
        target = index
        settleJob?.cancel()
        settleJob = scope.launch {
            anim.snapTo(from)
            anim.animateTo(detentHeights[index], springSpec, initialVelocity = velocityUp)
        }
    }

    /**
     * Couples a scrolling list inside the sheet to the sheet itself: the sheet expands before the
     * list scrolls, and when the list is at its top a downward drag collapses the sheet.
     */
    val nestedScroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (source == NestedScrollSource.UserInput && dy < 0 && height < max - 0.5f) {
                drag(-dy)
                return Offset(0f, dy)
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (source == NestedScrollSource.UserInput && dy > 0) {
                drag(-dy)
                return Offset(0f, dy)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (dragging) {
                release(-available.y)
                return available
            }
            return Velocity.Zero
        }
    }

    val orientation = Orientation.Vertical
}
