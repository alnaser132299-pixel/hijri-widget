package sd.taqweem.widget

import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/** Free weather with no key: https://open-meteo.com (CC BY 4.0). */
object OpenMeteo : WeatherSource {
    override val creditName = "Open-Meteo"

    override fun current(lat: Double, lon: Double, now: Long): Pair<Weather, List<DayForecast>> {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=7",
            lat, lon,
        )
        val json = Net.get(url)
        return OpenMeteoParse.weather(json, now) to OpenMeteoParse.forecast(json)
    }

    override fun findCity(query: String): Place? {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        return OpenMeteoParse.city(Net.get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=ar&format=json&name=$q"))
    }
}

/** The Hijri date by actual crescent sighting, from https://aladhan.com. */
object AlAdhan {
    fun hijriFor(year: Int, month: Int, day: Int): HDate {
        val url = String.format(Locale.US, "https://api.aladhan.com/v1/gToH/%02d-%02d-%04d?calendarMethod=HJCoSA", day, month, year)
        val h = JSONObject(Net.get(url)).getJSONObject("data").getJSONObject("hijri")
        return HDate(h.getString("year").toInt(), h.getJSONObject("month").getInt("number"), h.getString("day").toInt())
    }
}
