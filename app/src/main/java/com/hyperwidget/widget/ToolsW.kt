package com.hyperwidget.widget

import android.content.ContentUris
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateUtils
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Pi
import com.hyperwidget.data.Agenda
import com.hyperwidget.data.Agendum
import com.hyperwidget.data.Events
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.Note
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Todo
import com.hyperwidget.data.Todos
import java.util.Calendar

object ToolsW {
    fun note(r: Rc): RemoteViews {
        val rv = r.rv(R.layout.w_note)
        val n: Note? = Notes.forWidget(r.ctx, r.id) ?: if (r.preview) Note("demo", "Đi chợ cuối tuần\n• Rau cải, cà chua\n• Thịt bò 500g\n• Trái cây, sữa chua", 0, System.currentTimeMillis()) else null
        val color = Notes.COLORS.getOrNull(n?.color ?: 0) ?: Notes.COLORS[0]
        val themed = color.bg == 0
        var ink = color.ink
        var sub = color.sub
        if (themed) {
            rv.bg(r.pal); ink = r.pal.ink; sub = r.pal.sub
        } else {
            rv.bg(r.pal.copy(stroke = false), (color.bg and 0x00FFFFFF) or ((r.s.opacity * 255 / 100).coerceAtLeast(150) shl 24))
        }
        rv.show(R.id.n_main, n != null)
        rv.show(R.id.n_empty, n == null)
        if (n == null) {
            rv.tint(0xFFFFC233.toInt(), R.id.n_plus_bg)
            rv.tint(0xFF3D3000.toInt(), R.id.n_plus)
            rv.text(R.id.n_hint, "Chạm để viết ghi chú", sub)
        } else {
            rv.tint(sub, R.id.n_icon, R.id.n_edit)
            rv.text(R.id.n_label, "Ghi chú", sub)
            rv.text(R.id.n_title, n.title.ifBlank { "Ghi chú" }, ink)
            rv.text(R.id.n_body, n.body, ink)
            rv.show(R.id.n_body, n.body.isNotBlank())
            val lines = ((r.hDp - 90) / 20).coerceIn(1, 14)
            rv.setInt(R.id.n_body, "setMaxLines", lines)
            val uc = Calendar.getInstance().apply { timeInMillis = n.updated }
            val t = if (DateUtils.isToday(n.updated)) "Hôm nay " + Fmt.time(r.ctx, r.s, n.updated)
            else "${Fmt.dm(uc)}/${uc.get(Calendar.YEAR)}"
            rv.text(R.id.n_time, t, sub)
        }
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "note_edit", "${r.id}"))
        return rv
    }

    private val TR = intArrayOf(R.id.tr0, R.id.tr1, R.id.tr2, R.id.tr3, R.id.tr4, R.id.tr5, R.id.tr6)
    private val TK = intArrayOf(R.id.tk0, R.id.tk1, R.id.tk2, R.id.tk3, R.id.tk4, R.id.tk5, R.id.tk6)
    private val TX = intArrayOf(R.id.tx0, R.id.tx1, R.id.tx2, R.id.tx3, R.id.tx4, R.id.tx5, R.id.tx6)

    fun todo(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_todo)
        rv.bg(p)
        var list: List<Todo> = Todos.sorted(r.ctx)
        if (list.isEmpty() && r.preview) list = listOf(
            Todo("a", "Nộp báo cáo quý", false, 3, true, System.currentTimeMillis() + 3 * 3_600_000L), Todo("b", "Gọi điện cho mẹ", false, 2), Todo("c", "Mua quà sinh nhật", false, 1),
            Todo("d", "Đặt lịch bảo dưỡng xe", true, 0),
        )
        val open = list.count { !it.done }
        rv.text(R.id.td_title, "Việc cần làm", p.accent)
        val late = list.count { it.overdue() }
        rv.text(R.id.td_count, when { open == 0 -> "Đã xong hết"; late > 0 -> "$open việc · $late quá hạn"; else -> "$open việc còn lại" }, if (late > 0) p.red else p.sub)
        rv.tint(p.accent, R.id.td_add_bg)
        rv.tint(p.onAccent, R.id.td_add_icon)
        val capacity = ((r.hDp - 62) / 26).coerceIn(1, 7)
        val shown = list.take(capacity)
        for (i in 0 until 7) {
            val t = shown.getOrNull(i)
            rv.show(TR[i], t != null)
            if (t == null) continue
            rv.setImageViewResource(TK[i], if (t.done) R.drawable.ic_circle_check else R.drawable.ic_circle)
            rv.tint(if (t.done) p.accent else if (t.important || t.overdue()) p.red else p.sub, TK[i])
            if (t.due > 0 && !t.done) {
                val late = t.overdue()
                val label = Todos.shortDue(r.ctx, t.due)
                val sp = android.text.SpannableStringBuilder()
                sp.append(label, android.text.style.ForegroundColorSpan(if (late) p.red else p.accent), 0)
                sp.setSpan(android.text.style.RelativeSizeSpan(0.85f), 0, sp.length, 0)
                sp.append(" · " + t.text)
                rv.text(TX[i], sp, p.ink)
            } else rv.text(TX[i], t.text, if (t.done) p.sub else p.ink)
            rv.setOnClickPendingIntent(TK[i], Pi.action(r.ctx, "todo_toggle", t.id))
            rv.setOnClickPendingIntent(TX[i], Pi.app(r.ctx, "todos"))
        }
        val more = list.size - shown.size
        rv.text(R.id.td_more, "+$more việc khác", p.sub)
        rv.show(R.id.td_more, more > 0)
        rv.text(R.id.td_empty, "Tuyệt vời! Không còn việc nào 🎉\nChạm + để thêm việc mới", p.sub)
        rv.show(R.id.td_empty, list.isEmpty())
        rv.setOnClickPendingIntent(R.id.td_add, Pi.launch(r.ctx, "todo_add"))
        rv.setOnClickPendingIntent(R.id.td_head, Pi.app(r.ctx, "todos"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "todos"))
        return rv
    }

    fun countdown(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_countdown)
        val today = Holidays.todayEpoch(r.now)
        val o = Events.countdown(r.ctx, today, r.id)
        rv.bg(p.copy(stroke = false), p.accent)
        val n = o.epochDay - today
        rv.text(R.id.cd_emoji, o.emoji, 0xFFFFFFFF.toInt())
        rv.text(R.id.cd_kind, "ĐẾM NGƯỢC", 0xCCFFFFFF.toInt())
        val white = 0xFFFFFFFF.toInt()
        if (n == 0L) {
            rv.text(R.id.cd_pre, "Chính là", 0xD9FFFFFF.toInt())
            rv.text(R.id.cd_days, "Hôm nay", white)
            rv.size(R.id.cd_days, 34f)
            rv.show(R.id.cd_unit, false)
        } else {
            rv.text(R.id.cd_pre, "Còn", 0xD9FFFFFF.toInt())
            rv.text(R.id.cd_days, n.toString(), white)
            rv.size(R.id.cd_days, if (n >= 1000) 36f else 46f)
            rv.text(R.id.cd_unit, "ngày", white)
        }
        rv.text(R.id.cd_title, o.title, white)
        val c = Holidays.calOf(o.epochDay)
        val l = Lunar.of(c)
        rv.text(R.id.cd_date, "${Fmt.wdShort(c)}, ${Fmt.dm(c)}/${c.get(Calendar.YEAR)}" + if (o.lunar) " · ${Bits.lunarShort(l)} ÂL" else "", 0xD9FFFFFF.toInt())
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, if (r.id != 0 && !r.preview) "countdown/${r.id}" else "events"))
        return rv
    }

    private val ER = intArrayOf(R.id.er0, R.id.er1, R.id.er2, R.id.er3)
    private val EB = intArrayOf(R.id.eb0, R.id.eb1, R.id.eb2, R.id.eb3)
    private val ED = intArrayOf(R.id.ed0, R.id.ed1, R.id.ed2, R.id.ed3)
    private val EM = intArrayOf(R.id.em0, R.id.em1, R.id.em2, R.id.em3)
    private val ET = intArrayOf(R.id.et0, R.id.et1, R.id.et2, R.id.et3)
    private val ES = intArrayOf(R.id.es0, R.id.es1, R.id.es2, R.id.es3)
    private val EC = intArrayOf(R.id.ec0, R.id.ec1, R.id.ec2, R.id.ec3)

    fun events(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_events)
        rv.bg(p)
        val today = Holidays.todayEpoch(r.now)
        rv.tint(p.accent, R.id.e_icon)
        rv.text(R.id.e_title, "Sự kiện sắp tới", p.ink)
        rv.text(R.id.e_today, "Hôm nay ${Fmt.dm(r.now)}", p.sub)
        val rows = ((r.hDp - 40) / 34).coerceIn(1, 4)
        val list = Events.upcoming(r.ctx, today, rows)
        for (i in 0 until 4) {
            val o = list.getOrNull(i)
            rv.show(ER[i], o != null && i < rows)
            if (o == null) continue
            val c = Holidays.calOf(o.epochDay)
            val l = Lunar.of(c)
            val n = o.epochDay - today
            val hot = n <= 7
            rv.tint(if (hot) p.accent else p.tile, EB[i])
            rv.text(ED[i], c.get(Calendar.DAY_OF_MONTH).toString(), if (hot) p.onAccent else p.ink)
            rv.text(EM[i], "TH${c.get(Calendar.MONTH) + 1}", if (hot) p.onAccent else p.sub)
            rv.text(ET[i], "${o.emoji} ${o.title}", p.ink)
            rv.text(ES[i], "${Fmt.weekday(c)} · ${Bits.lunarShort(l)} ÂL", p.sub)
            rv.text(EC[i], when (n) { 0L -> "Hôm nay"; 1L -> "Ngày mai"; else -> "$n ngày" }, if (hot) p.accent else p.sub)
        }
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "events"))
        return rv
    }

    private val AR = intArrayOf(R.id.ar0, R.id.ar1, R.id.ar2, R.id.ar3)
    private val AB = intArrayOf(R.id.ab0, R.id.ab1, R.id.ab2, R.id.ab3)
    private val AT = intArrayOf(R.id.at0, R.id.at1, R.id.at2, R.id.at3)
    private val AW = intArrayOf(R.id.aw0, R.id.aw1, R.id.aw2, R.id.aw3)

    private fun whenText(r: Rc, a: Agendum): String {
        val b = Calendar.getInstance().apply { timeInMillis = a.begin }
        val dayDiff = ((Holidays.epochDay(b.get(Calendar.DAY_OF_MONTH), b.get(Calendar.MONTH) + 1, b.get(Calendar.YEAR))) - Holidays.todayEpoch(r.now))
        val day = when (dayDiff) {
            0L -> ""
            1L -> "Ngày mai · "
            else -> "${Fmt.wdShort(b)} ${Fmt.dm(b)} · "
        }
        val time = if (a.allDay) "Cả ngày" else "${Fmt.time(r.ctx, r.s, a.begin)} – ${Fmt.time(r.ctx, r.s, a.end)}"
        return day + time + if (a.location.isNotBlank()) " · ${a.location}" else ""
    }

    fun agenda(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_agenda)
        rv.bg(p)
        val c = r.now
        rv.text(R.id.a_wd, Fmt.weekday(c).uppercase(), p.red)
        rv.text(R.id.a_day, c.get(Calendar.DAY_OF_MONTH).toString(), p.ink)
        rv.text(R.id.a_lunar, "${Bits.lunarShort(Bits.lunar(r))} ÂL", p.sub)
        rv.tint(p.tile, R.id.a_add_bg)
        rv.tint(p.ink, R.id.a_add_icon)
        var list = Agenda.upcoming(r.ctx)
        val granted = list != null
        if (list == null && r.preview) {
            val base = System.currentTimeMillis() / 3_600_000 * 3_600_000
            list = listOf(
                Agendum(0, "Họp nhóm dự án", base + 3_600_000, base + 2 * 3_600_000, false, 0xFF3482FF.toInt(), "Phòng họp A"),
                Agendum(0, "Ăn trưa với khách hàng", base + 4 * 3_600_000, base + 5 * 3_600_000, false, 0xFFFF8C2B.toInt(), ""),
                Agendum(0, "Sinh nhật Lan 🎂", base + 86_400_000, base + 86_400_000, true, 0xFFFF4F8B.toInt(), ""),
            )
        }
        val rows = ((r.hDp - 28) / 38).coerceIn(1, 4)
        val l = list ?: emptyList()
        for (i in 0 until 4) {
            val a = l.getOrNull(i)
            rv.show(AR[i], a != null && i < rows)
            if (a == null) continue
            rv.tint(if (a.color != 0) a.color else p.accent, AB[i])
            rv.text(AT[i], a.title, p.ink)
            rv.text(AW[i], whenText(r, a), p.sub)
            if (a.eventId > 0) {
                val i2 = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, a.eventId))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, a.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, a.end)
                rv.setOnClickPendingIntent(AR[i], Pi.activity(r.ctx, "ag_${a.eventId}_${a.begin}", i2))
            }
        }
        rv.show(R.id.a_empty, l.isEmpty())
        rv.text(R.id.a_empty, if (!granted && !r.preview) "Chạm để cho phép đọc lịch" else "Không có lịch trình nào sắp tới 🌿", p.sub)
        rv.setOnClickPendingIntent(R.id.a_add, Pi.activity(r.ctx, "ag_add", Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)))
        rv.setOnClickPendingIntent(android.R.id.background, if (!granted) Pi.app(r.ctx, "permissions") else Pi.launch(r.ctx, "calendar"))
        rv.setOnClickPendingIntent(R.id.a_date, Pi.launch(r.ctx, "calendar"))
        return rv
    }
}
