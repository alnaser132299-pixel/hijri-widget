package sd.taqweem.widget

import android.content.Context
import android.icu.text.NumberFormat
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import java.util.Date
import java.util.Locale

/** Everything a widget shows, worked out once per redraw. */
data class Today(
    val hijri: HDate,
    val hijriText: String,
    val yearText: String,
    val gregText: String,
    val moon: MoonPhase,
    val weather: Weather?,
    val tempText: String,
    val place: String,
    val note: String,
    val adjust: Int,
    val source: Hijri.Source = Hijri.Source.UMM_AL_QURA,
) {
    companion object {
        private const val WEATHER_TOO_OLD = 6 * 60 * 60 * 1000L

        /** Arabic text, with the same digits the phone's clock uses: Arabic-Indic on an Arabic phone, Western otherwise. */
        fun locale(): ULocale =
            if (Locale.getDefault().language == "ar") ULocale.forLocale(Locale.getDefault()) else ULocale("ar@numbers=latn")

        fun num(n: Int, l: ULocale = locale()): String = NumberFormat.getIntegerInstance(l).apply { isGroupingUsed = false }.format(n.toLong())

        /** A temperature kept left to right, so a minus sign stays in front in Arabic text. */
        fun temp(t: Int, l: ULocale = locale()) = "\u2066${if (t < 0) "-" else ""}${num(kotlin.math.abs(t), l)}°\u2069"

        fun now(c: Context): Today {
            val prefs = Prefs(c)
            val now = System.currentTimeMillis()
            val l = locale()
            val h = HijriState.now(c)
            val wx = prefs.weather?.takeIf { now - it.fetchedAt in 0..WEATHER_TOO_OLD }
            val note = when {
                wx != null -> ""
                prefs.cityMissing && !prefs.useLocation -> c.getString(R.string.city_not_found_short)
                prefs.lastError.isNotEmpty() -> c.getString(R.string.weather_unavailable)
                else -> c.getString(R.string.weather_loading)
            }
            return Today(
                hijri = h.shown,
                hijriText = "${num(h.shown.day, l)} ${Hijri.monthName(h.shown)}",
                yearText = "${num(h.shown.year, l)} هـ",
                gregText = SimpleDateFormat("EEEE d MMMM", l).format(Date(now)),
                moon = Moon.phase(now),
                weather = wx,
                tempText = wx?.let { temp(it.temp, l) } ?: "",
                place = prefs.weatherPlace,
                note = note,
                adjust = h.offset,
                source = h.source,
            )
        }
    }
}
