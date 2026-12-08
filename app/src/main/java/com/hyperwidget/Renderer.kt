package com.hyperwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.util.SizeF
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
    val icon: Int
    val temp: String
    val cond: String
    val hilo: String
    val summary: String
    val place: String
    val aqi: String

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
            val a = if (sp.contains("aqi")) sp.getInt("aqi", 0) else -1
            aqi = if (a >= 0) "AQI $a · ${Weather.aqiLevel(a)}" else ""
            // Dòng tóm tắt chỉ nhắc mưa / không khí khi đáng lưu ý, cho gọn.
            summary = "$cond · $hilo" + (if (rain >= 30) " · mưa $rain%" else "") + (if (a > 100) " · AQI $a" else "")
        } else {
            icon = R.drawable.ic_wx_cloud_sun
            cond = "Đang cập nhật"
            temp = "--°"
            hilo = ""
            aqi = ""
            summary = cond
        }
    }

    /**
     * Sự kiện gần nhất: ngày lễ trong 7 ngày tới, Mùng 1 / Rằm trong 3 ngày tới.
     * Ví dụ "Hôm nay: Tết Trung Thu", "Mai là Rằm", "Vu Lan · còn 5 ngày".
     */
    private fun upcoming(now: Calendar): String? {
        val c = now.clone() as Calendar
        for (i in 0..7) {
            val d = c.get(Calendar.DAY_OF_MONTH)
            val m = c.get(Calendar.MONTH) + 1
            val y = c.get(Calendar.YEAR)
            val x = Lunar.convert(d, m, y)
            val name = Holidays.of(d, m, y, x)
                ?: if (i <= 3 && (x.day == 1 || x.day == 15)) (if (x.day == 1) "Mùng 1" else "Rằm") else null
            if (name != null) return when (i) {
                0 -> "Hôm nay: $name"
                1 -> "Mai: $name"
                else -> "$name · còn $i ngày"
            }
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        return null
    }

}

/** Một bố cục, dùng khi widget rộng ≥ [w] và cao ≥ [h] (dp). */
class Variant(val w: Int, val h: Int, val layout: Int)

/** Một mẫu widget: các bố cục từ nhỏ đến lớn; [main] là bố cục chuẩn (xem trước, máy cũ chưa rõ kích thước). */
class Spec(val cls: Class<*>, val main: Int, vararg val variants: Variant)

object Renderer {
    private const val WIDE = 220   // khoảng 3–4 ô trở lên
    private const val TALL = 100   // khoảng 2 ô trở lên
    const val XIAOMI_WEATHER = "com.miui.weather2"

    /** Thêm mẫu mới chỉ cần thêm một dòng ở đây. */
    val SPECS = listOf(
        Spec(W1::class.java, R.layout.w1, Variant(0, 0, R.layout.w_small), Variant(WIDE, 0, R.layout.w5), Variant(WIDE, TALL, R.layout.w1)),
        Spec(W2::class.java, R.layout.w2, Variant(0, 0, R.layout.w_small), Variant(WIDE, 0, R.layout.w5), Variant(WIDE, TALL, R.layout.w2)),
        Spec(W3::class.java, R.layout.w3, Variant(0, 0, R.layout.w3_small), Variant(WIDE, 0, R.layout.w5), Variant(WIDE, TALL, R.layout.w3)),
        Spec(W4::class.java, R.layout.w4, Variant(0, 0, R.layout.w_small), Variant(0, 220, R.layout.w4)),
        Spec(W5::class.java, R.layout.w5, Variant(0, 0, R.layout.w5_small), Variant(200, 0, R.layout.w5)),
        Spec(W6::class.java, R.layout.w6, Variant(0, 0, R.layout.w6), Variant(250, 200, R.layout.w6_large))
    )

    fun spec(cls: Class<*>) = SPECS.first { it.cls == cls }

    /** Tên thứ lấy theo ngôn ngữ máy; máy tiếng Việt: "Thứ Hai, 1 tháng 12". */
    private fun dateFormat(): String =
        if (Locale.getDefault().language == "vi") "EEEE, d 'tháng' M" else "EEE, d MMM"

    private val INK = intArrayOf(R.id.clock, R.id.date, R.id.temp, R.id.cond, R.id.place, R.id.lmonth)
    private val MUTE = intArrayOf(R.id.summary, R.id.hilo, R.id.canchi, R.id.aqi)
    private val ACCENT = intArrayOf(R.id.lunar, R.id.lday, R.id.note)

    fun updateAll(ctx: Context) {
        val s = Snapshot(ctx)
        val p = Style.palette(ctx)
        for (spec in SPECS) update(ctx, spec, null, s, p)
    }

    /** Vẽ lại các widget của một mẫu ([ids] = null: tất cả). */
    fun update(ctx: Context, spec: Spec, ids: IntArray?, s: Snapshot = Snapshot(ctx), p: Palette = Style.palette(ctx)) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val all = ids ?: mgr.getAppWidgetIds(ComponentName(ctx, spec.cls))
        if (all.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+: gửi mọi bố cục, launcher tự chọn khi người dùng kéo giãn widget.
            val map = spec.variants.associate { v ->
                SizeF(maxOf(v.w, 1).toFloat(), maxOf(v.h, 1).toFloat()) to view(ctx, v.layout, s, p)
            }
            mgr.updateAppWidget(all, RemoteViews(map))
        } else {
            for (id in all) mgr.updateAppWidget(id, view(ctx, pick(spec, mgr.getAppWidgetOptions(id)), s, p))
        }
    }

    /** Máy cũ: chọn bố cục lớn nhất vừa với kích thước hiện tại (theo chiều dọc màn hình). */
    private fun pick(spec: Spec, o: Bundle?): Int {
        val w = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        val h = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        if (w == 0 || h == 0) return spec.main
        return spec.variants.lastOrNull { w >= it.w && h >= it.h }?.layout ?: spec.variants.first().layout
    }

    fun view(ctx: Context, layout: Int, s: Snapshot = Snapshot(ctx), p: Palette = Style.palette(ctx)): RemoteViews =
        if (layout == R.layout.w6 || layout == R.layout.w6_large) CalRenderer.build(ctx, p, layout) else build(ctx, layout, s, p)

    /** Id không có trong layout sẽ được RemoteViews bỏ qua, nên mọi mẫu dùng chung một hàm. */
    private fun build(ctx: Context, layout: Int, s: Snapshot, p: Palette): RemoteViews {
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
        rv.setImageViewResource(R.id.icon, s.icon)
        rv.setContentDescription(R.id.icon, s.cond)
        rv.setTextViewText(R.id.temp, s.temp)
        rv.setTextViewText(R.id.cond, s.cond)
        rv.setTextViewText(R.id.hilo, s.hilo)
        rv.setTextViewText(R.id.summary, s.summary)
        rv.setTextViewText(R.id.place, s.place)
        rv.setTextViewText(R.id.aqi, s.aqi)
        rv.setViewVisibility(R.id.aqi, if (s.aqi.isEmpty()) View.GONE else View.VISIBLE)

        rv.setInt(android.R.id.background, "setBackgroundResource", p.bg)
        for (id in INK) p.text(rv, id) { it.ink }
        for (id in MUTE) p.text(rv, id) { it.mute }
        for (id in ACCENT) p.text(rv, id) { it.acc }
        p.tint(rv, R.id.icon)

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags
        )
        val alarm = PendingIntent.getActivity(
            ctx, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags
        )
        rv.setOnClickPendingIntent(android.R.id.background, open)
        rv.setOnClickPendingIntent(R.id.clock, alarm)
        // Chạm vào thời tiết: mở app Thời tiết của Xiaomi nếu có.
        ctx.packageManager.getLaunchIntentForPackage(XIAOMI_WEATHER)?.let { i ->
            val wx = PendingIntent.getActivity(ctx, 2, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            for (id in intArrayOf(R.id.icon, R.id.temp, R.id.place)) rv.setOnClickPendingIntent(id, wx)
        }
        return rv
    }
}
