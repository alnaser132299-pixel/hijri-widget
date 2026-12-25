package sd.taqweem.widget

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.ZoneId

/** Reads the Hijri date by sighting and the weather, then redraws every widget. */
class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val c = applicationContext
        val prefs = Prefs(c)
        val now = System.currentTimeMillis()
        val date = LocalDate.now(ZoneId.systemDefault())
        val today = date.toEpochDay()
        var failed = false

        // Hijri by sighting, once a day.
        if (prefs.online?.fetchedDay != today) {
            runCatching {
                val net = AlAdhan.hijriFor(date.year, date.monthValue, date.dayOfMonth)
                Hijri.shiftFrom(today, net, UmmAlQura)?.let { shift ->
                    prefs.online = Hijri.Online(shift, today, UmmAlQura.toHijri(today).monthKey)
                }
            }.onFailure { failed = true }
        }

        // Weather: the phone's place when allowed and known, else the chosen city.
        runCatching {
            val place = weatherPlace(c, prefs, now)
            if (place != null) {
                prefs.weather = OpenMeteo.current(place.lat, place.lon, now)
                prefs.weatherPlace = place.name
                prefs.lastError = ""
            }
        }.onFailure {
            failed = true
            prefs.lastError = "تعذّر تحديث الطقس"
        }

        WidgetRenderer.updateAll(c)
        // A failed read waits for the next hourly run; retrying sooner only drains the battery.
        return if (failed && runAttemptCount < 2) Result.retry() else Result.success()
    }

    private fun weatherPlace(c: Context, prefs: Prefs, now: Long): Place? {
        if (prefs.useLocation && Locator.hasPermission(c)) {
            Locator.lastKnown(c, now)?.let { l ->
                val old = prefs.here
                val moved = old == null || distanceKm(old.lat, old.lon, l.latitude, l.longitude) > 5
                val name = if (moved || old?.name.isNullOrBlank()) Locator.cityName(c, l.latitude, l.longitude) ?: old?.name ?: "" else old!!.name
                prefs.here = Place(name, l.latitude, l.longitude)
                prefs.hereAt = l.time
            }
            prefs.here?.let { return it.copy(name = it.name.ifBlank { "موقعك الحالي" }) }
        }
        prefs.cityPlace?.let { return it }
        val found = OpenMeteo.findCity(prefs.city)
        if (found == null) { prefs.cityMissing = true; return null }
        prefs.cityPlace = found
        prefs.cityMissing = false
        return found
    }

    private fun distanceKm(a: Double, b: Double, c: Double, d: Double): Double {
        val r = Math.toRadians(1.0)
        val x = (d - b) * r * Math.cos((a + c) / 2 * r)
        val y = (c - a) * r
        return Math.sqrt(x * x + y * y) * 6371
    }
}
