package com.hyperwidget.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.hyperwidget.R
import com.hyperwidget.core.Prefs
import com.hyperwidget.data.Todos
import com.hyperwidget.ui.MainActivity
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets
import kotlin.math.abs

/** One exact alarm per open to-do with a due time; fires a notification with a "Xong" action. */
object TodoAlarms {
    private const val CH = "todos"

    fun notifId(id: String) = 20_000 + abs(id.hashCode() % 100_000)

    private fun pi(ctx: Context, id: String) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, TodoAlarmReceiver::class.java).setData(Uri.parse("hyper://todo/$id")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Make the scheduled alarms match the to-do list (adds, moves and cancels). */
    fun sync(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val sp = Prefs.store(ctx, "data")
        val before = sp.getStringSet("todo_alarm_ids", emptySet()) ?: emptySet()
        val now = System.currentTimeMillis()
        val active = HashSet<String>()
        for (t in Todos.all(ctx)) {
            if (t.done || t.due <= now) continue
            active += t.id
            try {
                if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.due, pi(ctx, t.id))
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.due, pi(ctx, t.id))
            } catch (e: Exception) {
            }
        }
        for (id in before - active) try { am.cancel(pi(ctx, id)) } catch (e: Exception) {}
        sp.edit().putStringSet("todo_alarm_ids", active).apply()
    }

    fun notify(ctx: Context, id: String) {
        val t = Todos.get(ctx, id) ?: return
        if (t.done || !Reminders.canPost(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "Việc cần làm", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            ctx, notifId(id), Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/todos")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val done = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, ActionReceiver::class.java).setAction("todo_done").setData(Uri.parse("hyper://act/todo_done/0/${Uri.encode(id)}")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_checklist)
            .setColor(0xFF3482FF.toInt())
            .setContentTitle("⏰ ${t.text}")
            .setContentText("Đến hạn " + Todos.dueLabel(ctx, t.due, t.due + 1).removePrefix("Quá hạn · "))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "✓ Xong", done).build())
            .build()
        try { nm.notify(notifId(id), n) } catch (e: SecurityException) {}
    }
}

class TodoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment ?: return
        TodoAlarms.notify(ctx, id)
        Widgets.update(ctx, Kind.TODO) // shows the item as overdue
    }
}
