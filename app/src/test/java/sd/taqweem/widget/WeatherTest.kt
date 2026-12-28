package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    private val sample = """{"current":{"time":"2026-12-25T18:00","temperature_2m":27.6,"weather_code":2,"is_day":0},
        "daily":{"time":["2026-12-25"],"temperature_2m_max":[33.4],"temperature_2m_min":[17.5]}}"""

    @Test fun readsOpenMeteo() {
        val w = OpenMeteoParse.weather(sample, 99)
        assertEquals(28, w.temp)
        assertEquals(Sky.PARTLY, w.sky)
        assertTrue(w.night)
        assertEquals(33, w.high)
        assertEquals(18, w.low)
        assertEquals(99, w.fetchedAt)
    }

    @Test fun readsTheWeek() {
        val j = """{"current":{"temperature_2m":30,"weather_code":0,"is_day":1},"daily":{"time":["2026-12-25","2026-12-26","2026-12-27"],
            "weather_code":[0,2,null],"temperature_2m_max":[33.4,32.6,31],"temperature_2m_min":[17.5,18.4,16]}}"""
        val f = OpenMeteoParse.forecast(j)
        assertEquals(2, f.size)
        assertEquals(DayForecast("2026-12-26", 2, 33, 18), f[1])
        assertTrue(OpenMeteoParse.forecast("""{"current":{}}""").isEmpty())
    }

    @Test fun dailyIsOptional() {
        val w = OpenMeteoParse.weather("""{"current":{"temperature_2m":30,"weather_code":0,"is_day":1}}""", 0)
        assertNull(w.high)
        assertEquals(Sky.CLEAR, w.sky)
    }

    @Test(expected = Exception::class) fun rejectsMissingCurrent() {
        OpenMeteoParse.weather("""{"error":true}""", 0)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsImpossibleTemperature() {
        OpenMeteoParse.weather("""{"current":{"temperature_2m":400,"weather_code":0}}""", 0)
    }

    @Test fun readsCity() {
        val p = OpenMeteoParse.city("""{"results":[{"name":"أم درمان","latitude":15.64,"longitude":32.48}]}""")!!
        assertEquals("أم درمان", p.name)
        assertEquals(15.64, p.lat, 1e-9)
    }

    @Test fun noCity() {
        assertNull(OpenMeteoParse.city("""{"generationtime_ms":0.5}"""))
        assertNull(OpenMeteoParse.city("""{"results":[]}"""))
    }

    @Test fun weatherCodes() {
        assertEquals(Sky.CLEAR, Sky.of(0))
        assertEquals(Sky.PARTLY, Sky.of(1))
        assertEquals(Sky.CLOUD, Sky.of(3))
        assertEquals(Sky.FOG, Sky.of(45))
        assertEquals(Sky.DRIZZLE, Sky.of(53))
        assertEquals(Sky.RAIN, Sky.of(63))
        assertEquals(Sky.RAIN, Sky.of(81))
        assertEquals(Sky.SNOW, Sky.of(73))
        assertEquals(Sky.SNOW, Sky.of(86))
        assertEquals(Sky.STORM, Sky.of(95))
        assertEquals(Sky.STORM, Sky.of(99))
    }

    @Test fun layoutForSize() {
        assertEquals(Look.SMALL, Sizing.lookFor(180f, 180f))
        assertEquals(Look.SMALL, Sizing.lookFor(320f, 110f))
        assertEquals(Look.WIDE, Sizing.lookFor(320f, 150f))
        assertEquals(Look.WIDE, Sizing.lookFor(320f, 269f))
        assertEquals(Look.LARGE, Sizing.lookFor(320f, 300f))
        // optional lines need more height before the next size is used
        assertEquals(Look.WIDE, Sizing.lookFor(320f, 300f, largeRows = 2))
        assertEquals(Look.LARGE, Sizing.lookFor(320f, 320f, largeRows = 2))
        // Large text needs more room before each bigger size is used.
        assertEquals(Look.SMALL, Sizing.lookFor(320f, 140f, big = true))
        assertEquals(Look.WIDE, Sizing.lookFor(320f, 152f, big = true))
        assertEquals(Look.WIDE, Sizing.lookFor(320f, 300f, big = true))
        assertEquals(Look.LARGE, Sizing.lookFor(320f, 314f, big = true))
    }

    @Test fun readsMetNorway() {
        // 2026-12-27 in Khartoum (UTC+2): hourly from 16:00 UTC, then six-hourly.
        val steps = (0 until 40).map { i ->
            val at = java.time.Instant.parse("2026-12-27T16:00:00Z").plusSeconds(if (i < 24) i * 3600L else (24 + (i - 24) * 6) * 3600L)
            val temp = 25.0 + 8 * kotlin.math.sin((at.epochSecond / 3600.0 - 9) / 24 * 2 * Math.PI)
            val sym = if (i == 0) "clearsky_night" else "fair_day"
            """{"time":"$at","data":{"instant":{"details":{"air_temperature":$temp}},"next_1_hours":{"summary":{"symbol_code":"$sym"}}}}"""
        }
        val json = """{"properties":{"timeseries":[${steps.joinToString(",")}]}}"""
        val now = java.time.Instant.parse("2026-12-27T16:10:00Z").toEpochMilli()
        val r = MetNorwayParse.read(json, now) { 2.0 }
        val wx = r.weather
        val week = r.week
        assertEquals(0, wx.code)
        assertTrue(wx.night)
        assertEquals(kotlin.math.round(25.0 + 8 * kotlin.math.sin((java.time.Instant.parse("2026-12-27T16:00:00Z").epochSecond / 3600.0 - 9) / 24 * 2 * Math.PI)).toInt(), wx.temp)
        // Today is kept though only its evening is left, but its high and low aren't shown: they'd be too narrow.
        assertEquals("2026-12-27", week.first().date)
        assertEquals(18, r.todayFrom)
        assertNull(wx.high)
        assertNull(wx.low)
        assertEquals("2026-12-28", week[1].date)
        assertTrue(week[1].high > week[1].low)
    }

    @Test fun metSymbols() {
        assertEquals(0, MetNorwayParse.code("clearsky_day"))
        assertEquals(1, MetNorwayParse.code("fair_night"))
        assertEquals(2, MetNorwayParse.code("partlycloudy_day"))
        assertEquals(3, MetNorwayParse.code("cloudy"))
        assertEquals(45, MetNorwayParse.code("fog"))
        assertEquals(61, MetNorwayParse.code("lightrainshowers_day"))
        assertEquals(63, MetNorwayParse.code("rain"))
        assertEquals(65, MetNorwayParse.code("heavyrain"))
        assertEquals(71, MetNorwayParse.code("lightsnow"))
        assertEquals(95, MetNorwayParse.code("rainandthunder"))
        assertEquals(3, MetNorwayParse.code(null))
        assertEquals(Provider.AUTO, Provider.of("nonsense"))
        assertEquals(Provider.MET, Provider.of("met_norway"))
    }

    @Test fun agoInArabic() {
        assertEquals("الآن", Ago.words(20_000))
        assertEquals("قبل دقيقة", Ago.words(60_000))
        assertEquals("قبل دقيقتين", Ago.words(2 * 60_000L))
        assertEquals("قبل 5 دقائق", Ago.words(5 * 60_000L))
        assertEquals("قبل 25 دقيقة", Ago.words(25 * 60_000L))
        assertEquals("قبل ساعتين", Ago.words(130 * 60_000L))
        assertEquals("قبل 3 أيام", Ago.words(3 * 86_400_000L))
        assertEquals("الآن", Ago.words(-5000))
    }

    @Test fun metMorningKeepsToday() {
        // 10:00 in Khartoum: the series starts at 08:00 UTC; today still shows a high and low.
        val steps = (0 until 30).map { i ->
            val at = java.time.Instant.parse("2026-12-27T08:00:00Z").plusSeconds(i * 3600L)
            """{"time":"$at","data":{"instant":{"details":{"air_temperature":${20 + i % 12}}},"next_1_hours":{"summary":{"symbol_code":"fair_day"}}}}"""
        }
        val json = """{"properties":{"timeseries":[${steps.joinToString(",")}]}}"""
        val now = java.time.Instant.parse("2026-12-27T08:05:00Z").toEpochMilli()
        val r = MetNorwayParse.read(json, now) { 2.0 }
        val wx = r.weather
        assertEquals("2026-12-27", r.week.first().date)
        assertEquals(10, r.todayFrom)
        assertNull(wx.high) // from 10:00 only: not yet a whole day
        val merged = MetNorwayParse.mergeToday(r, listOf(DayForecast("2026-12-27", 1, 29, 18)), 0, "2026-12-27")
        assertEquals(31, merged.weather.high)
        assertEquals(18, merged.weather.low)
        assertTrue(!wx.night)
    }

    @Test fun metMergesEarlierRead() {
        val week = listOf(DayForecast("2026-12-27", 1, 28, 22), DayForecast("2026-12-28", 1, 33, 19))
        val r = MetNorwayParse.MetRead(Weather(25, 1, false, null, null, 0L), week, 14)
        val earlier = listOf(DayForecast("2026-12-27", 1, 34, 18), DayForecast("2026-12-28", 1, 40, 10))
        val m = MetNorwayParse.mergeToday(r, earlier, 7, "2026-12-27")
        assertEquals(34, m.weather.high)
        assertEquals(18, m.weather.low)
        assertEquals(7, m.todayFrom)
        assertEquals(DayForecast("2026-12-27", 1, 34, 18), m.week[0])
        assertEquals(week[1], m.week[1])
        // An earlier read that also started late: still not a whole day.
        assertNull(MetNorwayParse.mergeToday(r, earlier, 12, "2026-12-27").weather.high)
        // Nothing earlier: today's partial range stays hidden.
        val none = MetNorwayParse.mergeToday(r, emptyList(), 0, "2026-12-27")
        assertNull(none.weather.high)
        assertEquals(14, none.todayFrom)
    }

    private fun metar(icao: String, lat: Double, lon: Double, temp: Any?, obsTime: Long, wx: String? = null, clouds: String = "[]") =
        """{"icaoId":"$icao","name":"$icao test","lat":$lat,"lon":$lon,"temp":$temp,"obsTime":$obsTime,"wxString":${wx?.let { "\"$it\"" } ?: "null"},"clouds":$clouds}"""

    @Test fun nearestStation() {
        val now = 1_766_896_000_000L // seconds below are now/1000 minus a little
        val t = now / 1000
        val json = "[" + listOf(
            metar("HSSK", 15.59, 32.55, 19, t - 1800, clouds = """[{"cover":"FEW","base":3000}]"""),
            metar("HSSK", 15.59, 32.55, 18, t - 5400),
            metar("HSFA", 15.80, 32.80, 17, t - 600), // farther
            metar("HSXX", 15.62, 32.47, null, t - 600), // no temperature
            metar("HSOL", 15.64, 32.49, 25, t - 4 * 3600), // too old
        ).joinToString(",") + "]"
        val o = StationParse.nearest(json, 15.64, 32.48, now)!!
        assertEquals("HSSK", o.icao)
        assertEquals(19.0, o.temp, 0.0)
        assertEquals(1, o.code)
        assertEquals((t - 1800) * 1000, o.at)
        assertTrue(o.km in 5.0..12.0)
        // Nothing near, or an empty answer: no station.
        assertNull(StationParse.nearest("[" + metar("FAR", 17.0, 34.0, 20, t) + "]", 15.64, 32.48, now))
        assertNull(StationParse.nearest("", 15.64, 32.48, now))
        assertNull(StationParse.nearest("[]", 15.64, 32.48, now))
    }

    @Test fun stationSkyAndCombine() {
        assertEquals(95, StationParse.code("TSRA", emptyList(), true))
        assertEquals(61, StationParse.code("-RA", emptyList(), true))
        assertEquals(63, StationParse.code("RA", emptyList(), true))
        assertEquals(45, StationParse.code("FG", emptyList(), true))
        assertEquals(3, StationParse.code(null, listOf("FEW", "BKN"), true))
        assertEquals(2, StationParse.code("HZ", listOf("SCT"), true))
        assertEquals(0, StationParse.code(null, listOf("CAVOK"), true))
        assertEquals(0, StationParse.code(null, emptyList(), true))
        assertNull(StationParse.code(null, emptyList(), false))
        val model = Weather(21, 2, true, 33, 20, 5L)
        val o = StationParse.Obs("HSSK", "x", 18.6, null, 0L, 9.0)
        val w = StationParse.combine(model, o)
        assertEquals(19, w.temp)
        assertEquals(2, w.code) // the model's sky when the station says nothing
        assertEquals(19, w.low) // widened to the measured temperature
        assertEquals(33, w.high)
        assertTrue(w.night)
    }
}
