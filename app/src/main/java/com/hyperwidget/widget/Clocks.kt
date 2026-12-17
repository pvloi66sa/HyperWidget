package com.hyperwidget.widget

import android.content.res.ColorStateList
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Pi
import com.hyperwidget.core.ThemeMode
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.LunarDate
import com.hyperwidget.data.Proverbs
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.WorldClock
import com.hyperwidget.data.Wx
import com.hyperwidget.data.WxCode
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

/** Shared bits for widgets that show a little weather and lunar info. */
object Bits {
    fun wx(r: Rc): Wx? = WeatherRepo.cached(r.ctx) ?: if (r.preview) WeatherRepo.sample() else null

    fun lunar(r: Rc): LunarDate = Lunar.of(r.now)

    /** "Rằm còn 3 ngày", "Hôm nay Mùng 1", or the next holiday within a week. */
    fun nextMark(r: Rc): String? {
        val today = Holidays.todayEpoch(r.now)
        Holidays.on(r.now.get(Calendar.DAY_OF_MONTH), r.now.get(Calendar.MONTH) + 1, r.now.get(Calendar.YEAR)).firstOrNull()?.let { return it }
        for (i in 1..7) {
            val c = Holidays.calOf(today + i)
            val l = Lunar.of(c)
            if (l.day == 1 || l.day == 15) return "${if (l.day == 1) "Mùng 1" else "Rằm"} ${if (i == 1) "là ngày mai" else "còn $i ngày"}"
            Holidays.on(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l).firstOrNull()?.let {
                return "$it ${if (i == 1) "là ngày mai" else "còn $i ngày"}"
            }
        }
        val l = lunar(r)
        if (l.day == 1 || l.day == 15) return "Hôm nay ${if (l.day == 1) "Mùng 1" else "Rằm"}"
        return null
    }

    fun lunarShort(l: LunarDate) = "${l.day}/${l.month}${if (l.leap) "N" else ""}"

    /** Fill the standard weather trio if present in the layout. */
    fun weather(rv: RemoteViews, r: Rc, ink: Int, sub: Int, iconId: Int = R.id.wx_icon, tempId: Int = R.id.temp, condId: Int? = null, hiloId: Int? = null) {
        val w = wx(r)
        if (w == null) {
            rv.setImageViewResource(iconId, R.drawable.wx_partly_day)
            rv.text(tempId, "--°", ink)
            condId?.let { rv.text(it, "Đang cập nhật", sub) }
            hiloId?.let { rv.text(it, "", sub) }
            return
        }
        rv.setImageViewResource(iconId, WxCode.icon(w.code, w.isDay))
        rv.text(tempId, Fmt.temp(r.s, w.temp), ink)
        condId?.let { rv.text(it, WxCode.text(w.code), sub) }
        hiloId?.let { id -> w.today?.let { rv.text(id, "${Fmt.temp(r.s, it.max)} / ${Fmt.temp(r.s, it.min)}", sub) } }
    }
}

/** Green used for auspicious (hoàng đạo) markers. */
internal const val GOOD = 0xFF22C55E.toInt()

object Clocks {
    fun clockWeather(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_clock_weather)
        rv.bg(p)
        val l = Bits.lunar(r)
        rv.color(p.ink, R.id.clock)
        rv.clockFormat(R.id.clock, r)
        rv.text(R.id.date, Fmt.longDate(r.now), p.ink)
        val w = Bits.wx(r)
        val where = w?.place?.substringBefore(",")
        rv.text(R.id.info, "${Lunar.dayWord(l.day)} tháng ${l.month}${if (l.leap) " nhuận" else ""} · ${Lunar.yearCanChi(l.year)}" + (where?.let { " · $it" } ?: ""), p.sub)
        Bits.weather(rv, r, p.ink, p.sub, hiloId = R.id.hilo)
        val small = r.wDp < 250
        rv.show(R.id.hilo, r.hDp >= 120)
        rv.show(R.id.wx_icon, !small || r.hDp >= 120)
        rv.setOnClickPendingIntent(R.id.clock, Pi.launch(r.ctx, "alarm"))
        rv.setOnClickPendingIntent(R.id.wx_icon, Pi.launch(r.ctx, "weather"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    fun overview(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_overview)
        rv.bg(p)
        rv.color(p.ink, R.id.clock)
        rv.clockFormat(R.id.clock, r)
        rv.text(R.id.weekday, Fmt.weekday(r.now), p.ink)
        rv.text(R.id.date, "${r.now.get(Calendar.DAY_OF_MONTH)} tháng ${r.now.get(Calendar.MONTH) + 1}, ${r.now.get(Calendar.YEAR)}", p.sub)
        rv.tint(p.tile, R.id.t1, R.id.t2, R.id.t3)
        Bits.weather(rv, r, p.ink, p.sub, condId = R.id.cond, hiloId = R.id.hilo)
        val l = Bits.lunar(r)
        rv.text(R.id.lunar, "${Bits.lunarShort(l)} ÂL", p.accent)
        rv.text(R.id.lunar2, "Ngày ${Lunar.dayCanChi(l.jd)}", p.sub)
        rv.text(R.id.lunar3, "Năm ${Lunar.yearCanChi(l.year)}", p.sub)
        val today = Holidays.todayEpoch(r.now)
        val next = com.hyperwidget.data.Events.upcoming(r.ctx, today, 1).firstOrNull()
        if (next != null) {
            val n = next.epochDay - today
            rv.text(R.id.ev_days, if (n == 0L) "Hôm nay" else "$n ngày", p.ink)
            rv.text(R.id.ev_title, "${next.emoji} ${next.title}", p.sub)
        } else {
            rv.text(R.id.ev_days, "—", p.ink)
            rv.text(R.id.ev_title, "Không có sự kiện", p.sub)
        }
        rv.setOnClickPendingIntent(R.id.clock, Pi.launch(r.ctx, "alarm"))
        rv.setOnClickPendingIntent(R.id.c1, Pi.launch(r.ctx, "weather"))
        rv.setOnClickPendingIntent(R.id.c2, Pi.launch(r.ctx, "calendar"))
        rv.setOnClickPendingIntent(R.id.c3, Pi.app(r.ctx, "events"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    fun lunar(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_lunar)
        rv.bg(p)
        val l = Bits.lunar(r)
        rv.text(R.id.lmonth, "THÁNG ${Lunar.monthName(l.month).uppercase()}${if (l.leap) " NHUẬN" else ""}", p.accent)
        rv.img(R.id.lmoon, com.hyperwidget.core.Gfx.moon(r.ctx, 13f, l.day, if (p.dark) 0xFFFFE6A3.toInt() else 0xFFF5B83D.toInt(), if (p.dark) 0x33FFFFFF else 0x22000000))
        rv.text(R.id.lday, l.day.toString(), p.accent)
        rv.text(R.id.lyear, Lunar.yearCanChi(l.year), p.ink)
        rv.text(R.id.lanimal, "Năm con ${Lunar.yearAnimal(l.year)} · tháng ${if (Lunar.monthLength(l) == 30) "đủ" else "thiếu"}", p.sub)
        rv.tint(p.faint, R.id.divider)
        val c = r.now
        rv.text(R.id.solar, "${Fmt.weekday(c)}, ${c.get(Calendar.DAY_OF_MONTH)}/${c.get(Calendar.MONTH) + 1}/${c.get(Calendar.YEAR)}", p.ink)
        rv.text(R.id.canchi, "Ngày ${Lunar.dayCanChi(l.jd)} · Tháng ${Lunar.monthCanChi(l.month, l.year)}", p.sub)
        val di = Lunar.dayInfo(l)
        val sp = android.text.SpannableStringBuilder("Tiết ${Lunar.tietKhi(l.jd)} · ")
        sp.append(if (di.hoangDao) "Hoàng đạo" else "Hắc đạo", android.text.style.ForegroundColorSpan(if (di.hoangDao) GOOD else p.sub), 0)
        sp.append(" · Trực ${di.truc}")
        rv.text(R.id.tiet, sp, p.sub)
        rv.text(R.id.hd_label, "GIỜ HOÀNG ĐẠO", p.sub)
        val hd = Lunar.gioHoangDao(l.jd)
        rv.text(R.id.hoangdao, if (r.wDp >= 380) hd.joinToString(", ") { "${it.first} (${it.second})" } else hd.joinToString(" · ") { it.first }, p.ink)
        val mark = Bits.nextMark(r)
        rv.text(R.id.event, mark ?: "", p.accent)
        rv.show(R.id.event, mark != null && r.hDp >= 140)
        rv.show(R.id.hd_label, r.hDp >= 120)
        rv.show(R.id.hoangdao, r.hDp >= 120)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    fun vertical(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_vertical)
        rv.bg(p)
        rv.color(p.ink, R.id.clock)
        rv.clockFormat(R.id.clock, r)
        rv.text(R.id.date, Fmt.shortDate(r.now), p.ink)
        Bits.weather(rv, r, p.ink, p.sub, condId = R.id.cond, hiloId = R.id.hilo)
        rv.tint(p.faint, R.id.divider)
        val l = Bits.lunar(r)
        rv.text(R.id.lday, l.day.toString(), p.accent)
        rv.text(R.id.lmonth, "Tháng ${Lunar.monthName(l.month)}${if (l.leap) " nhuận" else ""} (ÂL)", p.ink)
        rv.text(R.id.canchi, "Ngày ${Lunar.dayCanChi(l.jd)}", p.sub)
        val mark = Bits.nextMark(r)
        rv.text(R.id.event, mark ?: Lunar.yearCanChi(l.year), p.sub)
        rv.setOnClickPendingIntent(R.id.clock, Pi.launch(r.ctx, "alarm"))
        rv.setOnClickPendingIntent(R.id.wx_icon, Pi.launch(r.ctx, "weather"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    fun strip(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_strip)
        rv.bg(p)
        rv.color(p.ink, R.id.clock)
        rv.clockFormat(R.id.clock, r)
        rv.tint(p.faint, R.id.divider)
        rv.text(R.id.date, Fmt.shortDate(r.now), p.ink)
        val l = Bits.lunar(r)
        val sp = android.text.SpannableStringBuilder()
        sp.append("${Bits.lunarShort(l)} ÂL", android.text.style.ForegroundColorSpan(p.accent), 0)
        sp.append(" · ${Lunar.dayCanChi(l.jd)}")
        rv.text(R.id.lunar, sp, p.sub)
        Bits.weather(rv, r, p.ink, p.sub)
        rv.show(R.id.wx_icon, r.wDp >= 220)
        rv.show(R.id.temp, r.wDp >= 220)
        rv.setOnClickPendingIntent(R.id.clock, Pi.launch(r.ctx, "alarm"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    fun stack(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_stack)
        rv.bg(p)
        rv.color(p.ink, R.id.hh)
        rv.color(p.accent, R.id.mm)
        rv.clockFormat(R.id.hh, r, "HH", "hh")
        rv.text(R.id.wd, Fmt.wdShort(r.now), p.sub)
        rv.text(R.id.day, r.now.get(Calendar.DAY_OF_MONTH).toString(), p.ink)
        rv.text(R.id.lunar, "${Bits.lunarShort(Bits.lunar(r))} ÂL", p.sub)
        Bits.weather(rv, r, p.ink, p.sub)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "alarm"))
        return rv
    }

    fun analog(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(if (r.s.showSeconds) R.layout.w_analog else R.layout.w_analog_nosec)
        rv.bg(p)
        rv.setColorStateList(R.id.clock, "setDialTintList", ColorStateList.valueOf(p.ink))
        rv.setColorStateList(R.id.clock, "setHourHandTintList", ColorStateList.valueOf(p.ink))
        rv.setColorStateList(R.id.clock, "setMinuteHandTintList", ColorStateList.valueOf(p.ink))
        if (r.s.showSeconds) rv.setColorStateList(R.id.clock, "setSecondHandTintList", ColorStateList.valueOf(0xFFFF6900.toInt()))
        rv.text(R.id.brand, "HYPER", p.sub)
        rv.text(R.id.date, "${Fmt.wdShort(r.now)} ${r.now.get(Calendar.DAY_OF_MONTH)}", p.accent)
        rv.text(R.id.lunar, "${Bits.lunarShort(Bits.lunar(r))} ÂL", p.sub)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "alarm"))
        return rv
    }

    fun world(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_world)
        rv.bg(p)
        rv.tint(p.sub, R.id.wc_icon)
        rv.text(R.id.wc_title, "Giờ thế giới", p.ink)
        rv.text(R.id.wc_local, "${Fmt.weekday(r.now)}, ${Fmt.dm(r.now)}", p.sub)
        val zones = WorldClock.selected(r.ctx)
        val tiles = intArrayOf(R.id.z0, R.id.z1, R.id.z2, R.id.z3)
        val bgs = intArrayOf(R.id.zt0, R.id.zt1, R.id.zt2, R.id.zt3)
        val icons = intArrayOf(R.id.zi0, R.id.zi1, R.id.zi2, R.id.zi3)
        val cities = intArrayOf(R.id.zc0, R.id.zc1, R.id.zc2, R.id.zc3)
        val clocks = intArrayOf(R.id.zk0, R.id.zk1, R.id.zk2, R.id.zk3)
        val offs = intArrayOf(R.id.zo0, R.id.zo1, R.id.zo2, R.id.zo3)
        val dws = intArrayOf(R.id.zd0, R.id.zd1, R.id.zd2, R.id.zd3)
        val local = TimeZone.getDefault()
        val nowMs = System.currentTimeMillis()
        val cols = if (r.wDp < 250) 2 else 4
        for (i in 0 until 4) {
            val z = zones.getOrNull(i)
            rv.show(tiles[i], z != null && i < cols)
            if (z == null) continue
            val tz = TimeZone.getTimeZone(z.id)
            rv.tint(p.tile, bgs[i])
            rv.text(cities[i], z.city, p.ink)
            rv.setString(clocks[i], "setTimeZone", z.id)
            rv.color(p.ink, clocks[i])
            rv.clockFormat(clocks[i], r)
            val c = Calendar.getInstance(tz)
            val h = c.get(Calendar.HOUR_OF_DAY)
            rv.setImageViewResource(icons[i], if (h in 6..17) R.drawable.wx_clear_day else R.drawable.wx_clear_night)
            val diffMin = (tz.getOffset(nowMs) - local.getOffset(nowMs)) / 60000
            val lc = Calendar.getInstance(local)
            val dayDiff = (c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)) - (lc.get(Calendar.YEAR) * 400 + lc.get(Calendar.DAY_OF_YEAR))
            val dayWord = when {
                dayDiff > 0 -> "Ngày mai"
                dayDiff < 0 -> "Hôm qua"
                else -> "Hôm nay"
            }
            val hrs = abs(diffMin) / 60
            val mins = abs(diffMin) % 60
            val off = when {
                diffMin == 0 -> "cùng giờ"
                mins == 0 -> "${if (diffMin > 0) "+" else "−"}$hrs giờ"
                else -> "${if (diffMin > 0) "+" else "−"}$hrs:${"%02d".format(mins)}"
            }
            rv.text(offs[i], off, p.sub)
            rv.text(dws[i], dayWord, if (dayDiff != 0) p.ink else p.sub)
        }
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "worldclock"))
        return rv
    }

    fun bloc(r: Rc): RemoteViews {
        val night = Palette.isNight(r.ctx)
        val darkPaper = r.s.theme == ThemeMode.DARK || ((r.s.theme == ThemeMode.AUTO || r.s.theme == ThemeMode.MONET) && night) ||
            (r.s.theme == ThemeMode.GLASS && !Palette.wallpaperLight(r.ctx) && night)
        val acc = Palette.accent(r.ctx, r.s)
        val base = if (darkPaper) Palette.dark(acc) else Palette.light(acc).copy(bg = 0xFFFFFCF6.toInt())
        val p = base.copy(bg = (base.bg and 0x00FFFFFF) or ((r.s.opacity * 255 / 100).coerceAtLeast(200) shl 24))
        val rv = r.rv(R.layout.w_bloc)
        val c = r.now
        val l = Bits.lunar(r)
        val holidays = Holidays.on(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)
        val sunday = c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        val red = p.red
        val dayColor = if (sunday || holidays.isNotEmpty() || Holidays.isMajor(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)) red else p.ink
        rv.bg(p)
        rv.tint(if (sunday || holidays.isNotEmpty()) red else p.accent, R.id.band)
        rv.text(R.id.month, "THÁNG ${c.get(Calendar.MONTH) + 1} · ${c.get(Calendar.YEAR)}", 0xFFFFFFFF.toInt())
        rv.text(R.id.day, c.get(Calendar.DAY_OF_MONTH).toString(), dayColor)
        rv.size(R.id.day, when { r.hDp >= 320 -> 88f; r.hDp >= 280 -> 72f; r.hDp >= 230 -> 60f; else -> 48f })
        rv.text(R.id.weekday, Fmt.weekday(c), dayColor)
        val di = Lunar.dayInfo(l)
        if (holidays.isNotEmpty()) rv.text(R.id.holiday, holidays.joinToString(" · "), red)
        else rv.text(R.id.holiday, "Ngày ${if (di.hoangDao) "hoàng đạo" else "hắc đạo"} · ${di.than}", if (di.hoangDao) GOOD else p.sub)
        rv.show(R.id.holiday, true)
        rv.tint(p.faint, R.id.divider)
        rv.text(R.id.l_label, "ÂM LỊCH", p.sub)
        rv.text(R.id.l_day, l.day.toString(), red)
        rv.text(R.id.l_month, "Tháng ${l.month}${if (l.leap) "N" else ""} (${if (Lunar.monthLength(l) == 30) "Đ" else "T"})", p.sub)
        rv.text(R.id.cc_day, "Ngày ${Lunar.dayCanChi(l.jd)}", p.ink)
        rv.text(R.id.cc_month, "Tháng ${Lunar.monthCanChi(l.month, l.year)}", p.ink)
        rv.text(R.id.cc_year, "Năm ${Lunar.yearCanChi(l.year)}", p.ink)
        rv.text(R.id.quote, "“${Proverbs.forDay(Holidays.todayEpoch(c))}”", p.sub)
        rv.show(R.id.quote, r.hDp >= 230)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    /** 2×2 day card: big solar date with the lunar date underneath. */
    fun day(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_day)
        rv.bg(p)
        val c = r.now
        val l = Bits.lunar(r)
        val holidays = Holidays.on(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)
        val special = c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY || holidays.isNotEmpty() ||
            Holidays.isMajor(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)
        rv.text(R.id.dy_wd, Fmt.weekday(c).uppercase(), if (special) p.red else p.accent)
        rv.text(R.id.dy_day, c.get(Calendar.DAY_OF_MONTH).toString(), if (special) p.red else p.ink)
        rv.size(R.id.dy_day, when { r.hDp >= 200 -> 68f; r.hDp >= 172 -> 56f; r.hDp >= 150 -> 48f; else -> 38f })
        rv.text(R.id.dy_month, "Tháng ${c.get(Calendar.MONTH) + 1}, ${c.get(Calendar.YEAR)}", p.sub)
        rv.tint(p.faint, R.id.dy_div)
        rv.text(R.id.dy_lunar, "${Lunar.dayWord(l.day)} tháng ${Lunar.monthName(l.month)}${if (l.leap) " nhuận" else ""}", p.ink)
        val di = Lunar.dayInfo(l)
        if (holidays.isNotEmpty()) rv.text(R.id.dy_sub, holidays.first(), p.red)
        else rv.text(R.id.dy_sub, "${Lunar.dayCanChi(l.jd)} · ${if (di.hoangDao) "Hoàng đạo" else "Hắc đạo"}", if (di.hoangDao) GOOD else p.sub)
        rv.show(R.id.dy_div, r.hDp >= 160)
        rv.show(R.id.dy_sub, r.hDp >= 140)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }

    /** 2×2 lunar day: moon phase, big lunar day, can chi year, solar date. */
    fun lunarMini(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_lunar_mini)
        rv.bg(p)
        val c = r.now
        val l = Bits.lunar(r)
        val moonLight = if (p.dark) 0xFFFFE6A3.toInt() else 0xFFF5B83D.toInt()
        rv.img(R.id.lm_moon, com.hyperwidget.core.Gfx.moon(r.ctx, 18f, l.day, moonLight, if (p.dark) 0x33FFFFFF else 0x22000000))
        val longName = "THÁNG ${Lunar.monthName(l.month).uppercase()}${if (l.leap) " NHUẬN" else ""}"
        rv.text(R.id.lm_month, if (r.wDp >= 160 || longName.length <= 11) longName else "THÁNG ${l.month}${if (l.leap) " NHUẬN" else ""} ÂL", p.accent)
        rv.text(R.id.lm_day, l.day.toString(), p.accent)
        rv.size(R.id.lm_day, when { r.hDp >= 200 -> 68f; r.hDp >= 172 -> 56f; r.hDp >= 150 -> 46f; else -> 38f })
        rv.text(R.id.lm_year, "Năm ${Lunar.yearCanChi(l.year)}", p.ink)
        rv.tint(p.faint, R.id.lm_div)
        rv.text(R.id.lm_solar, "${Fmt.weekday(c)}, ${Fmt.dm(c)}/${c.get(Calendar.YEAR)}", p.sub)
        val holidays = Holidays.on(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)
        val di = Lunar.dayInfo(l)
        if (holidays.isNotEmpty()) rv.text(R.id.lm_sub, holidays.first(), p.red)
        else rv.text(R.id.lm_sub, "${Lunar.dayCanChi(l.jd)} · ${if (di.hoangDao) "Hoàng đạo" else "Hắc đạo"}", if (di.hoangDao) GOOD else p.sub)
        rv.show(R.id.lm_div, r.hDp >= 160)
        rv.show(R.id.lm_sub, r.hDp >= 140)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "calendar"))
        return rv
    }
}
