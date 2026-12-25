package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun olderOnlineDateKeepsCounting() {
        val o = Hijri.Online(HDate(1448, 7, 20), day)
        assertEquals(HDate(1448, 7, 25), Hijri.base(day + 5, o, uq))
        // past day 29 it counts on by Umm al-Qura's month length (Rajab has 30 in the stand-in)
        assertEquals(HDate(1448, 7, 30), Hijri.base(day + 10, o, uq))
        assertEquals(HDate(1448, 8, 1), Hijri.base(day + 11, o, uq))
    }

    @Test fun earlierDaysCountBackFromTheAnnouncement() {
        val o = Hijri.Online(HDate(1448, 7, 20), day)
        assertEquals(HDate(1448, 7, 19), Hijri.base(day - 1, o, uq))
        assertEquals(HDate(1448, 6, 29), Hijri.base(day - 20, o, uq)) // Jumada II has 29 days in the stand-in
    }

    @Test fun believableOnlyWithinTwoDays() {
        assertTrue(Hijri.believable(HDate(1448, 7, 12), day, uq))
        assertTrue(Hijri.believable(HDate(1448, 7, 8), day, uq))
        assertFalse(Hijri.believable(HDate(1448, 7, 13), day, uq))
        assertFalse(Hijri.believable(HDate(1300, 7, 10), day, uq))
        assertFalse(Hijri.believable(HDate(1448, 13, 10), day, uq))
    }

    private fun press(day: Long, adj: Hijri.Adjust?, vararg dirs: Int): Hijri.Adjust? =
        dirs.fold(adj) { a, d -> Hijri.press(day, null, a, d, uq) }

    @Test fun correctionMovesTheDateAndStops() {
        assertEquals(HDate(1448, 7, 12), Hijri.today(day, null, press(day, null, 1, 1), uq))
        assertEquals(HDate(1448, 7, 8), Hijri.today(day, null, press(day, null, -1, -1, -1, -1), uq))
        assertNull(press(day, null, 1, -1))
    }

    @Test fun pressingMinusOnTheFirstGivesDay30() {
        // Umm al-Qura (tabular stand-in) gives Sha'ban 29 days; the country's Sha'ban has 30.
        val firstRamadan = uq.toEpochDay(HDate(1448, 9, 1))
        val adj = press(firstRamadan, null, -1)
        assertEquals(HDate(1448, 8, 30), Hijri.today(firstRamadan, null, adj, uq))
        assertEquals(HDate(1448, 9, 1), Hijri.today(firstRamadan + 1, null, adj, uq))
        assertEquals(HDate(1448, 9, 2), Hijri.today(firstRamadan + 2, null, adj, uq))
        // a second press goes on to 29 Sha'ban
        assertEquals(HDate(1448, 8, 29), Hijri.today(firstRamadan, null, press(firstRamadan, null, -1, -1), uq))
    }

    @Test fun pressingPlusOnThe29thGivesDay30() {
        val d29 = uq.toEpochDay(HDate(1448, 8, 29))
        val adj = press(d29, null, 1)
        assertEquals(HDate(1448, 8, 30), Hijri.today(d29, null, adj, uq))
        assertEquals(HDate(1448, 9, 1), Hijri.today(d29 + 1, null, adj, uq))
    }

    @Test fun minusOneLastsIntoTheNextMonth() {
        val midRamadan = uq.toEpochDay(HDate(1448, 9, 15))
        val adj = press(midRamadan, null, -1)
        val firstShawwal = uq.toEpochDay(HDate(1448, 10, 1))
        assertEquals(uq.toHijri(firstShawwal - 1), Hijri.today(firstShawwal, null, adj, uq))
    }

    @Test fun aSetCorrectionNeverRepeatsOrSkipsADay() {
        for (dir in listOf(-2, -1, 1, 2)) {
            val dirs = IntArray(kotlin.math.abs(dir)) { if (dir > 0) 1 else -1 }
            val adj = press(day, null, *dirs)
            var prev = Hijri.today(day + 1, null, adj, uq)
            for (d in day + 2..day + 120) {
                val cur = Hijri.today(d, null, adj, uq)
                assertEquals("dir $dir day $d", Hijri.plusDays(prev, 1, uq), cur)
                prev = cur
            }
        }
    }

    /** A Saudi announcement that gives Sha'ban 30 days where Umm al-Qura (the stand-in) gives 29. */
    private val sha1 = uq.toEpochDay(HDate(1448, 8, 1))
    private fun saudi(d: Long): HDate = (d - sha1).toInt().let { n ->
        if (n < 30) HDate(1448, 8, n + 1) else HDate(1448, 9, n - 29)
    }

    /** The phone as it runs: each day the announcement arrives (as HijriState.newAnnouncement saves it), then the date is shown. */
    private class Phone(val uq: HijriConverter) {
        var online: Hijri.Online? = null
        var adj: Hijri.Adjust? = null
        var known: Map<Int, Int> = emptyMap()
        fun announce(d: Long, h: HDate) {
            known = Hijri.learn(online, Hijri.Online(h, d), known)
            adj = Hijri.rebase(d, Hijri.Online(h, d), adj, uq, known)
            online = Hijri.Online(h, d)
        }
        fun press(d: Long, dir: Int) { adj = Hijri.press(d, online, adj, dir, uq, known) }
        fun show(d: Long) = Hijri.today(d, online, adj, uq, known)
    }

    @Test fun lateAnnouncementDoesNotPushTheDateBack() {
        val p = Phone(uq)
        val d30 = sha1 + 29 // Saudi: 30 Sha'ban; Umm al-Qura: 1 Ramadan
        for (d in sha1 until d30) p.announce(d, saudi(d))
        assertEquals(HDate(1448, 9, 1), p.show(d30)) // before today's announcement
        p.press(d30, -1)
        assertEquals(HDate(1448, 8, 30), p.show(d30))
        p.announce(d30, saudi(d30))
        assertEquals(HDate(1448, 8, 30), p.show(d30))
        p.announce(d30 + 1, saudi(d30 + 1))
        assertEquals(HDate(1448, 9, 1), p.show(d30 + 1))
        p.announce(d30 + 2, saudi(d30 + 2))
        assertEquals(HDate(1448, 9, 2), p.show(d30 + 2))
    }

    @Test fun oneDayBehindTheAnnouncementKeepsItsDay30() {
        val p = Phone(uq)
        val mid = sha1 + 14
        for (d in sha1..mid) p.announce(d, saudi(d))
        p.press(mid, -1)
        var prev = p.show(mid)
        for (d in mid + 1..sha1 + 40) {
            p.announce(d, saudi(d))
            val cur = p.show(d)
            val expected = if (prev.day == 29 && prev.month == 8) HDate(1448, 8, 30) else Hijri.plusDays(prev, 1, uq, p.known)
            assertEquals("day ${d - sha1}", expected, cur)
            prev = cur
        }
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
