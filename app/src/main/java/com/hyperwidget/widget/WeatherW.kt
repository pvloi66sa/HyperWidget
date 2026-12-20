package com.hyperwidget.widget

import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Gfx
import com.hyperwidget.core.Pal
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Pi
import com.hyperwidget.core.Phase
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Scene
import com.hyperwidget.core.Sky
import com.hyperwidget.data.Wx
import com.hyperwidget.data.WxCode
import java.util.Calendar
import kotlin.math.roundToInt

object WeatherW {
    private val HC = intArrayOf(R.id.hc0, R.id.hc1, R.id.hc2, R.id.hc3, R.id.hc4, R.id.hc5)
    private val HT = intArrayOf(R.id.ht0, R.id.ht1, R.id.ht2, R.id.ht3, R.id.ht4, R.id.ht5)
    private val HI = intArrayOf(R.id.hi0, R.id.hi1, R.id.hi2, R.id.hi3, R.id.hi4, R.id.hi5)
    private val HV = intArrayOf(R.id.hv0, R.id.hv1, R.id.hv2, R.id.hv3, R.id.hv4, R.id.hv5)
    private val DR = intArrayOf(R.id.dr0, R.id.dr1, R.id.dr2, R.id.dr3, R.id.dr4, R.id.dr5)
    private val DN = intArrayOf(R.id.dn0, R.id.dn1, R.id.dn2, R.id.dn3, R.id.dn4, R.id.dn5)
    private val DI = intArrayOf(R.id.di0, R.id.di1, R.id.di2, R.id.di3, R.id.di4, R.id.di5)
    private val DP = intArrayOf(R.id.dp0, R.id.dp1, R.id.dp2, R.id.dp3, R.id.dp4, R.id.dp5)
    private val DL = intArrayOf(R.id.dl0, R.id.dl1, R.id.dl2, R.id.dl3, R.id.dl4, R.id.dl5)
    private val DB = intArrayOf(R.id.db0, R.id.db1, R.id.db2, R.id.db3, R.id.db4, R.id.db5)
    private val DH = intArrayOf(R.id.dh0, R.id.dh1, R.id.dh2, R.id.dh3, R.id.dh4, R.id.dh5)

    /** Applies the painted sky (or theme background) plus animated effects; returns the palette to draw with. */
    private fun backdrop(rv: RemoteViews, r: Rc, w: Wx?): Pal {
        rv.show(R.id.fx_fast, false)
        rv.show(R.id.fx_soft, false)
        if (r.s.skyBackground) {
            val code = w?.code ?: 1
            val phase = Scene.phase(w?.isDay ?: true, w?.today?.sunrise ?: 0, w?.today?.sunset ?: 0)
            rv.setImageViewBitmap(R.id.bg, Scene.render(r.wDp, r.hDp, code, phase))
            rv.setInt(R.id.bg, "setColorFilter", 0)
            rv.setInt(R.id.bg, "setImageAlpha", 255)
            rv.show(R.id.stroke, false)
            if (r.s.weatherFx) effects(rv, r, Scene.sky(code), phase)
            return r.pal.onImage()
        }
        rv.bg(r.pal)
        return r.pal
    }

    private val RAIN = intArrayOf(R.drawable.fx_rain_0, R.drawable.fx_rain_1, R.drawable.fx_rain_2, R.drawable.fx_rain_3)
    private val DRIZZLE = intArrayOf(R.drawable.fx_drizzle_0, R.drawable.fx_drizzle_1, R.drawable.fx_drizzle_2, R.drawable.fx_drizzle_3)
    private val HEAVY = intArrayOf(R.drawable.fx_heavy_0, R.drawable.fx_heavy_1, R.drawable.fx_heavy_2, R.drawable.fx_heavy_3)
    private val SNOW = intArrayOf(R.drawable.fx_snow_0, R.drawable.fx_snow_1, R.drawable.fx_snow_2, R.drawable.fx_snow_3)
    private val STARS = intArrayOf(R.drawable.fx_stars_0, R.drawable.fx_stars_1, R.drawable.fx_stars_2)
    private val SUN = intArrayOf(R.drawable.fx_sun_0, R.drawable.fx_sun_1)
    private val CLOUD = intArrayOf(R.drawable.fx_cloud_0, R.drawable.fx_cloud_1, R.drawable.fx_cloud_2, R.drawable.fx_cloud_1)
    private val FOG = intArrayOf(R.drawable.fx_fog_0, R.drawable.fx_fog_1)
    private val STORM = HEAVY + intArrayOf(R.drawable.fx_heavy_0, R.drawable.fx_flash) + HEAVY + HEAVY

    /**
     * Animated overlay: frames in a ViewFlipper the launcher flips while the widget is on screen.
     * Falling things flip fast without fades; glows, stars, clouds and fog cross-fade slowly.
     */
    private fun effects(rv: RemoteViews, r: Rc, sky: Sky, phase: Phase) {
        val night = phase == Phase.NIGHT
        val (fast, frames, ms) = when (sky) {
            Sky.DRIZZLE -> Triple(true, DRIZZLE, 240)
            Sky.RAIN -> Triple(true, RAIN, 190)
            Sky.HEAVY -> Triple(true, HEAVY, 160)
            Sky.STORM -> Triple(true, STORM, 170)
            Sky.SNOW -> Triple(true, SNOW, 420)
            Sky.CLEAR -> if (night) Triple(false, STARS, 1400) else Triple(false, SUN, 1900)
            Sky.PARTLY -> if (night) Triple(false, STARS, 1400) else Triple(false, CLOUD, 2300)
            Sky.CLOUDY -> Triple(false, CLOUD, 2300)
            Sky.FOG -> Triple(false, FOG, 2200)
        }
        val id = if (fast) R.id.fx_fast else R.id.fx_soft
        rv.removeAllViews(id)
        for (f in frames) rv.addView(id, RemoteViews(r.ctx.packageName, R.layout.w_fx_frame).apply { setImageViewResource(R.id.fx_img, f) })
        rv.setInt(id, "setFlipInterval", ms)
        rv.show(id, true)
    }

    private fun header(rv: RemoteViews, r: Rc, w: Wx?, p: Pal) {
        val gps = Prefs.sp(r.ctx).getBoolean("gps", false)
        val age = w?.ageMin() ?: 0
        val place = w?.place?.substringBefore(",") ?: "Thời tiết"
        // an old download is labelled, so it is never mistaken for a fresh forecast
        rv.text(R.id.place, if (age >= 120) "$place · ${Fmt.ago(age)}" else place, p.ink)
        rv.tint(p.ink, R.id.nav)
        rv.show(R.id.nav, gps)
        if (w == null) {
            rv.text(R.id.temp, "--°", p.ink)
            rv.setImageViewResource(R.id.wx_icon, R.drawable.wx_partly_day)
            rv.text(R.id.cond, "Chạm để cập nhật", p.ink)
            rv.text(R.id.hilo, "Cần kết nối mạng", p.sub)
            return
        }
        rv.text(R.id.temp, Fmt.temp(r.s, w.temp), p.ink)
        rv.setImageViewResource(R.id.wx_icon, WxCode.icon(w.code, w.isDay))
        rv.text(R.id.cond, WxCode.text(w.code), p.ink)
        w.today?.let { rv.text(R.id.hilo, "C:${Fmt.temp(r.s, it.max)}  T:${Fmt.temp(r.s, it.min)}", p.sub) }
    }

    private fun hours(rv: RemoteViews, r: Rc, w: Wx?, p: Pal, step: Int) {
        val list = w?.upcoming() ?: emptyList()
        for (i in 0 until 6) {
            val h = list.getOrNull(i * step)
            rv.show(HC[i], h != null)
            if (h == null) continue
            rv.text(HT[i], if (i == 0) "Bây giờ" else Fmt.hourLabel(r.ctx, r.s, h.time * 1000), p.sub)
            rv.setImageViewResource(HI[i], WxCode.icon(h.code, h.day))
            rv.text(HV[i], Fmt.temp(r.s, h.temp), p.ink)
        }
    }

    private fun clicks(rv: RemoteViews, r: Rc) {
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "weather"))
        rv.setOnClickPendingIntent(R.id.temp, Pi.action(r.ctx, "wx_refresh"))
    }

    /** "Có thể mưa lúc 15h (70%)" when rain is coming soon, else sunrise/sunset/UV. */
    private fun extraLine(r: Rc, w: Wx): String? {
        val rainCodes = setOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99)
        val now = System.currentTimeMillis()
        if (w.code !in rainCodes) {
            w.upcoming(now).take(7).drop(1).firstOrNull { it.pop >= 60 && it.code in rainCodes }?.let { h ->
                return "☔ Có thể mưa lúc ${Fmt.hourLabel(r.ctx, r.s, h.time * 1000)} (${h.pop}%)" +
                    (w.today?.let { " · UV ${it.uv.roundToInt()}" } ?: "")
            }
        }
        val d = w.today ?: return null
        if (d.sunrise <= 0 || d.sunset <= 0) return "UV ${d.uv.roundToInt()} (${WxCode.uvText(d.uv)})"
        return "Mọc ${Fmt.time(r.ctx, r.s, d.sunrise * 1000)} · Lặn ${Fmt.time(r.ctx, r.s, d.sunset * 1000)} · UV ${d.uv.roundToInt()} (${WxCode.uvText(d.uv).lowercase()})"
    }

    fun weather(r: Rc): RemoteViews {
        val rv = r.rv(R.layout.w_weather)
        val w = Bits.wx(r)
        val p = backdrop(rv, r, w)
        header(rv, r, w, p)
        hours(rv, r, w, p, 1)
        rv.show(R.id.hours, r.hDp >= 140 && w != null)
        clicks(rv, r)
        return rv
    }

    fun small(r: Rc): RemoteViews {
        val rv = r.rv(R.layout.w_weather_small)
        val w = Bits.wx(r)
        val p = backdrop(rv, r, w)
        header(rv, r, w, p)
        clicks(rv, r)
        return rv
    }

    fun forecast(r: Rc): RemoteViews {
        val rv = r.rv(R.layout.w_forecast)
        val w = Bits.wx(r)
        val p = backdrop(rv, r, w)
        header(rv, r, w, p)
        rv.tint(p.faint, R.id.div1, R.id.div2)
        if (w != null) {
            rv.text(R.id.details, "Cảm giác ${Fmt.temp(r.s, w.feels)} · Ẩm ${w.humidity}% · Gió ${w.wind.roundToInt()} km/h", p.sub)
        } else {
            rv.text(R.id.details, "", p.sub)
        }
        val extra = w?.let { extraLine(r, it) }
        rv.text(R.id.details2, extra ?: "", p.sub)
        val showExtra = extra != null && r.hDp >= 300
        rv.show(R.id.details2, showExtra)
        hours(rv, r, w, p, 2)
        val showHours = r.hDp >= 280 && w != null
        rv.show(R.id.hours_box, showHours)
        rv.show(R.id.div2, showHours)
        val days = w?.days ?: emptyList()
        val maxRows = when {
            r.hDp >= 330 -> 6
            r.hDp >= 280 -> 5
            r.hDp >= 230 -> 4
            else -> 3
        }.let { if (!showHours) it + 1 else it }.let { if (showExtra && r.hDp < 360) it - 1 else it }.coerceIn(2, 6)
        val wMin = days.minOfOrNull { it.min } ?: 0.0
        val wMax = days.maxOfOrNull { it.max } ?: 1.0
        val barW = (r.wDp - 32 - 58 - 20 - 36 - 34 - 30 - 16).coerceAtLeast(40).toFloat()
        for (i in 0 until 6) {
            val d = days.getOrNull(i)
            rv.show(DR[i], d != null && i < maxRows)
            if (d == null) continue
            val c = Calendar.getInstance().apply { timeInMillis = d.time * 1000 }
            rv.text(DN[i], if (Fmt.isToday(d.time * 1000)) "Hôm nay" else Fmt.weekday(c).replace("Thứ ", "Th "), p.ink)
            rv.setImageViewResource(DI[i], WxCode.icon(d.code, true))
            rv.text(DP[i], if (d.pop >= 20) "${d.pop}%" else "", 0xFF9FD3FF.toInt())
            rv.text(DL[i], Fmt.temp(r.s, d.min), p.sub)
            rv.text(DH[i], Fmt.temp(r.s, d.max), p.ink)
            rv.img(DB[i], Gfx.range(r.ctx, barW, 5f, wMin, wMax, d.min, d.max, p.faint, if (Fmt.isToday(d.time * 1000)) w?.temp else null, p.ink))
        }
        clicks(rv, r)
        return rv
    }

    fun air(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_air)
        rv.bg(p)
        val w = Bits.wx(r)
        rv.tint(p.sub, R.id.aq_icon)
        rv.text(R.id.aq_title, "Không khí · ${w?.place?.substringBefore(",") ?: "--"}", p.sub)
        val aqi = w?.aqi
        rv.img(R.id.gauge, Gfx.gauge(r.ctx, 112f, 9f, aqi ?: 0, 300, if (aqi != null) Palette.aqi(aqi) else p.sub, p.faint))
        if (aqi == null) {
            rv.text(R.id.aqi, "--", p.ink)
            rv.text(R.id.aq_level, "Chưa có dữ liệu", p.ink)
            rv.text(R.id.aq_pm, "Chạm để cập nhật", p.sub)
        } else {
            rv.text(R.id.aqi, aqi.toString(), p.ink)
            rv.text(R.id.aq_level, WxCode.aqiText(aqi), Palette.aqi(aqi).let { if (aqi in 51..100 && !p.dark) 0xFFB38600.toInt() else it })
            rv.text(R.id.aq_pm, w.pm25?.let { "PM2.5 · ${it.roundToInt()} µg/m³" } ?: WxCode.aqiAdvice(aqi), p.sub)
        }
        rv.text(R.id.aq_unit, "US AQI", p.sub)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "weather"))
        return rv
    }
}
