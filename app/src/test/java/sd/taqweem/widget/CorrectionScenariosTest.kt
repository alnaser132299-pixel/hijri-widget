package sd.taqweem.widget
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The person's correction around month starts, against an announcement that gives Sha'ban 30 days where
 * Umm al-Qura gives 29. Left out because no phone can know them: being offline when a month turns, and being
 * k days ahead of the announcement, which shows the wrong date on the k days before a 30-day month is announced.
 * Both recover once the next announcement arrives.
 */
class CorrectionScenariosTest {
    private val uq = Tabular
    private val sha1 = uq.toEpochDay(HDate(1448, 8, 1))
    // Saudi: Sha'ban 30 days (UQ 29), starting same day
    private fun saudi(d: Long): HDate = (d - sha1).toInt().let { n -> if (n < 30) HDate(1448, 8, n + 1) else HDate(1448, 9, n - 29) }
    inner class Phone {
        var online: Hijri.Online? = null; var adj: Hijri.Adjust? = null; var known: Map<Int, Int> = emptyMap()
        fun announce(d: Long, h: HDate = saudi(d)) { known = Hijri.learn(online, Hijri.Online(h, d), known); adj = Hijri.rebase(d, Hijri.Online(h, d), adj, uq, known); online = Hijri.Online(h, d) }
        fun press(d: Long, dir: Int) { adj = Hijri.press(d, online, adj, dir, uq, known) }
        fun show(d: Long) = Hijri.today(d, online, adj, uq, known)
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
        assertEquals(29, Hijri.monthLength(1449, 8, uq, mapOf(k to 30)))
    }

    /** The announcement gives Rajab 29 days where Umm al-Qura gives 30; one day behind must not skip day 29. */
    @Test fun behindAcrossAShorterAnnouncedMonth() {
        val raj1 = uq.toEpochDay(HDate(1448, 7, 1))
        fun ann(d: Long): HDate = (d - raj1).toInt().let { n -> if (n < 29) HDate(1448, 7, n + 1) else HDate(1448, 8, n - 28) }
        val p = Phone()
        for (d in raj1..raj1 + 10) p.announce(d, ann(d))
        p.press(raj1 + 10, -1)
        var prev = p.show(raj1 + 10)
        for (d in raj1 + 11..raj1 + 45) {
            p.announce(d, ann(d))
            val cur = p.show(d)
            assertEquals("day ${d - raj1}", Hijri.plusDays(prev, 1, uq, p.known), cur)
            prev = cur
        }
    }

    /** Offline past day 29: the count keeps the announced offset instead of jumping to Umm al-Qura. */
    @Test fun offlinePastDay29KeepsCounting() {
        val p = Phone()
        val d = uq.toEpochDay(HDate(1448, 8, 28)) // Umm al-Qura 28 Sha'ban; the announcement says 29
        p.announce(d, HDate(1448, 8, 29))
        assertEquals(HDate(1448, 9, 1), p.show(d + 1)) // Sha'ban has 29 days by Umm al-Qura
        assertEquals(HDate(1448, 9, 2), p.show(d + 2))
        assertEquals(HDate(1448, 9, 10), p.show(d + 10))
    }

    @Test fun learnsMonthLengths() {
        val a = Hijri.Online(HDate(1448, 7, 29), 100)
        val b = Hijri.Online(HDate(1448, 8, 1), 101)
        assertEquals(mapOf(HDate(1448, 7, 1).monthKey to 29), Hijri.learn(a, b, emptyMap()))
        assertEquals(mapOf(HDate(1448, 7, 1).monthKey to 30), Hijri.learn(null, Hijri.Online(HDate(1448, 7, 30), 5), emptyMap()))
        // a day missed in between: 28 Rajab, then 1 Sha'ban two days later, still means Rajab had 29
        assertEquals(mapOf(HDate(1448, 7, 1).monthKey to 29), Hijri.learn(Hijri.Online(HDate(1448, 7, 28), 99), b, emptyMap()))
        // a reading of 30 corrected later the same day by 1 of the next month
        val wrong = Hijri.learn(null, Hijri.Online(HDate(1448, 7, 30), 101), emptyMap())
        assertEquals(mapOf(HDate(1448, 7, 1).monthKey to 29), Hijri.learn(Hijri.Online(HDate(1448, 7, 30), 101), b, wrong))
        // an impossible length teaches nothing
        assertEquals(emptyMap<Int, Int>(), Hijri.learn(Hijri.Online(HDate(1448, 7, 20), 99), b, emptyMap()))
    }

    @Test fun sourceOfTheDate() {
        val o = Hijri.Online(HDate(1448, 7, 10), 1000)
        assertEquals(Hijri.Source.ANNOUNCED, Hijri.source(1000, o, uq))
        assertEquals(Hijri.Source.COUNTED, Hijri.source(1001, o, uq))
        assertEquals(Hijri.Source.COUNTED, Hijri.source(999, o, uq))
        assertEquals(Hijri.Source.COUNTED, Hijri.source(1005, o, uq))
        assertEquals(Hijri.Source.UMM_AL_QURA, Hijri.source(1100, o, uq))
        assertEquals(Hijri.Source.UMM_AL_QURA, Hijri.source(1000, null, uq))
    }
}
