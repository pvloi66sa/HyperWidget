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

    private val MD = intArrayOf(R.id.md0, R.id.md1, R.id.md2, R.id.md3, R.id.md4, R.id.md5, R.id.md6, R.id.md7, R.id.md8, R.id.md9, R.id.md10, R.id.md11, R.id.md12, R.id.md13, R.id.md14, R.id.md15, R.id.md16, R.id.md17, R.id.md18, R.id.md19, R.id.md20, R.id.md21, R.id.md22, R.id.md23, R.id.md24, R.id.md25, R.id.md26, R.id.md27, R.id.md28, R.id.md29, R.id.md30, R.id.md31, R.id.md32, R.id.md33, R.id.md34, R.id.md35, R.id.md36, R.id.md37, R.id.md38, R.id.md39, R.id.md40, R.id.md41)
    private val MH = intArrayOf(R.id.mh0, R.id.mh1, R.id.mh2, R.id.mh3, R.id.mh4, R.id.mh5, R.id.mh6, R.id.mh7, R.id.mh8, R.id.mh9, R.id.mh10, R.id.mh11, R.id.mh12, R.id.mh13, R.id.mh14, R.id.mh15, R.id.mh16, R.id.mh17, R.id.mh18, R.id.mh19, R.id.mh20, R.id.mh21, R.id.mh22, R.id.mh23, R.id.mh24, R.id.mh25, R.id.mh26, R.id.mh27, R.id.mh28, R.id.mh29, R.id.mh30, R.id.mh31, R.id.mh32, R.id.mh33, R.id.mh34, R.id.mh35, R.id.mh36, R.id.mh37, R.id.mh38, R.id.mh39, R.id.mh40, R.id.mh41)
    private val MW = intArrayOf(R.id.mw0, R.id.mw1, R.id.mw2, R.id.mw3, R.id.mw4, R.id.mw5, R.id.mw6)
    private val MR = intArrayOf(R.id.mr0, R.id.mr1, R.id.mr2, R.id.mr3, R.id.mr4, R.id.mr5)

    /** Compact 2×2 month: day numbers only, lunar date of today in the header. */
    fun mini(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_month_mini)
        rv.bg(p)
        val off = if (r.preview) 0 else r.s.calendarOffsetMini
        val sunFirst = r.s.weekStartsSunday
        val today = r.now
        val first = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, off) }
        val month = first.get(Calendar.MONTH)
        val dow = first.get(Calendar.DAY_OF_WEEK)
        val lead = if (sunFirst) dow - 1 else (dow + 5) % 7
        val c = (first.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -lead) }
        val names = if (sunFirst) listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7") else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        names.forEachIndexed { i, n -> rv.text(MW[i], n, if (n == "CN") p.red else p.sub) }
        val big = r.hDp >= 200
        var rows = 6
        for (i in 0..41) {
            val d = c.get(Calendar.DAY_OF_MONTH)
            val m = c.get(Calendar.MONTH) + 1
            val y = c.get(Calendar.YEAR)
            val inMonth = c.get(Calendar.MONTH) == month
            if (i == 35 && !inMonth) rows = 5
            val isToday = y == today.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
            val l = Lunar.convert(d, m, y)
            val hol = Holidays.isMajor(d, m, y, l)
            val sunday = c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            val color = when {
                isToday -> p.onAccent
                !inMonth -> if (p.dark) 0x4DFFFFFF else 0x40000000
                hol || sunday -> p.red
                l.day == 1 || l.day == 15 -> p.accent
                else -> p.ink
            }
            rv.text(MD[i], d.toString(), color)
            rv.size(MD[i], if (big) 13f else 10.5f)
            rv.show(MH[i], isToday)
            if (isToday) rv.tint(p.accent, MH[i])
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        rv.show(MR[5], rows == 6)
        rv.text(R.id.mm_title, if (off == 0 || first.get(Calendar.YEAR) == today.get(Calendar.YEAR)) "Tháng ${month + 1}" else "Th${month + 1}/${first.get(Calendar.YEAR)}", p.ink)
        val lt = Lunar.of(if (off == 0) today else (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 15) })
        rv.text(R.id.mm_lunar, if (off == 0) "${Bits.lunarShort(lt)} ÂL" else "Hôm nay", if (off == 0) p.accent else p.sub)
        rv.tint(p.sub, R.id.mm_prev, R.id.mm_next)
        rv.setOnClickPendingIntent(R.id.mm_prev, Pi.action(r.ctx, PREV, "mini"))
        rv.setOnClickPendingIntent(R.id.mm_next, Pi.action(r.ctx, NEXT, "mini"))
        rv.setOnClickPendingIntent(R.id.mm_head, Pi.action(r.ctx, TODAY, "mini"))
        val viewDate = (first.clone() as Calendar).apply { if (off == 0) set(Calendar.DAY_OF_MONTH, today.get(Calendar.DAY_OF_MONTH)) }
        val open = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(viewDate.timeInMillis.toString()).build())
        rv.setOnClickPendingIntent(android.R.id.background, Pi.activity(r.ctx, "cal_open_mini", open))
        return rv
    }
}
