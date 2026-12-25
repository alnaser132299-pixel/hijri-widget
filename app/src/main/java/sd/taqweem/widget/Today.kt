package sd.taqweem.widget

import android.content.Context
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/** Everything a widget shows, worked out once per redraw. */
data class Today(
    val hijri: HDate,
    val hijriText: String,
    val yearText: String,
    val gregText: String,
    val moon: MoonPhase,
    val weather: Weather?,
    val place: String,
    val note: String,
    val adjust: Int,
) {
    companion object {
        private const val WEATHER_TOO_OLD = 6 * 60 * 60 * 1000L
        private val AR = ULocale("ar@numbers=latn")

        fun now(c: Context): Today {
            val prefs = Prefs(c)
            val now = System.currentTimeMillis()
            val day = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
            val h = Hijri.today(day, prefs.online, prefs.adjust, UmmAlQura)
            val wx = prefs.weather?.takeIf { now - it.fetchedAt in 0..WEATHER_TOO_OLD }
            val note = when {
                wx != null -> ""
                prefs.cityMissing && !prefs.useLocation -> "المدينة غير موجودة"
                prefs.lastError.isNotEmpty() -> "بدون طقس"
                else -> "..."
            }
            return Today(
                hijri = h,
                hijriText = "${h.day} ${Hijri.monthName(h)}",
                yearText = "${h.year} هـ",
                gregText = SimpleDateFormat("EEEE d MMMM", AR).format(Date(now)),
                moon = Moon.phase(now),
                weather = wx,
                place = prefs.weatherPlace,
                note = note,
                adjust = prefs.adjust,
            )
        }
    }
}
