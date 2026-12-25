package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.floor

/** The arithmetic (tabular) Hijri calendar stands in for Umm al-Qura, which only Android has. */
object Tabular : HijriConverter {
    private fun hToDay(y: Int, m: Int, d: Int): Long =
        (d + ceil(29.5 * (m - 1)).toLong() + (y - 1) * 354L + floor((3 + 11.0 * y) / 30).toLong() - 492149)

    override fun toEpochDay(h: HDate) = hToDay(h.year, h.month, h.day)

    override fun toHijri(epochDay: Long): HDate {
        val y = floor((30.0 * (epochDay + 492148) + 10646) / 10631).toInt()
        val m = minOf(12, ceil((epochDay - (29 + hToDay(y, 1, 1))) / 29.5).toInt() + 1)
        return HDate(y, m, (epochDay - hToDay(y, m, 1) + 1).toInt())
    }
}

class HijriTest {
    private val day = Tabular.toEpochDay(HDate(1448, 7, 10))

    @Test fun converterRoundTrips() {
        for (d in day - 400..day + 400) assertEquals(d, Tabular.toEpochDay(Tabular.toHijri(d)))
    }

    @Test fun noOnlineReadingMeansNoShift() {
        assertEquals(0, Hijri.onlineShift(day, null, Tabular))
        assertEquals(HDate(1448, 7, 10), Hijri.today(day, null, 0, Tabular))
    }

    @Test fun todaysReadingCounts() {
        val o = Hijri.Online(-1, day, Tabular.toHijri(day).monthKey)
        assertEquals(HDate(1448, 7, 9), Hijri.today(day, o, 0, Tabular))
    }

    @Test fun olderReadingCountsOnlyInTheSameMonth() {
        val o = Hijri.Online(1, day, Tabular.toHijri(day).monthKey)
        assertEquals(1, Hijri.onlineShift(day + 5, o, Tabular))
        val nextMonth = Tabular.toEpochDay(HDate(1448, 8, 2))
        assertEquals(0, Hijri.onlineShift(nextMonth, o, Tabular))
    }

    @Test fun readingFromTheFutureOrTooOldIsIgnored() {
        val o = Hijri.Online(1, day, Tabular.toHijri(day).monthKey)
        assertEquals(0, Hijri.onlineShift(day - 1, o, Tabular))
        assertEquals(0, Hijri.onlineShift(day + 31, o, Tabular))
    }

    @Test fun absurdShiftIsIgnored() {
        val o = Hijri.Online(5, day, Tabular.toHijri(day).monthKey)
        assertEquals(0, Hijri.onlineShift(day, o, Tabular))
    }

    @Test fun shiftFromTheInternet() {
        assertEquals(1, Hijri.shiftFrom(day, HDate(1448, 7, 11), Tabular))
        assertEquals(-1, Hijri.shiftFrom(day, HDate(1448, 7, 9), Tabular))
        assertEquals(0, Hijri.shiftFrom(day, HDate(1448, 7, 10), Tabular))
        assertNull(Hijri.shiftFrom(day, HDate(1448, 7, 20), Tabular))
        assertNull(Hijri.shiftFrom(day, HDate(1300, 7, 10), Tabular))
        assertNull(Hijri.shiftFrom(day, HDate(1448, 13, 10), Tabular))
    }

    @Test fun personalCorrectionIsLimitedToTwoDays() {
        assertEquals(HDate(1448, 7, 12), Hijri.today(day, null, 2, Tabular))
        assertEquals(HDate(1448, 7, 12), Hijri.today(day, null, 9, Tabular))
        assertEquals(HDate(1448, 7, 8), Hijri.today(day, null, -9, Tabular))
    }

    @Test fun correctionCrossesMonthEnd() {
        val last = Tabular.toEpochDay(HDate(1448, 7, 30))
        assertEquals(HDate(1448, 8, 1), Hijri.today(last, null, 1, Tabular))
    }

    @Test fun monthNames() {
        assertEquals("رمضان", Hijri.monthName(HDate(1448, 9, 1)))
        assertEquals("ذو الحجة", Hijri.monthName(HDate(1448, 12, 1)))
    }
}
