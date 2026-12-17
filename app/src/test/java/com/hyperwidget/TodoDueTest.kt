package com.hyperwidget

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hyperwidget.data.Todos
import com.hyperwidget.service.TodoAlarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TodoDueTest {
    @Test
    fun dueOrderingNotificationAndDone() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val now = System.currentTimeMillis()
        Todos.add(ctx, "Không hạn")
        Todos.add(ctx, "Sau 2 giờ", due = now + 2 * 3_600_000L)
        Todos.add(ctx, "Sau 1 giờ", due = now + 3_600_000L)
        assertEquals(listOf("Sau 1 giờ", "Sau 2 giờ", "Không hạn"), Todos.sorted(ctx).map { it.text })
        // two future alarms are tracked
        assertEquals(2, ctx.getSharedPreferences("data", 0).getStringSet("todo_alarm_ids", emptySet())!!.size)

        val t = Todos.sorted(ctx).first()
        TodoAlarms.notify(ctx, t.id)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n = shadowOf(nm).getNotification(TodoAlarms.notifId(t.id))
        assertTrue(n.extras.getString("android.title")!!.contains("Sau 1 giờ"))
        assertEquals("✓ Xong", n.actions[0].title.toString())

        // tapping "Xong" completes it and clears the alarm
        n.actions[0].actionIntent.send()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(Todos.get(ctx, t.id)!!.done)
        assertEquals(1, ctx.getSharedPreferences("data", 0).getStringSet("todo_alarm_ids", emptySet())!!.size)
        assertTrue(Todos.dueLabel(ctx, now + 3_600_000L).let { it.startsWith("Hôm nay") || it.startsWith("Ngày mai") })
    }
}
