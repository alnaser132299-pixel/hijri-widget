package sd.taqweem.widget

import android.content.Context
import android.content.SharedPreferences

/** Everything the app remembers, on the phone only. */
class Prefs(context: Context) {
    private val p: SharedPreferences = context.applicationContext.getSharedPreferences("hijri_widget", Context.MODE_PRIVATE)

    var adjust: Int
        get() = Hijri.clampAdjust(p.getInt("adjust", 0))
        set(v) = p.edit().putInt("adjust", Hijri.clampAdjust(v)).apply()

    var online: Hijri.Online?
        get() = if (!p.contains("online_day")) null else
            Hijri.Online(p.getInt("online_shift", 0), p.getLong("online_day", 0), p.getInt("online_month", 0))
        set(v) {
            val e = p.edit()
            if (v == null) e.remove("online_day").remove("online_shift").remove("online_month")
            else e.putInt("online_shift", v.shift).putLong("online_day", v.fetchedDay).putInt("online_month", v.monthKey)
            e.apply()
        }

    var city: String
        get() = p.getString("city", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_CITY
        set(v) = p.edit().putString("city", v.trim()).apply()

    /** The place found for [city], so the name is looked up once. */
    var cityPlace: Place?
        get() = place("city_place")?.takeIf { p.getString("city_place_q", null) == city }
        set(v) = putPlace("city_place", v).also { p.edit().putString("city_place_q", city).apply() }

    var cityMissing: Boolean
        get() = p.getBoolean("city_missing", false) && p.getString("city_place_q", null) == city
        set(v) = p.edit().putBoolean("city_missing", v).putString("city_place_q", city).apply()

    var useLocation: Boolean
        get() = p.getBoolean("use_location", false)
        set(v) = p.edit().putBoolean("use_location", v).apply()

    /** The phone's last known place, with the time it was taken. */
    var here: Place?
        get() = place("here")
        set(v) = putPlace("here", v)

    var hereAt: Long
        get() = p.getLong("here_at", 0)
        set(v) = p.edit().putLong("here_at", v).apply()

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

    /** The place name shown under the weather. */
    var weatherPlace: String
        get() = p.getString("wx_place", "") ?: ""
        set(v) = p.edit().putString("wx_place", v).apply()

    var lockNote: Boolean
        get() = p.getBoolean("lock_note", false)
        set(v) = p.edit().putBoolean("lock_note", v).apply()

    var lastError: String
        get() = p.getString("last_error", "") ?: ""
        set(v) = p.edit().putString("last_error", v).apply()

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
    }
}
