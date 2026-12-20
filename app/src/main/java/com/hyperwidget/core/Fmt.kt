package com.hyperwidget.core

import android.content.Context
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    val WEEKDAY = arrayOf("Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy")
    val WD_SHORT = arrayOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")

    fun weekday(c: Calendar) = WEEKDAY[c.get(Calendar.DAY_OF_WEEK) - 1]
    fun wdShort(c: Calendar) = WD_SHORT[c.get(Calendar.DAY_OF_WEEK) - 1]

    /** "Thứ Ba, 15 tháng 12" */
    fun longDate(c: Calendar) = "${weekday(c)}, ${c.get(Calendar.DAY_OF_MONTH)} tháng ${c.get(Calendar.MONTH) + 1}"

    /** "Thứ Ba, 15/12" */
    fun shortDate(c: Calendar) = "${weekday(c)}, ${c.get(Calendar.DAY_OF_MONTH)}/${c.get(Calendar.MONTH) + 1}"

    fun dm(c: Calendar) = "${c.get(Calendar.DAY_OF_MONTH)}/${c.get(Calendar.MONTH) + 1}"

    fun is24(ctx: Context, s: Settings) = when (s.clockFormat) {
        1 -> true
        2 -> false
        else -> DateFormat.is24HourFormat(ctx)
    }

    fun time(ctx: Context, s: Settings, millis: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        return time(ctx, s, c)
    }

    fun time(ctx: Context, s: Settings, c: Calendar): String {
        val h = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        return if (is24(ctx, s)) String.format(Locale.US, "%02d:%02d", h, m)
        else String.format(Locale.US, "%d:%02d %s", if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "SA" else "CH")
    }

    fun hourLabel(ctx: Context, s: Settings, millis: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        val h = c.get(Calendar.HOUR_OF_DAY)
        return if (is24(ctx, s)) "${h}h" else "${if (h % 12 == 0) 12 else h % 12}${if (h < 12) "SA" else "CH"}"
    }

    fun temp(s: Settings, c: Double): String = "${tempVal(s, c)}°"
    fun tempVal(s: Settings, c: Double): Int = if (s.fahrenheit) (c * 9 / 5 + 32).roundToInt() else c.roundToInt()

    fun duration(ms: Long): String {
        val min = ms / 60000
        val h = min / 60
        val m = min % 60
        return when {
            h > 0 && m > 0 -> "$h giờ $m phút"
            h > 0 -> "$h giờ"
            else -> "$m phút"
        }
    }

    fun durationShort(ms: Long): String {
        val min = ms / 60000
        val h = min / 60
        val m = min % 60
        return if (h > 0) "${h}g ${m}p" else "${m}p"
    }

    fun bytes(b: Long): String {
        val kb = 1024.0
        return when {
            b >= kb * kb * kb -> String.format(Locale("vi"), "%.1f GB", b / (kb * kb * kb))
            b >= kb * kb -> String.format(Locale("vi"), "%.0f MB", b / (kb * kb))
            b >= kb -> String.format(Locale("vi"), "%.0f KB", b / kb)
            else -> "$b B"
        }
    }

    fun daysWord(n: Long): String = when (n) {
        0L -> "Hôm nay"
        1L -> "Ngày mai"
        2L -> "Ngày kia"
        else -> "Còn $n ngày"
    }

    /** Whether [millis] falls on today's date on this phone. */
    fun isToday(millis: Long, now: Long = System.currentTimeMillis()): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = millis }
        val b = Calendar.getInstance().apply { timeInMillis = now }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    /** "5 phút trước", "3 giờ trước", "2 ngày trước". */
    fun ago(minutes: Long): String = when {
        minutes < 1 -> "vừa xong"
        minutes < 60 -> "$minutes phút trước"
        minutes < 48 * 60 -> "${minutes / 60} giờ trước"
        else -> "${minutes / 1440} ngày trước"
    }

    fun windDir(deg: Int): String {
        val dirs = arrayOf("Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc")
        return dirs[((deg % 360 + 22) / 45) % 8]
    }
}
