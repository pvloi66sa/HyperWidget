package com.hyperwidget.widget

import android.media.AudioManager
import android.os.SystemClock
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Gfx
import com.hyperwidget.core.Pi
import com.hyperwidget.core.Shortcuts
import com.hyperwidget.data.Device
import java.util.Locale

object SystemW {
    private val DEMO_BAT = com.hyperwidget.data.BatteryInfo(82, true, false, "Sạc nhanh", 31.0, "Tốt", 4.21, 38 * 60_000L)

    /** Real readings, or pleasant demo values when previewing on a host without them (tests, emulators). */
    private fun bat(r: Rc) = Device.battery(r.ctx).let { if (r.preview && it.level == 0) DEMO_BAT else it }
    private fun batteryColor(level: Int, charging: Boolean) = when {
        charging -> 0xFF22C55E.toInt()
        level <= 15 -> 0xFFF0443A.toInt()
        level <= 30 -> 0xFFF5A300.toInt()
        else -> 0xFF22C55E.toInt()
    }

    fun battery(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_battery)
        rv.bg(p)
        val b = bat(r)
        val col = batteryColor(b.level, b.charging)
        rv.tint(col, R.id.b_icon)
        rv.text(R.id.b_title, "Pin", p.sub)
        rv.text(R.id.b_temp, String.format(Locale("vi"), "%.0f°C", b.tempC), if (b.tempC >= 42) p.red else p.sub)
        val ringDp = (minOf(r.wDp, r.hDp) - 80).coerceIn(56, 120).toFloat()
        rv.img(R.id.ring, Gfx.ring(r.ctx, ringDp, 8f, b.level / 100f, col, p.faint, if (b.charging) 0xFF86EFAC.toInt() else null))
        rv.text(R.id.level, "${b.level}%", p.ink)
        rv.show(R.id.bolt, b.charging)
        rv.tint(col, R.id.bolt)
        val state = when {
            b.full -> "Đã sạc đầy"
            b.charging -> "Đang sạc" + (b.plug?.let { " · $it" } ?: "")
            b.level <= 15 -> "Pin yếu"
            else -> "Đang dùng pin"
        }
        rv.text(R.id.b_state, state, p.ink)
        val sub = when {
            b.charging && b.chargeLeftMs > 0 -> "Đầy lúc " + Fmt.time(r.ctx, r.s, System.currentTimeMillis() + b.chargeLeftMs)
            else -> "Tình trạng ${b.health.lowercase()} · ${String.format(Locale("vi"), "%.2f", b.voltage)} V"
        }
        rv.text(R.id.b_sub, sub, p.sub)
        rv.show(R.id.b_sub, r.hDp >= 140)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "battery"))
        return rv
    }

    fun system(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_system)
        rv.bg(p)
        rv.text(R.id.s_title, "Hệ thống", p.ink)
        val up = if (r.preview && SystemClock.elapsedRealtime() < 3_600_000) 274_000_000L else SystemClock.elapsedRealtime()
        val days = up / 86_400_000
        val hrs = (up / 3_600_000) % 24
        rv.text(R.id.s_sub, "Đã bật " + (if (days > 0) "$days ngày $hrs giờ" else "$hrs giờ ${(up / 60000) % 60} phút"), p.sub)
        rv.tint(p.accent, R.id.clean_bg)
        rv.tint(p.onAccent, R.id.clean_icon)
        rv.text(R.id.clean_text, "Dọn dẹp", p.onAccent)

        val demo = r.preview && Device.battery(r.ctx).level == 0
        val b = bat(r)
        val ram = if (demo) com.hyperwidget.data.Mem(5_100_000_000, 8_000_000_000) else Device.ram(r.ctx)
        val st = if (demo) com.hyperwidget.data.Mem(98_000_000_000, 256_000_000_000) else Device.storage()
        val gb = 1_000_000_000.0
        val vi = Locale("vi")
        val items = listOf(
            Triple(b.level / 100f, batteryColor(b.level, b.charging), Triple("${b.level}%", "Pin", if (b.charging) "Đang sạc" else String.format(vi, "%.0f°C", b.tempC))),
            Triple(ram.fraction, p.accent, Triple("${(ram.fraction * 100).toInt()}%", "RAM", String.format(vi, "%.1f/%d GB", ram.used / gb, Device.ramMarketing(ram.total)))),
            Triple(st.fraction, if (st.fraction > 0.9f) p.red else 0xFFFF8C2B.toInt(), Triple("${(st.fraction * 100).toInt()}%", "Bộ nhớ", String.format(vi, "%.0f/%.0f GB", st.used / gb, st.total / gb))),
        )
        val rings = intArrayOf(R.id.sr0, R.id.sr1, R.id.sr2)
        val vals = intArrayOf(R.id.sv0, R.id.sv1, R.id.sv2)
        val labs = intArrayOf(R.id.sl0, R.id.sl1, R.id.sl2)
        val dets = intArrayOf(R.id.sd0, R.id.sd1, R.id.sd2)
        items.forEachIndexed { i, (f, c, t) ->
            rv.img(rings[i], Gfx.ring(r.ctx, 62f, 6f, f, c, p.faint))
            rv.text(vals[i], t.first, p.ink)
            rv.text(labs[i], t.second, p.ink)
            rv.text(dets[i], t.third, p.sub)
        }
        rv.show(R.id.sd0, r.hDp >= 140); rv.show(R.id.sd1, r.hDp >= 140); rv.show(R.id.sd2, r.hDp >= 140)
        rv.setOnClickPendingIntent(R.id.clean, Pi.launch(r.ctx, "cleaner"))
        rv.setOnClickPendingIntent(R.id.sc0, Pi.launch(r.ctx, "battery"))
        rv.setOnClickPendingIntent(R.id.sc1, Pi.launch(r.ctx, "security"))
        rv.setOnClickPendingIntent(R.id.sc2, Pi.launch(r.ctx, "files"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.action(r.ctx, "refresh_sys"))
        return rv
    }

    private val TC = intArrayOf(R.id.tc0, R.id.tc1, R.id.tc2, R.id.tc3, R.id.tc4, R.id.tc5, R.id.tc6, R.id.tc7)
    private val TB = intArrayOf(R.id.tb0, R.id.tb1, R.id.tb2, R.id.tb3, R.id.tb4, R.id.tb5, R.id.tb6, R.id.tb7)
    private val TI = intArrayOf(R.id.ti0, R.id.ti1, R.id.ti2, R.id.ti3, R.id.ti4, R.id.ti5, R.id.ti6, R.id.ti7)
    private val TL = intArrayOf(R.id.tl0, R.id.tl1, R.id.tl2, R.id.tl3, R.id.tl4, R.id.tl5, R.id.tl6, R.id.tl7)

    fun toggles(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_toggles)
        rv.bg(p)
        val ctx = r.ctx
        val ring = Device.ringer(ctx)
        val canWrite = android.provider.Settings.System.canWrite(ctx)
        data class T(val label: String, val icon: Int, val on: Boolean, val pi: android.app.PendingIntent)
        val list = listOf(
            T("Đèn pin", R.drawable.ic_flashlight, Device.torch(ctx), Pi.action(ctx, "torch")),
            T("Wi‑Fi", R.drawable.ic_wifi, Device.wifi(ctx), Pi.launch(ctx, "wifi")),
            T("Dữ liệu", R.drawable.ic_data, Device.mobileData(ctx), Pi.launch(ctx, "internet")),
            T("Bluetooth", R.drawable.ic_bluetooth, Device.bluetooth(ctx), Pi.launch(ctx, "bluetooth")),
            when (ring) {
                AudioManager.RINGER_MODE_SILENT -> T("Im lặng", R.drawable.ic_mute, true, Pi.action(ctx, "ringer"))
                AudioManager.RINGER_MODE_VIBRATE -> T("Rung", R.drawable.ic_vibrate, true, Pi.action(ctx, "ringer"))
                else -> T("Chuông", R.drawable.ic_bell, false, Pi.action(ctx, "ringer"))
            },
            T("Không làm phiền", R.drawable.ic_moon, Device.dnd(ctx), if (Device.dndAccess(ctx)) Pi.action(ctx, "dnd") else Pi.launch(ctx, "dnd_settings")),
            T("Tự xoay", R.drawable.ic_rotate, Device.rotation(ctx), if (canWrite) Pi.action(ctx, "rotate") else Pi.launch(ctx, "write_settings")),
            T("Sáng tự động", R.drawable.ic_brightness, Device.autoBrightness(ctx), if (canWrite) Pi.action(ctx, "bright") else Pi.launch(ctx, "write_settings")),
        )
        val showLabels = r.hDp >= 130
        list.forEachIndexed { i, t ->
            rv.tint(if (t.on) p.accent else p.tile, TB[i])
            rv.setImageViewResource(TI[i], t.icon)
            rv.tint(if (t.on) p.onAccent else p.ink, TI[i])
            rv.text(TL[i], t.label, p.ink)
            rv.show(TL[i], showLabels)
            rv.setOnClickPendingIntent(TC[i], t.pi)
        }
        return rv
    }

    private val KC = intArrayOf(R.id.kc0, R.id.kc1, R.id.kc2, R.id.kc3, R.id.kc4, R.id.kc5, R.id.kc6, R.id.kc7)
    private val KI = intArrayOf(R.id.ki0, R.id.ki1, R.id.ki2, R.id.ki3, R.id.ki4, R.id.ki5, R.id.ki6, R.id.ki7)
    private val KL = intArrayOf(R.id.kl0, R.id.kl1, R.id.kl2, R.id.kl3, R.id.kl4, R.id.kl5, R.id.kl6, R.id.kl7)

    private fun shortcutGrid(r: Rc, layout: Int, count: Int, tileDp: Float): RemoteViews {
        val p = r.pal
        val rv = r.rv(layout)
        rv.bg(p)
        val list = Shortcuts.selected(r.ctx)
        val showLabels = if (count == 4) r.hDp >= 72 else r.hDp >= 130
        for (i in 0 until count) {
            val s = list.getOrNull(i)
            rv.show(KC[i], s != null)
            if (s == null) continue
            val app = s.appIcon?.let { pkg -> try { r.ctx.packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null } }
            rv.img(KI[i], Gfx.iconTile(r.ctx, tileDp, s.c1, s.c2, s.icon, app))
            rv.text(KL[i], s.label, p.ink)
            rv.show(KL[i], showLabels)
            rv.setOnClickPendingIntent(KC[i], if (s.key == "torch") Pi.action(r.ctx, "torch") else Pi.launch(r.ctx, s.key))
        }
        return rv
    }

    fun shortcuts(r: Rc) = shortcutGrid(r, R.layout.w_shortcuts, 8, 50f)
    fun shortcutsMini(r: Rc) = shortcutGrid(r, R.layout.w_shortcuts_mini, 4, 44f)

    fun usage(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_usage)
        rv.bg(p)
        val u = if (r.preview && !Device.usageAccess(r.ctx)) null else Device.usage(r.ctx)?.takeIf { !r.preview || it.totalMs > 0 }
        val granted = u != null
        rv.show(R.id.u_main, granted || r.preview)
        rv.show(R.id.u_perm, !granted && !r.preview)
        if (!granted && !r.preview) {
            rv.tint(p.accent, R.id.u_perm_icon)
            rv.text(R.id.u_perm_title, "Thời gian sử dụng", p.ink)
            rv.text(R.id.u_perm_text, "Chạm để cấp quyền Truy cập dữ liệu sử dụng", p.sub)
            rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "usage_access"))
            return rv
        }
        val palette = intArrayOf(p.accent, 0xFFFF8C2B.toInt(), 0xFF22C55E.toInt())
        val total = u?.totalMs ?: (3 * 3600_000L + 25 * 60_000L)
        val apps = u?.apps ?: listOf(
            com.hyperwidget.data.AppUse("", "YouTube", 72 * 60_000L, null),
            com.hyperwidget.data.AppUse("", "Zalo", 48 * 60_000L, null),
            com.hyperwidget.data.AppUse("", "Facebook", 31 * 60_000L, null),
        )
        rv.text(R.id.u_title, "Thời gian sử dụng hôm nay", p.sub)
        rv.text(R.id.u_total, Fmt.duration(total), p.ink)
        val parts = apps.mapIndexed { i, a -> (a.ms.toFloat() / total.coerceAtLeast(1)) to palette[i] } +
            listOf((1f - apps.sumOf { it.ms }.toFloat() / total.coerceAtLeast(1)).coerceAtLeast(0f) to p.sub)
        rv.img(R.id.u_bar, Gfx.segments(r.ctx, (r.wDp * 0.55f).coerceAtLeast(120f), 6f, parts, p.faint))
        val rows = intArrayOf(R.id.ua0, R.id.ua1, R.id.ua2)
        val icons = intArrayOf(R.id.ui0, R.id.ui1, R.id.ui2)
        val names = intArrayOf(R.id.un0, R.id.un1, R.id.un2)
        val times = intArrayOf(R.id.ut0, R.id.ut1, R.id.ut2)
        for (i in 0 until 3) {
            val a = apps.getOrNull(i)
            rv.show(rows[i], a != null && (i < 2 || r.hDp >= 150))
            if (a == null) continue
            if (a.icon != null) {
                rv.img(icons[i], a.icon)
                rv.setInt(icons[i], "setColorFilter", 0)
            } else {
                rv.img(icons[i], Gfx.dot(r.ctx, 18f, palette[i]))
                rv.setInt(icons[i], "setColorFilter", 0)
            }
            rv.text(names[i], a.label, p.ink)
            rv.text(times[i], Fmt.durationShort(a.ms), p.sub)
        }
        rv.tint(p.tile, R.id.u_tile)
        rv.text(R.id.u_l1, "Di động", p.sub)
        rv.text(R.id.u_v1, u?.mobile?.let { Fmt.bytes(it) } ?: if (r.preview) "1,2 GB" else "—", p.ink)
        rv.text(R.id.u_l2, "Wi‑Fi", p.sub)
        rv.text(R.id.u_v2, u?.wifi?.let { Fmt.bytes(it) } ?: if (r.preview) "3,4 GB" else "—", p.ink)
        rv.text(R.id.u_l3, "Mở khóa", p.sub)
        rv.text(R.id.u_v3, "${u?.opens ?: 45} lần", p.ink)
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "usage"))
        return rv
    }
}
