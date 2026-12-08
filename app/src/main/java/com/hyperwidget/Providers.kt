package com.hyperwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class WeatherWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ok = Weather.refresh(applicationContext)
        Renderer.updateAll(applicationContext)          // luôn vẽ lại để ngày/giờ không bị cũ
        Scheduler.scheduleMidnight(applicationContext)  // phòng khi hẹn giờ nửa đêm bị hệ thống xoá
        return if (ok || runAttemptCount >= 2) Result.success() else Result.retry()
    }
}

object Scheduler {
    private const val STALE_MS = 20 * 60 * 1000L

    private fun net() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Không đặt điều kiện mạng cho lịch định kỳ: mất mạng vẫn vẽ lại widget (ngày âm, lịch tháng),
     * chỉ phần thời tiết giữ số cũ.
     */
    fun ensure(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<WeatherWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("wx2", ExistingPeriodicWorkPolicy.KEEP, req)
        WorkManager.getInstance(ctx).cancelUniqueWork("wx")   // lịch cũ (bản 2.0) cần mạng mới chạy
        scheduleMidnight(ctx)
    }

    /** Hẹn vẽ lại lúc 00:00:30 cho ngày âm và ô "hôm nay" của lịch tháng. */
    fun scheduleMidnight(ctx: Context) {
        val next = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_MONTH, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 30)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val pi = PendingIntent.getBroadcast(
            ctx, 20, Intent(ctx, DayReceiver::class.java).setAction(DayReceiver.MIDNIGHT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pi)
    }

    fun refreshNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(net()).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("wx_now", ExistingWorkPolicy.REPLACE, req)
    }

    /** Tránh gọi mạng thừa mỗi lần launcher yêu cầu vẽ lại. */
    fun refreshIfStale(ctx: Context) {
        val ts = Prefs.sp(ctx).getLong("ts", 0)
        if (System.currentTimeMillis() - ts > STALE_MS) refreshNow(ctx)
    }
}

/** Mọi widget dùng chung: bố cục lấy từ [Renderer.SPECS] theo lớp của widget. */
abstract class BaseProvider : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        Renderer.update(ctx, Renderer.spec(javaClass), ids)
        Scheduler.ensure(ctx)
        Scheduler.refreshIfStale(ctx)
    }

    /** Máy dưới Android 12: người dùng kéo giãn widget → chọn lại bố cục vừa kích thước. */
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, options: Bundle) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) Renderer.update(ctx, Renderer.spec(javaClass), intArrayOf(id))
    }

    override fun onEnabled(ctx: Context) = Scheduler.ensure(ctx)
}

class W1 : BaseProvider()
class W2 : BaseProvider()
class W3 : BaseProvider()
class W4 : BaseProvider()
class W5 : BaseProvider()

/** Nửa đêm, đổi giờ/múi giờ, khởi động lại máy, cập nhật app: vẽ lại tất cả widget và hẹn lần sau. */
class DayReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Prefs.sp(ctx).edit().putInt("cal_off", 0).apply()
        Renderer.updateAll(ctx)
        Scheduler.ensure(ctx)
    }

    companion object {
        const val MIDNIGHT = "com.hyperwidget.MIDNIGHT"
    }
}
