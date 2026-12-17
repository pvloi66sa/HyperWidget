package com.hyperwidget.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.widget.Widgets
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Location first (when "follow my location" is on), then weather: re-locates once the
 * last fix is older than the refresh interval and refreshes weather when it is stale
 * or the phone has moved.
 */
object WeatherSync {
    fun run(ctx: Context, force: Boolean): Boolean {
        val interval = Settings(ctx).weatherInterval
        var moved = false
        if (com.hyperwidget.data.LocationSync.enabled(ctx)) {
            val age = System.currentTimeMillis() - com.hyperwidget.data.LocationSync.lastFix(ctx)
            if (force || age > interval * 60_000L - 120_000L) {
                moved = com.hyperwidget.data.LocationSync.update(ctx, (interval * 60_000L / 2).coerceAtLeast(5 * 60_000L)) ==
                    com.hyperwidget.data.LocationSync.Result.MOVED
            }
        }
        val ok = if (force || moved || WeatherRepo.isStale(ctx, interval - 5)) WeatherRepo.refresh(ctx) != null else true
        Prefs.sp(ctx).edit().putLong("sync_last", System.currentTimeMillis()).apply()
        return ok
    }
}

/** Periodic housekeeping: location + weather when due, then repaint every widget. */
class RefreshWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        WeatherSync.run(ctx, force = false)
        com.hyperwidget.service.Reminders.rainCheck(ctx)
        Scheduler.checkDayChange(ctx)
        com.hyperwidget.widget.Stacks.autoAdvance(ctx)
        Widgets.updateAll(ctx)
        Scheduler.midnight(ctx)
        return Result.success()
    }
}

class WeatherWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ok = WeatherSync.run(applicationContext, force = inputData.getBoolean("force", false))
        Widgets.updateWeather(applicationContext)
        com.hyperwidget.service.Reminders.rainCheck(applicationContext)
        Scheduler.weatherAlarm(applicationContext)
        return if (ok || runAttemptCount >= 2) Result.success() else Result.retry()
    }
}

/** Backup timer: HyperOS may hold back WorkManager, so an alarm also nudges the refresh. */
class WeatherAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.weatherNow(ctx, force = false)
        Scheduler.weatherAlarm(ctx)
    }
}

object Scheduler {
    private fun net() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun ensure(ctx: Context) {
        try {
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.UPDATE, req)
        } catch (e: Exception) {
        }
        midnight(ctx)
        weatherAlarm(ctx)
        com.hyperwidget.data.LocationSync.registerPassive(ctx)
        Reminders.schedule(ctx)
        TodoAlarms.sync(ctx)
    }

    fun weatherNow(ctx: Context, force: Boolean = true) {
        try {
            val req = OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(net())
                .setInputData(androidx.work.Data.Builder().putBoolean("force", force).build())
                .setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("wx_now", ExistingWorkPolicy.REPLACE, req)
        } catch (e: Exception) {
        }
    }

    /** Next backup refresh after one interval (inexact, allowed while idle). */
    fun weatherAlarm(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(ctx, 8, Intent(ctx, WeatherAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val at = System.currentTimeMillis() + Settings(ctx).weatherInterval * 60_000L
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) } catch (e: Exception) {}
    }

    fun weatherIfStale(ctx: Context) {
        val s = Settings(ctx)
        val locDue = com.hyperwidget.data.LocationSync.enabled(ctx) &&
            System.currentTimeMillis() - com.hyperwidget.data.LocationSync.lastFix(ctx) > s.weatherInterval * 60_000L
        if (locDue || WeatherRepo.isStale(ctx, s.weatherInterval)) weatherNow(ctx, force = false)
    }

    /** Repaint everything once a new day starts, also resetting the month widget to today. */
    fun checkDayChange(ctx: Context): Boolean {
        val sp = Prefs.sp(ctx)
        val today = Holidays.todayEpoch()
        if (sp.getLong("last_day", -1) == today) return false
        sp.edit().putLong("last_day", today).putInt("cal_off", 0).putInt("cal_off_mini", 0).apply()
        return true
    }

    fun midnight(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val c = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 5); set(Calendar.MILLISECOND, 0)
        }
        val pi = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, TickReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        } catch (e: Exception) {
            am.set(AlarmManager.RTC, c.timeInMillis, pi)
        }
    }
}

/** Fires just after midnight: new date, new lunar day, new proverb. */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                Scheduler.checkDayChange(ctx)
                Widgets.updateAll(ctx)
                Scheduler.midnight(ctx)
                Scheduler.weatherIfStale(ctx)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Boot, app update, clock/timezone/locale changes. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                Scheduler.checkDayChange(ctx)
                Scheduler.ensure(ctx)
                Widgets.updateAll(ctx)
                Scheduler.weatherIfStale(ctx)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
