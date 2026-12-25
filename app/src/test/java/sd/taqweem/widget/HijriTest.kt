package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    private val uq = Tabular

    @Test fun converterRoundTrips() {
        for (d in day - 400..day + 400) assertEquals(d, Tabular.toEpochDay(Tabular.toHijri(d)))
    }

    @Test fun noOnlineDateMeansUmmAlQura() {
        assertEquals(HDate(1448, 7, 10), Hijri.today(day, null, null, uq))
    }

    @Test fun todaysOnlineDateIsShownAsIs() {
        assertEquals(HDate(1448, 7, 9), Hijri.today(day, Hijri.Online(HDate(1448, 7, 9), day), null, uq))
    }

    @Test fun day30ThatUmmAlQuraLacksIsKept() {
        // Umm al-Qura (here the tabular stand-in) gives Sha'ban 29 days; the announcement says 30 Sha'ban.
        val firstRamadan = uq.toEpochDay(HDate(1448, 9, 1))
        assertEquals(29, Hijri.monthLength(1448, 8, uq))
        val net = HDate(1448, 8, 30)
        assertTrue(Hijri.believable(net, firstRamadan, uq))
        assertEquals(net, Hijri.today(firstRamadan, Hijri.Online(net, firstRamadan), null, uq))
    }

    @Test fun olderOnlineDateCountsForwardOnlyUpTo29() {
        val o = Hijri.Online(HDate(1448, 7, 20), day)
        assertEquals(HDate(1448, 7, 25), Hijri.base(day + 5, o, uq))
        assertEquals(HDate(1448, 7, 29), Hijri.base(day + 9, o, uq))
        // day 30 or the next month can't be known from an old reading: Umm al-Qura stands in
        assertEquals(uq.toHijri(day + 10), Hijri.base(day + 10, o, uq))
    }

    @Test fun onlineDateFromTheFutureIsIgnored() {
        val o = Hijri.Online(HDate(1448, 7, 20), day)
        assertEquals(uq.toHijri(day - 1), Hijri.base(day - 1, o, uq))
    }

    @Test fun believableOnlyWithinTwoDays() {
        assertTrue(Hijri.believable(HDate(1448, 7, 12), day, uq))
        assertTrue(Hijri.believable(HDate(1448, 7, 8), day, uq))
        assertFalse(Hijri.believable(HDate(1448, 7, 13), day, uq))
        assertFalse(Hijri.believable(HDate(1300, 7, 10), day, uq))
        assertFalse(Hijri.believable(HDate(1448, 13, 10), day, uq))
    }

    @Test fun correctionMovesTheDate() {
        val base = uq.toHijri(day)
        assertEquals(HDate(1448, 7, 12), Hijri.today(day, null, Hijri.Adjust(2, base.monthKey), uq))
        assertEquals(HDate(1448, 7, 8), Hijri.today(day, null, Hijri.Adjust(-9, base.monthKey), uq))
    }

    @Test fun correctionEndsWithItsMonth() {
        val adj = Hijri.Adjust(1, uq.toHijri(day).monthKey)
        val nextMonth = uq.toEpochDay(HDate(1448, 8, 3))
        assertEquals(HDate(1448, 8, 3), Hijri.today(nextMonth, null, adj, uq))
    }

    @Test fun correctionCrossesMonthEnds() {
        val last = uq.toEpochDay(HDate(1448, 7, 30))
        val month = HDate(1448, 7, 30).monthKey
        assertEquals(HDate(1448, 8, 1), Hijri.today(last, null, Hijri.Adjust(1, month), uq))
        val first = uq.toEpochDay(HDate(1448, 8, 1))
        assertEquals(HDate(1448, 7, 30), Hijri.today(first, null, Hijri.Adjust(-1, HDate(1448, 8, 1).monthKey), uq))
    }

    @Test fun plusDaysKeepsADay30() {
        assertEquals(HDate(1448, 9, 1), Hijri.plusDays(HDate(1448, 8, 30), 1, uq))
        assertEquals(HDate(1448, 8, 29), Hijri.plusDays(HDate(1448, 8, 30), -1, uq))
        assertEquals(HDate(1447, 12, Hijri.monthLength(1447, 12, uq)), Hijri.plusDays(HDate(1448, 1, 1), -1, uq))
    }

    @Test fun monthNames() {
        assertEquals("رمضان", Hijri.monthName(HDate(1448, 9, 1)))
        assertEquals("ذو الحجة", Hijri.monthName(HDate(1448, 12, 1)))
    }
}
