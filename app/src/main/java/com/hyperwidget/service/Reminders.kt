package com.hyperwidget.service

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings
import com.hyperwidget.data.Events
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.Occurrence
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.WxCode
import com.hyperwidget.ui.MainActivity
import java.util.Calendar

/**
 * Smart reminders:
 *  - evening (19:30): tomorrow is Mùng 1 / Rằm, tomorrow's holidays and personal events;
 *  - morning (06:30): weather brief for today + today's lunar day, holidays, events;
 *  - rain alert whenever a refresh sees rain coming within ~2 hours.
 */
object Reminders {
    private const val CH_LUNAR = "lunar"
    private const val CH_EVENTS = "events"
    private const val CH_WEATHER = "weather"
    private const val CH_RAIN = "rain"

    private fun sp(ctx: Context) = Prefs.sp(ctx)
    fun lunarOn(ctx: Context) = sp(ctx).getBoolean("rem_lunar", true)
    fun eventsOn(ctx: Context) = sp(ctx).getBoolean("rem_events", true)
    fun morningOn(ctx: Context) = sp(ctx).getBoolean("rem_morning", true)
    fun rainOn(ctx: Context) = sp(ctx).getBoolean("rem_rain", true)
    fun set(ctx: Context, key: String, on: Boolean) {
        sp(ctx).edit().putBoolean(key, on).apply()
        schedule(ctx)
    }
    fun morningHour(ctx: Context) = sp(ctx).getInt("rem_morning_h", 6)
    fun morningMinute(ctx: Context) = sp(ctx).getInt("rem_morning_m", 30)
    fun setMorningTime(ctx: Context, h: Int, m: Int) {
        sp(ctx).edit().putInt("rem_morning_h", h).putInt("rem_morning_m", m).apply()
        schedule(ctx)
    }

    fun canPost(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).areNotificationsEnabled()

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            NotificationChannel(CH_LUNAR, "Mùng 1 & Rằm", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CH_EVENTS, "Sự kiện & ngày lễ", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CH_WEATHER, "Bản tin thời tiết buổi sáng", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_RAIN, "Cảnh báo mưa", NotificationManager.IMPORTANCE_HIGH),
        ).forEach { nm.createNotificationChannel(it) }
    }

    private fun post(ctx: Context, id: Int, channel: String, title: String, text: String, screen: String, icon: Int) {
        if (!canPost(ctx)) return
        channels(ctx)
        val open = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/$screen")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, channel)
            .setSmallIcon(icon)
            .setColor(0xFF3482FF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, n) } catch (e: SecurityException) {}
    }

    // ---------------------------------------------------------------- scheduling

    private fun alarm(ctx: Context, code: Int, slot: String, h: Int, m: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, ReminderReceiver::class.java).setAction(slot),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000) add(Calendar.DAY_OF_MONTH, 1)
        }
        try {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        } catch (e: Exception) {
        }
    }

    fun schedule(ctx: Context) {
        alarm(ctx, 41, "morning", morningHour(ctx), morningMinute(ctx))
        alarm(ctx, 42, "evening", 19, 30)
    }

    // ---------------------------------------------------------------- content

    private fun lunarWord(day: Int, month: Int) = "${if (day == 1) "Mùng 1" else "Rằm"} tháng ${Lunar.monthName(month)}"

    private fun eventsOn(ctx: Context, epoch: Long): List<Occurrence> =
        (Events.occurrences(ctx, epoch) + Holidays.upcoming(epoch, 0, majorOnly = true)).filter { it.epochDay == epoch }

    fun evening(ctx: Context, today: Long = Holidays.todayEpoch()) {
        val tomorrow = today + 1
        val c = Holidays.calOf(tomorrow)
        val l = Lunar.of(c)
        if (lunarOn(ctx) && !l.leap && (l.day == 1 || l.day == 15)) {
            post(ctx, 101, CH_LUNAR, "🪔 Ngày mai là ${lunarWord(l.day, l.month)}",
                "${Fmt.weekday(c)}, ${Fmt.dm(c)} · Ngày ${Lunar.dayCanChi(l.jd)}. Nhớ chuẩn bị hương hoa, lễ vật.", "calendar", R.drawable.ic_moon)
        }
        if (eventsOn(ctx)) {
            val ev = eventsOn(ctx, tomorrow)
            if (ev.isNotEmpty()) post(ctx, 102, CH_EVENTS, "📅 Ngày mai: " + ev.joinToString(", ") { it.title },
                ev.joinToString("\n") { "${it.emoji} ${it.title}" + if (it.lunar) " (${l.day}/${l.month} âm lịch)" else "" }, "events", R.drawable.ic_event)
        }
    }

    fun morning(ctx: Context, now: Calendar = Calendar.getInstance()) {
        val today = Holidays.todayEpoch(now)
        val l = Lunar.of(now)
        val info = Lunar.dayInfo(l)
        if (lunarOn(ctx) && !l.leap && (l.day == 1 || l.day == 15)) {
            post(ctx, 103, CH_LUNAR, "🪔 Hôm nay ${lunarWord(l.day, l.month)}", "Ngày ${Lunar.dayCanChi(l.jd)} · ${info.label}", "calendar", R.drawable.ic_moon)
        }
        if (eventsOn(ctx)) {
            val ev = eventsOn(ctx, today)
            if (ev.isNotEmpty()) post(ctx, 104, CH_EVENTS, "🎉 Hôm nay: " + ev.joinToString(", ") { it.title }, ev.joinToString("\n") { "${it.emoji} ${it.title}" }, "events", R.drawable.ic_event)
        }
        if (morningOn(ctx)) {
            val s = Settings(ctx)
            val w = WeatherRepo.cached(ctx)
            val lines = ArrayList<String>()
            var title = "Chào buổi sáng! ${Fmt.weekday(now)}, ${Fmt.dm(now)}"
            if (w != null) {
                val d = w.today
                title = "${w.place.substringBefore(",")}: ${WxCode.text(w.code)}, ${Fmt.temp(s, w.temp)}"
                if (d != null) lines += "Hôm nay ${Fmt.temp(s, d.min)} – ${Fmt.temp(s, d.max)}, khả năng mưa ${d.pop}%" + if (d.pop >= 50) " ☔ nhớ mang ô" else ""
                rainSoon(w, 12)?.let { lines += "Có thể mưa lúc ${Fmt.hourLabel(ctx, s, it.time * 1000)} (${it.pop}%)" }
                w.aqi?.let { lines += "Không khí: AQI $it (${WxCode.aqiText(it)})" + if (it > 100) " – nên đeo khẩu trang" else "" }
                if (d != null && d.uv >= 8) lines += "UV ${d.uv.toInt()} rất cao – che chắn khi ra ngoài"
            }
            lines += "${Lunar.dayWord(l.day)} tháng ${Lunar.monthName(l.month)} ÂL · ${info.ratingText} (${info.label})"
            post(ctx, 105, CH_WEATHER, title, lines.joinToString("\n"), "weather", R.drawable.ic_sun)
        }
    }

    private val RAIN = setOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99)

    private fun rainSoon(w: com.hyperwidget.data.Wx, hours: Int) =
        if (w.code in RAIN) null else w.upcoming().drop(1).take(hours).firstOrNull { it.pop >= 60 && it.code in RAIN }

    /** After each refresh: warn once if rain is likely within the next two hours. */
    fun rainCheck(ctx: Context) {
        if (!rainOn(ctx) || !canPost(ctx)) return
        val w = WeatherRepo.cached(ctx) ?: return
        if (System.currentTimeMillis() - w.fetched > 90 * 60_000) return
        val h = rainSoon(w, 2) ?: return
        val last = sp(ctx).getLong("rain_alert", 0)
        if (System.currentTimeMillis() - last < 3 * 3_600_000L) return
        sp(ctx).edit().putLong("rain_alert", System.currentTimeMillis()).apply()
        val s = Settings(ctx)
        post(ctx, 106, CH_RAIN, "☔ Sắp mưa lúc ${Fmt.hourLabel(ctx, s, h.time * 1000)} (${h.pop}%)",
            "${w.place.substringBefore(",")} có thể mưa trong khoảng 2 giờ tới. Nhớ mang ô hoặc áo mưa.", "weather", R.drawable.ic_drop)
    }
}

/** Fires at the morning/evening reminder times; the morning brief first refreshes weather. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val slot = intent.action ?: return
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(androidx.work.Data.Builder().putString("slot", slot).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("rem_$slot", ExistingWorkPolicy.REPLACE, req)
        Reminders.schedule(ctx)
    }
}

class ReminderWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        when (inputData.getString("slot")) {
            "morning" -> {
                if (Reminders.morningOn(ctx)) try { WeatherSync.run(ctx, force = false) } catch (e: Exception) {}
                Reminders.morning(ctx)
            }
            "evening" -> Reminders.evening(ctx)
        }
        return Result.success()
    }
}
