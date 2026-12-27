package sd.taqweem.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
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
    private const val HOURLY = "hourly" // the old hourly run, stopped once
    private const val EVERY_HALF_HOUR = "half_hourly"
    private const val NOW = "now"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(c: Context) {
        WorkManager.getInstance(c).cancelUniqueWork(HOURLY)
        // Every half hour, so the temperature shown is never far behind.
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(30, TimeUnit.MINUTES).setConstraints(online).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(EVERY_HALF_HOUR, ExistingPeriodicWorkPolicy.UPDATE, req)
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
        WorkManager.getInstance(c).cancelUniqueWork(EVERY_HALF_HOUR)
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

    /** Whether Android lets this app wake the phone at an exact minute; the prayer countdown is shown only then. */
    fun exactAllowed(c: Context): Boolean {
        val am = c.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    /**
     * Redraws the widget when the next prayer starts, so the countdown moves on to the following one.
     * An exact alarm where Android allows it; otherwise an inexact one, and the widget shows no countdown.
     */
    fun prayerAlarm(c: Context, at: Long?) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val exact = tickIntent(c, 8)
        val backup = tickIntent(c, 9)
        if (at == null || at <= System.currentTimeMillis()) { am.cancel(exact); am.cancel(backup); return }
        // The inexact one stays as a backup in case exact alarms are taken away later.
        am.setAndAllowWhileIdle(AlarmManager.RTC, at, backup)
        if (exactAllowed(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC, at, exact) else am.cancel(exact)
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
