package app.bananamaps.glass

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

// =====================================================================================
//  Backdrop: a GPU-side handle on the live map image.
// =====================================================================================

/**
 * Holds a Compose [GraphicsLayer] (an hwui RenderNode) into which the map composable records
 * its own drawing every frame. Because MapLibre runs in TextureView mode, that recording is a
 * single "draw texture layer" op referencing the map's latest GL frame — no pixels are copied.
 * Glass elements draw this node again, inside their own effect layer.
 */
@Stable
class MapBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var positionInRoot: Offset = Offset.Zero
    private val listeners = ArrayList<() -> Unit>(8)

    /** Number of map frames delivered so far (for the performance HUD). */
    var contentFrames: Long = 0L
        private set

    internal fun addListener(l: () -> Unit) { listeners += l }
    internal fun removeListener(l: () -> Unit) { listeners -= l }

    /** Called on the main thread when the map texture has a new frame. */
    fun onContentInvalidated() {
        contentFrames++
        for (i in listeners.indices) listeners[i]()
    }
}

@Composable
fun rememberMapBackdrop(): MapBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { MapBackdrop(layer) }
}

/** Apply to the map composable: records it into [backdrop] and draws it normally. */
fun Modifier.mapBackdropSource(backdrop: MapBackdrop): Modifier = this then BackdropSourceElement(backdrop)

private data class BackdropSourceElement(val backdrop: MapBackdrop) : ModifierNodeElement<BackdropSourceNode>() {
    override fun create() = BackdropSourceNode(backdrop)
    override fun update(node: BackdropSourceNode) { node.backdrop = backdrop }
    override fun InspectorInfo.inspectableProperties() { name = "mapBackdropSource" }
}

private class BackdropSourceNode(var backdrop: MapBackdrop) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun ContentDrawScope.draw() {
        val layer = backdrop.layer
        layer.record { this@draw.drawContent() }
        drawLayer(layer)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        backdrop.positionInRoot = coordinates.positionInRoot()
    }
}

// =====================================================================================
//  Material description
// =====================================================================================

/**
 * Physical and perceptual parameters of one glass material. Values are ESTIMATES chosen to match
 * public iOS 26/27 material demos by eye; see docs/LIQUID_GLASS.md. They are not Apple values.
 */
@Immutable
data class GlassStyle(
    val cornerRadius: Dp,
    val bezel: Dp = 14.dp,
    val depth: Dp = 18.dp,
    val ior: Float = 1.52f,
    val dispersion: Float = 1.0f,
    val magnify: Float = 1.06f,
    val blur: Dp = 2.dp,
    val tint: Color = Color.White,
    val tintAmount: Float = 0.10f,
    val lumaLo: Float = 0.70f,
    val lumaHi: Float = 1.0f,
    val lumaAmount: Float = 0.60f,
    val saturation: Float = 1.35f,
    val specular: Float = 0.30f,
    val rim: Float = 0.55f,
    val shadow: Float = 0.16f,
    val shadowRadius: Dp = 14.dp,
    val shadowOffsetY: Dp = 4.dp,
    val dark: Boolean = false,
    /** Colour used when the optical path is unavailable (API < 33, shader failure). */
    val fallback: Color = Color(0xF2F6F6F8),
) {
    companion object {
        fun control(dark: Boolean, radius: Dp = 1000.dp) = if (!dark) {
            // Emulator review: saturation > 1.2 turned water-backed glass cyan; keep vibrancy mild.
            GlassStyle(cornerRadius = radius, saturation = 1.08f, tintAmount = 0.16f, lumaLo = 0.74f)
        } else {
            GlassStyle(
                cornerRadius = radius, tint = Color(0xFF1C1C1E), tintAmount = 0.22f,
                lumaLo = 0.04f, lumaHi = 0.30f, lumaAmount = 0.70f, saturation = 1.08f,
                specular = 0.22f, rim = 0.40f, shadow = 0.30f, dark = true, fallback = Color(0xF22C2C2E),
            )
        }

        /** The search sheet: thicker diffusion; [opacity] 0..1 grows as the sheet expands. */
        fun sheet(dark: Boolean, radius: Dp, opacity: Float) = if (!dark) {
            GlassStyle(
                cornerRadius = radius, bezel = 18.dp, depth = 18.dp, magnify = 1.0f, blur = 22.dp,
                tint = Color(0xFFF7F7F9), tintAmount = 0.48f + 0.42f * opacity,
                lumaLo = 0.82f, lumaHi = 1.0f, lumaAmount = 0.80f, saturation = 1.05f,
                specular = 0.20f, rim = 0.50f, shadow = 0.14f, shadowRadius = 20.dp, shadowOffsetY = 2.dp,
            )
        } else {
            GlassStyle(
                cornerRadius = radius, bezel = 18.dp, depth = 18.dp, magnify = 1.0f, blur = 22.dp,
                tint = Color(0xFF1C1C1E), tintAmount = 0.45f + 0.45f * opacity,
                lumaLo = 0.03f, lumaHi = 0.22f, lumaAmount = 0.80f, saturation = 1.05f,
                specular = 0.16f, rim = 0.38f, shadow = 0.32f, shadowRadius = 20.dp, shadowOffsetY = 2.dp,
                dark = true, fallback = Color(0xF21C1C1E),
            )
        }
    }
}

/** Interaction inputs animated by the owner (see GlassPress). */
@Stable
interface GlassInteraction {
    val press: Float
    val touch: Offset
}

object NoInteraction : GlassInteraction {
    override val press = 0f
    override val touch = Offset.Zero
}

/** Global switch for A/B comparison and reduced-transparency accessibility mode. */
object GlassSettings {
    @Volatile var opticalEnabled: Boolean = true
    /** Set when the AGSL program failed to compile on this device. */
    @Volatile var shaderError: String? = null
}

// =====================================================================================
//  The glass modifier
// =====================================================================================

/**
 * Draws optical Liquid Glass behind this element's content.
 *
 * Content (text, icons) is drawn AFTER the glass layer with no effect applied, so it stays
 * pixel-sharp. The glass itself re-renders whenever the map produces a frame, whenever this
 * element moves relative to the map, and whenever [style] or [interaction] change.
 */
fun Modifier.liquidGlass(
    backdrop: MapBackdrop,
    style: () -> GlassStyle,
    interaction: GlassInteraction = NoInteraction,
): Modifier = this then LiquidGlassElement(backdrop, style, interaction)

private data class LiquidGlassElement(
    val backdrop: MapBackdrop,
    val style: () -> GlassStyle,
    val interaction: GlassInteraction,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(backdrop, style, interaction)
    override fun update(node: LiquidGlassNode) = node.update(backdrop, style, interaction)
    override fun InspectorInfo.inspectableProperties() { name = "liquidGlass" }
}

private class LiquidGlassNode(
    var backdrop: MapBackdrop,
    var style: () -> GlassStyle,
    var interaction: GlassInteraction,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null
    private var program: Any? = null // RuntimeShader on API 33+
    private var effectKey: EffectKey? = null
    private val invalidator: () -> Unit = { invalidateDraw() }
    private var lastPos = Offset.Unspecified

    fun update(b: MapBackdrop, s: () -> GlassStyle, i: GlassInteraction) {
        if (b !== backdrop) {
            if (isAttached) { backdrop.removeListener(invalidator); b.addListener(invalidator) }
            backdrop = b
        }
        style = s
        interaction = i
        effectKey = null
        invalidateDraw()
    }

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
        backdrop.addListener(invalidator)
    }

    override fun onDetach() {
        backdrop.removeListener(invalidator)
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        effectKey = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val p = coordinates.positionInRoot()
        if (p != lastPos) { lastPos = p; invalidateDraw() }
    }

    override fun ContentDrawScope.draw() {
        val s = style()
        val press = interaction.press
        val touch = interaction.touch
        val l = layer
        val optical = Build.VERSION.SDK_INT >= 33 && GlassSettings.opticalEnabled && GlassSettings.shaderError == null && l != null

        if (optical) {
            drawOptical(l!!, s, press, touch)
        } else {
            drawFallback(s)
        }
        drawContent()
    }

    private fun ContentDrawScope.drawFallback(s: GlassStyle) {
        val r = s.cornerRadius.toPx()
        val path = continuousRectPath(size, r, ContinuousRoundedShape.LAME_N, ContinuousRoundedShape.LAME_EXTENT)
        drawPath(path, s.fallback)
    }

    @RequiresApi(33)
    private fun ContentDrawScope.drawOptical(l: GraphicsLayer, s: GlassStyle, press: Float, touch: Offset) {
        val shader = (program as? RuntimeShader) ?: createProgram() ?: run { drawFallback(s); return }

        val shadowR = s.shadowRadius.toPx()
        val shadowY = s.shadowOffsetY.toPx()
        val depth = s.depth.toPx()
        val pad = ceil(max(shadowR + abs(shadowY), depth) + 4f)
        val w = size.width
        val h = size.height
        val layerSize = IntSize(ceil(w + 2 * pad).toInt(), ceil(h + 2 * pad).toInt())
        if (layerSize.width <= 0 || layerSize.height <= 0) return

        val key = EffectKey(s, press, touch, w, h, pad)
        if (key != effectKey) {
            effectKey = key
            configure(shader, s, press, touch, w, h, pad)
            val blurPx = s.blur.toPx()
            val shaderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
            val effect = if (blurPx >= 0.5f) {
                android.graphics.RenderEffect.createChainEffect(
                    shaderEffect,
                    android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP),
                )
            } else shaderEffect
            l.renderEffect = effect.asComposeRenderEffect()
        }

        val coords = requireLayoutCoordinates()
        val pos = coords.positionInRoot() - backdrop.positionInRoot
        val source = backdrop.layer
        l.clip = true
        l.record(layerSize) {
            translate(pad - pos.x, pad - pos.y) { drawLayer(source) }
        }
        translate(-pad, -pad) { drawLayer(l) }
    }

    @RequiresApi(33)
    private fun createProgram(): RuntimeShader? = try {
        RuntimeShader(LIQUID_GLASS_AGSL).also { program = it }
    } catch (t: Throwable) {
        Log.e("LiquidGlass", "AGSL compile failed; using fallback material", t)
        GlassSettings.shaderError = t.message ?: t.javaClass.simpleName
        null
    }

    @RequiresApi(33)
    private fun ContentDrawScope.configure(sh: RuntimeShader, s: GlassStyle, press: Float, touch: Offset, w: Float, h: Float, pad: Float) {
        val radius = minOf(s.cornerRadius.toPx(), minOf(w, h) / 2f / ContinuousRoundedShape.LAME_EXTENT)
        sh.setFloatUniform("uOrigin", pad, pad)
        sh.setFloatUniform("uSize", w, h)
        sh.setFloatUniform("uRadius", radius)
        sh.setFloatUniform("uLameN", ContinuousRoundedShape.LAME_N)
        sh.setFloatUniform("uLameExtent", ContinuousRoundedShape.LAME_EXTENT)
        sh.setFloatUniform("uBezel", minOf(s.bezel.toPx(), minOf(w, h) / 2f))
        sh.setFloatUniform("uDepth", s.depth.toPx())
        sh.setFloatUniform("uIor", s.ior)
        sh.setFloatUniform("uDispersion", s.dispersion)
        sh.setFloatUniform("uMagnify", s.magnify)
        sh.setFloatUniform("uTint", s.tint.red, s.tint.green, s.tint.blue, s.tintAmount.coerceIn(0f, 1f))
        sh.setFloatUniform("uLumaBand", s.lumaLo, s.lumaHi)
        sh.setFloatUniform("uLumaAmount", s.lumaAmount)
        sh.setFloatUniform("uSaturation", s.saturation)
        // Light from the upper left, the conventional key light for iOS materials.
        sh.setFloatUniform("uLight", -0.6f, -0.8f)
        sh.setFloatUniform("uSpecular", s.specular)
        sh.setFloatUniform("uRim", s.rim)
        sh.setFloatUniform("uShadow", s.shadow)
        sh.setFloatUniform("uShadowRadius", s.shadowRadius.toPx())
        sh.setFloatUniform("uShadowOffset", 0f, s.shadowOffsetY.toPx())
        sh.setFloatUniform("uPress", press)
        sh.setFloatUniform("uTouch", touch.x, touch.y)
        sh.setFloatUniform("uDark", if (s.dark) 1f else 0f)
    }

    private data class EffectKey(val s: GlassStyle, val press: Float, val touch: Offset, val w: Float, val h: Float, val pad: Float)
}
