package app.bananamaps

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.bananamaps.glass.GlassStyle
import app.bananamaps.glass.LIQUID_GLASS_AGSL
import app.bananamaps.glass.MapBackdrop
import app.bananamaps.glass.liquidGlass
import app.bananamaps.glass.mapBackdropSource
import app.bananamaps.glass.rememberMapBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Automated version of the BM-04 optical acceptance test.
 *
 * A high-contrast stripe pattern plays the role of the moving road network. A glass element
 * with an exaggerated (but physically parameterised) lens is placed over it. We verify that:
 *  1. the AGSL program compiles on the device's GPU stack and every uniform exists;
 *  2. the pattern seen THROUGH the glass is spatially distorted relative to the pattern
 *     outside it (refraction/magnification, not a flat blur);
 *  3. when the pattern moves, the refracted image moves with it on the next frames (live
 *     sampling, no stale snapshot), by the amount the lens model predicts.
 */
@RunWith(AndroidJUnit4::class)
class OpticalGlassTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val testLens = GlassStyle(
        cornerRadius = 40.dp, bezel = 30.dp, depth = 30.dp, magnify = 1.5f, blur = 0.dp,
        tintAmount = 0f, lumaAmount = 0f, saturation = 1f, specular = 0f, rim = 0f, shadow = 0f, dispersion = 0f,
    )

    @Test
    fun shaderCompilesAndAllUniformsExist() {
        assumeTrue("RuntimeShader needs API 33", Build.VERSION.SDK_INT >= 33)
        val s = RuntimeShader(LIQUID_GLASS_AGSL)
        val floats1 = listOf("uRadius", "uLameN", "uLameExtent", "uBezel", "uDepth", "uIor", "uDispersion", "uMagnify",
            "uLumaAmount", "uSaturation", "uSpecular", "uRim", "uShadow", "uShadowRadius", "uPress", "uDark")
        floats1.forEach { s.setFloatUniform(it, 1f) }
        listOf("uOrigin", "uSize", "uLumaBand", "uLight", "uShadowOffset", "uTouch").forEach { s.setFloatUniform(it, 1f, 1f) }
        s.setFloatUniform("uTint", 1f, 1f, 1f, 0f)
    }

    @Test
    fun refractionDistortsAndFollowsMovingContent() {
        assumeTrue("Optical glass needs API 33", Build.VERSION.SDK_INT >= 33)
        var phase by mutableFloatStateOf(0f)
        lateinit var backdrop: MapBackdrop
        val periodPx = 36f

        rule.setContent {
            backdrop = rememberMapBackdrop()
            Box(Modifier.fillMaxSize().testTag("root")) {
                Canvas(Modifier.fillMaxSize().mapBackdropSource(backdrop)) {
                    drawRect(Color.White)
                    var x = -periodPx + (phase % periodPx)
                    while (x < size.width) {
                        drawRect(Color.Black, Offset(x, 0f), Size(periodPx / 2, size.height))
                        x += periodPx
                    }
                }
                Box(
                    Modifier.align(Alignment.Center).size(260.dp, 140.dp)
                        .liquidGlass(backdrop, style = { testLens }),
                )
            }
        }
        rule.waitForIdle()
        val before = capture("optical_before")

        val cy = before.height / 2
        val cx = before.width / 2
        val outside = row(before, cy, 0, before.width / 6)
        val inside = row(before, cy, cx - 120, cx + 120)

        val tOut = transitions(outside).toDouble() / outside.size
        val tIn = transitions(inside).toDouble() / inside.size
        // Magnification 1.5 → inside transitions per px ≈ outside / 1.5.
        val ratio = tOut / tIn
        assertTrue("glass must magnify the stripes (ratio=$ratio, out=$tOut in=$tIn)", ratio in 1.3..1.7)

        // Move the "map" by 10 px and notify like the TextureView hook does.
        val shift = 10f
        rule.runOnIdle {
            phase = shift
            backdrop.onContentInvalidated()
        }
        rule.waitForIdle()
        val after = capture("optical_after")

        val insideAfter = row(after, cy, cx - 120, cx + 120)
        // Search windows stay below half a stripe period, otherwise a periodic pattern aliases
        // (a +10 px shift is indistinguishable from 10 − period).
        val measured = bestShift(inside, insideAfter, maxLag = (periodPx * 1.5f / 2f).toInt() - 1)
        // Content moved +10 px under a 1.5× lens → the image inside moves ≈ +15 px.
        assertEquals("refracted image must follow the moving content", shift * 1.5, measured.toDouble(), 3.0)
        val outsideAfter = row(after, cy, 0, before.width / 6)
        assertEquals("unrefracted image moves 1:1", shift.toDouble(), bestShift(outside, outsideAfter, (periodPx / 2f).toInt() - 1).toDouble(), 2.0)
    }

    private fun capture(name: String): Bitmap {
        val bmp = rule.onNodeWithTag("root").captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("test-screenshots")!!
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }

    private fun row(b: Bitmap, y: Int, x0: Int, x1: Int): IntArray =
        IntArray(x1 - x0) { i -> val c = b.getPixel(x0 + i, y); ((c shr 16 and 0xFF) + (c shr 8 and 0xFF) + (c and 0xFF)) / 3 }

    private fun transitions(r: IntArray): Int {
        var n = 0
        for (i in 1 until r.size) if ((r[i] > 127) != (r[i - 1] > 127)) n++
        return n
    }

    /** Integer lag minimising the mean absolute difference between [a] shifted and [b]. */
    private fun bestShift(a: IntArray, b: IntArray, maxLag: Int): Int {
        var best = 0
        var bestErr = Double.MAX_VALUE
        for (lag in -maxLag..maxLag) {
            var err = 0.0
            var n = 0
            for (i in maxLag until a.size - maxLag) {
                err += abs(a[i] - b[i + lag]); n++
            }
            val e = err / n
            if (e < bestErr) { bestErr = e; best = lag }
        }
        return best
    }
}
