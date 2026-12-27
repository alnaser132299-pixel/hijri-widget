package sd.taqweem.widget

import android.app.Application
import android.content.res.Configuration

/** Redraws the widgets when the phone switches between light and dark while the app is running. */
class App : Application() {
    private var night = 0

    override fun onCreate() {
        super.onCreate()
        night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val now = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        // On Android 11 and older the widget's colours are fixed for one mode, so they're drawn again.
        if (now != night) {
            night = now
            WidgetRenderer.updateAll(this)
        }
    }
}
