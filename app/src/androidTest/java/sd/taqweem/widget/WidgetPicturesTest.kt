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

    private fun sample(wx: Boolean, lit: Double, waxing: Boolean, extras: Boolean = false) = Today(
        hijri = HDate(1448, 7, 6),
        hijriText = "6 رجب",
        yearText = "1448 هـ",
        gregText = "الجمعة 25 ديسمبر",
        gregShort = "25 ديسمبر",
        moon = MoonPhase(lit, waxing, if (waxing) lit / 2 else 1 - lit / 2),
        weather = if (wx) Weather(27, 2, false, 33, 17, System.currentTimeMillis()) else null,
        tempText = if (wx) Today.temp(27) else "",
        place = "أم درمان",
        note = "...",
        adjust = 1,
        prayerText = if (extras) "العصر 3:04" else null,
        prayerAt = if (extras) System.currentTimeMillis() + 83 * 60_000L else null,
        occasion = if (extras) "رمضان بعد 52 يوماً" else null,
        info = "إضاءة القمر\u00A028٪\nالشروق\u00A0\u20666:14\u2069  ·  الغروب\u00A0\u20665:27\u2069",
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
            // The content's own height (the pattern image only fills whatever room there is).
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val needed = view.findViewById<View>(R.id.content).let {
                it.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                it.measuredHeight
            }
            if (needed > h) tooTall += "$look ${if (night) "dark" else "light"} wx=$wx at ${size.first}x${size.second}dp needs ${needed / d}dp"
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

    /** The optional lines and the themes, each at the smallest size it is used for. */
    @Test fun extrasAndThemesFit() {
        val out = File(app.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        val d = app.resources.displayMetrics.density
        val prefs = Prefs(app)
        val tooTall = mutableListOf<String>()
        val cases = listOf(
            Triple(Look.WIDE, Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.WIDE_MIN_HEIGHT.toInt(), Theme.PAPER),
            Triple(Look.LARGE, Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.largeMinHeight(2).toInt(), Theme.PAPER),
            Triple(Look.WIDE, 330 to 200, Theme.GLASS),
            Triple(Look.WIDE, 330 to 200, Theme.PATTERN),
            Triple(Look.LARGE, 330 to 360, Theme.WALLPAPER),
            Triple(Look.SMALL, 170 to 170, Theme.PATTERN),
        )
        try {
            // Prayers off (moon and sun line), no clock, half see-through: the large size at its smallest.
            for (night in listOf(false, true)) {
                prefs.showClock = false
                prefs.opacity = 50
                val c = themed(night)
                val t = sample(true, 0.28, true).copy(occasion = "رمضان بعد 52 يوماً")
                val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
                val view = WidgetRenderer.build(app, Look.LARGE, t, moon, prefs).apply(c, FrameLayout(c))
                val w = (Sizing.WIDE_MIN_WIDTH * d).toInt()
                val h = (Sizing.largeMinHeight(2) * d).toInt()
                val content = view.findViewById<View>(R.id.content)
                content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                if (content.measuredHeight > h) tooTall += "LARGE no clock ${if (night) "dark" else "light"} needs ${content.measuredHeight / d}dp"
                assertTrue(view.findViewById<View>(R.id.info).visibility == View.VISIBLE)
                assertTrue(view.findViewById<View>(R.id.clock).visibility == View.GONE)
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                Canvas(bmp).apply { drawColor(0xFF6E8B8A.toInt()) }.also { view.draw(it) }
                File(out, "extras-large-noclock-half-${if (night) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            prefs.showClock = true
            prefs.opacity = 100
            // Large text, each look at the smallest size it is used for.
            prefs.bigText = true
            val bigCases = listOf(
                Look.SMALL to (110 to 110),
                Look.WIDE to (Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.wideMinHeight(0, true).toInt()),
                Look.LARGE to (Sizing.WIDE_MIN_WIDTH.toInt() to Sizing.largeMinHeight(2, true).toInt()),
            )
            for (night in listOf(false, true)) for ((look, size) in bigCases) {
                val c = themed(night)
                // The longest month and the longest phase name.
                val t = sample(true, 0.7, false, extras = true).copy(hijriText = "29 جمادى الآخرة")
                val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
                val view = WidgetRenderer.build(app, look, t, moon, prefs).apply(c, FrameLayout(c))
                view.findViewById<android.widget.TextClock>(R.id.clock)?.text = "4:53"
                val w = (size.first * d).toInt()
                val h = (size.second * d).toInt()
                val content = view.findViewById<View>(R.id.content)
                content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                if (content.measuredHeight > h) tooTall += "BIG $look ${if (night) "dark" else "light"} at ${size.first}x${size.second}dp needs ${content.measuredHeight / d}dp"
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bmp))
                File(out, "big-${look.name.lowercase()}-${size.first}x${size.second}-${if (night) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            prefs.bigText = false
            for (night in listOf(false, true)) for ((look, size, theme) in cases) {
                prefs.theme = theme
                val c = themed(night)
                val t = sample(true, 0.28, true, extras = true)
                val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
                val view = WidgetRenderer.build(app, look, t, moon, prefs).apply(c, FrameLayout(c))
                view.findViewById<android.widget.TextClock>(R.id.clock)?.text = "4:53"
                val w = (size.first * d).toInt()
                val h = (size.second * d).toInt()
                // The content's own height (the pattern image only fills whatever room there is).
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val needed = view.findViewById<View>(R.id.content).let {
                it.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                it.measuredHeight
            }
                if (needed > h) tooTall += "$look $theme ${if (night) "dark" else "light"} at ${size.first}x${size.second}dp needs ${needed / d}dp"
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bmp))
                val name = "extras-${look.name.lowercase()}-${theme.name.lowercase()}-${size.first}x${size.second}-${if (night) "dark" else "light"}.png"
                File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        } finally {
            prefs.theme = Theme.PAPER
            prefs.showClock = true
            prefs.opacity = 100
            prefs.bigText = false
        }
        assertTrue("Cut off: " + tooTall.joinToString("; "), tooTall.isEmpty())
    }

    @Test fun forecastScreenOpens() {
        Prefs(app).forecast = listOf(
            DayForecast(java.time.LocalDate.now().minusDays(1).toString(), 0, 34, 18),
            DayForecast(java.time.LocalDate.now().toString(), 2, 33, 18),
            DayForecast(java.time.LocalDate.now().plusDays(1).toString(), 61, 30, 19),
        )
        androidx.test.core.app.ActivityScenario.launch(ForecastActivity::class.java).use { s ->
            s.onActivity { a -> assertTrue(a.findViewById<android.widget.LinearLayout>(R.id.forecast_list).childCount == 2) }
        }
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

    /** A launcher may keep the last views and apply only the new picture's changes: every setting must still go back. */
    @Test fun settingsGoBackWhenViewsAreReused() {
        val prefs = Prefs(app)
        val d = app.resources.displayMetrics.density
        val t = sample(true, 0.5, true, extras = true)
        val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
        try {
            for (look in listOf(Look.WIDE, Look.LARGE)) {
                prefs.theme = Theme.PATTERN; prefs.showClock = false; prefs.prayerOn = true
                val view = WidgetRenderer.build(app, look, t, moon, prefs).apply(app, FrameLayout(app))
                assertTrue(view.findViewById<View>(R.id.ornament).visibility == View.VISIBLE)
                assertTrue("$look prayer shown", view.findViewById<View>(R.id.prayer_text).visibility == View.VISIBLE)
                prefs.theme = Theme.PAPER; prefs.showClock = true
                val noExtras = t.copy(prayerText = null, prayerAt = null, occasion = null)
                WidgetRenderer.build(app, look, noExtras, moon, prefs).reapply(app, view)
                assertTrue("$look ornament", view.findViewById<View>(R.id.ornament).visibility == View.GONE)
                assertTrue("$look clock", view.findViewById<View>(R.id.clock).visibility == View.VISIBLE)
                if (look == Look.LARGE) assertTrue("prayer row", view.findViewById<View>(R.id.prayer_row).visibility == View.GONE)
                if (look == Look.WIDE) assertTrue("prayer text", view.findViewById<View>(R.id.prayer_text).visibility == View.GONE)
                if (look == Look.WIDE) assertTrue("place", view.findViewById<View>(R.id.wx_place).visibility == View.VISIBLE)
                // Wallpaper colours, then back to the plain look: the text colour must come back too.
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    prefs.theme = Theme.WALLPAPER
                    WidgetRenderer.build(app, look, noExtras, moon, prefs).reapply(app, view)
                    prefs.theme = Theme.PAPER
                    WidgetRenderer.build(app, look, noExtras, moon, prefs).reapply(app, view)
                    assertTrue("$look colour", view.findViewById<android.widget.TextView>(R.id.hijri).currentTextColor == app.getColor(R.color.ink))
                }
            }
        } finally {
            prefs.theme = Theme.PAPER; prefs.showClock = true; prefs.prayerOn = false
        }
    }

    /** Every colour theme, light and dark, plain and glass, for the review. */
    @Test fun palettesPictures() {
        val out = File(app.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        val prefs = Prefs(app)
        val d = app.resources.displayMetrics.density
        val t = sample(true, 0.62, true, extras = true)
        val moon = MoonPainter.litPart((64 * d).toInt(), t.moon)
        try {
            for (p in Palette.values()) for (style in listOf(Theme.PAPER, Theme.GLASS)) for (night in listOf(false, true)) {
                prefs.palette = p
                prefs.theme = style
                val c = themed(night)
                val view = WidgetRenderer.build(c, Look.WIDE, t, moon, prefs).apply(c, FrameLayout(c))
                view.findViewById<android.widget.TextClock>(R.id.clock)?.text = "4:53"
                val w = (330 * d).toInt()
                val h = (170 * d).toInt()
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                Canvas(bmp).apply { drawColor(0xFF6E8B8A.toInt()) }.also { view.draw(it) }
                File(out, "palette-${p.name.lowercase()}-${style.name.lowercase()}-${if (night) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            // Back from a colour theme to the first one: the text colour comes back too.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                prefs.theme = Theme.PAPER
                prefs.palette = Palette.MAROON
                val view = WidgetRenderer.build(app, Look.WIDE, t, moon, prefs).apply(app, FrameLayout(app))
                prefs.palette = Palette.EMERALD
                WidgetRenderer.build(app, Look.WIDE, t, moon, prefs).reapply(app, view)
                assertTrue(view.findViewById<android.widget.TextView>(R.id.hijri).currentTextColor == app.getColor(R.color.ink))
            }
        } finally {
            prefs.palette = Palette.EMERALD
            prefs.theme = Theme.PAPER
        }
    }
}
