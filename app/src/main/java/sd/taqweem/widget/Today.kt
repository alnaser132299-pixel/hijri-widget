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
    /** The next prayer, e.g. "العصر 3:16", and when it starts; null when prayer times are off or no place is known. */
    val prayerText: String? = null,
    val prayerAt: Long? = null,
    /** A line about the coming occasion, or null when occasions are off. */
    val occasion: String? = null,
    /** A quiet line for the space under the dates: tonight's moon, and sunrise and sunset where the place is known. */
    val info: String = "",
    /** The Gregorian date without the weekday, for the small size. */
    val gregShort: String = gregText,
) {
    companion object {
        private const val WEATHER_TOO_OLD = 6 * 60 * 60 * 1000L

        /** Arabic text, with the same digits the phone's clock uses: Arabic-Indic on an Arabic phone, Western otherwise. */
        fun locale(): ULocale =
            if (Locale.getDefault().language == "ar") ULocale.forLocale(Locale.getDefault()) else ULocale("ar@numbers=latn")

        fun num(n: Int, l: ULocale = locale()): String = NumberFormat.getIntegerInstance(l).apply { isGroupingUsed = false }.format(n.toLong())

        /** A temperature kept left to right, so a minus sign stays in front in Arabic text. */
        fun temp(t: Int, l: ULocale = locale()) = "\u2066${if (t < 0) "-" else ""}${num(kotlin.math.abs(t), l)}°\u2069"

        /** The next prayer at the last known place, worked out on the phone. */
        fun nextPrayer(c: Context, prefs: Prefs, now: Long, l: ULocale): Pair<String?, Long?> {
            val place = prefs.lastPlace ?: return c.getString(R.string.prayer_no_place) to null
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            fun times(d: java.time.LocalDate): DayTimes? {
                val off = zone.rules.getOffset(d.atTime(12, 0).atZone(zone).toInstant()).totalSeconds / 3600.0
                return PrayerTimes.compute(d.year, d.monthValue, d.dayOfMonth, place.lat, place.lon, off, prefs.prayerMethod, if (prefs.asrHanafi) 2 else 1)
            }
            val t0 = times(today) ?: return c.getString(R.string.prayer_none_here) to null
            val t1 = times(today.plusDays(1)) ?: return c.getString(R.string.prayer_none_here) to null
            // Wall-clock minutes, so a day with a daylight-saving change still lines up.
            val local = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
            val n = PrayerTimes.next(times(today.minusDays(1)), t0, t1, local.toSecondOfDay() / 60.0)
            val (hh, mm) = PrayerTimes.clock(n.atMinute, android.text.format.DateFormat.is24HourFormat(c))
            // From that day's midnight, so a prayer after midnight lands on the right day.
            val at = today.plusDays(n.dayOffset.toLong()).atStartOfDay().plusMinutes(n.atMinute.toLong()).atZone(zone).toInstant().toEpochMilli()
            return "${n.prayer.words} ${num(hh, l)}:${num(mm, l).padStart(2, num(0, l)[0])}" to at
        }

        private fun clockText(c: Context, minutes: Double, l: ULocale): String {
            val (hh, mm) = PrayerTimes.clock(minutes, android.text.format.DateFormat.is24HourFormat(c))
            return "\u2066${num(hh, l)}:${num(mm, l).padStart(2, num(0, l)[0])}\u2069"
        }

        /** "إضاءة القمر ٩٨٪" then, on a second line, "الشروق ٦:١٤ · الغروب ٥:٢٧"; worked out on the phone. */
        fun info(c: Context, prefs: Prefs, now: Long, moon: MoonPhase, l: ULocale): String {
            // Each label is kept on the same line as its value. The moon's name is on the year line already.
            val parts = mutableListOf("${c.getString(R.string.moon_lit)}\u00A0${num((moon.lit * 100).toInt(), l)}٪")
            val place = prefs.lastPlace
            if (place != null) {
                val zone = java.time.ZoneId.systemDefault()
                val d = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                val off = zone.rules.getOffset(d.atTime(12, 0).atZone(zone).toInstant()).totalSeconds / 3600.0
                // Sunrise and sunset don't depend on the prayer method.
                PrayerTimes.compute(d.year, d.monthValue, d.dayOfMonth, place.lat, place.lon, off, PrayerMethod.EGYPT)?.let {
                    parts += "${c.getString(R.string.sunrise)}\u00A0${clockText(c, it.sunrise, l)}"
                    parts += "${c.getString(R.string.sunset)}\u00A0${clockText(c, it.maghrib, l)}"
                }
            }
            // The moon on the first line, sunrise and sunset together on the second (the large size shows two lines).
            return parts.first() + if (parts.size > 1) "\n" + parts.drop(1).joinToString("  ·  ") else ""
        }

        fun now(c: Context): Today {
            val prefs = Prefs(c)
            val now = System.currentTimeMillis()
            val l = locale()
            val h = HijriState.now(c)
            // A city that wasn't found shows that, not the last city's weather.
            val wx = prefs.weather?.takeIf { now - it.fetchedAt in 0..WEATHER_TOO_OLD && !(prefs.cityMissing && !prefs.useLocation) }
            val note = when {
                wx != null -> ""
                prefs.cityMissing && !prefs.useLocation -> c.getString(R.string.city_not_found_short)
                prefs.lastError.isNotEmpty() -> c.getString(R.string.weather_unavailable)
                else -> c.getString(R.string.weather_loading)
            }
            val (prayerText, prayerAt) = if (prefs.prayerOn) nextPrayer(c, prefs, now, l) else (null to null)
            val moon = Moon.phase(now)
            val occasion = if (prefs.occasionsOn) Occasions.line(h.shown, UmmAlQura, prefs.known) { num(it, l) }.ifBlank { null } else null
            return Today(
                hijri = h.shown,
                hijriText = "${num(h.shown.day, l)} ${Hijri.monthName(h.shown)}",
                yearText = "${num(h.shown.year, l)} هـ",
                gregText = SimpleDateFormat("EEEE d MMMM", l).format(Date(now)),
                moon = moon,
                weather = wx,
                tempText = wx?.let { temp(it.temp, l) } ?: "",
                place = prefs.weatherPlace,
                note = note,
                adjust = h.offset,
                source = h.source,
                prayerText = prayerText,
                prayerAt = prayerAt,
                occasion = occasion,
                info = info(c, prefs, now, moon, l),
                gregShort = SimpleDateFormat("d MMMM", l).format(Date(now)),
            )
        }
    }
}
