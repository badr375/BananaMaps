package app.bananamaps

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.bananamaps.map.MapController
import app.bananamaps.perf.FrameStats
import app.bananamaps.perf.WindowFrameMonitor
import app.bananamaps.search.PhotonSearch
import app.bananamaps.sheet.SheetState
import app.bananamaps.ui.BananaTheme

class MainActivity : ComponentActivity() {

    private val mapController = MapController()
    private val uiFrameStats = FrameStats(capacity = 600)
    private val frameMonitor = WindowFrameMonitor(uiFrameStats)
    private var appState: AppState? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onLocationGranted(startTracking = true)
        } else {
            val permanently = !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) &&
                !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
            appState?.locationNotice = if (permanently) LocationNotice.PermanentlyDenied else LocationNotice.Denied
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        requestHighestRefreshRate()

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { mapController.onStart() }
            override fun onResume(owner: LifecycleOwner) { mapController.onResume(); frameMonitor.start(this@MainActivity) }
            override fun onPause(owner: LifecycleOwner) { frameMonitor.stop(this@MainActivity); mapController.onPause() }
            override fun onStop(owner: LifecycleOwner) { mapController.onStop() }
            override fun onDestroy(owner: LifecycleOwner) { mapController.onDestroy() }
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (appState?.onBack() != true) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val state = remember {
                AppState(context, scope, mapController, SheetState(scope), PhotonSearch()).also { appState = it }
            }
            val systemDark = isSystemInDarkTheme()
            val dark = when (state.appearance) {
                Appearance.System -> systemDark
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            LaunchedEffect(dark) { mapController.setDark(this@MainActivity, dark) }
            LaunchedEffect(mapController.styleLoaded) {
                // If permission was granted in an earlier session, show the dot without prompting.
                if (mapController.styleLoaded && hasLocationPermission()) onLocationGranted(startTracking = false)
            }
            BananaTheme(dark) {
                BananaMapsScreen(
                    state = state,
                    dark = dark,
                    uiFrameStats = uiFrameStats,
                    onLocationButton = ::onLocationButton,
                    onOpenSettings = ::openAppSettings,
                    onHaptic = { window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                )
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapController.onLowMemory()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The permission prompt only ever appears as a direct result of tapping the location button. */
    private fun onLocationButton() {
        window.decorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (!hasLocationPermission()) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return
        }
        onLocationGranted(startTracking = true)
    }

    private fun onLocationGranted(startTracking: Boolean) {
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        mapController.onLocationPermissionGranted(this)
        if (startTracking) {
            if (!LocationManagerCompat.isLocationEnabled(lm)) {
                appState?.locationNotice = LocationNotice.ServicesOff
                return
            }
            mapController.cycleTracking()
        }
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    /**
     * Ask for the panel's highest refresh rate at the current resolution (120 Hz on the
     * Galaxy S24). The system may still lower it for thermal or battery reasons; the HUD shows
     * the rate actually in use.
     */
    private fun requestHighestRefreshRate() {
        val display = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
        display ?: return
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.also { it.preferredDisplayModeId = best.modeId }
        currentRefreshRate = best.refreshRate
    }
}
