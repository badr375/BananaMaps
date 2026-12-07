package app.bananamaps.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Place(
    val name: String,
    val subtitle: String,
    val lat: Double,
    val lon: Double,
    val category: String?,
    val distanceMeters: Double?,
)

/** Provider boundary for search; swap implementations without touching the sheet. */
interface SearchProvider {
    val attribution: String
    suspend fun search(query: String, biasLat: Double?, biasLon: Double?, limit: Int = 12): List<Place>
}

sealed interface SearchError {
    data object Offline : SearchError
    data class Http(val code: Int) : SearchError
    data class Other(val message: String) : SearchError
}

class SearchException(val error: SearchError) : Exception(error.toString())

/**
 * Photon (komoot) geocoder over OpenStreetMap data. Photon explicitly supports
 * search-as-you-type and requires no key; usage is kept light (debounced, ≤ 1 request per
 * 350 ms while typing) per its fair-use terms. No personal data is sent: only the query, an
 * optional location bias (map centre, not the user's GPS fix) and a generic User-Agent.
 */
class PhotonSearch(
    private val baseUrl: String = "https://photon.komoot.io/api/",
    private val userAgent: String = "BananaMaps/0.1 (personal non-commercial; Android)",
) : SearchProvider {
    override val attribution = "Search © OpenStreetMap contributors, via Photon by komoot"

    override suspend fun search(query: String, biasLat: Double?, biasLon: Double?, limit: Int): List<Place> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val url = buildString {
            append(baseUrl).append("?q=").append(URLEncoder.encode(q, "UTF-8"))
            append("&limit=").append(limit)
            if (biasLat != null && biasLon != null) {
                append("&lat=").append("%.5f".format(java.util.Locale.ROOT, biasLat))
                append("&lon=").append("%.5f".format(java.util.Locale.ROOT, biasLon))
            }
            val lang = java.util.Locale.getDefault().language
            if (lang in setOf("en", "de", "fr", "it")) append("&lang=").append(lang)
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code != 200) throw SearchException(SearchError.Http(code))
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body, biasLat, biasLon)
        } catch (e: SearchException) {
            throw e
        } catch (e: IOException) {
            throw SearchException(SearchError.Offline)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        /** Parses a Photon GeoJSON FeatureCollection. Pure function: unit-tested on the JVM. */
        fun parse(json: String, biasLat: Double? = null, biasLon: Double? = null): List<Place> {
            val root = JSONObject(json)
            val features = root.optJSONArray("features") ?: return emptyList()
            val out = ArrayList<Place>(features.length())
            val seen = HashSet<String>()
            for (i in 0 until features.length()) {
                val f = features.optJSONObject(i) ?: continue
                val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                val p = f.optJSONObject("properties") ?: JSONObject()
                val street = p.optString("street").takeIf { it.isNotBlank() }
                val housenumber = p.optString("housenumber").takeIf { it.isNotBlank() }
                val name = p.optString("name").takeIf { it.isNotBlank() }
                    ?: listOfNotNull(housenumber, street).joinToString(" ").takeIf { it.isNotBlank() }
                    ?: continue
                val streetLine = listOfNotNull(street?.let { s -> housenumber?.let { "$it $s" } ?: s })
                    .filter { it != name }
                val subtitle = (streetLine + listOfNotNull(
                    p.optString("city").takeIf { it.isNotBlank() && it != name },
                    p.optString("state").takeIf { it.isNotBlank() && it != name },
                    p.optString("country").takeIf { it.isNotBlank() && it != name },
                )).distinct().joinToString(", ")
                val key = "$name|${"%.4f".format(java.util.Locale.ROOT, lat)}|${"%.4f".format(java.util.Locale.ROOT, lon)}"
                if (!seen.add(key)) continue
                val category = p.optString("osm_value").takeIf { it.isNotBlank() }
                val dist = if (biasLat != null && biasLon != null) haversineMeters(biasLat, biasLon, lat, lon) else null
                out += Place(name, subtitle, lat, lon, category, dist)
            }
            return out
        }

        private const val EARTH_RADIUS_M = 6_371_008.8 // IUGG mean radius R1

        /**
         * Great-circle distance with the haversine formula, numerically stable for small
         * distances (unlike the spherical law of cosines). Error vs. the WGS-84 ellipsoid is
         * < 0.5 %, adequate for "2.3 km away" labels.
         */
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val p1 = lat1 * PI / 180
            val p2 = lat2 * PI / 180
            val dp = (lat2 - lat1) * PI / 180
            val dl = (lon2 - lon1) * PI / 180
            val a = sin(dp / 2).let { it * it } + cos(p1) * cos(p2) * sin(dl / 2).let { it * it }
            return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
        }

        fun formatDistance(meters: Double, metric: Boolean = true): String = if (metric) {
            when {
                meters < 950 -> "${(meters / 10).toInt() * 10} m"
                meters < 10_000 -> "%.1f km".format(meters / 1000)
                else -> "${(meters / 1000).toInt()} km"
            }
        } else {
            val miles = meters / 1609.344
            when {
                miles < 0.1 -> "${(meters * 3.28084 / 10).toInt() * 10} ft"
                miles < 10 -> "%.1f mi".format(miles)
                else -> "${miles.toInt()} mi"
            }
        }
    }
}
