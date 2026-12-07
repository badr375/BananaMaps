package app.bananamaps

import app.bananamaps.map.MapImages
import app.bananamaps.map.MapPalette
import app.bananamaps.map.MapStyle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural checks on the generated MapLibre style. org.json is provided on the JVM test
 * classpath by Android's unit-test stubs only as no-op methods, so we use a real parser
 * (see build.gradle: testImplementation org.json).
 */
class StyleTest {
    @Test fun lightAndDarkHaveIdenticalLayerStructure() {
        val light = JSONObject(MapStyle.build(MapPalette.Light)).getJSONArray("layers")
        val dark = JSONObject(MapStyle.build(MapPalette.Dark)).getJSONArray("layers")
        assertEquals(light.length(), dark.length())
        val ids = HashSet<String>()
        for (i in 0 until light.length()) {
            val id = light.getJSONObject(i).getString("id")
            assertEquals(id, dark.getJSONObject(i).getString("id"))
            assertTrue("duplicate layer id $id", ids.add(id))
        }
        assertTrue(light.length() > 30)
    }

    @Test fun styleUsesOnlyDeclaredSourceAndKnownFonts() {
        val style = JSONObject(MapStyle.build(MapPalette.Light))
        assertEquals(8, style.getInt("version"))
        val layers = style.getJSONArray("layers")
        val fonts = setOf(MapStyle.FONT_REGULAR, MapStyle.FONT_BOLD, MapStyle.FONT_ITALIC)
        for (i in 0 until layers.length()) {
            val l = layers.getJSONObject(i)
            if (l.has("source")) assertEquals(MapStyle.SOURCE, l.getString("source"))
            val layout = l.optJSONObject("layout") ?: continue
            val tf = layout.optJSONArray("text-font") ?: continue
            for (j in 0 until tf.length()) assertTrue(tf.getString(j) in fonts)
        }
    }

    @Test fun poiExpressionCoversEveryCategory() {
        val expr = MapImages.poiIconExpression().toString()
        MapImages.PoiCategory.entries.forEach { assertTrue(expr.contains(it.imageName)) }
    }
}
