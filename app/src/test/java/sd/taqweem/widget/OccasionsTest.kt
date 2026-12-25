package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccasionsTest {
    private val uq = Tabular

    @Test fun countsToRamadan() {
        // Sha'ban has 29 days in the stand-in calendar.
        assertEquals("رمضان متوقّع غداً", Occasions.line(HDate(1448, 8, 29), uq))
        assertEquals("رمضان متوقّع بعد يومين", Occasions.line(HDate(1448, 8, 28), uq))
        assertEquals("رمضان بعد 9 أيام", Occasions.line(HDate(1448, 8, 21), uq))
    }

    @Test fun knownThirtyDaysCount() {
        val k = mapOf(HDate(1448, 8, 1).monthKey to 30)
        assertEquals("رمضان متوقّع بعد يومين", Occasions.line(HDate(1448, 8, 29), uq, k))
    }

    @Test fun onTheDay() {
        assertEquals("أول أيام رمضان", Occasions.line(HDate(1448, 9, 1), uq))
        assertEquals("اليوم 12 من رمضان", Occasions.line(HDate(1448, 9, 12), uq))
        assertEquals("عيد الفطر مبارك", Occasions.line(HDate(1448, 10, 1), uq))
        assertEquals("اليوم يوم عرفة", Occasions.line(HDate(1448, 12, 9), uq))
        assertEquals("عيد الأضحى مبارك", Occasions.line(HDate(1448, 12, 12), uq))
    }

    @Test fun afterEidCountsToArafah() {
        assertTrue(Occasions.line(HDate(1448, 10, 5), uq).startsWith("يوم عرفة بعد"))
        assertTrue(Occasions.line(HDate(1448, 12, 14), uq).startsWith("رمضان بعد"))
    }

    @Test fun whiteDays() {
        assertEquals("الأيام البيض: اليوم الأول", Occasions.line(HDate(1448, 7, 13), uq))
        assertEquals("الأيام البيض: اليوم الثالث", Occasions.line(HDate(1448, 7, 15), uq))
        assertFalse(Occasions.isWhiteDay(HDate(1448, 12, 13)))
    }

    @Test fun arabicDayCounts() {
        assertEquals("يوم واحد", Occasions.days(1))
        assertEquals("يومان", Occasions.days(2))
        assertEquals("3 أيام", Occasions.days(3))
        assertEquals("10 أيام", Occasions.days(10))
        assertEquals("11 يوماً", Occasions.days(11))
        assertEquals("100 يوم", Occasions.days(100))
        assertEquals("103 أيام", Occasions.days(103))
    }
}
