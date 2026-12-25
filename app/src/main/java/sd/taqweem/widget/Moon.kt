package sd.taqweem.widget

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** How much of the moon is lit (0 new, 1 full) and whether it is growing. */
data class MoonPhase(val lit: Double, val waxing: Boolean, val turn: Double) {
    /** The phase's Arabic name, from where the moon is in its cycle (0 new, 0.5 full). */
    val name: String
        get() = when {
            turn < 0.03 || turn >= 0.97 -> "محاق"
            turn < 0.22 -> "هلال متزايد"
            turn < 0.28 -> "تربيع أول"
            turn < 0.47 -> "أحدب متزايد"
            turn < 0.53 -> "بدر"
            turn < 0.72 -> "أحدب متناقص"
            turn < 0.78 -> "تربيع أخير"
            else -> "هلال متناقص"
        }
}

/**
 * The true times of new moon, quarters and full moon (Meeus, "Astronomical Algorithms", ch. 49),
 * then the share of the cycle between the two nearest ones. Good to well under an hour.
 */
object Moon {
    private const val DAY = 86_400_000.0
    private const val SYNODIC = 29.530588861
    private const val NEW_MOON_2000 = 10962.76 // 2000-01-06, in days since 1970

    /** The time of the phase with lunation number [k] (k.00 new, .25 first quarter, .50 full, .75 last quarter). */
    fun phaseTime(k: Double): Double {
        val t = k / 1236.85
        val e = 1 - 0.002516 * t
        val r = PI / 180
        val q = (((k % 1) + 1) % 1 * 4).roundToInt() % 4
        val m = (2.5534 + 29.1053567 * k) * r
        val a = (201.5643 + 385.81693528 * k + 0.0107582 * t * t) * r
        val f = (160.7108 + 390.67050284 * k - 0.0016118 * t * t) * r
        val o = (124.7746 - 1.56375588 * k) * r
        val fix = if (q % 2 == 0) {
            val full = q == 2
            (if (full) -0.40614 else -0.4072) * sin(a) + (if (full) 0.17302 else 0.17241) * e * sin(m) +
                (if (full) 0.01614 else 0.01608) * sin(2 * a) + (if (full) 0.01043 else 0.01039) * sin(2 * f) +
                (if (full) 0.00734 else 0.00739) * e * sin(a - m) - (if (full) 0.00515 else 0.00514) * e * sin(a + m) +
                (if (full) 0.00209 else 0.00208) * e * e * sin(2 * m) - 0.00111 * sin(a - 2 * f) - 0.00057 * sin(a + 2 * f) +
                0.00056 * e * sin(2 * a + m) - 0.00042 * sin(3 * a) + 0.00042 * e * sin(m + 2 * f) +
                0.00038 * e * sin(m - 2 * f) - 0.00024 * e * sin(2 * a - m) - 0.00017 * sin(o)
        } else {
            -0.62801 * sin(a) + 0.17172 * e * sin(m) - 0.01183 * e * sin(a + m) + 0.00862 * sin(2 * a) +
                0.00804 * sin(2 * f) + 0.00454 * e * sin(a - m) + 0.00204 * e * e * sin(2 * m) - 0.0018 * sin(a - 2 * f) -
                0.0007 * sin(a + 2 * f) - 0.0004 * sin(3 * a) - 0.00034 * e * sin(2 * a - m) + 0.00032 * e * sin(m + 2 * f) +
                0.00032 * e * sin(m - 2 * f) - 0.00028 * e * e * sin(a + 2 * m) + 0.00027 * e * sin(2 * a + m) - 0.00017 * sin(o) +
                (if (q == 1) 1 else -1) * (0.00306 - 0.00038 * e * cos(m) + 0.00026 * cos(a))
        }
        // Julian ephemeris day to Unix milliseconds, less about 70 s for the difference between TT and UTC.
        return (2451550.09766 + SYNODIC * k + 0.00015437 * t * t + fix - 2440587.5) * DAY - 70_000
    }

    fun phase(epochMillis: Long): MoonPhase {
        val now = epochMillis.toDouble()
        var k = floor((now / DAY - NEW_MOON_2000) / SYNODIC * 4) / 4 - 0.5
        while (phaseTime(k) <= now) k += 0.25
        val next = phaseTime(k)
        val before = phaseTime(k - 0.25)
        val q = (((k % 1) + 1) % 1 * 4).roundToInt() % 4
        val turn = ((((q - 1) + (now - before) / (next - before)) / 4) % 1 + 1) % 1
        return MoonPhase((1 - cos(2 * PI * turn)) / 2, turn < 0.5, turn)
    }
}
