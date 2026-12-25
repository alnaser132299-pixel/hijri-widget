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
}
