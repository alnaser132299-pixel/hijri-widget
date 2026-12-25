package sd.taqweem.widget

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** How a country computes Fajr and Isha. Isha is an angle, or [ishaMinutes] after Maghrib. */
enum class PrayerMethod(val words: String, val fajr: Double, val isha: Double, val ishaMinutes: Int = 0) {
    EGYPT("الهيئة المصرية العامة للمساحة (السودان ومصر)", 19.5, 17.5),
    UMM_AL_QURA("أم القرى (السعودية)", 18.5, 0.0, 90),
    MWL("رابطة العالم الإسلامي", 18.0, 17.0),
    KARACHI("جامعة العلوم الإسلامية بكراتشي", 18.0, 18.0),
    ISNA("أمريكا الشمالية (ISNA)", 15.0, 15.0),
}

enum class Prayer(val words: String) { FAJR("الفجر"), DHUHR("الظهر"), ASR("العصر"), MAGHRIB("المغرب"), ISHA("العشاء") }

/** The five prayers and sunrise for one day, in minutes after local midnight. */
data class DayTimes(val fajr: Double, val sunrise: Double, val dhuhr: Double, val asr: Double, val maghrib: Double, val isha: Double) {
    fun of(p: Prayer) = when (p) {
        Prayer.FAJR -> fajr
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }
}

/**
 * Prayer times computed on the phone, with no internet, by the usual astronomical method
 * (the one praytimes.org publishes): the sun's position, then the hour it reaches each angle.
 */
object PrayerTimes {
    private const val RISE_SET = 0.833
    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun dtan(d: Double) = tan(Math.toRadians(d))
    private fun darcsin(x: Double) = Math.toDegrees(asin(x))
    private fun darccos(x: Double) = Math.toDegrees(acos(x))
    private fun darctan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun darccot(x: Double) = Math.toDegrees(atan(1 / x))
    private fun fix(a: Double, b: Double) = (a - b * floor(a / b)).let { if (it < 0) it + b else it }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year; var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** The sun's declination and the equation of time (hours), for a Julian day. */
    private fun sun(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * d, 360.0)
        val q = fix(280.459 + 0.98564736 * d, 360.0)
        val l = fix(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
        val e = 23.439 - 0.00000036 * d
        val ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15
        val eqt = q / 15 - fix(ra, 24.0)
        return darcsin(dsin(e) * dsin(l)) to eqt
    }

    /**
     * The times for a Gregorian date at a place. [zoneHours] is the place's offset from UTC that day.
     * [asrFactor] is 1 for most schools and 2 for the Hanafi school. Null if the sun never reaches an angle.
     */
    fun compute(
        year: Int, month: Int, day: Int, lat: Double, lon: Double, zoneHours: Double,
        method: PrayerMethod = PrayerMethod.EGYPT, asrFactor: Int = 1,
    ): DayTimes? {
        val jd = julian(year, month, day) - lon / (15 * 24.0)
        fun noon(t: Double) = fix(12 - sun(jd + t).second, 24.0)
        fun angleTime(angle: Double, t: Double, before: Boolean): Double {
            val decl = sun(jd + t).first
            val c = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            if (c < -1 || c > 1) return Double.NaN
            val h = darccos(c) / 15
            return noon(t) + if (before) -h else h
        }
        fun asr(t: Double): Double {
            val decl = sun(jd + t).first
            return angleTime(-darccot(asrFactor + dtan(abs(lat - decl))), t, false)
        }
        // A first guess at each time, then once more from it, as praytimes.org does.
        var t = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0)
        var noFajr = false
        var noIsha = false
        repeat(2) {
            val f = t.map { it / 24 }
            t = doubleArrayOf(
                angleTime(method.fajr, f[0], true), angleTime(RISE_SET, f[1], true), noon(f[2]),
                asr(f[3]), angleTime(RISE_SET, f[4], false),
                if (method.ishaMinutes > 0) Double.NaN else angleTime(method.isha, f[5], false),
            )
            // No sunrise or sunset at all (polar day or night): nothing sensible to show.
            if (t[1].isNaN() || t[2].isNaN() || t[3].isNaN() || t[4].isNaN()) return null
            // Keep the guesses usable for the next round even where an angle is never reached.
            noFajr = t[0].isNaN()
            noIsha = t[5].isNaN() && method.ishaMinutes == 0
            if (noFajr) t[0] = t[1] - 1.5
            if (noIsha) t[5] = t[4] + 1.5
        }
        // Far from the equator the sun may not reach the Fajr or Isha angle, or reach it very late:
        // then Fajr is at most half the night before sunrise and Isha at most half the night after sunset
        // ("middle of the night", the praytimes.org default).
        val night = 24 - (t[4] - t[1])
        val half = night / 2
        if (noFajr || t[1] - t[0] > half) t[0] = t[1] - half
        if (method.ishaMinutes == 0 && (noIsha || t[5] - t[4] > half)) t[5] = t[4] + half
        val shift = zoneHours - lon / 15
        fun min(h: Double) = (h + shift) * 60
        val maghrib = min(t[4])
        val isha = if (method.ishaMinutes > 0) maghrib + method.ishaMinutes else min(t[5])
        return DayTimes(min(t[0]), min(t[1]), min(t[2]), min(t[3]), maghrib, isha)
    }

    /** [atMinute] counts from midnight of the day [dayOffset] days from today; it can pass 1440 when a prayer falls after midnight. */
    data class Next(val prayer: Prayer, val atMinute: Double, val dayOffset: Int) {
        val tomorrow get() = dayOffset > 0
        /** Minutes from today's midnight. */
        val fromToday get() = atMinute + dayOffset * 1440
    }

    /** The minute a prayer is shown as starting: its time rounded up. */
    fun startMinute(m: Double) = kotlin.math.ceil(m - 1e-9)

    /**
     * The next prayer after [nowMinute] (minutes after today's midnight), by its shown minute. Yesterday's
     * prayers that fall after midnight (Isha in a northern summer) count, and after today's Isha comes tomorrow's Fajr.
     */
    fun next(yesterday: DayTimes?, today: DayTimes, tomorrow: DayTimes, nowMinute: Double): Next {
        val todayFajr = startMinute(today.fajr)
        val candidates = buildList {
            // Yesterday's prayers count only before today's Fajr; on short nights Isha and Fajr can share a minute.
            if (yesterday != null) for (p in Prayer.values()) Next(p, startMinute(yesterday.of(p)), -1).let { if (it.fromToday < todayFajr) add(it) }
            for (p in Prayer.values()) add(Next(p, startMinute(today.of(p)), 0))
            for (p in Prayer.values()) add(Next(p, startMinute(tomorrow.of(p)), 1))
        }
        // On a tie, today's prayer first: before midnight Isha shows, after midnight today's Fajr.
        return candidates.filter { it.fromToday > nowMinute }.minWithOrNull(compareBy<Next>({ it.fromToday }, { if (it.dayOffset == 0) 0 else 1 }))
            ?: candidates.last()
    }

    fun next(today: DayTimes, tomorrow: DayTimes, nowMinute: Double) = next(null, today, tomorrow, nowMinute)

    /** Minutes after midnight as a clock time, rounded up to the minute (a prayer starts at or after it). */
    fun clock(minutes: Double, h24: Boolean): Pair<Int, Int> {
        val m = kotlin.math.ceil(minutes - 1e-9).toInt().mod(24 * 60)
        val h = m / 60
        return (if (h24) h else ((h + 11) % 12) + 1) to m % 60
    }
}
