package com.hyperwidget

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings
import com.hyperwidget.core.ThemeMode
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.TimeZone

/**
 * Renders every widget's RemoteViews onto a wallpaper and writes PNG contact sheets,
 * so layouts can be reviewed without a device. Output: snapshots-out/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetSnapshots {
    private val out = File(System.getProperty("snapshots.dir") ?: "build/snapshots").apply { mkdirs() }

    private fun wallpaper(w: Int, h: Int, light: Boolean): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (light) {
            p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(0xFFE9EEF7.toInt(), 0xFFF6E8EC.toInt(), 0xFFE6F2EE.toInt()), null, Shader.TileMode.CLAMP)
        } else {
            p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(0xFF1B2B6B.toInt(), 0xFF5B2A86.toInt(), 0xFFB24A5E.toInt(), 0xFFE08A3C.toInt()), null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(w * 0.8f, h * 0.2f, w * 0.6f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return b
    }

    private fun sheet(name: String, kinds: List<Kind>, setup: (Settings) -> Unit, lightWall: Boolean) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        val s = Settings(act)
        setup(s)
        Prefs.sp(act).edit().putBoolean("wp_light", lightWall).apply()
        val d = act.resources.displayMetrics.density
        val gap = (14 * d).toInt()
        val colW = (352 * d).toInt()
        val cols = 2
        // layout cells: place each widget in a column flow
        data class Cell(val k: Kind, val x: Int, val y: Int, val w: Int, val h: Int)
        val cells = ArrayList<Cell>()
        val colY = IntArray(cols) { gap }
        for (k in kinds) {
            val w = (k.defW * d).toInt()
            val h = (k.defH * d).toInt()
            val col = colY.indices.minBy { colY[it] }
            cells += Cell(k, gap + col * (colW + gap), colY[col] + (16 * d).toInt(), w, h)
            colY[col] += h + gap + (16 * d).toInt()
        }
        val W = gap + cols * (colW + gap)
        val H = colY.max() + gap
        val bmp = wallpaper(W, H, lightWall)
        val c = Canvas(bmp)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (lightWall) 0xFF333333.toInt() else Color.WHITE; textSize = 11 * d }
        val root = FrameLayout(act)
        act.setContentView(root)
        for (cell in cells) {
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(cell.w, cell.h))
            val v = try {
                Widgets.preview(act, cell.k).apply(act, host)
            } catch (e: Throwable) {
                throw AssertionError("${cell.k} failed to apply: $e", e)
            }
            host.addView(v, FrameLayout.LayoutParams(cell.w, cell.h))
            host.measure(View.MeasureSpec.makeMeasureSpec(cell.w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(cell.h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, cell.w, cell.h)
            c.drawText("${cell.k.title} (${cell.k.cols}×${cell.k.rows})", cell.x.toFloat(), cell.y - 5 * d, label)
            c.save()
            c.translate(cell.x.toFloat(), cell.y.toFloat())
            host.draw(c)
            c.restore()
            root.removeView(host)
        }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val clock = Kind.entries.filter { it.cat == com.hyperwidget.widget.Category.CLOCK }
    private val weather = Kind.entries.filter { it.cat == com.hyperwidget.widget.Category.WEATHER }
    private val system = Kind.entries.filter { it.cat == com.hyperwidget.widget.Category.SYSTEM }
    private val rest = Kind.entries.filter { it.cat == com.hyperwidget.widget.Category.TOOLS || it.cat == com.hyperwidget.widget.Category.MEDIA }

    /** Picker preview images: each widget alone, dark theme, transparent corners. */
    @Test
    fun pickerPreviews() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).apply { theme = ThemeMode.DARK; accent = 0; skyBackground = true; opacity = 100 }
        val dir = File(out, "previews").apply { mkdirs() }
        val d = act.resources.displayMetrics.density
        val root = FrameLayout(act)
        act.setContentView(root)
        for (k in Kind.entries) {
            val w = (k.defW * d).toInt()
            val h = (k.defH * d).toInt()
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = Widgets.preview(act, k).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(b))
            File(dir, "wp_${k.name.lowercase()}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            root.removeView(host)
        }
    }

    /** Real (non-preview) renders of widgets whose content depends on edition/permissions. */
    @Test
    fun liveRenders() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).theme = ThemeMode.DARK
        val d = act.resources.displayMetrics.density
        val kinds = listOf(Kind.MUSIC, Kind.LUNAR, Kind.NOTE, Kind.PHOTO, Kind.CONTACTS)
        val root = FrameLayout(act)
        act.setContentView(root)
        val sheetW = (360 * d).toInt()
        val heights = kinds.map { (it.defH * d).toInt() + (12 * d).toInt() }
        val sheet = Bitmap.createBitmap(sheetW, heights.sum(), Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFF3A2F6B.toInt())
        var y = 0
        kinds.forEachIndexed { i, k ->
            val w = (k.defW * d).toInt(); val h = (k.defH * d).toInt()
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = k.render(com.hyperwidget.widget.Rc(act, 1, k.defW, k.defH)).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            c.save(); c.translate(0f, y.toFloat()); host.draw(c); c.restore()
            y += heights[i]
            root.removeView(host)
        }
        File(out, "live_renders.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Flip through every card of the 2×2 stack (as the dot rail does) and render each. */
    @Test
    fun stackCycle() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).theme = ThemeMode.GLASS
        val d = act.resources.displayMetrics.density
        val k = Kind.STACK_SMALL
        val n = com.hyperwidget.widget.Stacks.cards(act, com.hyperwidget.widget.StackSize.SMALL).size
        val w = (k.defW * d).toInt(); val h = (k.defH * d).toInt()
        val sheet = wallpaper(w * n + (n + 1) * 20, h + 40, false)
        val c = Canvas(sheet)
        val root = FrameLayout(act)
        act.setContentView(root)
        for (i in 0 until n) {
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = k.render(com.hyperwidget.widget.Rc(act, 7, k.defW, k.defH)).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            c.save(); c.translate((20 + i * (w + 20)).toFloat(), 20f); host.draw(c); c.restore()
            root.removeView(host)
            com.hyperwidget.widget.Stacks.step(act, 7)
        }
        File(out, "stack_cycle.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 2×2 widgets placed in non-square launcher cells must still draw as squares. */
    @Test
    fun squareCells() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).theme = ThemeMode.GLASS
        val d = act.resources.displayMetrics.density
        val cells = listOf(Kind.LUNAR_MINI to (170 to 200), Kind.BATTERY to (200 to 170), Kind.STACK_SMALL to (180 to 205), Kind.DAY to (165 to 190))
        val pad = (16 * d).toInt()
        val totalW = cells.sumOf { (it.second.first * d).toInt() + pad } + pad
        val sheet = wallpaper(totalW, (220 * d).toInt(), false)
        val c = Canvas(sheet)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = d; color = 0x88FFFFFF.toInt() }
        val root = FrameLayout(act)
        act.setContentView(root)
        var x = pad
        for ((k, wh) in cells) {
            val w = (wh.first * d).toInt(); val h = (wh.second * d).toInt()
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = Widgets.renderSized(act, k, 9, wh.first, wh.second).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            c.save(); c.translate(x.toFloat(), pad.toFloat()); host.draw(c)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), outline) // the launcher cell
            c.restore()
            x += w + pad
            root.removeView(host)
        }
        File(out, "square_cells.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** All three stack sizes in tap mode. (Swipe mode uses a StackView that Robolectric cannot populate.) */
    @Test
    fun stackModes() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).theme = ThemeMode.DARK
        val d = act.resources.displayMetrics.density
        val root = FrameLayout(act)
        act.setContentView(root)
        val shots = ArrayList<Bitmap>()
        for ((k, swipe) in listOf(Kind.STACK_SMALL to false, Kind.STACK_WIDE to false, Kind.STACK_LARGE to false)) {
            com.hyperwidget.widget.Stacks.setSwipe(act, swipe)
            val w = (k.defW * d).toInt(); val h = (k.defH * d).toInt()
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = k.render(com.hyperwidget.widget.Rc(act, 11, k.defW, k.defH)).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            repeat(4) {
                host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                host.layout(0, 0, w, h)
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            val b = wallpaper(w, h, false)
            host.draw(Canvas(b))
            shots += b
            root.removeView(host)
        }
        com.hyperwidget.widget.Stacks.setSwipe(act, false)
        val gap = (16 * d).toInt()
        val sheet = wallpaper(shots.sumOf { it.width } + gap * (shots.size + 1), shots.maxOf { it.height } + 2 * gap, false)
        val c = Canvas(sheet)
        var x = gap
        for (b in shots) { c.drawBitmap(b, x.toFloat(), gap.toFloat(), null); x += b.width + gap }
        File(out, "stack_modes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun smartPick() {
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        val list = listOf(Kind.LUNAR_MINI, Kind.WEATHER_SMALL, Kind.TODO)
        fun at(h: Int) = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h) }
        // Robolectric battery reads 0% → battery rule applies only if a battery card is in the stack
        org.junit.Assert.assertEquals(Kind.WEATHER_SMALL, com.hyperwidget.widget.Stacks.smartPick(act, list, at(7)))
        org.junit.Assert.assertEquals(Kind.TODO, com.hyperwidget.widget.Stacks.smartPick(act, list, at(21)))
        org.junit.Assert.assertEquals(Kind.BATTERY, com.hyperwidget.widget.Stacks.smartPick(act, list + Kind.BATTERY, at(21)))
        org.junit.Assert.assertEquals(null, com.hyperwidget.widget.Stacks.smartPick(act, listOf(Kind.LUNAR_MINI), at(3)))
    }

    /** Weather widget under every sky: sunny, golden hour, starry night, clouds, fog, drizzle, rain, storm, snow. */
    @Test
    fun weatherScenes() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        Settings(act).apply { theme = ThemeMode.GLASS; skyBackground = true; weatherFx = true }
        val d = act.resources.displayMetrics.density
        val base = com.hyperwidget.data.WeatherRepo.sample()
        val nowS = System.currentTimeMillis() / 1000
        data class Case(val label: String, val code: Int, val day: Boolean, val golden: Boolean = false)
        val cases = listOf(
            Case("Nắng", 0, true), Case("Hoàng hôn", 1, true, true), Case("Đêm sao", 0, false), Case("Mây rải rác", 2, true),
            Case("Đêm mây", 2, false), Case("Nhiều mây", 3, true), Case("Sương mù", 45, true), Case("Mưa phùn", 53, true),
            Case("Mưa", 63, true), Case("Mưa to đêm", 82, false), Case("Giông", 95, false), Case("Tuyết", 73, true),
        )
        val k = Kind.WEATHER
        val w = (k.defW * d).toInt(); val h = (k.defH * d).toInt()
        val gap = (12 * d).toInt()
        val sheet = Bitmap.createBitmap(2 * w + 3 * gap, 6 * (h + gap) + gap, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFF20222A.toInt())
        val root = FrameLayout(act)
        act.setContentView(root)
        cases.forEachIndexed { i, cs ->
            val today = base.days[0].copy(sunrise = if (cs.golden) nowS - 1200 else nowS - 30000, sunset = if (cs.golden) nowS + 40000 else nowS + 30000)
            com.hyperwidget.data.WeatherRepo.save(act, base.copy(code = cs.code, isDay = cs.day, place = cs.label, days = listOf(today) + base.days.drop(1), fetched = System.currentTimeMillis()))
            val host = FrameLayout(act)
            root.addView(host, ViewGroup.LayoutParams(w, h))
            val v = k.render(com.hyperwidget.widget.Rc(act, 3, k.defW, k.defH)).apply(act, host)
            host.addView(v, FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            c.save(); c.translate((gap + (i % 2) * (w + gap)).toFloat(), (gap + (i / 2) * (h + gap)).toFloat()); host.draw(c); c.restore()
            root.removeView(host)
        }
        File(out, "weather_scenes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun moonPhases() {
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        val days = listOf(1, 3, 5, 8, 11, 15, 18, 22, 25, 28, 30)
        val size = (40 * act.resources.displayMetrics.density).toInt()
        val strip = Bitmap.createBitmap(size * days.size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(strip)
        c.drawColor(0xFF1C1C1F.toInt())
        days.forEachIndexed { i, d ->
            c.drawBitmap(com.hyperwidget.core.Gfx.moon(act, 40f, d, 0xFFFFE6A3.toInt(), 0x33FFFFFF), (i * size).toFloat(), 0f, null)
        }
        File(out, "moon_phases.png").outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun glassClock() = sheet("glass_clock", clock, { it.theme = ThemeMode.GLASS }, false)
    @Test fun glassWeather() = sheet("glass_weather", weather, { it.theme = ThemeMode.GLASS }, false)
    @Test fun glassSystem() = sheet("glass_system", system, { it.theme = ThemeMode.GLASS }, false)
    @Test fun glassRest() = sheet("glass_rest", rest, { it.theme = ThemeMode.GLASS }, false)
    @Test fun lightClock() = sheet("light_clock", clock, { it.theme = ThemeMode.LIGHT; it.accent = 1 }, true)
    @Test fun lightOther() = sheet("light_other", weather + system + rest, { it.theme = ThemeMode.LIGHT; it.skyBackground = false }, true)
    @Test fun darkAll() = sheet("dark_all", Kind.entries, { it.theme = ThemeMode.DARK; it.accent = 4 }, false)
}
