package sd.taqweem.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MoonTest {
    private fun at(s: String) = Moon.phase(Instant.parse(s).toEpochMilli())

    @Test fun newMoon() = assertTrue(at("2024-01-11T11:57:00Z").lit < 0.02)

    @Test fun fullMoon() = assertTrue(at("2024-01-25T17:54:00Z").lit > 0.98)

    @Test fun firstQuarterIsHalfAndGrowing() {
        val p = at("2024-01-18T03:53:00Z")
        assertEquals(0.5, p.lit, 0.02)
        assertTrue(p.waxing)
    }

    @Test fun lastQuarterIsHalfAndShrinking() {
        val p = at("2024-02-02T23:18:00Z")
        assertEquals(0.5, p.lit, 0.02)
        assertFalse(p.waxing)
    }

    @Test fun beforeTheReferenceDateStillWorks() {
        val p = at("1990-01-26T19:20:00Z") // a new moon
        assertTrue(p.lit < 0.03)
    }

    @Test fun phaseNames() {
        assertEquals("محاق", MoonPhase(0.0, true, 0.0).name)
        assertEquals("هلال متزايد", MoonPhase(0.1, true, 0.1).name)
        assertEquals("تربيع أول", MoonPhase(0.5, true, 0.25).name)
        assertEquals("بدر", MoonPhase(1.0, false, 0.5).name)
        assertEquals("تربيع أخير", MoonPhase(0.5, false, 0.75).name)
        assertEquals("هلال متناقص", MoonPhase(0.1, false, 0.9).name)
        assertEquals("محاق", MoonPhase(0.0, false, 0.99).name)
    }
}
