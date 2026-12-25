package sd.taqweem.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object Scheduler {
    private const val HOURLY = "hourly"
    private const val NOW = "now"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(c: Context) {
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.HOURS).setConstraints(online).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(HOURLY, ExistingPeriodicWorkPolicy.KEEP, req)
        midnight(c)
    }

    /** [force] asks for the Hijri date again even if it was read a moment ago (the person pressed refresh). */
    fun refreshNow(c: Context, force: Boolean = false) {
        val req = OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(online)
            .setInputData(androidx.work.Data.Builder().putBoolean(UpdateWorker.FORCE, force).build()).build()
        WorkManager.getInstance(c).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
    }

    fun stop(c: Context) {
        WorkManager.getInstance(c).cancelUniqueWork(HOURLY)
        c.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(c))
        prayerAlarm(c, null)
    }

    /** Redraws the dates just after midnight. No exact-alarm permission: Android may run it a few minutes late. */
    fun midnight(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val zone = ZoneId.systemDefault()
        val at = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 30_000
        am.setAndAllowWhileIdle(AlarmManager.RTC, at, midnightIntent(c))
    }

    /**
     * Redraws the widget when the next prayer starts, so the countdown moves on to the following one.
     * Two alarms: one within a minute while the phone is awake, one that may come later in deep sleep.
     */
    fun prayerAlarm(c: Context, at: Long?) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val awake = tickIntent(c, 8)
        val asleep = tickIntent(c, 9)
        if (at == null || at <= System.currentTimeMillis()) { am.cancel(awake); am.cancel(asleep); return }
        am.setWindow(AlarmManager.RTC, at + 2_000, 60_000, awake)
        am.setAndAllowWhileIdle(AlarmManager.RTC, at + 2_000, asleep)
    }

    private fun tickIntent(c: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        c, code, Intent(c, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun midnightIntent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 7, Intent(c, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_MIDNIGHT),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
