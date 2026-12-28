package sd.taqweem.widget

import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/** The source the person picked. */
fun weatherSource(p: Provider): WeatherSource = when (p) {
    Provider.MET -> MetNorway
    Provider.STATION -> Station
    else -> OpenMeteo(p)
}

/** Free weather with no key: https://open-meteo.com (CC BY 4.0), with one of its weather models. */
class OpenMeteo(private val model: Provider = Provider.AUTO) : WeatherSource {
    override val creditName = "Open-Meteo"

    override fun current(lat: Double, lon: Double, now: Long): Pair<Weather, List<DayForecast>> {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=7",
            lat, lon,
        ) + if (model == Provider.AUTO) "" else "&models=${model.id}"
        val json = Net.get(url)
        return OpenMeteoParse.weather(json, now) to OpenMeteoParse.forecast(json)
    }

    override fun findCity(query: String): Place? = Companion.findCity(query)

    companion object {
        fun findCity(query: String): Place? {
            val q = URLEncoder.encode(query.trim(), "UTF-8")
            return OpenMeteoParse.city(Net.get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=ar&format=json&name=$q"))
        }
    }
}

/** Free weather with no key from the Norwegian Meteorological Institute: https://api.met.no (CC BY 4.0). */
object MetNorway : WeatherSource {
    override val creditName = "MET Norway"

    override fun current(lat: Double, lon: Double, now: Long): Pair<Weather, List<DayForecast>> =
        read(lat, lon, now).let { it.weather to it.week }

    fun read(lat: Double, lon: Double, now: Long): MetNorwayParse.MetRead {
        val url = String.format(Locale.US, "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.2f&lon=%.2f", lat, lon)
        val zone = java.time.ZoneId.systemDefault()
        // MET Norway asks every app to name itself and a way to reach its maker: the app's public page.
        val agent = "HijriWidget/${BuildConfig.VERSION_NAME} github.com/alnaser132299-pixel/hijri-widget"
        return MetNorwayParse.read(Net.get(url, MET_BYTES, agent), now) { at ->
            zone.rules.getOffset(java.time.Instant.ofEpochMilli(at)).totalSeconds / 3600.0
        }
    }

    override fun findCity(query: String): Place? = OpenMeteo.findCity(query)

    private const val MET_BYTES = 256 * 1024

}

/**
 * The temperature measured at the nearest airport weather station (US Aviation Weather Center, public data),
 * with the high, low and week from Open-Meteo's best model.
 */
object Station : WeatherSource {
    override val creditName = "Aviation Weather Center"

    override fun current(lat: Double, lon: Double, now: Long): Pair<Weather, List<DayForecast>> =
        read(lat, lon, now).let { it.second to it.third }

    /** The reading itself too, for the compare screen. Throws [NoStationException] if no station is near. */
    fun read(lat: Double, lon: Double, now: Long): Triple<StationParse.Obs, Weather, List<DayForecast>> {
        val d = 0.6 // about 65 km each way, a little more than the farthest station used
        val url = String.format(
            Locale.US,
            "https://aviationweather.gov/api/data/metar?bbox=%.2f,%.2f,%.2f,%.2f&hours=3&format=json",
            lat - d, lon - d, lat + d, lon + d,
        )
        val obs = StationParse.nearest(Net.get(url), lat, lon, now) ?: throw NoStationException()
        val (model, week) = OpenMeteo(Provider.AUTO).current(lat, lon, now)
        return Triple(obs, StationParse.combine(model, obs), week)
    }

    override fun findCity(query: String): Place? = OpenMeteo.findCity(query)
}

/** The Hijri date by actual crescent sighting, from https://aladhan.com. */
object AlAdhan {
    fun hijriFor(year: Int, month: Int, day: Int): HDate {
        val url = String.format(Locale.US, "https://api.aladhan.com/v1/gToH/%02d-%02d-%04d?calendarMethod=HJCoSA", day, month, year)
        val h = JSONObject(Net.get(url)).getJSONObject("data").getJSONObject("hijri")
        return HDate(h.getString("year").toInt(), h.getJSONObject("month").getInt("number"), h.getString("day").toInt())
    }
}
