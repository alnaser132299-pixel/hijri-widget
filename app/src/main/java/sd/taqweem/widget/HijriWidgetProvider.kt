package sd.taqweem.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import java.time.LocalDate
import java.time.ZoneId

class HijriWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        WidgetRenderer.updateAll(c)
        Scheduler.start(c)
        if (stale(c)) Scheduler.refreshNow(c)
    }

    override fun onAppWidgetOptionsChanged(c: Context, mgr: AppWidgetManager, id: Int, options: Bundle) {
        WidgetRenderer.update(c, mgr, id)
    }

    override fun onEnabled(c: Context) {
        Scheduler.start(c)
        Scheduler.refreshNow(c)
    }

    override fun onDisabled(c: Context) {
        // The lock-screen date still needs the daily redraw.
        if (!Prefs(c).lockNote) Scheduler.stop(c)
    }

    companion object {
        private const val HOUR = 60 * 60 * 1000L

        fun stale(c: Context): Boolean {
            val p = Prefs(c)
            val today = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
            val wx = p.weather
            return p.online?.fetchedDay != today || wx == null || System.currentTimeMillis() - wx.fetchedAt > HOUR
        }
    }
}
