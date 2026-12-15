package com.hyperwidget.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.util.TypedValue
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Pi
import com.hyperwidget.core.Prefs
import com.hyperwidget.data.Agenda
import com.hyperwidget.data.Device
import com.hyperwidget.service.LaunchActivity
import java.util.Calendar

/** The three stack sizes, each holding cards of exactly its own size. */
enum class StackSize(val key: String, val cols: Int, val rows: Int, val label: String, val defaults: List<Kind>) {
    SMALL("stack_s", 2, 2, "2×2", listOf(Kind.LUNAR_MINI, Kind.WEATHER_SMALL, Kind.BATTERY, Kind.TODO)),
    WIDE("stack_w", 4, 2, "4×2", listOf(Kind.CLOCK_WEATHER, Kind.WEATHER, Kind.LUNAR, Kind.EVENTS)),
    LARGE("stack_l", 4, 4, "4×4", listOf(Kind.FORECAST, Kind.MONTH)),
}

/**
 * In-app widget stack ("Ngăn xếp"): one home-screen slot that shows several
 * same-size widgets as cards. HyperOS's own stacking only accepts Xiaomi-listed
 * widgets, so this works on any launcher.
 *
 * Tap mode (default): the card is the real widget RemoteViews nested in the host,
 * so its buttons keep working; a page-dot rail flips cards.
 * Swipe mode: a native StackView; swipe to flip, a tap opens the card's main screen.
 */
object Stacks {
    const val MAX = 6
    private val DOTS = intArrayOf(R.id.sd0, R.id.sd1, R.id.sd2, R.id.sd3, R.id.sd4, R.id.sd5)

    /** 0 = off, 1 = rotate in order, 2 = smart (pick the card that fits the moment). */
    const val AUTO_OFF = 0
    const val AUTO_ROTATE = 1
    const val AUTO_SMART = 2

    fun isStack(k: Kind) = k == Kind.STACK_SMALL || k == Kind.STACK_WIDE || k == Kind.STACK_LARGE

    fun sizeOf(k: Kind): StackSize? = when (k) {
        Kind.STACK_SMALL -> StackSize.SMALL
        Kind.STACK_WIDE -> StackSize.WIDE
        Kind.STACK_LARGE -> StackSize.LARGE
        else -> null
    }

    /** Widgets that can go in a stack of the given size. */
    fun eligible(size: StackSize): List<Kind> = Kind.entries.filter { !isStack(it) && it.cols == size.cols && it.rows == size.rows }

    fun cards(ctx: Context, size: StackSize): List<Kind> {
        val raw = Prefs.store(ctx, "data").getString(size.key, null) ?: return size.defaults
        val ok = eligible(size).toSet()
        return raw.split(",").mapNotNull { n -> Kind.entries.firstOrNull { it.name == n } }.filter { it in ok }.take(MAX)
            .ifEmpty { size.defaults }
    }

    fun setCards(ctx: Context, size: StackSize, kinds: List<Kind>) =
        Prefs.store(ctx, "data").edit().putString(size.key, kinds.take(MAX).joinToString(",") { it.name }).apply()

    fun autoMode(ctx: Context): Int = Prefs.store(ctx, "data").let {
        it.getInt("stack_auto", if (it.getBoolean("stack_rotate", false)) AUTO_ROTATE else AUTO_OFF)
    }
    fun setAutoMode(ctx: Context, m: Int) = Prefs.store(ctx, "data").edit().putInt("stack_auto", m).apply()

    fun swipe(ctx: Context) = Prefs.store(ctx, "data").getBoolean("stack_swipe", false)
    fun setSwipe(ctx: Context, on: Boolean) = Prefs.store(ctx, "data").edit().putBoolean("stack_swipe", on).apply()

    fun index(ctx: Context, id: Int) = Prefs.store(ctx, "data").getInt("stk_$id", 0)
    private fun setIndex(ctx: Context, id: Int, i: Int) = Prefs.store(ctx, "data").edit().putInt("stk_$id", i).apply()
    fun step(ctx: Context, id: Int) = setIndex(ctx, id, index(ctx, id) + 1)

    /** Whether any stack currently includes [k] (so data changes for [k] repaint stacks too). */
    fun contains(ctx: Context, k: Kind) = StackSize.entries.any { k in cards(ctx, it) }

    /**
     * Smart Stack: the card that suits this moment, or null to leave the stack alone.
     * Music playing → music; event within the hour → agenda; charging or low battery →
     * battery/system; morning → weather; evening → to-dos/notes.
     */
    fun smartPick(ctx: Context, list: List<Kind>, now: Calendar = Calendar.getInstance()): Kind? {
        fun first(vararg ks: Kind) = ks.firstOrNull { it in list }
        val playing = try { (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive } catch (e: Exception) { false }
        if (playing) first(Kind.MUSIC)?.let { return it }
        val soon = try {
            Agenda.upcoming(ctx, 1, 3)?.any { !it.allDay && it.begin - System.currentTimeMillis() in 0..3_600_000 } == true
        } catch (e: Exception) { false }
        if (soon) first(Kind.AGENDA)?.let { return it }
        val b = Device.battery(ctx)
        if (b.charging || b.level <= 20) first(Kind.BATTERY, Kind.SYSTEM)?.let { return it }
        val h = now.get(Calendar.HOUR_OF_DAY)
        if (h in 5..9) first(Kind.WEATHER_SMALL, Kind.WEATHER, Kind.CLOCK_WEATHER, Kind.FORECAST, Kind.AIR)?.let { return it }
        if (h in 19..23) first(Kind.TODO, Kind.NOTE, Kind.AGENDA, Kind.EVENTS)?.let { return it }
        if (h in 10..18) first(Kind.AGENDA, Kind.TODO, Kind.WEATHER_SMALL, Kind.WEATHER)?.let { return it }
        return null
    }

    /** Called on each periodic refresh. */
    fun autoAdvance(ctx: Context) {
        val mode = autoMode(ctx)
        if (mode == AUTO_OFF) return
        for (size in StackSize.entries) {
            val kind = when (size) { StackSize.SMALL -> Kind.STACK_SMALL; StackSize.WIDE -> Kind.STACK_WIDE; StackSize.LARGE -> Kind.STACK_LARGE }
            val list = cards(ctx, size)
            for (id in Widgets.ids(ctx, kind)) {
                if (mode == AUTO_ROTATE) step(ctx, id)
                else smartPick(ctx, list)?.let { setIndex(ctx, id, list.indexOf(it)) }
            }
        }
    }

    /** Screen a card opens when tapped in swipe mode. */
    private fun cardTarget(k: Kind): String = when (k.cat) {
        Category.WEATHER -> "weather"
        Category.CLOCK -> if (k == Kind.ANALOG || k == Kind.STACK) "alarm" else if (k == Kind.WORLD) "app:worldclock" else "calendar"
        else -> when (k) {
            Kind.BATTERY, Kind.SYSTEM -> "battery"
            Kind.USAGE -> "usage"
            Kind.NOTE -> "app:notes"
            Kind.TODO -> "app:todos"
            Kind.COUNTDOWN, Kind.EVENTS -> "app:events"
            Kind.AGENDA -> "calendar"
            Kind.MUSIC -> "music"
            Kind.CONTACTS -> "app:contacts"
            Kind.PHOTO -> "app:photos"
            Kind.SEARCH -> "search"
            else -> "app:home"
        }
    }

    fun render(r: Rc, size: StackSize): RemoteViews {
        val ctx = r.ctx
        val list = cards(ctx, size)
        return if (swipe(ctx) && !r.preview && list.size > 1) renderSwipe(r, size, list) else renderTap(r, size, list)
    }

    private fun cardSize(r: Rc, size: StackSize, rail: Int): Pair<Int, Int> {
        val cw = if (size.cols == size.rows) minOf(r.wDp - rail, r.hDp) else r.wDp - rail
        val ch = if (size.cols == size.rows) cw else r.hDp
        return cw.coerceAtLeast(60) to ch.coerceAtLeast(60)
    }

    private fun renderTap(r: Rc, size: StackSize, list: List<Kind>): RemoteViews {
        val ctx = r.ctx
        val idx = Math.floorMod(if (r.preview) 0 else index(ctx, r.id), list.size)
        val host = RemoteViews(ctx.packageName, R.layout.w_stack_host)
        // square stacks keep a square card; 4×2 uses the full slot minus the dot rail
        val (cw, ch) = cardSize(r, size, 14)
        val card = list[idx].render(Rc(ctx, r.id, cw, ch, r.preview))
        host.removeAllViews(R.id.stack_card)
        host.addView(R.id.stack_card, card)
        host.setViewLayoutWidth(R.id.stack_card, cw.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        host.setViewLayoutHeight(R.id.stack_card, ch.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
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

    private fun renderSwipe(r: Rc, size: StackSize, list: List<Kind>): RemoteViews {
        val ctx = r.ctx
        val host = RemoteViews(ctx.packageName, R.layout.w_stack_swipe)
        // StackView leaves room for the cards peeking behind; render cards a bit smaller.
        val (cw, ch) = cardSize(r, size, 0)
        val inner = Rc(ctx, r.id, (cw * 0.9f).toInt(), (ch * 0.9f).toInt())
        val b = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true)
        val views = list.map { k ->
            k.render(inner).also { card ->
                card.setOnClickFillInIntent(android.R.id.background, Intent().setData(Uri.parse("hyper://launch/card/${Uri.encode(cardTarget(k))}")))
            }
        }
        b.setViewTypeCount(views.map { it.layoutId }.distinct().size.coerceAtLeast(1))
        views.forEachIndexed { i, v -> b.addItem(i.toLong(), v) }
        host.setRemoteAdapter(R.id.stack_swipe, b.build())
        val template = PendingIntent.getActivity(
            ctx, 77, Intent(ctx, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        host.setPendingIntentTemplate(R.id.stack_swipe, template)
        return host
    }
}
