package app.bananamaps.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import app.bananamaps.R
import app.bananamaps.perf.FrameStats
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point

/**
 * Provider boundary. The app talks to the basemap only through this description, so a future
 * provider (self-hosted PMTiles, a commercial vector provider, an offline pack) can be swapped in
 * without touching UI code.
 */
interface BasemapProvider {
    val id: String
    val attribution: String
    fun styleJson(dark: Boolean): String
}

object OpenFreeMapProvider : BasemapProvider {
    override val id = "openfreemap"
    override val attribution = MapStyle.ATTRIBUTION
    override fun styleJson(dark: Boolean) = MapStyle.build(if (dark) MapPalette.Dark else MapPalette.Light)
}

enum class TrackingMode { None, Follow, FollowHeading }

/**
 * Owns the MapLibre [MapView] and exposes camera state to Compose.
 *
 * Threading: MapLibre delivers camera and frame callbacks on the main thread, so all
 * snapshot-state writes below happen on the main thread.
 */
@Stable
class MapController(private val provider: BasemapProvider = OpenFreeMapProvider) {
    var map: MapLibreMap? = null
        private set
    var mapView: MapView? = null
        private set

    var bearing by mutableDoubleStateOf(0.0)
        private set
    var pitch by mutableDoubleStateOf(0.0)
        private set
    var zoom by mutableDoubleStateOf(0.0)
        private set
    var styleLoaded by mutableStateOf(false)
        private set
    var tracking by mutableStateOf(TrackingMode.None)
        private set
    /** Increments each time the user starts a gesture (used to hide transient UI). */
    var gestureCount by mutableIntStateOf(0)
        private set
    var lastStyleError by mutableStateOf<String?>(null)
        private set

    val frameStats = FrameStats(capacity = 600)

    private var dark: Boolean? = null
    private var density = 3f
    private val mainHandler = Handler(Looper.getMainLooper())

    val attribution: String get() = provider.attribution

    // San Francisco Ferry Building — the BM-01 reference landmark.
    private val initialCamera = CameraPosition.Builder()
        .target(LatLng(37.7955, -122.3937))
        .zoom(14.6)
        .build()

    /**
     * Creates the map view. Compose builds it after the Activity has already passed ON_START /
     * ON_RESUME, so the MapView is brought up to the current [lifecycle] state here; later
     * transitions are forwarded by MainActivity's observer.
     */
    fun createView(context: Context, lifecycle: Lifecycle, onContentFrame: () -> Unit): View {
        org.maplibre.android.MapLibre.getInstance(context)
        density = context.resources.displayMetrics.density
        val options = MapLibreMapOptions.createFromAttributes(context)
            // TextureView mode is REQUIRED for optical glass: the map becomes an ordinary
            // hwui layer that other RenderNodes can sample. A SurfaceView is composited by
            // SurfaceFlinger outside the app's render tree and cannot be refracted.
            .textureMode(true)
            .translucentTextureSurface(false)
            .camera(initialCamera)
            .compassEnabled(false)
            .logoEnabled(false)
            .attributionEnabled(false) // Attribution is rendered by our own always-visible legal label.
            .minZoomPreference(1.0)
            .maxZoomPreference(20.5)
            .maxPitchPreference(60.0)
            .foregroundLoadColor(0x00000000)

        val view = MapView(context, options)
        val host = BackdropFrameLayout(context).apply {
            onDescendantInvalidated = onContentFrame
            addView(view, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        mapView = view
        view.onCreate(null)
        val st = lifecycle.currentState
        if (st.isAtLeast(Lifecycle.State.STARTED)) view.onStart()
        if (st.isAtLeast(Lifecycle.State.RESUMED)) view.onResume()
        view.addOnDidFinishRenderingFrameListener { _, stats ->
            frameStats.record(stats.renderingTime * 1000.0, stats.encodingTime * 1000.0)
        }
        view.getMapAsync { m -> onMapReady(context, m) }
        return host
    }

    private fun onMapReady(context: Context, m: MapLibreMap) {
        map = m
        m.uiSettings.apply {
            isCompassEnabled = false
            isLogoEnabled = false
            isAttributionEnabled = false
            // Physically decaying fling: MapLibre integrates v(t) = v0·e^(−t/τ); a longer base
            // time approximates UIScrollView's "normal" deceleration more closely.
            flingAnimationBaseTime = 220
            flingThreshold = 900
        }
        m.addOnCameraMoveListener { syncCamera() }
        m.addOnCameraIdleListener { syncCamera() }
        m.addOnCameraMoveStartedListener { reason ->
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                gestureCount++
                if (tracking != TrackingMode.None) tracking = TrackingMode.None
            }
        }
        syncCamera()
        dark?.let { applyStyle(context, it, force = true) }
    }

    private fun syncCamera() {
        val cam = map?.cameraPosition ?: return
        bearing = cam.bearing
        pitch = cam.tilt
        zoom = cam.zoom
    }

    fun setDark(context: Context, isDark: Boolean) {
        if (dark == isDark && styleLoaded) return
        dark = isDark
        applyStyle(context, isDark, force = false)
    }

    private fun applyStyle(context: Context, isDark: Boolean, force: Boolean) {
        val m = map ?: return
        if (!force && m.style?.isFullyLoaded == true && m.style?.json?.contains(if (isDark) "Banana Maps Dark" else "Banana Maps Light") == true) return
        styleLoaded = false
        val builder = Style.Builder().fromJson(provider.styleJson(isDark))
        MapImages.PoiCategory.entries.forEach { builder.withImage(it.imageName, MapImages.poiBitmap(it, density)) }
        builder.withImage(MapImages.PIN_IMAGE, MapImages.pinBitmap(density))
        m.setStyle(builder) { style ->
            installOverlays(style)
            activateLocation(context, style, isDark)
            styleLoaded = true
        }
    }

    // ---- search result pin ------------------------------------------------------------------

    private val pinSourceId = "bm-search-result"
    private var pinned: LatLng? = null

    private fun installOverlays(style: Style) {
        val source = GeoJsonSource(pinSourceId)
        style.addSource(source)
        val layer = SymbolLayer("bm-search-pin-layer", pinSourceId).withProperties(
            PropertyFactory.iconImage(MapImages.PIN_IMAGE),
            PropertyFactory.iconAnchor("bottom"),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        )
        style.addLayer(layer)
        pinned?.let { showPin(it) }
    }

    fun showPin(target: LatLng?) {
        pinned = target
        val src = map?.style?.getSourceAs<GeoJsonSource>(pinSourceId) ?: return
        if (target == null) {
            src.setGeoJson(org.maplibre.geojson.FeatureCollection.fromFeatures(emptyList()))
        } else {
            src.setGeoJson(Feature.fromGeometry(Point.fromLngLat(target.longitude, target.latitude)))
        }
    }

    // ---- camera --------------------------------------------------------------------------------

    fun center(): LatLng? = map?.cameraPosition?.target

    /**
     * Camera flight. MapLibre's animateCamera interpolates on the van Wijk & Nuij (2003)
     * "smooth and efficient zooming and panning" path for large moves, which keeps the
     * perceived velocity constant across zoom levels.
     */
    fun flyTo(target: LatLng, zoom: Double = 16.0, bottomInsetPx: Int = 0) {
        val m = map ?: return
        val cam = CameraPosition.Builder().target(target).zoom(zoom).bearing(m.cameraPosition.bearing)
            .padding(0.0, 0.0, 0.0, bottomInsetPx.toDouble()).build()
        m.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 1100)
    }

    fun resetNorth() {
        val m = map ?: return
        val cam = CameraPosition.Builder(m.cameraPosition).bearing(0.0).tilt(0.0).build()
        m.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 420)
    }

    fun togglePitch() {
        val m = map ?: return
        val target = if (m.cameraPosition.tilt > 5) 0.0 else 55.0
        val z = if (target > 0 && m.cameraPosition.zoom < 16) 16.5 else m.cameraPosition.zoom
        m.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(m.cameraPosition).tilt(target).zoom(z).build()), 650)
    }

    // ---- location --------------------------------------------------------------------------------

    var locationActive by mutableStateOf(false)
        private set
    private var locationPermitted = false

    @SuppressLint("MissingPermission")
    private fun activateLocation(context: Context, style: Style, isDark: Boolean) {
        if (!locationPermitted) return
        val m = map ?: return
        val lc = m.locationComponent
        val opts = LocationComponentOptions.builder(context)
            .foregroundDrawable(R.drawable.puck_foreground)
            .backgroundDrawable(R.drawable.puck_background)
            .bearingDrawable(R.drawable.puck_bearing)
            .gpsDrawable(R.drawable.puck_foreground)
            .foregroundDrawableStale(R.drawable.puck_stale)
            .backgroundDrawableStale(R.drawable.puck_background)
            .accuracyColor(0xFF0A84FF.toInt())
            .accuracyAlpha(if (isDark) 0.22f else 0.15f)
            .accuracyAnimationEnabled(true)
            .compassAnimationEnabled(true)
            .pulseEnabled(false)
            .elevation(0f)
            .trackingAnimationDurationMultiplier(1.0f)
            .build()
        try {
            if (!lc.isLocationComponentActivated) {
                lc.activateLocationComponent(
                    LocationComponentActivationOptions.builder(context, style)
                        .locationComponentOptions(opts)
                        .useDefaultLocationEngine(true)
                        .build(),
                )
            } else {
                lc.applyStyle(opts)
            }
            lc.isLocationComponentEnabled = true
            lc.renderMode = RenderMode.COMPASS
            locationActive = true
            applyTracking(tracking)
        } catch (t: Throwable) {
            locationActive = false
            lastStyleError = "Location unavailable: ${t.message}"
        }
    }

    /** Call after the permission has been granted. */
    fun onLocationPermissionGranted(context: Context) {
        locationPermitted = true
        val style = map?.style ?: return
        if (style.isFullyLoaded) activateLocation(context, style, dark ?: false)
    }

    /** Apple-style location button cycle: none → follow → follow with heading → follow. */
    fun cycleTracking() {
        val next = when (tracking) {
            TrackingMode.None -> TrackingMode.Follow
            TrackingMode.Follow -> TrackingMode.FollowHeading
            TrackingMode.FollowHeading -> TrackingMode.Follow
        }
        applyTracking(next)
    }

    @SuppressLint("MissingPermission")
    private fun applyTracking(mode: TrackingMode) {
        tracking = mode
        val m = map ?: return
        if (!locationActive) return
        val lc = m.locationComponent
        when (mode) {
            TrackingMode.None -> lc.cameraMode = CameraMode.NONE
            TrackingMode.Follow -> {
                lc.setCameraMode(CameraMode.TRACKING, 900L, maxOf(m.cameraPosition.zoom, 15.0), 0.0, null, null)
            }
            TrackingMode.FollowHeading -> {
                lc.setCameraMode(CameraMode.TRACKING_COMPASS, 700L, null, null, null, null)
            }
        }
    }

    fun hasLastLocation(): Boolean = try {
        map?.locationComponent?.lastKnownLocation != null
    } catch (_: Throwable) {
        false
    }

    // ---- lifecycle -------------------------------------------------------------------------------

    fun onStart() = mapView?.onStart()
    fun onResume() = mapView?.onResume()
    fun onPause() = mapView?.onPause()
    fun onStop() = mapView?.onStop()
    fun onLowMemory() = mapView?.onLowMemory()
    fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        mapView?.onDestroy()
        mapView = null
        map = null
    }

    fun screenPoint(latLng: LatLng): PointF? = map?.projection?.toScreenLocation(latLng)
}

/**
 * Hosts the MapView and reports every invalidation coming from below — in TextureView mode
 * that is exactly "the map produced a new frame" — so glass elements can re-render on the
 * same vsync without polling.
 */
class BackdropFrameLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    var onDescendantInvalidated: (() -> Unit)? = null

    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        onDescendantInvalidated?.invoke()
    }
}
