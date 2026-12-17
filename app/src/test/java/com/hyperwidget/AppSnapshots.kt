package com.hyperwidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import com.hyperwidget.data.Events
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Todos
import com.hyperwidget.ui.MainActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h1900dp-xhdpi")
class AppSnapshots {
    private val out = File(System.getProperty("snapshots.dir") ?: "build/snapshots").apply { mkdirs() }

    private fun shot(a: MainActivity, name: String) {
        repeat(5) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(30) }
        val v = a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "app_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun screens() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        Notes.create(ctx, "Đi chợ cuối tuần\n• Rau cải, cà chua\n• Thịt bò 500g", 0)
        Notes.create(ctx, "Mật khẩu Wi‑Fi nhà\nhyper2026", 2)
        Todos.add(ctx, "Nộp báo cáo quý", true, System.currentTimeMillis() - 3_600_000L)
        Todos.add(ctx, "Gọi điện cho mẹ", due = Todos.tonight()); Todos.add(ctx, "Mua quà sinh nhật")
        com.hyperwidget.data.WeatherRepo.save(ctx, com.hyperwidget.data.WeatherRepo.sample())
        com.hyperwidget.core.Prefs.sp(ctx).edit().putLong("sync_last", System.currentTimeMillis() - 12 * 60_000L).apply()
        Events.save(ctx, Events.create("Sinh nhật mẹ", 12, 3, 1965, true, true, "🎂"))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, "0_widgets")
        a.tab.intValue = 1; shot(a, "1_calendar")
        a.tab.intValue = 2; shot(a, "2_style")
        a.tab.intValue = 3; shot(a, "3_content")
        a.tab.intValue = 4; shot(a, "4_settings")
        for (s in listOf("weather", "notes", "todos", "events", "shortcuts", "worldclock", "contacts", "photos", "stacks", "countdown:5")) {
            a.sub.value = s; shot(a, "sub_$s")
        }
    }
}
