package com.hyperwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale

/** Toàn bộ dữ liệu hiển thị, tính MỘT lần rồi dùng chung cho mọi widget. */
class Snapshot(ctx: Context) {
    val lunar: String
    val lday: String
    val lmonth: String
    val canchi: String
    val note: String?
    val icon: String
    val temp: String
    val cond: String
    val hilo: String
    val summary: String
    val place: String

    init {
        val now = Calendar.getInstance()
        val d = now.get(Calendar.DAY_OF_MONTH)
        val m = now.get(Calendar.MONTH) + 1
        val l = Lunar.convert(d, m, now.get(Calendar.YEAR))
        val leap = if (l.leap) " nhuận" else ""

        lunar = "${l.day}/${l.month}$leap ÂL"
        lday = l.day.toString()
        lmonth = "Tháng ${l.month}$leap âm lịch"
        canchi = "Ngày ${Lunar.dayName(l.jd)} · năm ${Lunar.yearName(l.year)}"
        note = upcoming(now)

        val sp = Prefs.sp(ctx)
        place = Weather.place(ctx)
        if (sp.contains("t")) {
            val (i, c) = Weather.describe(sp.getInt("code", 0), sp.getBoolean("day", true))
            icon = i
            cond = c
            temp = "${sp.getInt("t", 0)}°"
            hilo = "C:${sp.getInt("hi", 0)}° T:${sp.getInt("lo", 0)}°"
            val rain = sp.getInt("rain", 0)
            summary = "$cond · $hilo" + if (rain >= 30) " · 💧$rain%" else ""
        } else {
            icon = "⛅"
            cond = "Đang cập nhật"
            temp = "--°"
            hilo = ""
            summary = cond
        }
    }

    /** "Hôm nay là Rằm", "Mai là Mùng 1", "Rằm · còn 3 ngày" — chỉ báo trong 3 ngày tới. */
    private fun upcoming(now: Calendar): String? {
        val c = now.clone() as Calendar
        for (i in 0..3) {
            val x = Lunar.convert(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
            if (x.day == 1 || x.day == 15) {
                val n = if (x.day == 1) "Mùng 1" else "Rằm"
                return when (i) {
                    0 -> "Hôm nay là $n"
                    1 -> "Mai là $n"
                    else -> "$n · còn $i ngày"
                }
            }
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        return null
    }

}

object Renderer {
    /** Widget ↔ layout. Thêm mẫu mới chỉ cần thêm một dòng ở đây. */
    val WIDGETS = listOf(
        W1::class.java to R.layout.w1, W2::class.java to R.layout.w2, W3::class.java to R.layout.w3,
        W4::class.java to R.layout.w4, W5::class.java to R.layout.w5
    )

    /** Tên thứ lấy theo ngôn ngữ máy; máy tiếng Việt: "Thứ Hai, 1 tháng 12". */
    private fun dateFormat(): String =
        if (Locale.getDefault().language == "vi") "EEEE, d 'tháng' M" else "EEE, d MMM"

    private val INK = intArrayOf(R.id.clock, R.id.date, R.id.temp, R.id.cond, R.id.place, R.id.lmonth)
    private val MUTE = intArrayOf(R.id.summary, R.id.hilo, R.id.canchi)
    private val ACCENT = intArrayOf(R.id.lunar, R.id.lday, R.id.note)

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val s = Snapshot(ctx)
        val p = Style.palette(ctx)
        for ((cls, layout) in WIDGETS) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) mgr.updateAppWidget(ids, build(ctx, layout, s, p))
        }
        CalRenderer.updateAll(ctx, p)
    }

    /** Id không có trong layout sẽ được RemoteViews bỏ qua, nên mọi mẫu dùng chung một hàm. */
    fun build(ctx: Context, layout: Int, s: Snapshot = Snapshot(ctx), p: Palette = Style.palette(ctx)): RemoteViews {
        val rv = RemoteViews(ctx.packageName, layout)
        // Ngày dương là TextClock: hệ thống tự đổi lúc nửa đêm kể cả khi app bị HyperOS dừng.
        rv.setCharSequence(R.id.date, "setFormat12Hour", dateFormat())
        rv.setCharSequence(R.id.date, "setFormat24Hour", dateFormat())
        rv.setTextViewText(R.id.lunar, s.lunar)
        rv.setTextViewText(R.id.lday, s.lday)
        rv.setTextViewText(R.id.lmonth, s.lmonth)
        rv.setTextViewText(R.id.canchi, s.canchi)
        rv.setTextViewText(R.id.note, s.note ?: "")
        rv.setViewVisibility(R.id.note, if (s.note == null) View.GONE else View.VISIBLE)
        rv.setTextViewText(R.id.icon, s.icon)
        rv.setTextViewText(R.id.temp, s.temp)
        rv.setTextViewText(R.id.cond, s.cond)
        rv.setTextViewText(R.id.hilo, s.hilo)
        rv.setTextViewText(R.id.summary, s.summary)
        rv.setTextViewText(R.id.place, s.place)

        rv.setInt(android.R.id.background, "setBackgroundResource", p.bg)
        for (id in INK) rv.setTextColor(id, p.ink)
        for (id in MUTE) rv.setTextColor(id, p.mute)
        for (id in ACCENT) rv.setTextColor(id, p.acc)

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags
        )
        val alarm = PendingIntent.getActivity(
            ctx, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags
        )
        rv.setOnClickPendingIntent(android.R.id.background, open)
        rv.setOnClickPendingIntent(R.id.clock, alarm)
        return rv
    }
}
