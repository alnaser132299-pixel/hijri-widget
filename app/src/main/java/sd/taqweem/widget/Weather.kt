package sd.taqweem.widget

import org.json.JSONObject
import kotlin.math.roundToInt

enum class Sky(val words: String) {
    CLEAR("صافٍ"), PARTLY("غائم جزئياً"), CLOUD("غائم"), FOG("ضباب"),
    DRIZZLE("رذاذ"), RAIN("مطر"), SNOW("ثلج"), STORM("عاصفة رعدية");

    companion object {
        /** WMO weather codes, as Open-Meteo gives them. */
        fun of(code: Int): Sky = when {
            code == 0 -> CLEAR
            code <= 2 -> PARTLY
            code == 3 -> CLOUD
            code <= 49 -> FOG
            code <= 59 -> DRIZZLE
            code <= 69 || code in 80..82 -> RAIN
            code <= 79 || code in 85..86 -> SNOW
            code >= 95 -> STORM
            else -> CLOUD
        }
    }
}

data class Weather(
    val temp: Int,
    val code: Int,
    val night: Boolean,
    val high: Int?,
    val low: Int?,
    val fetchedAt: Long,
) {
    val sky: Sky get() = Sky.of(code)
}

data class Place(val name: String, val lat: Double, val lon: Double)

/** Where the weather comes from. A different provider only needs another implementation. */
interface WeatherSource {
    val creditName: String
    fun current(lat: Double, lon: Double, now: Long): Weather
    fun findCity(query: String): Place?
}

object OpenMeteoParse {
    fun weather(json: String, now: Long): Weather {
        val o = JSONObject(json)
        val cur = o.getJSONObject("current")
        val t = cur.getDouble("temperature_2m")
        if (t.isNaN() || t < -90 || t > 70) throw IllegalArgumentException("temperature out of range")
        val daily = o.optJSONObject("daily")
        fun first(name: String): Int? {
            val a = daily?.optJSONArray(name) ?: return null
            if (a.length() == 0 || a.isNull(0)) return null
            return a.getDouble(0).roundToInt()
        }
        return Weather(
            temp = t.roundToInt(),
            code = cur.optInt("weather_code", 3),
            night = cur.optInt("is_day", 1) == 0,
            high = first("temperature_2m_max"),
            low = first("temperature_2m_min"),
            fetchedAt = now,
        )
    }

    fun city(json: String): Place? {
        val a = JSONObject(json).optJSONArray("results") ?: return null
        if (a.length() == 0) return null
        val r = a.getJSONObject(0)
        val name = r.optString("name").ifBlank { return null }
        return Place(name, r.getDouble("latitude"), r.getDouble("longitude"))
    }
}
