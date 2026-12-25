package sd.taqweem.widget
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The person's correction around month starts, against an announcement that gives Sha'ban 30 days where
 * Umm al-Qura gives 29. Three cases are left out because no phone can know them: offline on the day the month
 * turns, and one day ahead on the day before a 30-day month is announced. Those show one wrong day, then recover.
 */
class CorrectionScenariosTest {
    private val uq = Tabular
    private val sha1 = uq.toEpochDay(HDate(1448, 8, 1))
    // Saudi: Sha'ban 30 days (UQ 29), starting same day
    private fun saudi(d: Long): HDate = (d - sha1).toInt().let { n -> if (n < 30) HDate(1448, 8, n + 1) else HDate(1448, 9, n - 29) }
    inner class Phone {
        var online: Hijri.Online? = null; var adj: Hijri.Adjust? = null; var known30: Int? = null
        fun announce(d: Long, h: HDate = saudi(d)) { if (h.day == 30) known30 = h.monthKey; adj = Hijri.rebase(d, Hijri.Online(h, d), adj, uq, known30); online = Hijri.Online(h, d) }
        fun press(d: Long, dir: Int) { adj = Hijri.press(d, online, adj, dir, uq, known30) }
        fun show(d: Long) = Hijri.today(d, online, adj, uq, known30)
        fun off(d: Long) = Hijri.offsetToday(d, adj)
    }
    // expected: person's date = Saudi date shifted by k Gregorian days
    private fun seq(p: Phone, from: Long, to: Long, k: Int, online: (Long) -> Boolean = { true }): List<String> {
        val bad = mutableListOf<String>()
        for (d in from..to) { if (online(d)) p.announce(d); val s = p.show(d); val e = saudi(d + k); if (s != e) bad += "d${d - sha1}: got $s want $e off=${p.off(d)}" }
        return bad
    }

    @Test fun behindPressedOnThe30th() { // press -1 on Saudi 30 Sha'ban
        val p = Phone(); for (d in sha1..sha1 + 29) p.announce(d); p.press(sha1 + 29, -1)
        assertEquals(HDate(1448, 8, 29), p.show(sha1 + 29))
        assertEquals(listOf<String>(), seq(p, sha1 + 30, sha1 + 35, -1))
    }
    @Test fun aheadPressedOn29() {
        val p = Phone(); for (d in sha1..sha1 + 28) p.announce(d); p.press(sha1 + 28, 1)
        assertEquals(HDate(1448, 8, 30), p.show(sha1 + 28))
        assertEquals(listOf<String>(), seq(p, sha1 + 29, sha1 + 35, 1))
    }
    @Test fun pressAgainSameDayAfterLateAnnouncement() {
        val p = Phone(); val d30 = sha1 + 29
        for (d in sha1 until d30) p.announce(d)
        p.press(d30, -1); p.announce(d30); p.press(d30, -1) // now 29 Sha'ban, one behind Saudi
        assertEquals(HDate(1448, 8, 29), p.show(d30))
        assertEquals(listOf<String>(), seq(p, d30 + 1, d30 + 5, -1))
    }
    @Test fun plusAfterLateAnnouncementSameDay() {
        val p = Phone(); val d30 = sha1 + 29
        for (d in sha1 until d30) p.announce(d)
        p.press(d30, -1); p.announce(d30); p.press(d30, 1)
        assertEquals("press +1 should move the date", HDate(1448, 9, 1), p.show(d30))
    }
    @Test fun offlineMinusOnFirstAfter30DayMonth() {
        val d = sha1; val adj = Hijri.press(d, null, null, -1, uq)
        assertEquals(HDate(1448, 7, 30), Hijri.today(d, null, adj, uq))
        assertEquals(HDate(1448, 8, 1), Hijri.today(d + 1, null, adj, uq))
    }
    @Test fun offlinePlusOn29Of30DayMonth() {
        val d = uq.toEpochDay(HDate(1448, 7, 29)); val adj = Hijri.press(d, null, null, 1, uq)
        assertEquals(HDate(1448, 7, 30), Hijri.today(d, null, adj, uq))
        assertEquals(HDate(1448, 8, 1), Hijri.today(d + 1, null, adj, uq))
    }
    @Test fun staleKnown30NextYear() {
        val k = HDate(1448, 8, 30).monthKey
        assertEquals(29, Hijri.monthLength(1449, 8, uq, k))
    }
}
