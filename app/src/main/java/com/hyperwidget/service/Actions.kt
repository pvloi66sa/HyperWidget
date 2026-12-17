package com.hyperwidget.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings as HSettings
import com.hyperwidget.data.Device
import com.hyperwidget.data.Photos
import com.hyperwidget.data.Todos
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.MonthCal
import com.hyperwidget.widget.Widgets

/** Handles taps that change state without opening a screen. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val seg = intent.data?.pathSegments ?: emptyList()
        // hyper://act/<action>/<widgetId>/<arg>
        val widgetId = seg.getOrNull(1)?.toIntOrNull() ?: 0
        val arg = seg.getOrNull(2) ?: ""
        val s = HSettings(ctx)
        when (intent.action) {
            MonthCal.PREV, MonthCal.NEXT, MonthCal.TODAY -> {
                val step = when (intent.action) { MonthCal.PREV -> -1; MonthCal.NEXT -> 1; else -> 0 }
                if (arg == "mini") {
                    s.calendarOffsetMini = if (step == 0) 0 else s.calendarOffsetMini + step
                    Widgets.update(ctx, Kind.MONTH_MINI)
                } else {
                    s.calendarOffset = if (step == 0) 0 else s.calendarOffset + step
                    Widgets.update(ctx, Kind.MONTH)
                }
            }
            "wx_refresh" -> {
                Toast.makeText(ctx, "Đang cập nhật thời tiết…", Toast.LENGTH_SHORT).show()
                Scheduler.weatherNow(ctx)
            }
            "refresh_sys" -> Widgets.update(ctx, Kind.SYSTEM, Kind.BATTERY, Kind.USAGE)
            "torch" -> { Toggles.torch(ctx); Toggles.refresh(ctx) }
            "ringer" -> { Toggles.ringer(ctx); Toggles.refresh(ctx) }
            "dnd" -> { Toggles.dnd(ctx); Toggles.refresh(ctx) }
            "rotate" -> { Toggles.rotate(ctx); Toggles.refresh(ctx) }
            "bright" -> { Toggles.autoBrightness(ctx); Toggles.refresh(ctx) }
            "todo_toggle" -> { Todos.toggle(ctx, arg); Widgets.update(ctx, Kind.TODO) }
            "todo_done" -> {
                Todos.complete(ctx, arg)
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(TodoAlarms.notifId(arg))
                Widgets.update(ctx, Kind.TODO)
            }
            "photo_next" -> { Photos.step(ctx, widgetId); Widgets.updateId(ctx, widgetId) }
            "stack_next" -> { com.hyperwidget.widget.Stacks.step(ctx, widgetId); Widgets.updateId(ctx, widgetId) }
            "media_prev", "media_toggle", "media_next" -> {
                MediaControl.send(ctx, intent.action!!)
                val pending = goAsync()
                Thread {
                    try { Thread.sleep(900); Widgets.update(ctx, Kind.MUSIC) } finally { pending.finish() }
                }.start()
            }
        }
    }
}

object Toggles {
    fun refresh(ctx: Context) = Widgets.update(ctx, Kind.TOGGLES, Kind.SHORTCUTS, Kind.SHORTCUTS_MINI)

    fun torch(ctx: Context) {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            val on = !Device.torch(ctx)
            cm.setTorchMode(id, on)
            Prefs.sp(ctx).edit().putBoolean("torch_on", on).apply()
        } catch (e: Exception) {
            Toast.makeText(ctx, "Không bật được đèn pin (camera đang bận?)", Toast.LENGTH_SHORT).show()
            Prefs.sp(ctx).edit().putBoolean("torch_on", false).apply()
        }
    }

    fun ringer(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val next = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (Device.dndAccess(ctx)) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            am.ringerMode = next
            Toast.makeText(ctx, when (next) {
                AudioManager.RINGER_MODE_VIBRATE -> "Chế độ rung"
                AudioManager.RINGER_MODE_SILENT -> "Im lặng"
                else -> "Đổ chuông"
            }, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(ctx, "Cần quyền Không làm phiền", Toast.LENGTH_SHORT).show()
        }
    }

    fun dnd(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return
        nm.setInterruptionFilter(if (Device.dnd(ctx)) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    fun rotate(ctx: Context) {
        if (!Settings.System.canWrite(ctx)) return
        Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (Device.rotation(ctx)) 0 else 1)
    }

    fun autoBrightness(ctx: Context) {
        if (!Settings.System.canWrite(ctx)) return
        Settings.System.putInt(
            ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
            if (Device.autoBrightness(ctx)) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
        )
    }
}

object MediaControl {
    fun controllers(ctx: Context): List<MediaController> = try {
        (ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager)
            .getActiveSessions(ComponentName(ctx, LiveService::class.java))
    } catch (e: SecurityException) {
        emptyList()
    }

    fun best(list: List<MediaController>): MediaController? =
        list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()

    fun send(ctx: Context, action: String) {
        val c = best(controllers(ctx))
        if (c == null) {
            // No notification access (standard edition): send a media key to whatever app owns playback.
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val code = when (action) {
                "media_prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                "media_next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            }
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            return
        }
        val t = c.transportControls
        when (action) {
            "media_prev" -> t.skipToPrevious()
            "media_next" -> t.skipToNext()
            else -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
        }
    }
}
