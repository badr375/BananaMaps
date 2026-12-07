package app.bananamaps.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import app.bananamaps.motion.SpringSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Press state for a glass control. The value is driven by an under-damped spring
 * ([SpringSpec.GlassPress]) so the material swells and settles with a single soft wobble.
 */
@Stable
class GlassPressState(private val scope: CoroutineScope) : GlassInteraction {
    private val anim = Animatable(0f)
    override val press: Float get() = anim.value
    override var touch: Offset by mutableStateOf(Offset.Zero)
        private set

    private val spec = spring<Float>(
        dampingRatio = SpringSpec.GlassPress.dampingFraction,
        stiffness = SpringSpec.GlassPress.stiffness,
    )

    fun down(at: Offset) {
        touch = at
        scope.launch { anim.animateTo(1f, spec) }
    }

    fun up() {
        scope.launch { anim.animateTo(0f, spec) }
    }
}

@Composable
fun rememberGlassPressState(): GlassPressState {
    val scope = rememberCoroutineScope()
    return remember { GlassPressState(scope) }
}

/** Tap handling that feeds [state] so the glass reacts to the finger. */
fun Modifier.glassPressable(
    state: GlassPressState,
    enabled: Boolean = true,
    onLongPress: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = if (!enabled) this else this.pointerInput(state, onClick, onLongPress) {
    detectTapGestures(
        onPress = { offset ->
            state.down(offset)
            tryAwaitRelease()
            state.up()
        },
        onLongPress = onLongPress?.let { cb -> { _: Offset -> cb() } },
        onTap = { onClick() },
    )
}
