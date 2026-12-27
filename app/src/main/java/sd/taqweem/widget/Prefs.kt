package sd.taqweem.widget

import android.content.Context
import android.content.SharedPreferences

/** How the widget looks. */
enum class Theme { PAPER, GLASS, PATTERN, WALLPAPER }

/** Everything the app remembers, on the phone only. */
class Prefs(context: Context) {
    private val p: SharedPreferences = context.applicationContext.getSharedPreferences("hijri_widget", Context.MODE_PRIVATE)

    var adjust: Hijri.Adjust?
        get() = if (!p.contains("adj_steps")) null else Hijri.Adjust(
            p.getInt("adj_steps", 0), p.getInt("adj_days", 0), p.getLong("adj_anchor", 0),
            HDate(p.getInt("adj_y", 0), p.getInt("adj_m", 0), p.getInt("adj_d", 0)),
        )
        set(v) {
            val e = p.edit()
            e.remove("adj_month") // from a test build
            if (v == null) e.remove("adj_steps") else e.putInt("adj_steps", v.steps).putInt("adj_days", v.days)
                .putLong("adj_anchor", v.anchorDay).putInt("adj_y", v.label.year).putInt("adj_m", v.label.month).putInt("adj_d", v.label.day)
            e.apply()
        }

    var online: Hijri.Online?
        get() = if (!p.contains("net_day")) null else Hijri.Online(
            HDate(p.getInt("net_y", 0), p.getInt("net_m", 0), p.getInt("net_d", 0)), p.getLong("net_day", 0),
        )
        set(v) {
            val e = p.edit()
            if (v == null) e.remove("net_day") else e.putInt("net_y", v.date.year).putInt("net_m", v.date.month)
                .putInt("net_d", v.date.day).putLong("net_day", v.fetchedDay)
            e.apply()
        }

    /** Month lengths the announcements showed (month key to 29 or 30), so counting across those months is right. */
    var known: Map<Int, Int>
        get() = (p.getString("known_months", "") ?: "").split(',').mapNotNull { e ->
            val (k, v) = e.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            val key = k.toIntOrNull(); val len = v.toIntOrNull()
            if (key != null && (len == 29 || len == 30)) key to len else null
        }.toMap()
        set(v) = p.edit().putString("known_months", v.entries.joinToString(",") { "${it.key}:${it.value}" }).remove("known30").apply()

    /** When the internet date was last asked for and answered. */
    var onlineAskedAt: Long
        get() = p.getLong("net_asked", 0)
        set(v) = p.edit().putLong("net_asked", v).apply()

    var city: String
        get() = p.getString("city", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_CITY
        set(v) = p.edit().putString("city", v.trim()).apply()

    /** The place found for [city], so the name is looked up once. */
    var cityPlace: Place?
        get() = place("city_place")?.takeIf { p.getString("city_place_q", null) == city }
        set(v) = putPlace("city_place", v).also { p.edit().putString("city_place_q", city).apply() }

    var cityMissing: Boolean
        get() = p.getBoolean("city_missing", false) && p.getString("city_place_q", null) == city
        // A city that wasn't found has no place: the last city's place must not count as this one's.
        set(v) = p.edit().putBoolean("city_missing", v).putString("city_place_q", city)
            .apply { if (v) remove("city_place_name").remove("city_place_lat").remove("city_place_lon") }.apply()

    var useLocation: Boolean
        get() = p.getBoolean("use_location", false)
        set(v) = p.edit().putBoolean("use_location", v).apply()

    /** The phone's last known place, with the time it was taken. */
    var here: Place?
        get() = place("here")
        set(v) = putPlace("here", v)

    var weather: Weather?
        get() = if (!p.contains("wx_at")) null else Weather(
            p.getInt("wx_t", 0), p.getInt("wx_code", 3), p.getBoolean("wx_night", false),
            p.getInt("wx_hi", Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE },
            p.getInt("wx_lo", Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE },
            p.getLong("wx_at", 0),
        )
        set(v) {
            val e = p.edit()
            if (v == null) e.remove("wx_at") else e.putInt("wx_t", v.temp).putInt("wx_code", v.code)
                .putBoolean("wx_night", v.night).putInt("wx_hi", v.high ?: Int.MIN_VALUE)
                .putInt("wx_lo", v.low ?: Int.MIN_VALUE).putLong("wx_at", v.fetchedAt)
            e.apply()
        }

    /** The source and place the stored forecast came from. */
    var forecastFrom: String
        get() = p.getString("forecast_from", "") ?: ""
        set(v) = p.edit().putString("forecast_from", v).apply()

    /** The day and local hour MET's readings for that day reached back to, across that day's reads. */
    var todayFrom: Pair<String, Int>?
        get() = (p.getString("today_from", "") ?: "").split(',').let { e ->
            e.getOrNull(1)?.toIntOrNull()?.let { e[0] to it }
        }
        set(v) = p.edit().putString("today_from", v?.let { "${it.first},${it.second}" } ?: "").apply()

    /** The weather source the person picked after comparing them. */
    var provider: Provider
        get() = Provider.of(p.getString("wx_provider", null))
        set(v) = p.edit().putString("wx_provider", v.id).apply()

    /** The place name shown under the weather. */
    var weatherPlace: String
        get() = p.getString("wx_place", "") ?: ""
        set(v) = p.edit().putString("wx_place", v).apply()

    /** The place last used for the weather, which the prayer times use too. */
    var lastPlace: Place?
        get() = place("last_place")
        set(v) = putPlace("last_place", v)

    /** The week ahead, as "date,code,high,low;..." */
    var forecast: List<DayForecast>
        get() = (p.getString("forecast", "") ?: "").split(';').mapNotNull { e ->
            val f = e.split(',')
            if (f.size != 4) null else runCatching { DayForecast(f[0], f[1].toInt(), f[2].toInt(), f[3].toInt()) }.getOrNull()
        }
        set(v) = p.edit().putString("forecast", v.joinToString(";") { "${it.date},${it.code},${it.high},${it.low}" }).apply()

    var prayerOn: Boolean
        get() = p.getBoolean("prayer_on", false)
        set(v) = p.edit().putBoolean("prayer_on", v).apply()

    var prayerMethod: PrayerMethod
        get() = runCatching { PrayerMethod.valueOf(p.getString("prayer_method", "") ?: "") }.getOrDefault(PrayerMethod.EGYPT)
        set(v) = p.edit().putString("prayer_method", v.name).apply()

    var asrHanafi: Boolean
        get() = p.getBoolean("asr_hanafi", false)
        set(v) = p.edit().putBoolean("asr_hanafi", v).apply()

    var occasionsOn: Boolean
        get() = p.getBoolean("occasions_on", false)
        set(v) = p.edit().putBoolean("occasions_on", v).apply()

    var whiteDaysOn: Boolean
        get() = p.getBoolean("white_on", false)
        set(v) = p.edit().putBoolean("white_on", v).apply()

    /** The Hijri month the white-days reminder was last sent for. */
    var whiteNotified: Int
        get() = p.getInt("white_notified", -1)
        set(v) = p.edit().putInt("white_notified", v).apply()

    var theme: Theme
        get() = runCatching { Theme.valueOf(p.getString("theme", "") ?: "") }.getOrDefault(Theme.PAPER)
        set(v) = p.edit().putString("theme", v.name).apply()

    var smartTaps: Boolean
        get() = p.getBoolean("smart_taps", false)
        set(v) = p.edit().putBoolean("smart_taps", v).apply()

    /** Whether the widget shows its own clock (the status bar has one too). */
    var showClock: Boolean
        get() = p.getBoolean("show_clock", true)
        set(v) = p.edit().putBoolean("show_clock", v).apply()

    /** The colour theme of the app and the widget. */
    var palette: Palette
        get() = Palette.of(p.getString("palette", null))
        set(v) = p.edit().putString("palette", v.name).apply()

    /** Larger dates and weather on the widget, for easier reading. */
    var bigText: Boolean
        get() = p.getBoolean("big_text", false)
        set(v) = p.edit().putBoolean("big_text", v).apply()

    /** How solid the widget's background is, 20 to 100 (below that the text can't be read over a light wallpaper). */
    var opacity: Int
        get() = p.getInt("opacity", 100).coerceIn(MIN_OPACITY, 100)
        set(v) = p.edit().putInt("opacity", v.coerceIn(MIN_OPACITY, 100)).apply()

    var lockNote: Boolean
        get() = p.getBoolean("lock_note", false)
        set(v) = p.edit().putBoolean("lock_note", v).apply()

    /** When the background update last finished. */
    var lastRun: Long
        get() = p.getLong("last_run", 0)
        set(v) = p.edit().putLong("last_run", v).apply()

    var lastError: String
        get() = p.getString("last_error", "") ?: ""
        set(v) = p.edit().putString("last_error", v).apply()

    /** Calls [l] whenever anything saved changes, from the app or from the background update. */
    fun listen(l: SharedPreferences.OnSharedPreferenceChangeListener) = p.registerOnSharedPreferenceChangeListener(l)
    fun unlisten(l: SharedPreferences.OnSharedPreferenceChangeListener) = p.unregisterOnSharedPreferenceChangeListener(l)

    private fun place(key: String): Place? {
        val name = p.getString("${key}_name", null) ?: return null
        if (!p.contains("${key}_lat")) return null
        return Place(name, Double.fromBits(p.getLong("${key}_lat", 0)), Double.fromBits(p.getLong("${key}_lon", 0)))
    }

    private fun putPlace(key: String, v: Place?) {
        val e = p.edit()
        if (v == null) e.remove("${key}_name").remove("${key}_lat").remove("${key}_lon")
        else e.putString("${key}_name", v.name).putLong("${key}_lat", v.lat.toRawBits()).putLong("${key}_lon", v.lon.toRawBits())
        e.apply()
    }

    companion object {
        const val DEFAULT_CITY = "أم درمان"
        const val MIN_OPACITY = 20
    }
}
