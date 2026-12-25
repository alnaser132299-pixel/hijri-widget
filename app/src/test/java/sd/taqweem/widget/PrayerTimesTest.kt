package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTimesTest {
    @Test fun khartoumInDecember() {
        // Khartoum, 25 Dec 2026, UTC+2, Egyptian method.
        val t = PrayerTimes.compute(2026, 12, 25, 15.5007, 32.5599, 2.0)!!
        // Sunrise 06:14 and sunset 17:27 match published sun tables for Khartoum that day; solar noon is
        // about 11:50 because Khartoum lies 2.6° east of the UTC+2 meridian.
        assertEquals(4 * 60 + 50.0, t.fajr, 3.0)
        assertEquals(6 * 60 + 14.0, t.sunrise, 3.0)
        assertEquals(11 * 60 + 50.0, t.dhuhr, 2.0)
        assertEquals(15 * 60 + 3.0, t.asr, 3.0)
        assertEquals(17 * 60 + 27.0, t.maghrib, 3.0)
        assertEquals(18 * 60 + 41.0, t.isha, 3.0)
    }

    @Test fun makkahUmmAlQuraIshaIs90MinutesAfterMaghrib() {
        val t = PrayerTimes.compute(2026, 6, 21, 21.4225, 39.8262, 3.0, PrayerMethod.UMM_AL_QURA)!!
        assertEquals(90.0, t.isha - t.maghrib, 0.01)
        assertEquals(5 * 60 + 40.0, t.sunrise, 3.0)
        assertEquals(12 * 60 + 23.0, t.dhuhr, 2.0)
        assertEquals(19 * 60 + 6.0, t.maghrib, 3.0)
    }

    @Test fun hanafiAsrIsLater() {
        val a = PrayerTimes.compute(2026, 12, 25, 15.5, 32.56, 2.0)!!
        val b = PrayerTimes.compute(2026, 12, 25, 15.5, 32.56, 2.0, asrFactor = 2)!!
        assertTrue(b.asr - a.asr > 30)
    }

    @Test fun inOrderAllYear() {
        for (m in 1..12) for (d in listOf(1, 15, 28)) {
            val t = PrayerTimes.compute(2026, m, d, 15.5, 32.56, 2.0)!!
            val seq = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
            assertEquals("$m/$d", seq.sorted(), seq)
        }
    }

    @Test fun midnightSunHasNoTimes() {
        assertNull(PrayerTimes.compute(2026, 6, 21, 69.65, 18.96, 2.0)) // Tromsø in June: the sun never sets
    }

    @Test fun londonInJuneUsesTheMiddleOfTheNight() {
        // The sun never gets 19.5° below the horizon in London in June, yet every prayer still has a time.
        for (m in listOf(PrayerMethod.EGYPT, PrayerMethod.MWL, PrayerMethod.UMM_AL_QURA)) {
            val t = PrayerTimes.compute(2026, 6, 21, 51.5074, -0.1278, 1.0, m)!!
            val night = 24 * 60 - (t.maghrib - t.sunrise)
            assertTrue(m.name, t.sunrise - t.fajr <= night / 2 + 0.01)
            assertEquals(4 * 60 + 43.0, t.sunrise, 4.0)
            assertEquals(21 * 60 + 22.0, t.maghrib, 4.0)
            if (m != PrayerMethod.UMM_AL_QURA) assertTrue(m.name, t.isha - t.maghrib <= night / 2 + 0.01)
        }
    }

    @Test fun nextPrayer() {
        val t = DayTimes(300.0, 390.0, 720.0, 915.0, 1050.0, 1125.0)
        val tomorrow = t.copy(fajr = 301.0)
        assertEquals(Prayer.FAJR, PrayerTimes.next(t, tomorrow, 100.0).prayer)
        assertEquals(Prayer.DHUHR, PrayerTimes.next(t, tomorrow, 400.0).prayer)
        assertEquals(Prayer.ASR, PrayerTimes.next(t, tomorrow, 720.0).prayer)
        // a time of 915.2 is shown as 916, so at minute 915.5 Asr is still the next prayer
        assertEquals(Prayer.ASR, PrayerTimes.next(t.copy(asr = 915.2), tomorrow, 915.5).prayer)
        val late = PrayerTimes.next(t, tomorrow, 1200.0)
        assertEquals(Prayer.FAJR, late.prayer)
        assertTrue(late.tomorrow)
        assertEquals(301.0, late.atMinute, 0.0)
        assertFalse(PrayerTimes.next(t, tomorrow, 1000.0).tomorrow)
    }

    @Test fun yesterdaysIshaAfterMidnightIsStillNext() {
        val yesterday = DayTimes(240.0, 300.0, 800.0, 1000.0, 1300.0, 1470.0) // Isha at 00:30 next day
        val today = yesterday.copy()
        val n = PrayerTimes.next(yesterday, today, today, 10.0)
        assertEquals(Prayer.ISHA, n.prayer)
        assertEquals(-1, n.dayOffset)
        assertEquals(30.0, n.fromToday, 0.0)
        assertEquals(0 to 30, PrayerTimes.clock(n.atMinute, true))
    }

    @Test fun shortSummerNightKeepsFajr() {
        // London in June (MWL): the middle-of-night rule puts yesterday's Isha and today's Fajr on the same minute.
        val y = PrayerTimes.compute(2026, 6, 20, 51.5074, -0.1278, 1.0, PrayerMethod.MWL)!!
        val t = PrayerTimes.compute(2026, 6, 21, 51.5074, -0.1278, 1.0, PrayerMethod.MWL)!!
        val n = PrayerTimes.compute(2026, 6, 22, 51.5074, -0.1278, 1.0, PrayerMethod.MWL)!!
        val seen = mutableListOf<Prayer>()
        for (minute in 0 until 24 * 60) {
            val p = PrayerTimes.next(y, t, n, minute.toDouble()).prayer
            if (seen.lastOrNull() != p) seen += p
        }
        assertTrue(seen.toString(), seen.containsAll(Prayer.values().toList()))
        assertEquals(Prayer.FAJR, PrayerTimes.next(y, t, n, 10.0).prayer)
    }

    @Test fun reykjavikUmmAlQuraIshaAfterFajrStillShows() {
        // Maghrib after midnight, and Umm al-Qura's Isha (Maghrib + 90 min) after Fajr.
        val days = (20..22).map { PrayerTimes.compute(2026, 6, it, 64.1466, -21.9426, 0.0, PrayerMethod.UMM_AL_QURA)!! }
        val seen = mutableListOf<Prayer>()
        for (minute in 0 until 24 * 60) {
            val p = PrayerTimes.next(days[0], days[1], days[2], minute.toDouble()).prayer
            if (seen.lastOrNull() != p) seen += p
        }
        assertTrue(seen.toString(), seen.contains(Prayer.ISHA) && seen.contains(Prayer.FAJR) && seen.contains(Prayer.DHUHR))
    }

    @Test fun todaysIshaAfterMidnightCountsForward() {
        val t = DayTimes(240.0, 300.0, 800.0, 1000.0, 1300.0, 1470.0)
        val n = PrayerTimes.next(t, t, t, 1350.0) // 22:30
        assertEquals(Prayer.ISHA, n.prayer)
        assertEquals(0, n.dayOffset)
        assertEquals(1470.0, n.fromToday, 0.0)
    }

    @Test fun clockRoundsUpAnd12Hour() {
        assertEquals(15 to 16, PrayerTimes.clock(15 * 60 + 15.2, true))
        assertEquals(3 to 16, PrayerTimes.clock(15 * 60 + 15.2, false))
        assertEquals(12 to 0, PrayerTimes.clock(12 * 60.0, false))
    }
}
