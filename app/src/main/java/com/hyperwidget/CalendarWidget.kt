package com.hyperwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

object CalRenderer {
    const val PREV = "com.hyperwidget.CAL_PREV"
    const val NEXT = "com.hyperwidget.CAL_NEXT"
    const val TODAY = "com.hyperwidget.CAL_TODAY"

    fun updateAll(ctx: Context, p: Palette = Style.palette(ctx)) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, W6::class.java))
        if (ids.isNotEmpty()) mgr.updateAppWidget(ids, build(ctx, p))
    }

    private fun act(ctx: Context, code: Int, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, W6::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    fun build(ctx: Context, p: Palette = Style.palette(ctx)): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.w6)
        val sp = Prefs.sp(ctx)
        val showLunar = sp.getBoolean("cal_lunar", true)
        val off = sp.getInt("cal_off", 0)

        val today = Calendar.getInstance()
        val first = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, off)
        }
        val year = first.get(Calendar.YEAR)
        val month = first.get(Calendar.MONTH)
        val lead = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7          // tuần bắt đầu từ Thứ Hai
        val days = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        val rows = (lead + days + 6) / 7
        val isThisMonth = today.get(Calendar.YEAR) == year && today.get(Calendar.MONTH) == month
        val todayIdx = if (isThisMonth) lead + today.get(Calendar.DAY_OF_MONTH) - 1 else -1

        val daySize = if (showLunar) 10f else 12f
        for (i in 0 until 42) {
            val dayNum = i - lead + 1
            val inMonth = dayNum in 1..days
            val d = CalIds.D[i]
            val l = CalIds.L[i]
            if (!inMonth) {
                rv.setTextViewText(d, "")
                rv.setTextViewText(l, "")
                rv.setInt(d, "setBackgroundResource", 0)
                continue
            }
            val isToday = i == todayIdx
            rv.setTextViewText(d, dayNum.toString())
            rv.setTextColor(d, if (isToday) 0xFFFFFFFF.toInt() else p.ink)
            rv.setInt(d, "setBackgroundResource", if (isToday) p.today else 0)
            rv.setTextViewTextSize(d, TypedValue.COMPLEX_UNIT_SP, daySize)
            if (showLunar) {
                val lu = Lunar.convert(dayNum, month + 1, year)
                val special = lu.day == 1 || lu.day == 15
                rv.setTextViewText(l, if (lu.day == 1) "${lu.day}/${lu.month}" else lu.day.toString())
                rv.setTextColor(l, if (special) p.acc else p.mute)
            }
            rv.setViewVisibility(l, if (showLunar) View.VISIBLE else View.GONE)
        }
        for (r in CalIds.ROW.indices) rv.setViewVisibility(CalIds.ROW[r], if (r < rows) View.VISIBLE else View.GONE)
        for (id in CalIds.WH) rv.setTextColor(id, p.mute)

        rv.setTextViewText(
            R.id.ctitle,
            "Tháng ${month + 1}" + if (year != today.get(Calendar.YEAR)) ", $year" else ""
        )
        val ref = if (off == 0) today else (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 15) }
        val lu = Lunar.convert(ref.get(Calendar.DAY_OF_MONTH), ref.get(Calendar.MONTH) + 1, ref.get(Calendar.YEAR))
        rv.setTextViewText(
            R.id.clunar,
            if (off == 0) "${lu.day}/${lu.month}${if (lu.leap) " nhuận" else ""} ÂL" else "Tháng ${lu.month} ÂL"
        )
        rv.setTextColor(R.id.ctitle, p.acc)
        rv.setTextColor(R.id.clunar, p.mute)
        rv.setTextColor(R.id.cprev, p.mute)
        rv.setTextColor(R.id.cnext, p.mute)
        rv.setInt(android.R.id.background, "setBackgroundResource", p.bg)

        rv.setOnClickPendingIntent(R.id.cprev, act(ctx, 11, PREV))
        rv.setOnClickPendingIntent(R.id.cnext, act(ctx, 12, NEXT))
        rv.setOnClickPendingIntent(R.id.ctitle, act(ctx, 13, TODAY))
        val calIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        rv.setOnClickPendingIntent(
            android.R.id.background,
            PendingIntent.getActivity(ctx, 14, calIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        )
        return rv
    }
}

class W6 : BaseProvider() {
    override fun build(ctx: Context) = CalRenderer.build(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        val sp = Prefs.sp(ctx)
        val off = sp.getInt("cal_off", 0)
        val next = when (intent.action) {
            CalRenderer.PREV -> off - 1
            CalRenderer.NEXT -> off + 1
            CalRenderer.TODAY -> 0
            else -> return super.onReceive(ctx, intent)
        }
        sp.edit().putInt("cal_off", next).apply()
        CalRenderer.updateAll(ctx)
    }
}
