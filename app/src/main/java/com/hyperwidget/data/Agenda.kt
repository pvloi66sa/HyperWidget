package com.hyperwidget.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.util.Calendar
import java.util.TimeZone

data class Agendum(val eventId: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int, val location: String)

object Agenda {
    fun granted(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun upcoming(ctx: Context, days: Int = 7, limit: Int = 12): List<Agendum>? {
        if (!granted(ctx)) return null
        val now = System.currentTimeMillis()
        val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
        val end = start + days * 86_400_000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start)
            ContentUris.appendId(it, end)
        }.build()
        val proj = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.EVENT_LOCATION,
        )
        val out = ArrayList<Agendum>()
        try {
            ctx.contentResolver.query(uri, proj, "${CalendarContract.Instances.VISIBLE}=1", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(4) == 1
                    var b = c.getLong(2)
                    var e = c.getLong(3)
                    if (allDay) { // all-day instances are in UTC
                        val off = TimeZone.getDefault().getOffset(b)
                        b -= off; e -= off
                    }
                    if (e < now) continue
                    out += Agendum(c.getLong(0), c.getString(1) ?: "(Không tiêu đề)", b, e, allDay, c.getInt(5), c.getString(6) ?: "")
                    if (out.size >= limit) break
                }
            }
        } catch (e: SecurityException) {
            return null
        }
        return out
    }
}
