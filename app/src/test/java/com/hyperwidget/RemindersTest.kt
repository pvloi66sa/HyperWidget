package com.hyperwidget

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hyperwidget.data.Events
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Hour
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.service.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemindersTest {
    private lateinit var ctx: Context
    private lateinit var nm: NotificationManager

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        ctx = ApplicationProvider.getApplicationContext()
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    private fun titles() = shadowOf(nm).allNotifications.map { it.extras.getString("android.title") ?: "" }

    @Test
    fun eveningBeforeRamAndBirthday() {
        // 22/12/2026 is 14/11 âm lịch, so tomorrow (23/12) is Rằm tháng Mười Một
        val today = Holidays.epochDay(22, 12, 2026)
        Events.save(ctx, Events.create("Sinh nhật mẹ", 23, 12, 1965, false, true, "🎂"))
        Reminders.evening(ctx, today)
        val t = titles()
        assertTrue(t.toString(), t.any { it.contains("Ngày mai là Rằm tháng Mười Một") })
        assertTrue(t.toString(), t.any { it.contains("Sinh nhật mẹ") })
    }

    @Test
    fun morningBriefUsesWeather() {
        WeatherRepo.save(ctx, WeatherRepo.sample())
        val now = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 17, 6, 30) }
        Reminders.morning(ctx, now)
        val n = shadowOf(nm).allNotifications.last()
        val text = n.extras.getCharSequence("android.bigText").toString()
        assertTrue(text, text.contains("khả năng mưa"))
        assertTrue(text, text.contains("ÂL"))
    }

    @Test
    fun rainAlertOncePerThreeHours() {
        val base = WeatherRepo.sample()
        val now = System.currentTimeMillis() / 1000 / 3600 * 3600
        val hours = (0 until 6).map { Hour(now + it * 3600L, 27.0, if (it == 1) 63 else 2, if (it == 1) 80 else 5, true) }
        WeatherRepo.save(ctx, base.copy(code = 2, hours = hours, fetched = System.currentTimeMillis()))
        Reminders.rainCheck(ctx)
        Reminders.rainCheck(ctx)
        assertEquals(1, titles().count { it.startsWith("☔") })
    }
}
