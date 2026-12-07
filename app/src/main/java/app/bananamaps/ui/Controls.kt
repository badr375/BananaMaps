package app.bananamaps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bananamaps.glass.GlassStyle
import app.bananamaps.glass.MapBackdrop
import app.bananamaps.glass.glassPressable
import app.bananamaps.glass.liquidGlass
import app.bananamaps.glass.rememberGlassPressState
import app.bananamaps.map.TrackingMode
import app.bananamaps.sheet.Glyph
import kotlin.math.cos
import kotlin.math.sin

/** Width of the floating control column (estimate pending BM-01 measurements). */
val ControlWidth = 46.dp
private val ButtonHeight = 46.dp

/**
 * Two stacked controls sharing one glass capsule: map options and the location button.
 * Each half has its own press state so the material reacts under the finger.
 */
@Composable
fun MapControlStack(
    backdrop: MapBackdrop,
    dark: Boolean,
    tracking: TrackingMode,
    locationAvailable: Boolean,
    onMapOptions: () -> Unit,
    onLocation: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBmColors.current
    val topPress = rememberGlassPressState()
    val bottomPress = rememberGlassPressState()
    // One capsule, but the press of either half drives the shared material.
    val lowerHalfY = with(androidx.compose.ui.platform.LocalDensity.current) { (ButtonHeight + 0.5.dp).toPx() }
    val shared = androidx.compose.runtime.remember(topPress, bottomPress, lowerHalfY) {
        object : app.bananamaps.glass.GlassInteraction {
            override val press: Float get() = maxOf(topPress.press, bottomPress.press)
            override val touch: Offset
                get() = if (topPress.press >= bottomPress.press) topPress.touch else bottomPress.touch + Offset(0f, lowerHalfY)
        }
    }
    Column(
        modifier
            .width(ControlWidth)
            .liquidGlass(backdrop, style = { GlassStyle.control(dark) }, interaction = shared),
    ) {
        Box(
            Modifier.fillMaxWidth().height(ButtonHeight)
                .glassPressable(topPress, onLongPress = onLongPress, onClick = onMapOptions)
                .semantics { contentDescription = "Map options"; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(BmIcons.Map, colors.controlGlyph, 21.dp, Modifier.graphicsLayer { scaleX = 1f + 0.06f * topPress.press; scaleY = scaleX })
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator.copy(alpha = 0.35f)))
        Box(
            Modifier.fillMaxWidth().height(ButtonHeight)
                .glassPressable(bottomPress, onClick = onLocation)
                .semantics {
                    contentDescription = when (tracking) {
                        TrackingMode.None -> "Show my location"
                        TrackingMode.Follow -> "Following location. Tap for heading"
                        TrackingMode.FollowHeading -> "Following heading"
                    }
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            val icon = if (tracking == TrackingMode.None) BmIcons.Location else BmIcons.LocationFill
            val tint = when {
                !locationAvailable && tracking == TrackingMode.None -> colors.controlGlyph
                tracking == TrackingMode.None -> colors.controlGlyph
                else -> colors.tint
            }
            Box(Modifier.graphicsLayer { scaleX = 1f + 0.06f * bottomPress.press; scaleY = scaleX }) {
                Glyph(icon, tint, 20.dp)
                if (tracking == TrackingMode.FollowHeading) {
                    // Heading mode: a small beam above the arrow.
                    Canvas(Modifier.size(20.dp)) {
                        drawArc(tint.copy(alpha = 0.5f), 225f, 90f, useCenter = false,
                            topLeft = Offset(-6f, -6f), size = androidx.compose.ui.geometry.Size(size.width + 12f, size.height + 12f),
                            style = Stroke(width = 3f))
                    }
                }
            }
        }
    }
}

/** Small round glass button (3D / 2D). */
@Composable
fun GlassRoundButton(
    backdrop: MapBackdrop,
    dark: Boolean,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBmColors.current
    val press = rememberGlassPressState()
    Box(
        modifier
            .size(ControlWidth)
            .liquidGlass(backdrop, style = { GlassStyle.control(dark) }, interaction = press)
            .glassPressable(press, onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = LocalBmType.current.subhead.copy(color = colors.controlGlyph, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        )
    }
}

/**
 * Compass: shown only while the map is rotated. A north-pointing red needle and an "N" that
 * counter-rotate with the camera bearing; tap to animate back to north.
 */
@Composable
fun GlassCompass(
    backdrop: MapBackdrop,
    dark: Boolean,
    bearing: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBmColors.current
    val press = rememberGlassPressState()
    val red = colors.red
    val tick = colors.controlGlyph
    Box(
        modifier
            .size(ControlWidth)
            .liquidGlass(backdrop, style = { GlassStyle.control(dark) }, interaction = press)
            .glassPressable(press, onClick = onClick)
            .semantics { contentDescription = "Compass. Tap to face north"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(ControlWidth)) {
            val c = center
            val r = size.minDimension / 2f
            rotate(-bearing(), c) {
                // Minor ticks every 30°, major at the cardinal points.
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0 - 90.0)
                    val major = i % 3 == 0
                    val r0 = r * (if (major) 0.70f else 0.76f)
                    val r1 = r * 0.84f
                    drawLine(
                        tick.copy(alpha = if (major) 0.9f else 0.45f),
                        Offset(c.x + r0 * cos(a).toFloat(), c.y + r0 * sin(a).toFloat()),
                        Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                        strokeWidth = if (major) 2.2f else 1.4f,
                    )
                }
                // North needle (red) and south needle (neutral).
                val n = Path().apply {
                    moveTo(c.x, c.y - r * 0.62f); lineTo(c.x + r * 0.13f, c.y); lineTo(c.x - r * 0.13f, c.y); close()
                }
                val s = Path().apply {
                    moveTo(c.x, c.y + r * 0.62f); lineTo(c.x + r * 0.13f, c.y); lineTo(c.x - r * 0.13f, c.y); close()
                }
                drawPath(n, red)
                drawPath(s, tick.copy(alpha = 0.35f))
            }
        }
        BasicText(
            "N",
            Modifier.graphicsLayer {
                val a = Math.toRadians(-bearing().toDouble() - 90.0)
                val rr = 11.dp.toPx()
                translationX = (rr * cos(a)).toFloat()
                translationY = (rr * sin(a)).toFloat() - 0f
            },
            style = LocalBmType.current.caption2.copy(color = colors.label, fontWeight = FontWeight.Bold, fontSize = 9.sp),
        )
    }
}

@Suppress("unused")
private val Transparent = Color.Transparent
