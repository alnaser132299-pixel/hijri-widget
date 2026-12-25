package sd.taqweem.widget

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppOpensTest {
    @Test fun settingsScreenOpens() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { a -> assertTrue(a.findViewById<android.widget.TextView>(R.id.today_hijri).text.isNotBlank()) }
        }
    }
}
