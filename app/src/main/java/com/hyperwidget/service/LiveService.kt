package com.hyperwidget.service

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Bitmap
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.hyperwidget.core.Gfx
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.ThemeMode
import com.hyperwidget.core.Settings as HSettings
import com.hyperwidget.data.Media
import com.hyperwidget.data.NowPlaying
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets

/**
 * Notification listener used as a lightweight, system-managed live link:
 * keeps the music widget in sync and repaints system widgets the moment
 * battery, sound mode, Wi‑Fi, torch, theme or date changes. No notifications are read.
 */
class LiveService : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private val pending = HashSet<Kind>()
    private var lastBattery = -1
    private var controller: MediaController? = null
    private var registered = false

    private fun schedule(vararg kinds: Kind) {
        synchronized(pending) { pending.addAll(kinds) }
        main.removeCallbacks(flush)
        main.postDelayed(flush, 350)
    }

    private val flush = Runnable {
        val list = synchronized(pending) { pending.toList().also { pending.clear() } }
        Thread { list.forEach { Widgets.update(applicationContext, it) } }.start()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val key = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 10 + i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    if (key != lastBattery) {
                        lastBattery = key
                        schedule(Kind.BATTERY, Kind.SYSTEM)
                    }
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    if (Scheduler.checkDayChange(ctx)) Thread { Widgets.updateAll(ctx) }.start()
                    schedule(Kind.SYSTEM, Kind.USAGE, Kind.TOGGLES, Kind.AGENDA)
                    Scheduler.weatherIfStale(ctx)
                }
                Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                    Scheduler.checkDayChange(ctx)
                    Thread { Widgets.updateAll(ctx) }.start()
                    Scheduler.midnight(ctx)
                }
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    val night = Palette.isNight(ctx)
                    val sp = Prefs.sp(ctx)
                    if (sp.getBoolean("last_night", !night) != night) {
                        sp.edit().putBoolean("last_night", night).apply()
                        val t = HSettings(ctx).theme
                        if (t == ThemeMode.AUTO || t == ThemeMode.MONET) Thread { Widgets.updateAll(ctx) }.start()
                    }
                }
                else -> schedule(Kind.TOGGLES)
            }
        }
    }

    private val settingsObserver = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = schedule(Kind.TOGGLES)
    }

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            Prefs.sp(applicationContext).edit().putBoolean("torch_on", enabled).apply()
            schedule(Kind.TOGGLES, Kind.SHORTCUTS, Kind.SHORTCUTS_MINI)
        }
    }

    private val wallpaper = WallpaperManager.OnColorsChangedListener { _, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) {
            Palette.refreshWallpaper(applicationContext)
            if (HSettings(applicationContext).theme == ThemeMode.GLASS) Thread { Widgets.updateAll(applicationContext) }.start()
        }
    }

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list ?: emptyList()) }

    private val mediaCb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() {
            pick(MediaControl.controllers(applicationContext))
        }
    }

    private fun pick(list: List<MediaController>) {
        val best = MediaControl.best(list)
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(mediaCb)
            controller = best
            best?.registerCallback(mediaCb, main)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        if (c == null) {
            Media.save(applicationContext, null)
            schedule(Kind.MUSIC)
            return
        }
        val md = c.metadata
        val art: Bitmap? = md?.let {
            it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }?.let { Gfx.fit(it, 360) }
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val app = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(c.packageName, 0)).toString() } catch (e: Exception) { c.packageName }
        val st = c.playbackState
        if (title.isBlank() && st == null) {
            Media.save(applicationContext, null)
        } else {
            Media.save(
                applicationContext,
                NowPlaying(title.ifBlank { app }, artist, app, c.packageName, st?.state == PlaybackState.STATE_PLAYING, st?.position ?: 0,
                    md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0, art),
            )
        }
        schedule(Kind.MUSIC)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (registered) return
        registered = true
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction("android.bluetooth.adapter.action.STATE_CHANGED")
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
        for (uri in listOf(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            Settings.Global.getUriFor("mobile_data"),
        )) contentResolver.registerContentObserver(uri, false, settingsObserver)
        try { (getSystemService(CAMERA_SERVICE) as CameraManager).registerTorchCallback(torch, main) } catch (e: Exception) {}
        try { WallpaperManager.getInstance(this).addOnColorsChangedListener(wallpaper, main) } catch (e: Exception) {}
        try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            msm.addOnActiveSessionsChangedListener(sessions, ComponentName(this, LiveService::class.java), main)
            pick(msm.getActiveSessions(ComponentName(this, LiveService::class.java)))
        } catch (e: Exception) {}
        Prefs.sp(this).edit().putBoolean("live", true).apply()
        schedule(*Kind.entries.toTypedArray())
    }

    override fun onListenerDisconnected() {
        cleanup()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (!registered) return
        registered = false
        try { unregisterReceiver(receiver) } catch (e: Exception) {}
        try { contentResolver.unregisterContentObserver(settingsObserver) } catch (e: Exception) {}
        try { (getSystemService(CAMERA_SERVICE) as CameraManager).unregisterTorchCallback(torch) } catch (e: Exception) {}
        try { WallpaperManager.getInstance(this).removeOnColorsChangedListener(wallpaper) } catch (e: Exception) {}
        try { (getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager).removeOnActiveSessionsChangedListener(sessions) } catch (e: Exception) {}
        controller?.unregisterCallback(mediaCb)
        controller = null
    }
}
