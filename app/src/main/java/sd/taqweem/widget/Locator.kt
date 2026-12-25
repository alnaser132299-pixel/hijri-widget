package sd.taqweem.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import java.util.Locale
import java.util.concurrent.Executors

/** The phone's place, at city level only (coarse location). Nothing leaves the phone but the rounded coordinates sent for the weather. */
object Locator {
    private const val STALE_MS = 6 * 60 * 60 * 1000L

    fun hasPermission(c: Context) =
        c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasBackground(c: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The newest location the phone already knows, if it is allowed and not older than a few hours. */
    @SuppressLint("MissingPermission")
    fun lastKnown(c: Context, now: Long): Location? {
        if (!hasPermission(c)) return null
        val lm = c.getSystemService(LocationManager::class.java) ?: return null
        return listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { now - it.time < STALE_MS }
            .maxByOrNull { it.time }
    }

    /** Asks for one fresh city-level fix while the app is open. Calls back on the main thread, with null on failure. */
    @SuppressLint("MissingPermission")
    fun fresh(c: Context, done: (Location?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        if (!hasPermission(c)) { done(null); return }
        val lm = c.getSystemService(LocationManager::class.java) ?: run { done(null); return }
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> { done(null); return }
        }
        var finished = false
        val finish = { l: Location? -> if (!finished) { finished = true; done(l) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cancel = CancellationSignal()
            lm.getCurrentLocation(provider, cancel, c.mainExecutor) { finish(it) }
            main.postDelayed({ cancel.cancel(); finish(null) }, 20_000)
        } else {
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(l: Location) { lm.removeUpdates(this); finish(l) }
                @Deprecated("old API") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }
            lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            main.postDelayed({ lm.removeUpdates(listener); finish(null) }, 20_000)
        }
    }

    /** A city name for a place, from the phone's own geocoder. Blocking; call off the main thread. */
    fun cityName(c: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return runCatching {
            @Suppress("DEPRECATION")
            val a = Geocoder(c, Locale("ar")).getFromLocation(lat, lon, 1)?.firstOrNull()
            a?.locality ?: a?.subAdminArea ?: a?.adminArea
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** Saves a fresh fix and its name, off the main thread, then calls [after] on the main thread. */
    fun remember(c: Context, l: Location, after: () -> Unit) {
        val app = c.applicationContext
        Executors.newSingleThreadExecutor().execute {
            val prefs = Prefs(app)
            val name = cityName(app, l.latitude, l.longitude) ?: prefs.here?.name ?: ""
            prefs.here = Place(name, l.latitude, l.longitude)
            prefs.hereAt = l.time
            Handler(Looper.getMainLooper()).post(after)
        }
    }
}
