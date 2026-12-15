package com.hyperwidget.widget

import android.provider.CalendarContract
import android.content.Intent
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Pi
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import java.util.Calendar

object MonthCal {
    const val PREV = "cal_prev"
    const val NEXT = "cal_next"
    const val TODAY = "cal_today"

    private val D = intArrayOf(
        R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6, R.id.d7, R.id.d8, R.id.d9, R.id.d10, R.id.d11, R.id.d12, R.id.d13,
        R.id.d14, R.id.d15, R.id.d16, R.id.d17, R.id.d18, R.id.d19, R.id.d20, R.id.d21, R.id.d22, R.id.d23, R.id.d24, R.id.d25, R.id.d26, R.id.d27,
        R.id.d28, R.id.d29, R.id.d30, R.id.d31, R.id.d32, R.id.d33, R.id.d34, R.id.d35, R.id.d36, R.id.d37, R.id.d38, R.id.d39, R.id.d40, R.id.d41,
    )
    private val L = intArrayOf(
        R.id.l0, R.id.l1, R.id.l2, R.id.l3, R.id.l4, R.id.l5, R.id.l6, R.id.l7, R.id.l8, R.id.l9, R.id.l10, R.id.l11, R.id.l12, R.id.l13,
        R.id.l14, R.id.l15, R.id.l16, R.id.l17, R.id.l18, R.id.l19, R.id.l20, R.id.l21, R.id.l22, R.id.l23, R.id.l24, R.id.l25, R.id.l26, R.id.l27,
        R.id.l28, R.id.l29, R.id.l30, R.id.l31, R.id.l32, R.id.l33, R.id.l34, R.id.l35, R.id.l36, R.id.l37, R.id.l38, R.id.l39, R.id.l40, R.id.l41,
    )
    private val H = intArrayOf(
        R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5, R.id.h6, R.id.h7, R.id.h8, R.id.h9, R.id.h10, R.id.h11, R.id.h12, R.id.h13,
        R.id.h14, R.id.h15, R.id.h16, R.id.h17, R.id.h18, R.id.h19, R.id.h20, R.id.h21, R.id.h22, R.id.h23, R.id.h24, R.id.h25, R.id.h26, R.id.h27,
        R.id.h28, R.id.h29, R.id.h30, R.id.h31, R.id.h32, R.id.h33, R.id.h34, R.id.h35, R.id.h36, R.id.h37, R.id.h38, R.id.h39, R.id.h40, R.id.h41,
    )
    private val WH = intArrayOf(R.id.wh0, R.id.wh1, R.id.wh2, R.id.wh3, R.id.wh4, R.id.wh5, R.id.wh6)
    private val ROWS = intArrayOf(R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)

    fun render(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_month)
        rv.bg(p)
        val off = if (r.preview) 0 else r.s.calendarOffset
        val sunFirst = r.s.weekStartsSunday
        val showLunar = r.s.calendarLunar && r.hDp >= 200
        val today = r.now
        val first = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, off) }
        val year = first.get(Calendar.YEAR)
        val month = first.get(Calendar.MONTH)
        val dow = first.get(Calendar.DAY_OF_WEEK) // 1=Sun
        val lead = if (sunFirst) dow - 1 else (dow + 5) % 7
        val c = (first.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -lead) }

        val names = if (sunFirst) listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7") else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        names.forEachIndexed { i, n -> rv.text(WH[i], n, if (n == "CN") p.red else p.sub) }

        val small = r.hDp < 200
        var rowsNeeded = 6
        for (i in 0..41) {
            val d = c.get(Calendar.DAY_OF_MONTH)
            val m = c.get(Calendar.MONTH) + 1
            val y = c.get(Calendar.YEAR)
            val inMonth = c.get(Calendar.MONTH) == month
            if (i == 35 && !inMonth) rowsNeeded = 5
            val isToday = y == today.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
            val l = Lunar.convert(d, m, y)
            val hol = Holidays.isMajor(d, m, y, l) || Holidays.on(d, m, y, l).isNotEmpty()
            val sunday = c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            val dayColor = when {
                isToday -> p.onAccent
                !inMonth -> p.faint.let { if (p.dark) 0x59FFFFFF else 0x47000000 }
                hol || sunday -> p.red
                else -> p.ink
            }
            rv.text(D[i], d.toString(), dayColor)
            rv.size(D[i], if (small) 11.5f else if (showLunar) 14f else 15f)
            rv.show(L[i], showLunar)
            if (showLunar) {
                val ltxt = if (l.day == 1) "${l.day}/${l.month}" else l.day.toString()
                val lc = when {
                    isToday -> (p.onAccent and 0x00FFFFFF) or 0xCC000000.toInt()
                    !inMonth -> if (p.dark) 0x40FFFFFF else 0x33000000
                    hol -> p.red
                    l.day == 1 || l.day == 15 -> p.accent
                    else -> p.sub
                }
                rv.text(L[i], ltxt, lc)
            }
            rv.show(H[i], isToday)
            if (isToday) rv.tint(p.accent, H[i])
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        rv.show(ROWS[5], rowsNeeded == 6)

        rv.text(R.id.m_title, "Tháng ${month + 1}, $year", p.ink)
        val lt = Lunar.of(if (off == 0) today else (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 15) })
        val sub = if (off == 0) "${Bits.lunarShort(lt)} ÂL · Ngày ${Lunar.dayCanChi(lt.jd)}"
        else "Tháng ${Lunar.monthName(lt.month)} năm ${Lunar.yearCanChi(lt.year)}"
        rv.text(R.id.m_lunar, sub, p.sub)
        rv.text(R.id.m_today, "Hôm nay", p.accent)
        rv.show(R.id.m_today, off != 0)
        rv.tint(p.ink, R.id.m_prev, R.id.m_next)

        rv.setOnClickPendingIntent(R.id.m_prev, Pi.action(r.ctx, PREV))
        rv.setOnClickPendingIntent(R.id.m_next, Pi.action(r.ctx, NEXT))
        rv.setOnClickPendingIntent(R.id.m_today, Pi.action(r.ctx, TODAY))
        rv.setOnClickPendingIntent(R.id.m_head, Pi.action(r.ctx, TODAY))
        val viewDate = (first.clone() as Calendar).apply { if (off == 0) set(Calendar.DAY_OF_MONTH, today.get(Calendar.DAY_OF_MONTH)) }
        val open = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(viewDate.timeInMillis.toString()).build())
        rv.setOnClickPendingIntent(android.R.id.background, Pi.activity(r.ctx, "cal_open", open))
        return rv
    }
}
