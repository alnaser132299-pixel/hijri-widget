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

        // The announced Hijri date: on a new day, and again every few hours, since an announcement can come late.
        // A date more than two days from Umm al-Qura is not believed.
        val force = inputData.getBoolean(FORCE, false)
        if (force || prefs.online?.fetchedDay != today || now - prefs.onlineAskedAt > ASK_AGAIN_MS) {
            runCatching {
                val net = AlAdhan.hijriFor(date.year, date.monthValue, date.dayOfMonth)
                prefs.onlineAskedAt = now
                if (Hijri.believable(net, today, UmmAlQura)) HijriState.newAnnouncement(c, Hijri.Online(net, today))
            }.onFailure { /* the date by Umm al-Qura stands in */ }
        }

        // Weather: the phone's place when allowed and known, else the chosen city.
        runCatching {
            val place = weatherPlace(c, prefs, now)
            if (place != null) {
                prefs.lastPlace = place
                // Which source and place the stored forecast came from, so only a matching one is merged.
                val from = String.format(java.util.Locale.US, "%s@%.2f,%.2f", prefs.provider.name, place.lat, place.lon)
                val wx: Weather
                val week: List<DayForecast>
                if (prefs.provider == Provider.MET) {
                    var r = MetNorway.read(place.lat, place.lon, now)
                    val earlierOk = prefs.forecastFrom == from && now - (prefs.weather?.fetchedAt ?: 0L) < DAY_MS
                    // A stored entry for today from an earlier day's read was a whole forecast day, from midnight.
                    val earlierFrom = prefs.todayFrom.let { if (it?.first == date.toString()) it.second else 0 }
                    if (earlierOk) r = MetNorwayParse.mergeToday(r, prefs.forecast, earlierFrom, date.toString())
                    prefs.todayFrom = r.todayFrom?.let { date.toString() to it }
                    wx = r.weather
                    week = r.week
                } else {
                    val r = weatherSource(prefs.provider).current(place.lat, place.lon, now)
                    wx = r.first
                    week = r.second
                }
                prefs.weather = wx
                prefs.forecast = week
                prefs.forecastFrom = from
                prefs.weatherPlace = place.name
                prefs.lastError = ""
            }
        }.onFailure {
            prefs.lastError = c.getString(if (it is NoStationException) R.string.weather_no_station else R.string.weather_failed)
        }

        Reminders.whiteDays(c)
        WidgetRenderer.updateAll(c)
        prefs.lastRun = System.currentTimeMillis() // tells an open settings screen the update is over
        // A failed read waits for the next run in half an hour; retrying sooner only drains the battery.
        return Result.success()
    }

    companion object {
        const val FORCE = "force"
        private const val ASK_AGAIN_MS = 4 * 60 * 60 * 1000L
        private const val DAY_MS = 24 * 60 * 60 * 1000L
    }

    private fun weatherPlace(c: Context, prefs: Prefs, now: Long): Place? {
        if (prefs.useLocation && Locator.hasPermission(c)) {
            Locator.lastKnown(c, now)?.let { l ->
                val old = prefs.here
                val moved = old == null || distanceKm(old.lat, old.lon, l.latitude, l.longitude) > 5
                val name = if (moved || old?.name.isNullOrBlank()) Locator.cityName(c, l.latitude, l.longitude) ?: old?.name ?: "" else old!!.name
                prefs.here = Place(name, l.latitude, l.longitude)
            }
            prefs.here?.let { return it.copy(name = it.name.ifBlank { c.getString(R.string.your_place) }) }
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
