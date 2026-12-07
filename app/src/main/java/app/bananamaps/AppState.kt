package app.bananamaps

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.bananamaps.map.MapController
import app.bananamaps.search.Place
import app.bananamaps.search.PlaceStore
import app.bananamaps.search.SearchError
import app.bananamaps.search.SearchException
import app.bananamaps.search.SearchProvider
import app.bananamaps.sheet.Detent
import app.bananamaps.sheet.SearchSheetModel
import app.bananamaps.sheet.SheetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng
import java.util.Locale

enum class Appearance { System, Light, Dark }

/** Single state holder for the home screen. */
@Stable
class AppState(
    context: Context,
    private val scope: CoroutineScope,
    val map: MapController,
    val sheet: SheetState,
    private val search: SearchProvider,
) : SearchSheetModel {
    private val store = PlaceStore(context.applicationContext)
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override var query by mutableStateOf("")
        private set
    override var focused by mutableStateOf(false)
        private set
    override var loading by mutableStateOf(false)
        private set
    override var results by mutableStateOf<List<Place>>(emptyList())
        private set
    override var errorMessage by mutableStateOf<String?>(null)
        private set
    override var selected by mutableStateOf<Place?>(null)
        private set
    override val recents get() = store.recents
    override val home get() = store.home
    override val work get() = store.work
    override val attribution get() = "${map.attribution}\n${search.attribution}"
    override val metric: Boolean = Locale.getDefault().country !in setOf("US", "LR", "MM", "GB")

    var appearance by mutableStateOf(Appearance.entries.getOrElse(prefs.getInt("appearance", 0)) { Appearance.System })
        private set
    var showHud by mutableStateOf(prefs.getBoolean("hud", false))
        private set
    var opticalGlass by mutableStateOf(prefs.getBoolean("optical", true))
        private set
    var optionsOpen by mutableStateOf(false)
    var locationNotice by mutableStateOf<LocationNotice?>(null)
    var toast by mutableStateOf<String?>(null)
        private set

    private var searchJob: Job? = null
    private var toastJob: Job? = null

    fun chooseAppearance(a: Appearance) { appearance = a; prefs.edit { putInt("appearance", a.ordinal) } }
    fun chooseHud(on: Boolean) { showHud = on; prefs.edit { putBoolean("hud", on) } }
    fun chooseOptical(on: Boolean) { opticalGlass = on; prefs.edit { putBoolean("optical", on) } }

    fun showToast(text: String) {
        toast = text
        toastJob?.cancel()
        toastJob = scope.launch { delay(2200); toast = null }
    }

    override fun onQueryChange(q: String) {
        query = q
        selected = null
        map.showPin(null)
        searchJob?.cancel()
        if (q.isBlank()) {
            results = emptyList(); errorMessage = null; loading = false
            return
        }
        loading = true
        searchJob = scope.launch {
            delay(350) // debounce: at most ~3 requests/s while typing (Photon fair use)
            runSearch(q)
        }
    }

    private suspend fun runSearch(q: String) {
        val c = map.center()
        try {
            val r = search.search(q, c?.latitude, c?.longitude)
            if (q == query) { results = r; errorMessage = null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SearchException) {
            errorMessage = when (val err = e.error) {
                SearchError.Offline -> "You’re offline. Search needs an internet connection."
                is SearchError.Http -> if (err.code == 429) "Search is busy. Try again in a moment." else "Search is unavailable (${err.code})."
                is SearchError.Other -> "Search failed."
            }
        } finally {
            if (q == query) loading = false
        }
    }

    override fun onFocusChange(f: Boolean) {
        focused = f
    }

    override fun onSubmit() {
        searchJob?.cancel()
        if (query.isBlank()) return
        loading = true
        searchJob = scope.launch { runSearch(query) }
    }

    override fun onSelect(p: Place) {
        selected = p
        focused = false
        store.addRecent(p)
        map.showPin(LatLng(p.lat, p.lon))
        sheet.animateTo(Detent.Medium)
        val inset = sheet.detentHeights.getOrElse(1) { 0f }.toInt()
        map.flyTo(LatLng(p.lat, p.lon), zoom = 16.0, bottomInsetPx = inset)
    }

    override fun onCloseSearch() {
        searchJob?.cancel()
        query = ""
        results = emptyList()
        errorMessage = null
        loading = false
        focused = false
        sheet.animateTo(Detent.Collapsed)
    }

    override fun onCloseCard() {
        selected = null
        map.showPin(null)
        if (query.isBlank()) sheet.animateTo(Detent.Collapsed) else sheet.animateTo(Detent.Large)
    }

    override fun onSaveHome(p: Place) { store.saveHome(p); showToast("Saved as Home") }
    override fun onSaveWork(p: Place) { store.saveWork(p); showToast("Saved as Work") }
    override fun onClearRecents() = store.clearRecents()

    /** System back. Returns true if consumed. */
    fun onBack(): Boolean = when {
        optionsOpen -> { optionsOpen = false; true }
        locationNotice != null -> { locationNotice = null; true }
        selected != null -> { onCloseCard(); true }
        focused || query.isNotBlank() -> { onCloseSearch(); true }
        sheet.target != Detent.Collapsed.ordinal -> { sheet.animateTo(Detent.Collapsed); true }
        else -> false
    }
}

enum class LocationNotice { Denied, PermanentlyDenied, ServicesOff }
