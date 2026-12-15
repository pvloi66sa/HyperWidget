package com.hyperwidget.widget

import android.content.Context
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Pi
import com.hyperwidget.core.Prefs

/**
 * In-app widget stack ("Ngăn xếp"): one home-screen slot that shows several
 * same-size widgets as cards. HyperOS's own stacking only accepts Xiaomi-listed
 * widgets, so this works on any launcher. Cards stay fully interactive because
 * each one is the real widget RemoteViews nested in the host.
 */
object Stacks {
    const val MAX = 6
    private val DOTS = intArrayOf(R.id.sd0, R.id.sd1, R.id.sd2, R.id.sd3, R.id.sd4, R.id.sd5)
    private val DEFAULT_SMALL = listOf(Kind.LUNAR_MINI, Kind.WEATHER_SMALL, Kind.BATTERY, Kind.TODO)
    private val DEFAULT_WIDE = listOf(Kind.CLOCK_WEATHER, Kind.WEATHER, Kind.LUNAR, Kind.EVENTS)

    fun isStack(k: Kind) = k == Kind.STACK_SMALL || k == Kind.STACK_WIDE

    /** Widgets that can go in a stack of the given size. */
    fun eligible(small: Boolean): List<Kind> = Kind.entries.filter {
        !isStack(it) && if (small) it.cols == 2 && it.rows == 2 else it.cols == 4 && it.rows == 2
    }

    private fun key(small: Boolean) = if (small) "stack_s" else "stack_w"

    fun cards(ctx: Context, small: Boolean): List<Kind> {
        val raw = Prefs.store(ctx, "data").getString(key(small), null) ?: return if (small) DEFAULT_SMALL else DEFAULT_WIDE
        val ok = eligible(small).toSet()
        return raw.split(",").mapNotNull { n -> Kind.entries.firstOrNull { it.name == n } }.filter { it in ok }.take(MAX)
            .ifEmpty { if (small) DEFAULT_SMALL else DEFAULT_WIDE }
    }

    fun setCards(ctx: Context, small: Boolean, kinds: List<Kind>) =
        Prefs.store(ctx, "data").edit().putString(key(small), kinds.take(MAX).joinToString(",") { it.name }).apply()

    var Context.autoRotate: Boolean
        get() = Prefs.store(this, "data").getBoolean("stack_rotate", false)
        set(v) = Prefs.store(this, "data").edit().putBoolean("stack_rotate", v).apply()

    fun index(ctx: Context, id: Int) = Prefs.store(ctx, "data").getInt("stk_$id", 0)
    fun step(ctx: Context, id: Int) {
        val sp = Prefs.store(ctx, "data")
        sp.edit().putInt("stk_$id", sp.getInt("stk_$id", 0) + 1).apply()
    }

    /** Whether any stack currently includes [k] (so data changes for [k] repaint stacks too). */
    fun contains(ctx: Context, k: Kind) = k in cards(ctx, true) || k in cards(ctx, false)

    fun render(r: Rc, small: Boolean): RemoteViews {
        val ctx = r.ctx
        val list = cards(ctx, small)
        val idx = Math.floorMod(if (r.preview) 0 else index(ctx, r.id), list.size)
        val host = RemoteViews(ctx.packageName, R.layout.w_stack_host)
        // 2×2 stacks keep a square card; 4×2 stacks use the full slot minus the dot rail
        val cw = if (small) minOf(r.wDp - 16, r.hDp) else r.wDp - 16
        val ch = if (small) cw else r.hDp
        val card = list[idx].render(Rc(ctx, r.id, cw.coerceAtLeast(60), ch.coerceAtLeast(60), r.preview))
        host.removeAllViews(R.id.stack_card)
        host.addView(R.id.stack_card, card)
        host.setViewLayoutWidth(R.id.stack_card, cw.coerceAtLeast(60).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        host.setViewLayoutHeight(R.id.stack_card, ch.coerceAtLeast(60).toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        val light = Palette.wallpaperLight(ctx)
        val on = if (light) 0xE6000000.toInt() else 0xFFFFFFFF.toInt()
        val off = if (light) 0x4D000000 else 0x66FFFFFF
        for (i in DOTS.indices) {
            host.show(DOTS[i], i < list.size)
            if (i < list.size) host.tint(if (i == idx) on else off, DOTS[i])
        }
        host.setOnClickPendingIntent(R.id.stack_dots, Pi.action(ctx, "stack_next", widgetId = r.id))
        return host
    }
}
