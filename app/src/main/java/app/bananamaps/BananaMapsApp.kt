package app.bananamaps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.bananamaps.glass.ContinuousRoundedShape
import app.bananamaps.glass.GlassSettings
import app.bananamaps.glass.GlassStyle
import app.bananamaps.glass.MapBackdrop
import app.bananamaps.glass.liquidGlass
import app.bananamaps.glass.mapBackdropSource
import app.bananamaps.glass.rememberMapBackdrop
import app.bananamaps.motion.smoothstep
import app.bananamaps.perf.FrameStats
import app.bananamaps.sheet.SearchSheet
import app.bananamaps.ui.ControlWidth
import app.bananamaps.ui.GlassCompass
import app.bananamaps.ui.GlassRoundButton
import app.bananamaps.ui.LocalBmColors
import app.bananamaps.ui.LocalBmType
import app.bananamaps.ui.MapControlStack
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BananaMapsScreen(
    state: AppState,
    dark: Boolean,
    uiFrameStats: FrameStats,
    onLocationButton: () -> Unit,
    onOpenSettings: () -> Unit,
    onHaptic: () -> Unit,
) {
    val backdrop = rememberMapBackdrop()
    val density = LocalDensity.current
    val colors = LocalBmColors.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }

    GlassSettings.opticalEnabled = state.opticalGlass

    BoxWithConstraints(Modifier.fillMaxSize().background(if (dark) Color(0xFF232528) else Color(0xFFF3F1EC))) {
        val screenH = constraints.maxHeight.toFloat()
        with(density) {
            val collapsed = (navBottom + 8.dp + 14.dp + 44.dp + 10.dp).toPx()
            val medium = screenH * 0.46f
            val large = screenH - (statusTop + 10.dp).toPx()
            state.sheet.updateDetents(collapsed, medium, large, screenH)
        }

        // ---- the live map (recorded into the glass backdrop) ---------------------------------
        MapHost(state, backdrop)

        // Top scroll-edge treatment so the status bar stays legible over busy map areas.
        Box(
            Modifier.fillMaxWidth().height(statusTop + 18.dp).background(
                Brush.verticalGradient(
                    listOf(
                        (if (dark) Color(0xFF1C1D20) else Color(0xFFF7F6F2)).copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                ),
            ),
        )

        // ---- floating controls -------------------------------------------------------------
        // Visibility follows the sheet: fully visible when collapsed, gone by the medium detent.
        val controlsAlpha = { 1f - smoothstep(0.15f, 0.75f, state.sheet.toMedium) }
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = statusTop + 8.dp, end = 10.dp)
                .graphicsLayer {
                    val a = controlsAlpha()
                    alpha = a
                    val s = 0.92f + 0.08f * a
                    scaleX = s; scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                },
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MapControlStack(
                backdrop = backdrop,
                dark = dark,
                tracking = state.map.tracking,
                locationAvailable = state.map.locationActive,
                onMapOptions = { state.optionsOpen = !state.optionsOpen },
                onLocation = onLocationButton,
                onLongPress = { onHaptic(); state.chooseHud(!state.showHud) },
            )
            AnimatedVisibility(
                visible = state.map.zoom >= 15.0,
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
            ) {
                GlassRoundButton(
                    backdrop, dark,
                    label = if (state.map.pitch > 5) "2D" else "3D",
                    description = if (state.map.pitch > 5) "Switch to 2D" else "Switch to 3D",
                    onClick = { state.map.togglePitch() },
                )
            }
            AnimatedVisibility(
                visible = abs(normalizeBearing(state.map.bearing)) > 0.8 || state.map.pitch > 5,
                enter = fadeIn() + scaleIn(initialScale = 0.7f),
                exit = fadeOut() + scaleOut(targetScale = 0.7f),
            ) {
                GlassCompass(backdrop, dark, bearing = { state.map.bearing.toFloat() }, onClick = { state.map.resetNorth() })
            }
        }

        // ---- legal / attribution (always visible above the collapsed sheet) ------------------
        BasicText(
            "© OpenStreetMap",
            Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(16.dp.roundToPx(), -(state.sheet.height + 6.dp.toPx()).roundToInt()) }
                .graphicsLayer { alpha = controlsAlpha() }
                .clickable { state.sheet.animateTo(app.bananamaps.sheet.Detent.Large) },
            style = LocalBmType.current.caption2.copy(
                color = colors.secondaryLabel,
                // Halo keeps the attribution legible over labels and roads (map-label convention).
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = if (dark) Color(0xE6000000) else Color(0xF2FFFFFF), blurRadius = 6f,
                ),
            ),
        )

        // ---- search sheet ----------------------------------------------------------------------
        SearchSheet(state.sheet, state, backdrop, dark, bottomInset = navBottom)

        // ---- map options popover ---------------------------------------------------------------
        if (state.optionsOpen) {
            Box(Modifier.fillMaxSize().clickable(indication = null, interactionSource = null) { state.optionsOpen = false })
            MapOptionsPanel(
                state, backdrop, dark,
                Modifier.align(Alignment.TopEnd).padding(top = statusTop + 8.dp, end = 10.dp + ControlWidth + 10.dp),
            )
        }

        // ---- location notice ---------------------------------------------------------------------
        state.locationNotice?.let { notice ->
            LocationNoticeCard(notice, backdrop, dark, onOpenSettings = onOpenSettings, onDismiss = { state.locationNotice = null },
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 36.dp))
        }

        // ---- toast ----------------------------------------------------------------------------------
        state.toast?.let { msg ->
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = statusTop + 12.dp)
                    .liquidGlass(backdrop, style = { GlassStyle.control(dark, 22.dp) })
                    .padding(horizontal = 18.dp, vertical = 11.dp),
            ) { BasicText(msg, style = LocalBmType.current.subhead.copy(color = colors.label)) }
        }

        if (state.showHud) {
            PerfHud(state, backdrop, uiFrameStats, Modifier.align(Alignment.TopStart).padding(top = statusTop + 8.dp, start = 10.dp))
        }
    }
}

fun normalizeBearing(b: Double): Double {
    var x = b % 360.0
    if (x > 180) x -= 360
    if (x < -180) x += 360
    return x
}

@Composable
private fun MapHost(state: AppState, backdrop: MapBackdrop) {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    AndroidView(
        factory = { ctx -> state.map.createView(ctx, lifecycle, onContentFrame = backdrop::onContentInvalidated) },
        modifier = Modifier.fillMaxSize().mapBackdropSource(backdrop),
    )
}

@Composable
private fun MapOptionsPanel(state: AppState, backdrop: MapBackdrop, dark: Boolean, modifier: Modifier) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    Column(
        modifier
            .widthIn(min = 230.dp, max = 260.dp)
            .liquidGlass(backdrop, style = { GlassStyle.control(dark, 24.dp).copy(tintAmount = if (dark) 0.5f else 0.45f, blur = 8.dp) })
            .padding(vertical = 8.dp),
    ) {
        BasicText("Map", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = type.headline.copy(color = colors.label))
        OptionRow("Explore", selected = true, detail = "Standard map") {}
        Divider()
        BasicText("Appearance", Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp), style = type.footnote.copy(color = colors.secondaryLabel))
        Appearance.entries.forEach { a ->
            OptionRow(
                when (a) { Appearance.System -> "Automatic"; Appearance.Light -> "Light"; Appearance.Dark -> "Dark" },
                selected = state.appearance == a,
            ) { state.chooseAppearance(a) }
        }
        Divider()
        OptionRow("Optical Liquid Glass", selected = state.opticalGlass,
            detail = GlassSettings.shaderError?.let { "Unavailable: shader error" }
                ?: if (android.os.Build.VERSION.SDK_INT < 33) "Needs Android 13" else if (state.opticalGlass) "On" else "Reduced transparency") {
            state.chooseOptical(!state.opticalGlass)
        }
        OptionRow("Performance HUD", selected = state.showHud, detail = if (state.showHud) "On" else "Off") { state.chooseHud(!state.showHud) }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(0.5.dp).background(LocalBmColors.current.separator))
}

@Composable
private fun OptionRow(title: String, selected: Boolean, detail: String? = null, onClick: () -> Unit) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = type.body.copy(color = colors.label))
            if (detail != null) BasicText(detail, style = type.footnote.copy(color = colors.secondaryLabel))
        }
        if (selected) BasicText("✓", style = type.headline.copy(color = colors.tint))
    }
}

@Composable
private fun LocationNoticeCard(
    notice: LocationNotice,
    backdrop: MapBackdrop,
    dark: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier,
) {
    val colors = LocalBmColors.current
    val type = LocalBmType.current
    val (title, body) = when (notice) {
        LocationNotice.Denied -> "Location Not Allowed" to "Banana Maps can show where you are on the map once you allow location access."
        LocationNotice.PermanentlyDenied -> "Location Access Is Off" to "To show your location, allow location access for Banana Maps in Settings."
        LocationNotice.ServicesOff -> "Location Services Are Off" to "Turn on Location in your phone’s quick settings to see where you are."
    }
    Column(
        modifier
            .liquidGlass(backdrop, style = { GlassStyle.control(dark, 26.dp).copy(tintAmount = if (dark) 0.6f else 0.6f, blur = 10.dp) })
            .padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(title, Modifier.padding(horizontal = 20.dp), style = type.headline.copy(color = colors.label))
        Spacer(Modifier.height(6.dp))
        BasicText(body, Modifier.padding(horizontal = 20.dp), style = type.footnote.copy(color = colors.label, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
        Row(Modifier.fillMaxWidth().height(46.dp)) {
            Box(Modifier.weight(1f).fillMaxSize().clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                BasicText("Not Now", style = type.body.copy(color = colors.tint))
            }
            if (notice != LocationNotice.Denied) {
                Box(Modifier.width(0.5.dp).fillMaxSize().background(colors.separator))
                Box(Modifier.weight(1f).fillMaxSize().clickable { onDismiss(); onOpenSettings() }, contentAlignment = Alignment.Center) {
                    BasicText("Settings", style = type.headline.copy(color = colors.tint))
                }
            }
        }
    }
}

/** Live frame statistics for on-device testing (long-press the map button, or Map ▸ Performance HUD). */
@Composable
private fun PerfHud(state: AppState, backdrop: MapBackdrop, ui: FrameStats, modifier: Modifier) {
    val text by produceState("…", state, ui) {
        while (true) {
            val u = ui.snapshot()
            val m = state.map.frameStats.snapshot()
            val budget = 1000.0 / currentRefreshRate
            value = buildString {
                append("Display %.0f Hz  budget %.2f ms\n".format(currentRefreshRate, budget))
                append("UI   p50 %.1f  p95 %.1f  p99 %.1f  n=%d\n".format(u.p50, u.p95, u.p99, u.count))
                append("     over budget: %d\n".format(ui.overBudget(budget)))
                append("MAP  p50 %.1f  p95 %.1f  p99 %.1f  n=%d\n".format(m.p50, m.p95, m.p99, m.count))
                append("glass frames: %d  optical: %s\n".format(backdrop.contentFrames,
                    when {
                        GlassSettings.shaderError != null -> "ERROR"
                        android.os.Build.VERSION.SDK_INT < 33 -> "n/a (API<33)"
                        state.opticalGlass -> "on"
                        else -> "off"
                    }))
                append("zoom %.2f  bearing %.0f°  pitch %.0f°".format(state.map.zoom, state.map.bearing, state.map.pitch))
            }
            delay(500)
        }
    }
    Box(
        modifier
            .clip(ContinuousRoundedShape(12.dp))
            .background(Color(0xCC000000))
            .padding(10.dp),
    ) {
        BasicText(text, style = LocalBmType.current.caption.copy(color = Color(0xFF7CFC9A), fontFamily = FontFamily.Monospace, fontSize = 10.sp))
    }
}

/** Updated by MainActivity from the current display mode. */
@Volatile
var currentRefreshRate: Float = 60f
