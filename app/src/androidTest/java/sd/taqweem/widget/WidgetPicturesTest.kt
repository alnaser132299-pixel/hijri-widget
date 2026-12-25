package sd.taqweem.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Before a release: every widget layout must inflate the way a launcher does it, in light and dark,
 * and each is saved as a picture (made-up data only) for the review.
 */
@RunWith(AndroidJUnit4::class)
class WidgetPicturesTest {
    private val app: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun sample(wx: Boolean, lit: Double, waxing: Boolean) = Today(
        hijri = HDate(1448, 7, 6),
        hijriText = "6 رجب",
        yearText = "1448 هـ",
        gregText = "الجمعة 25 ديسمبر",
        moon = MoonPhase(lit, waxing, if (waxing) lit / 2 else 1 - lit / 2),
        weather = if (wx) Weather(27, 2, false, 33, 17, System.currentTimeMillis()) else null,
        tempText = if (wx) Today.temp(27) else "",
        place = "أم درمان",
        note = "...",
        adjust = 1,
    )

    private fun themed(night: Boolean): Context {
        val cfg = Configuration(app.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return app.createConfigurationContext(cfg)
    }

    /** Each layout at the smallest size it is used for, and at a common phone size. */
    private val sizes = listOf(
        Look.SMALL to (110 to 110), Look.SMALL to (170 to 170),
        Look.WIDE to (Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.WIDE_MIN_HEIGHT.toInt()), Look.WIDE to (330 to 170),
        Look.LARGE to (Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.LARGE_MIN_HEIGHT.toInt()), Look.LARGE to (330 to 330),
    )

    @Test fun everyLayoutInflatesAndIsDrawn() {
        val out = File(app.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        val d = app.resources.displayMetrics.density
        var n = 0
        val tooTall = mutableListOf<String>()
        for (night in listOf(false, true)) for ((look, size) in sizes) for (wx in listOf(true, false)) {
            val c = themed(night)
            val t = sample(wx, if (look == Look.LARGE) 0.62 else 0.28, look != Look.WIDE)
            val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
            val parent = FrameLayout(c)
            val view = WidgetRenderer.build(app, look, t, moon).apply(c, parent)
            // A clock only ticks once a launcher shows it; the picture gets a fixed time instead.
            view.findViewById<android.widget.TextClock>(R.id.clock)?.text = "4:53"
            val w = (size.first * d).toInt()
            val h = (size.second * d).toInt()
            // Nothing may be cut off: the content's own height must fit in the widget.
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            if (view.measuredHeight > h) tooTall += "$look ${if (night) "dark" else "light"} wx=$wx at ${size.first}x${size.second}dp needs ${view.measuredHeight / d}dp"
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            val name = "${look.name.lowercase()}-${size.first}x${size.second}-${if (night) "dark" else "light"}-${if (wx) "weather" else "noweather"}.png"
            File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            n++
        }
        assertTrue(n == 24)
        assertTrue("Cut off: " + tooTall.joinToString("; "), tooTall.isEmpty())
    }

    @Test fun moonPicturesForEveryPhase() {
        for (i in 0..16) {
            val lit = i / 16.0
            assertTrue(MoonPainter.litPart(96, MoonPhase(lit, true, lit / 2)).width == 96)
            assertTrue(MoonPainter.litPart(96, MoonPhase(lit, false, 1 - lit / 2)).width == 96)
        }
    }

    @Test fun ummAlQuraKnownDates() {
        // 1 Ramadan 1447 = 2026-02-18 and 1 Muharram 1448 = 2026-06-16 in the Umm al-Qura calendar.
        val ramadan = java.time.LocalDate.of(2026, 2, 18).toEpochDay()
        val muharram = java.time.LocalDate.of(2026, 6, 16).toEpochDay()
        assertTrue(UmmAlQura.toHijri(ramadan) == HDate(1447, 9, 1))
        assertTrue(UmmAlQura.toHijri(muharram) == HDate(1448, 1, 1))
        assertTrue(UmmAlQura.toEpochDay(HDate(1447, 9, 1)) == ramadan)
    }
}
