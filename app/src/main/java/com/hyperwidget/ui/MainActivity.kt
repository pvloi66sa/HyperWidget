package com.hyperwidget.ui

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Settings
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.service.Scheduler
import com.hyperwidget.widget.Widgets

class MainActivity : ComponentActivity() {
    /** Bumped whenever settings or data change, so previews and lists recompose. */
    val version = mutableIntStateOf(0)
    val tab = mutableIntStateOf(0)
    val sub = mutableStateOf<String?>(null)

    private val main = Handler(Looper.getMainLooper())
    private val pushWidgets = Runnable { Thread { Widgets.updateAll(applicationContext) }.start() }

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        version.intValue++
        main.removeCallbacks(pushWidgets)
        main.postDelayed(pushWidgets, 500)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        route(intent)
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(listener)
        Prefs.store(this, "data").registerOnSharedPreferenceChangeListener(listener)
        Scheduler.ensure(this)
        Thread {
            Palette.refreshWallpaper(this)
            Scheduler.checkDayChange(this)
            // Opening the app always allows a foreground fix: follow the phone if it moved.
            val loc = com.hyperwidget.data.LocationSync
            val moved = loc.enabled(this) && System.currentTimeMillis() - loc.lastFix(this) > 10 * 60_000 &&
                loc.update(this, 10 * 60_000L) == com.hyperwidget.data.LocationSync.Result.MOVED
            if (moved || WeatherRepo.isStale(this, Settings(this).weatherInterval)) WeatherRepo.refresh(this)
            runOnUiThread { bump() }
        }.start()
        setContent { HyperTheme { HyperApp(this) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        route(intent)
    }

    override fun onResume() {
        super.onResume()
        version.intValue++
        main.removeCallbacks(pushWidgets)
        main.postDelayed(pushWidgets, 300)
    }

    override fun onDestroy() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(listener)
        Prefs.store(this, "data").unregisterOnSharedPreferenceChangeListener(listener)
        super.onDestroy()
    }

    private fun route(i: Intent?) {
        when (val s = i?.data?.pathSegments?.firstOrNull() ?: i?.data?.host?.takeIf { it != "app" }) {
            null, "home" -> {}
            "calendar", "lich" -> { tab.intValue = 1; sub.value = null }
            "countdown" -> { tab.intValue = 3; sub.value = "countdown:" + (i?.data?.pathSegments?.getOrNull(1) ?: "0") }
            "style" -> { tab.intValue = 2; sub.value = null }
            "settings", "permissions" -> { tab.intValue = 4; sub.value = null }
            else -> { tab.intValue = 3; sub.value = s }
        }
    }

    fun bump() { version.intValue++ }
}
