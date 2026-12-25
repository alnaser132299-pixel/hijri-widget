package sd.taqweem.widget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Optional: today's Hijri date as a quiet notification that stays on the lock screen.
 * Most Android phones don't let apps put widgets on the lock screen, so this is the way that works on all of them.
 */
object LockNote {
    private const val CHANNEL = "lock_date"
    private const val ID = 1448

    fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 ||
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun update(c: Context, t: Today = Today.now(c)) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (!Prefs(c).lockNote || !allowed(c)) { nm.cancel(ID); return }
        if (nm.getNotificationChannel(CHANNEL) == null) {
            // Default importance so phones show it on the lock screen, with no sound or vibration.
            val ch = NotificationChannel(CHANNEL, c.getString(R.string.lock_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_moon_small)
            .setContentTitle("${t.hijriText} ${t.yearText}")
            .setContentText(t.gregText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(open)
            .build()
        nm.notify(ID, n)
    }
}
