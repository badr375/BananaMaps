package app.bananamaps.search

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only storage of recents and Home/Work. Nothing leaves the device and nothing is
 * backed up (allowBackup=false, data-extraction rules exclude everything).
 */
@Stable
class PlaceStore(context: Context) {
    private val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)

    var recents by mutableStateOf(load("recents"))
        private set
    var home by mutableStateOf(load("home").firstOrNull())
        private set
    var work by mutableStateOf(load("work").firstOrNull())
        private set

    fun addRecent(p: Place) {
        val list = (listOf(p) + recents.filterNot { it.name == p.name && it.lat == p.lat && it.lon == p.lon }).take(12)
        recents = list
        save("recents", list)
    }

    fun clearRecents() { recents = emptyList(); save("recents", emptyList()) }

    fun saveHome(p: Place?) { home = p; save("home", listOfNotNull(p)) }
    fun saveWork(p: Place?) { work = p; save("work", listOfNotNull(p)) }

    private fun load(key: String): List<Place> = try {
        val arr = JSONArray(prefs.getString(key, "[]"))
        (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.toPlace() }
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(key: String, list: List<Place>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit { putString(key, arr.toString()) }
    }

    private fun Place.toJson() = JSONObject().put("n", name).put("s", subtitle).put("la", lat).put("lo", lon).put("c", category ?: "")
    private fun JSONObject.toPlace() = Place(optString("n"), optString("s"), optDouble("la"), optDouble("lo"), optString("c").ifBlank { null }, null)
}
