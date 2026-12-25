package sd.taqweem.widget

import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone

/** Umm al-Qura, as Android's own calendar library computes it. Works with no internet. */
object UmmAlQura : HijriConverter {
    private const val DAY = 86_400_000L
    private val utc = TimeZone.getTimeZone("UTC")

    private fun calendar() = IslamicCalendar(utc).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    }

    override fun toHijri(epochDay: Long): HDate {
        val c = calendar()
        c.timeInMillis = epochDay * DAY + DAY / 2
        return HDate(c.get(IslamicCalendar.YEAR), c.get(IslamicCalendar.MONTH) + 1, c.get(IslamicCalendar.DAY_OF_MONTH))
    }

    override fun toEpochDay(h: HDate): Long {
        val c = calendar()
        c.clear()
        c.set(h.year, h.month - 1, h.day, 12, 0, 0)
        return Math.floorDiv(c.timeInMillis, DAY)
    }
}
