package sd.taqweem.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The widget's buttons, the midnight redraw and the phone's clock, zone and restart events. Not exported. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val prefs = Prefs(c)
        when (intent.action) {
            ACTION_PLUS -> HijriState.change(c, +1)
            ACTION_MINUS -> HijriState.change(c, -1)
            ACTION_REFRESH -> Scheduler.refreshNow(c, force = true)
            ACTION_MIDNIGHT -> { Scheduler.midnight(c); Scheduler.refreshNow(c) }
            ACTION_TICK -> Unit
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> Scheduler.midnight(c)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (WidgetRenderer.widgetIds(c).isNotEmpty() || prefs.lockNote) Scheduler.start(c)
            }
            else -> return
        }
        WidgetRenderer.updateAll(c)
    }

    companion object {
        const val ACTION_PLUS = "sd.taqweem.widget.PLUS"
        const val ACTION_MINUS = "sd.taqweem.widget.MINUS"
        const val ACTION_REFRESH = "sd.taqweem.widget.REFRESH"
        const val ACTION_MIDNIGHT = "sd.taqweem.widget.MIDNIGHT"
        const val ACTION_TICK = "sd.taqweem.widget.TICK"
    }
}
