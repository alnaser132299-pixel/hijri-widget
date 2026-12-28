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

/** One day of the weekly forecast. [date] is yyyy-mm-dd. */
data class DayForecast(val date: String, val code: Int, val high: Int, val low: Int) {
    val sky: Sky get() = Sky.of(code)
}

/** The free weather sources the person can pick from, after comparing them on their phone. */
enum class Provider(val id: String, val words: String) {
    AUTO("best_match", "تلقائي"),
    ECMWF("ecmwf_ifs025", "النموذج الأوروبي"),
    GFS("gfs_seamless", "النموذج الأمريكي"),
    ICON("icon_seamless", "النموذج الألماني"),
    MET("met_norway", "الأرصاد النرويجية (Yr)");

    companion object {
        fun of(id: String?) = values().firstOrNull { it.id == id } ?: AUTO
    }
}

/** Where the weather comes from. A different provider only needs another implementation. */
interface WeatherSource {
    val creditName: String
    /** Today's weather and the week ahead. */
    fun current(lat: Double, lon: Double, now: Long): Pair<Weather, List<DayForecast>>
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

    /** The days of the forecast, as many as came and are complete. */
    fun forecast(json: String): List<DayForecast> {
        val d = JSONObject(json).optJSONObject("daily") ?: return emptyList()
        val dates = d.optJSONArray("time") ?: return emptyList()
        val codes = d.optJSONArray("weather_code")
        val hi = d.optJSONArray("temperature_2m_max")
        val lo = d.optJSONArray("temperature_2m_min")
        return (0 until minOf(dates.length(), 7)).mapNotNull { i ->
            if (codes == null || hi == null || lo == null || i >= codes.length() || i >= hi.length() || i >= lo.length()) return@mapNotNull null
            if (codes.isNull(i) || hi.isNull(i) || lo.isNull(i)) return@mapNotNull null
            DayForecast(dates.getString(i), codes.getInt(i), hi.getDouble(i).roundToInt(), lo.getDouble(i).roundToInt())
        }
    }

    fun city(json: String): Place? {
        val a = JSONObject(json).optJSONArray("results") ?: return null
        if (a.length() == 0) return null
        val r = a.getJSONObject(0)
        val name = r.optString("name").ifBlank { return null }
        return Place(name, r.getDouble("latitude"), r.getDouble("longitude"))
    }
}

/** MET Norway's locationforecast (compact), as https://api.met.no gives it. */
object MetNorwayParse {
    /** Yr's symbol names, as WMO codes so the rest of the app is the same for every source. */
    fun code(symbol: String?): Int {
        val s = symbol ?: return 3
        return when {
            s.contains("thunder") -> 95
            s.contains("snow") || s.contains("sleet") -> 71
            s.contains("heavyrain") -> 65
            s.contains("rain") -> if (s.startsWith("light")) 61 else 63
            s.startsWith("fog") -> 45
            s.startsWith("clearsky") -> 0
            s.startsWith("fair") -> 1
            s.startsWith("partlycloudy") -> 2
            else -> 3
        }
    }

    /**
     * Now, and each day's high and low in the phone's time zone ([offsetHours] from UTC for each instant).
     * [now] is when it was read; the forecast step closest to it is "now".
     */
    /** What one MET read gives: now, the days, and the local hour today's readings start at (null if none). */
    data class MetRead(val weather: Weather, val week: List<DayForecast>, val todayFrom: Int?)

    /** Today's high and low only count once readings reach back to the morning; before that they'd be too narrow. */
    const val FULL_DAY_FROM = 9

    fun read(json: String, now: Long, offsetHours: (Long) -> Double): MetRead {
        val series = JSONObject(json).getJSONObject("properties").getJSONArray("timeseries")
        if (series.length() == 0) throw IllegalArgumentException("no forecast")
        data class Step(val at: Long, val temp: Double, val symbol: String?)
        val steps = (0 until series.length()).map { i ->
            val e = series.getJSONObject(i)
            val at = java.time.Instant.parse(e.getString("time")).toEpochMilli()
            val data = e.getJSONObject("data")
            val t = data.getJSONObject("instant").getJSONObject("details").getDouble("air_temperature")
            val sym = data.optJSONObject("next_1_hours")?.optJSONObject("summary")?.optString("symbol_code")
                ?: data.optJSONObject("next_6_hours")?.optJSONObject("summary")?.optString("symbol_code")
            Step(at, t, sym?.ifBlank { null })
        }
        val cur = steps.minByOrNull { kotlin.math.abs(it.at - now) }!!
        if (cur.temp.isNaN() || cur.temp < -90 || cur.temp > 70) throw IllegalArgumentException("temperature out of range")
        fun day(at: Long) = java.time.LocalDate.ofEpochDay(Math.floorDiv(at + (offsetHours(at) * 3_600_000).toLong(), 86_400_000L))
        fun hour(at: Long) = ((at + (offsetHours(at) * 3_600_000).toLong()) / 3_600_000L % 24).toInt()
        val week = steps.groupBy { day(it.at) }.toSortedMap().entries.mapNotNull { (d, list) ->
            // A day only counts with readings from morning to evening, so a half day doesn't give a wrong high or low.
            // Today is kept even when only its rest is left (the series starts at the current hour);
            // [mergeToday] adds what an earlier read of the same day saw.
            val hours = list.map { hour(it.at) }
            if (d != day(now) && (hours.min() > 9 || hours.max() < 15)) return@mapNotNull null
            val midday = list.minByOrNull { kotlin.math.abs(hour(it.at) - 13) }?.symbol
            DayForecast(d.toString(), code(midday), list.maxOf { it.temp }.roundToInt(), list.minOf { it.temp }.roundToInt())
        }.take(7)
        val today = week.firstOrNull { it.date == day(now).toString() }
        val todayFrom = steps.filter { day(it.at) == day(now) }.minOfOrNull { hour(it.at) }
        val full = todayFrom != null && todayFrom <= FULL_DAY_FROM
        return MetRead(
            Weather(
                temp = cur.temp.roundToInt(),
                code = code(cur.symbol),
                night = cur.symbol?.endsWith("_night") == true,
                high = if (full) today?.high else null,
                low = if (full) today?.low else null,
                fetchedAt = now,
            ),
            week,
            todayFrom,
        )
    }

    /**
     * Today's high and low widened by an earlier read of the same day ([earlier], whose today readings started
     * at [earlierFrom]), since MET's series only covers the hours still ahead. They're shown only once the
     * readings together reach back to the morning. Other days are left as they are.
     */
    fun mergeToday(r: MetRead, earlier: List<DayForecast>, earlierFrom: Int?, today: String): MetRead {
        val now = r.week.firstOrNull { it.date == today }
        val old = earlier.firstOrNull { it.date == today }
        val merged = if (now != null && old != null) now.copy(high = maxOf(now.high, old.high), low = minOf(now.low, old.low)) else now
        val from = listOfNotNull(r.todayFrom, if (old != null) earlierFrom else null).minOrNull()
        val full = merged != null && from != null && from <= FULL_DAY_FROM
        return MetRead(
            r.weather.copy(high = if (full) merged!!.high else null, low = if (full) merged!!.low else null),
            if (merged == null) r.week else r.week.map { if (it.date == today) merged else it },
            from,
        )
    }
}
