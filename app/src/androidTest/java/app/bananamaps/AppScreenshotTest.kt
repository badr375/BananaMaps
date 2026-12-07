package app.bananamaps

import android.content.Context
import android.graphics.Bitmap
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * End-to-end smoke test on an emulator: launches the real app, waits for live tiles, drives the
 * sheet through its detents and records screenshots in light and dark appearance. Screenshots
 * are pulled by CI and attached to the workflow run as visual-progress evidence.
 *
 * These are EMULATOR images (SwiftShader GPU). They are not representative of S24 colour,
 * frame rate or glass quality.
 */
@RunWith(AndroidJUnit4::class)
class AppScreenshotTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instr)
    private val ctx: Context = instr.targetContext

    @Before
    fun reset() {
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun shot(name: String) {
        val dir = ctx.getExternalFilesDir("test-screenshots")!!
        val bmp: Bitmap = instr.uiAutomation.takeScreenshot()
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun runIn(appearance: Appearance, prefix: String) {
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putInt("appearance", appearance.ordinal).commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Tiles over the network on a software GPU: give them time.
            Thread.sleep(14_000)
            var texture: TextureView? = null
            scenario.onActivity { a -> texture = findTexture(a.window.decorView) }
            assertNotNull("MapLibre must run in TextureView mode for optical glass", texture)
            shot("${prefix}_1_home")

            val w = device.displayWidth
            val h = device.displayHeight
            // Pan the map so roads move under the glass controls.
            device.swipe(w / 2, h / 3, w / 2 - w / 4, h / 3 + h / 10, 40)
            Thread.sleep(2500)
            shot("${prefix}_2_panned")

            // Drag the sheet up to the medium detent.
            device.swipe(w / 2, h - 120, w / 2, (h * 0.55).toInt(), 30)
            Thread.sleep(1500)
            shot("${prefix}_3_sheet_medium")

            // Fling to large.
            device.swipe(w / 2, (h * 0.56).toInt(), w / 2, h / 6, 8)
            Thread.sleep(1500)
            shot("${prefix}_4_sheet_large")

            device.pressBack()
            Thread.sleep(1500)
            shot("${prefix}_5_collapsed_again")
        }
    }

    @Test fun lightAppearance() = runIn(Appearance.Light, "light")

    @Test fun darkAppearance() = runIn(Appearance.Dark, "dark")

    private fun findTexture(v: View): TextureView? {
        if (v is TextureView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findTexture(v.getChildAt(i))?.let { return it }
        return null
    }
}
