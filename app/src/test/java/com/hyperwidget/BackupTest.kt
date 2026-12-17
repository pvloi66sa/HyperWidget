package com.hyperwidget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hyperwidget.core.Backup
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings
import com.hyperwidget.core.ThemeMode
import com.hyperwidget.data.Events
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Todos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupTest {
    @Test
    fun roundTrip() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Notes.create(ctx, "Mật khẩu Wi‑Fi\nhyper2026", 2)
        Todos.add(ctx, "Gọi điện cho mẹ", due = System.currentTimeMillis() + 3_600_000)
        Events.save(ctx, Events.create("Giỗ ông", 10, 3, 0, true, true, "🙏"))
        Settings(ctx).theme = ThemeMode.DARK
        Prefs.sp(ctx).edit().putString("wx_cache", "{}").apply()
        val json = Backup.export(ctx)
        assertFalse(json.contains("wx_cache"))

        // wipe and restore
        Prefs.sp(ctx).edit().clear().commit()
        Prefs.store(ctx, "data").edit().clear().commit()
        val n = Backup.import(ctx, json)
        assert(n > 3)
        assertEquals("Mật khẩu Wi‑Fi", Notes.all(ctx).first().title)
        assertEquals(1, Todos.all(ctx).size)
        assertEquals("Giỗ ông", Events.all(ctx).first().title)
        assertEquals(ThemeMode.DARK, Settings(ctx).theme)
    }
}
