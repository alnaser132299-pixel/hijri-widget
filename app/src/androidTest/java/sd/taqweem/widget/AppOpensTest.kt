package sd.taqweem.widget

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AppOpensTest {
    @Test fun settingsScreenOpens() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { a ->
                assertTrue(a.findViewById<android.widget.TextView>(R.id.today_hijri).text.isNotBlank())
                // The version is shown so the person can tell which one they have.
                assertTrue(a.findViewById<android.widget.TextView>(R.id.app_version).text.contains(BuildConfig.VERSION_NAME))
                // The live preview holds the widget itself.
                assertTrue(a.findViewById<android.widget.FrameLayout>(R.id.preview_box).childCount == 1)
            }
        }
    }

    /** The widget's moon opens the app at the correction card. */
    @Test fun opensAtTheCorrection() {
        val c = InstrumentationRegistry.getInstrumentation().targetContext
        val i = Intent(c, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS, MainActivity.FOCUS_ADJUST)
        ActivityScenario.launch<MainActivity>(i).use { s ->
            Thread.sleep(1500) // the scroll is smooth
            s.onActivity { a -> assertTrue(a.findViewById<ScrollView>(R.id.scroll).scrollY > 0) }
        }
    }

    /** A picture of the whole settings screen for the review (no personal data on it). */
    @Test fun settingsScreenPicture() {
        val c = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(c.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { a ->
                val page = a.findViewById<ScrollView>(R.id.scroll).getChildAt(0)
                val w = a.window.decorView.width.takeIf { it > 0 } ?: c.resources.displayMetrics.widthPixels
                page.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                page.layout(0, 0, w, page.measuredHeight)
                val bmp = Bitmap.createBitmap(w, page.measuredHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(a.getColor(R.color.ground))
                page.draw(canvas)
                File(out, "settings-screen.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
    }

    /** The weather sources screen, read live for Omdurman's centre (a public place), for the review. */
    @Test fun compareScreenPicture() {
        val c = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = Prefs(c)
        val before = prefs.lastPlace
        val beforeName = prefs.weatherPlace
        prefs.lastPlace = Place("أم درمان", 15.64, 32.48)
        prefs.weatherPlace = "أم درمان"
        val out = File(c.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        try {
            ActivityScenario.launch(CompareActivity::class.java).use { s ->
                Thread.sleep(15_000) // six sources over the network
                s.onActivity { a ->
                    val v = a.window.decorView
                    val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                    v.draw(Canvas(bmp))
                    File(out, "compare-screen.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    assertTrue(a.findViewById<android.widget.LinearLayout>(R.id.compare_list).childCount == Provider.values().size)
                }
            }
        } finally {
            prefs.lastPlace = before
            prefs.weatherPlace = beforeName
        }
    }

    /** The launcher icon as the phone draws it, for the review. */
    @Test fun iconPicture() {
        val c = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(c.getExternalFilesDir(null), "widget-pictures").apply { mkdirs() }
        val icon = c.getDrawable(R.mipmap.ic_launcher)!!
        assertTrue(icon is android.graphics.drawable.AdaptiveIconDrawable)
        val bmp = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 432, 432)
        icon.draw(Canvas(bmp))
        File(out, "launcher-icon.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
