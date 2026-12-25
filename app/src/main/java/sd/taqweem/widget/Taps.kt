package sd.taqweem.widget

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract

/** Where the optional smart taps lead. A tap whose app is missing on the phone opens this app instead. */
object Taps {
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun ifAnyApp(c: Context, i: Intent, code: Int): PendingIntent? =
        if (i.resolveActivity(c.packageManager) != null) PendingIntent.getActivity(c, code, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS) else null

    fun alarms(c: Context) = ifAnyApp(c, Intent(AlarmClock.ACTION_SHOW_ALARMS), 10)

    fun calendar(c: Context): PendingIntent? {
        val uri = ContentUris.appendId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time"), System.currentTimeMillis()).build()
        return ifAnyApp(c, Intent(Intent.ACTION_VIEW, uri), 11)
    }

    fun forecast(c: Context): PendingIntent =
        PendingIntent.getActivity(c, 12, Intent(c, ForecastActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
}
