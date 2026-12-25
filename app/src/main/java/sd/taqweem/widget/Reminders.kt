package sd.taqweem.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalTime

/** Optional: on the evening of the 12th of each Hijri month, a reminder that the white days start tomorrow. */
object Reminders {
    private const val CHANNEL = "white_days"
    private const val ID = 1515

    fun whiteDays(c: Context) {
        val prefs = Prefs(c)
        if (!prefs.whiteDaysOn || !LockNote.allowed(c)) return
        val h = HijriState.now(c).shown
        // Not in Ramadan, nor in Dhu al-Hijjah, whose 13th is one of the days of Eid.
        if (h.day != 12 || h.month == 9 || h.month == 12 || prefs.whiteNotified == h.monthKey) return
        if (LocalTime.now().hour !in 17..22) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, c.getString(R.string.white_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(
            ID,
            Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_moon_small)
                .setContentTitle(c.getString(R.string.white_title))
                .setContentText(c.getString(R.string.white_text))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
        prefs.whiteNotified = h.monthKey
    }
}
