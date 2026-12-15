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

/** Periodic housekeeping: refresh weather when stale and repaint every widget. */
class RefreshWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val s = Settings(ctx)
        if (WeatherRepo.isStale(ctx, s.weatherInterval - 5)) WeatherRepo.refresh(ctx)
        Scheduler.checkDayChange(ctx)
        with(com.hyperwidget.widget.Stacks) {
            if (ctx.autoRotate) (Widgets.ids(ctx, com.hyperwidget.widget.Kind.STACK_SMALL) + Widgets.ids(ctx, com.hyperwidget.widget.Kind.STACK_WIDE)).forEach { step(ctx, it) }
        }
        Widgets.updateAll(ctx)
        Scheduler.midnight(ctx)
        return Result.success()
    }
}

class WeatherWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ok = WeatherRepo.refresh(applicationContext) != null
        Widgets.updateWeather(applicationContext)
        return if (ok || runAttemptCount >= 2) Result.success() else Result.retry()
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
    }

    fun weatherNow(ctx: Context) {
        try {
            val req = OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(net()).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("wx_now", ExistingWorkPolicy.REPLACE, req)
        } catch (e: Exception) {
        }
    }

    fun weatherIfStale(ctx: Context) {
        if (WeatherRepo.isStale(ctx, Settings(ctx).weatherInterval)) weatherNow(ctx)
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
