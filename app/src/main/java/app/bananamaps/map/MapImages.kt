package app.bananamaps.map

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import org.json.JSONArray

/**
 * Runtime-drawn map images: Apple-style POI discs and the search-result balloon.
 *
 * All glyphs are ORIGINAL geometry drawn with simple paths on a 24-unit grid. They are not
 * traced from SF Symbols or any Apple asset (see BM-02's asset rules).
 */
object MapImages {

    enum class PoiCategory(val key: String, val color: Int, val textColorLight: Int, val textColorDark: Int) {
        Food("food", 0xFFF2902A.toInt(), 0xFFC8650A.toInt(), 0xFFF5A253.toInt()),
        Shopping("shop", 0xFFF2B320.toInt(), 0xFFA07400.toInt(), 0xFFF2C14E.toInt()),
        Health("health", 0xFFEF5459.toInt(), 0xFFC4343A.toInt(), 0xFFF2787C.toInt()),
        Education("education", 0xFFA7825A.toInt(), 0xFF84613C.toInt(), 0xFFC4A07A.toInt()),
        Lodging("lodging", 0xFF8C6DDE.toInt(), 0xFF6A4DBE.toInt(), 0xFFAA92EA.toInt()),
        Nature("nature", 0xFF46A94E.toInt(), 0xFF2E7F35.toInt(), 0xFF6CC06F.toInt()),
        Culture("culture", 0xFFE25A8E.toInt(), 0xFFB93A6B.toInt(), 0xFFEC82A9.toInt()),
        Transit("transit", 0xFF3D85EE.toInt(), 0xFF2464C4.toInt(), 0xFF6EA6F2.toInt()),
        Services("services", 0xFF8E8E93.toInt(), 0xFF636366.toInt(), 0xFFAEAEB2.toInt());

        val imageName get() = "poi-$key"
    }

    /** OpenMapTiles `poi.class` → category. Unlisted classes fall back to [PoiCategory.Services]. */
    val classToCategory: Map<String, PoiCategory> = buildMap {
        listOf("restaurant", "fast_food", "cafe", "bar", "beer", "ice_cream", "bakery", "food_court", "pub")
            .forEach { put(it, PoiCategory.Food) }
        listOf("shop", "grocery", "clothing_store", "alcohol_shop", "convenience", "supermarket", "jewelry", "furniture",
            "hardware", "mobile_phone", "books", "shoe", "gift", "florist", "department_store", "marketplace")
            .forEach { put(it, PoiCategory.Shopping) }
        listOf("hospital", "doctors", "pharmacy", "dentist", "veterinary", "clinic").forEach { put(it, PoiCategory.Health) }
        listOf("school", "college", "library", "kindergarten", "university").forEach { put(it, PoiCategory.Education) }
        listOf("lodging", "hotel", "hostel", "motel", "campsite").forEach { put(it, PoiCategory.Lodging) }
        listOf("park", "garden", "golf", "playground", "zoo", "picnic_site", "swimming", "pitch", "stadium", "nature_reserve")
            .forEach { put(it, PoiCategory.Nature) }
        listOf("museum", "theatre", "cinema", "music", "attraction", "art_gallery", "castle", "monument", "entertainment")
            .forEach { put(it, PoiCategory.Culture) }
        listOf("bus", "railway", "airport", "harbor", "ferry_terminal", "aerialway", "subway", "tram")
            .forEach { put(it, PoiCategory.Transit) }
    }

    fun poiIconExpression(): JSONArray {
        val m = JSONArray().put("match").put(JSONArray().put("get").put("class"))
        PoiCategory.entries.filter { it != PoiCategory.Services }.forEach { cat ->
            val classes = classToCategory.filterValues { it == cat }.keys
            m.put(JSONArray(classes.toList())).put(cat.imageName)
        }
        m.put(PoiCategory.Services.imageName)
        return m
    }

    fun poiTextColorExpression(dark: Boolean): JSONArray {
        val m = JSONArray().put("match").put(JSONArray().put("get").put("class"))
        fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)
        PoiCategory.entries.filter { it != PoiCategory.Services }.forEach { cat ->
            val classes = classToCategory.filterValues { it == cat }.keys
            m.put(JSONArray(classes.toList())).put(hex(if (dark) cat.textColorDark else cat.textColorLight))
        }
        m.put(hex(if (dark) PoiCategory.Services.textColorDark else PoiCategory.Services.textColorLight))
        return m
    }

    /** POI disc: 26 dp diameter coloured disc, 1.5 dp white rim, white glyph. */
    fun poiBitmap(cat: PoiCategory, density: Float): Bitmap {
        val sizeDp = 28f
        val px = (sizeDp * density).toInt()
        val bmp = createBitmap(px, px)
        val c = Canvas(bmp)
        val r = px / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        c.drawCircle(r, r, r - 0.5f * density, paint)
        paint.color = cat.color
        c.drawCircle(r, r, r - 2.0f * density, paint)
        // Glyph space: 24 units mapped to 14 dp centred.
        val g = 14f * density / 24f
        c.withSave {
            translate(r - 12f * g, r - 12f * g)
            scale(g, g)
            drawGlyph(this, cat)
        }
        return bmp
    }

    private fun drawGlyph(c: Canvas, cat: PoiCategory) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2.4f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        when (cat) {
            PoiCategory.Food -> { // fork + knife
                c.drawLine(8f, 3f, 8f, 21f, stroke)
                c.drawLine(5f, 3f, 5f, 8f, stroke); c.drawLine(11f, 3f, 11f, 8f, stroke)
                c.drawArc(RectF(5f, 4f, 11f, 12f), 0f, 180f, false, stroke)
                val knife = Path().apply { moveTo(17f, 21f); lineTo(17f, 3f); cubicTo(20.5f, 5f, 20.5f, 11f, 19.5f, 13f); lineTo(17f, 13f) }
                c.drawPath(knife, stroke)
            }
            PoiCategory.Shopping -> { // bag
                c.drawRoundRect(RectF(4.5f, 8f, 19.5f, 21f), 2.5f, 2.5f, fill)
                c.drawArc(RectF(8f, 3f, 16f, 12f), 180f, 180f, false, stroke)
            }
            PoiCategory.Health -> { // cross
                c.drawRoundRect(RectF(9.2f, 3.5f, 14.8f, 20.5f), 1.5f, 1.5f, fill)
                c.drawRoundRect(RectF(3.5f, 9.2f, 20.5f, 14.8f), 1.5f, 1.5f, fill)
            }
            PoiCategory.Education -> { // book
                val p = Path().apply {
                    moveTo(12f, 6.5f); cubicTo(9f, 4.5f, 6f, 4.5f, 3.5f, 5.5f); lineTo(3.5f, 19f); cubicTo(6f, 18f, 9f, 18f, 12f, 20f)
                    cubicTo(15f, 18f, 18f, 18f, 20.5f, 19f); lineTo(20.5f, 5.5f); cubicTo(18f, 4.5f, 15f, 4.5f, 12f, 6.5f); close()
                }
                c.drawPath(p, fill)
                val sep = Paint(stroke).apply { color = cat.color; strokeWidth = 1.4f }
                c.drawLine(12f, 7f, 12f, 19f, sep)
            }
            PoiCategory.Lodging -> { // bed
                c.drawRoundRect(RectF(3f, 12f, 21f, 17f), 1.2f, 1.2f, fill)
                c.drawRoundRect(RectF(3f, 6f, 5.6f, 20f), 1.2f, 1.2f, fill)
                c.drawRoundRect(RectF(18.4f, 14f, 21f, 20f), 1.2f, 1.2f, fill)
                c.drawCircle(8.6f, 9.6f, 2.3f, fill)
                c.drawRoundRect(RectF(11.5f, 8f, 21f, 12.6f), 2f, 2f, fill)
            }
            PoiCategory.Nature -> { // tree
                val crown = Path().apply { moveTo(12f, 2.5f); lineTo(19.5f, 15f); lineTo(4.5f, 15f); close() }
                c.drawPath(crown, fill)
                c.drawRoundRect(RectF(10.6f, 13f, 13.4f, 21.5f), 1f, 1f, fill)
            }
            PoiCategory.Culture -> { // five-point star
                val p = Path()
                for (i in 0 until 10) {
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val rr = if (i % 2 == 0) 9.5 else 4.1
                    val x = (12 + rr * Math.cos(a)).toFloat(); val y = (12.8 + rr * Math.sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close(); c.drawPath(p, fill)
            }
            PoiCategory.Transit -> { // tram/bus front
                c.drawRoundRect(RectF(5f, 3f, 19f, 18.5f), 3.5f, 3.5f, fill)
                val cut = Paint(fill).apply { color = cat.color }
                c.drawRoundRect(RectF(7.2f, 5.5f, 16.8f, 11.5f), 1.2f, 1.2f, cut)
                c.drawCircle(8.6f, 15f, 1.3f, cut); c.drawCircle(15.4f, 15f, 1.3f, cut)
                c.drawLine(8f, 19f, 6.5f, 21.5f, stroke); c.drawLine(16f, 19f, 17.5f, 21.5f, stroke)
            }
            PoiCategory.Services -> { // pin dot
                c.drawCircle(12f, 12f, 5f, fill)
            }
        }
    }

    const val PIN_IMAGE = "bm-search-pin"

    /**
     * Search-result balloon: a 36 dp disc with a tapered stem, soft contact shadow and a white
     * dot. Anchor is the stem tip (use icon-anchor = bottom).
     */
    fun pinBitmap(density: Float, color: Int = 0xFFFF3B30.toInt()): Bitmap {
        val w = (44 * density).toInt()
        val h = (58 * density).toInt()
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val cx = w / 2f
        val r = 17f * density
        val cy = r + 3f * density
        val tipY = h - 3f * density

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0x40000000; maskFilter = BlurMaskFilter(2.5f * density, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawOval(RectF(cx - 6 * density, tipY - 2.2f * density, cx + 6 * density, tipY + 2.2f * density), shadow)

        val body = Path().apply {
            addCircle(cx, cy, r, Path.Direction.CW)
            moveTo(cx - 3.2f * density, cy + r - 1.5f * density)
            lineTo(cx, tipY)
            lineTo(cx + 3.2f * density, cy + r - 1.5f * density)
            close()
        }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2.2f * density }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val drop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0x33000000; maskFilter = BlurMaskFilter(3f * density, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawCircle(cx, cy + 1.5f * density, r, drop)
        c.drawPath(body, fill)
        c.drawCircle(cx, cy, r, rim)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE }
        c.drawCircle(cx, cy, 5.5f * density, dot)
        return bmp
    }
}
