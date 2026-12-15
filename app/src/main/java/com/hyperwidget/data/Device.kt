package com.hyperwidget.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import com.hyperwidget.core.Prefs
import java.util.Calendar

data class BatteryInfo(
    val level: Int,
    val charging: Boolean,
    val full: Boolean,
    val plug: String?,
    val tempC: Double,
    val health: String,
    val voltage: Double,
    val chargeLeftMs: Long,
)

data class Mem(val used: Long, val total: Long) {
    val fraction: Float get() = if (total > 0) used.toFloat() / total else 0f
}

data class AppUse(val pkg: String, val label: String, val ms: Long, val icon: Bitmap?)
data class UsageInfo(val totalMs: Long, val apps: List<AppUse>, val mobile: Long?, val wifi: Long?, val opens: Int)

object Device {
    fun battery(ctx: Context): BatteryInfo {
        val i: Intent? = try { ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) } catch (e: Exception) { null }
        val level = i?.let {
            val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val s = it.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (l >= 0 && s > 0) l * 100 / s else null
        } ?: (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plug = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "Sạc nhanh"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Sạc không dây"
            else -> null
        }
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Tốt"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Quá nóng"
            BatteryManager.BATTERY_HEALTH_COLD -> "Quá lạnh"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Hỏng"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Quá áp"
            else -> "Bình thường"
        }
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val left = try { bm.computeChargeTimeRemaining() } catch (e: Exception) { -1L }
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || (plugged != 0 && status != BatteryManager.BATTERY_STATUS_DISCHARGING)
        return BatteryInfo(
            level.coerceIn(0, 100), charging, status == BatteryManager.BATTERY_STATUS_FULL || (plugged != 0 && level >= 100), plug,
            (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0, health,
            (i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000.0, left,
        )
    }

    fun ram(ctx: Context): Mem {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return Mem(mi.totalMem - mi.availMem, mi.totalMem)
    }

    /** Marketing-size total (e.g. 256 GB) to match what the phone box says. */
    fun storage(): Mem {
        return try {
            val st = StatFs(Environment.getDataDirectory().path)
            val avail = st.availableBytes
            val raw = st.totalBytes
            val gb = 1_000_000_000L
            val sizes = longArrayOf(16, 32, 64, 128, 256, 512, 1024, 2048)
            val total = sizes.map { it * gb }.firstOrNull { it >= raw } ?: raw
            Mem(total - avail, total)
        } catch (e: Exception) {
            Mem(0, 1)
        }
    }

    /** Pretty RAM size: 7.6 GB of usable RAM is an "8 GB" phone. */
    fun ramMarketing(total: Long): Int {
        val gb = total / 1_000_000_000.0
        return intArrayOf(2, 3, 4, 6, 8, 12, 16, 18, 24, 32).firstOrNull { it >= gb } ?: gb.toInt()
    }

    fun uptime(): Long = SystemClock.elapsedRealtime()

    // ---------- toggle states
    fun torch(ctx: Context) = Prefs.sp(ctx).getBoolean("torch_on", false)
    fun wifi(ctx: Context) = try { (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled } catch (e: Exception) { false }
    fun bluetooth(ctx: Context) = try { (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true } catch (e: Exception) { false }
    fun mobileData(ctx: Context) = try { (ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).isDataEnabled } catch (e: Exception) { false }
    fun ringer(ctx: Context) = (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode
    fun dnd(ctx: Context) = (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).currentInterruptionFilter.let {
        it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }
    fun dndAccess(ctx: Context) = (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted
    fun rotation(ctx: Context) = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    fun autoBrightness(ctx: Context) = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    fun airplane(ctx: Context) = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    fun location(ctx: Context) = try { (ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled } catch (e: Exception) { false }

    // ---------- usage
    fun usageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    }

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun usage(ctx: Context, iconPx: Int = 96): UsageInfo? {
        if (!usageAccess(ctx)) return null
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val start = startOfDay()
        val now = System.currentTimeMillis()
        val pm = ctx.packageManager
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        val skip = setOf(home, "com.android.systemui", "com.miui.home", "com.mi.android.globallauncher", ctx.packageName)
        val open = HashMap<String, Long>()
        val total = HashMap<String, Long>()
        var opens = 0
        val ev = usm.queryEvents(start, now)
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            val p = e.packageName ?: continue
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> { if (!open.containsKey(p)) open[p] = e.timeStamp }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> open.remove(p)?.let { s -> total[p] = (total[p] ?: 0) + (e.timeStamp - s) }
                UsageEvents.Event.KEYGUARD_HIDDEN -> opens++
            }
        }
        // apps still in foreground: count only the most recent one, until now
        open.maxByOrNull { it.value }?.let { (p, s) -> total[p] = (total[p] ?: 0) + (now - s) }
        val list = total.filter { it.key !in skip && it.value > 30_000 }.entries.sortedByDescending { it.value }
        val apps = list.take(3).map { (p, ms) ->
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (x: Exception) { p.substringAfterLast('.') }
            val icon = try {
                val d = pm.getApplicationIcon(p)
                Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888).also { b ->
                    d.setBounds(0, 0, iconPx, iconPx); d.draw(Canvas(b))
                }
            } catch (x: Exception) { null }
            AppUse(p, label, ms, icon)
        }
        return UsageInfo(list.sumOf { it.value }, apps, netBytes(ctx, ConnectivityManager.TYPE_MOBILE, start, now), netBytes(ctx, ConnectivityManager.TYPE_WIFI, start, now), opens)
    }

    @Suppress("DEPRECATION")
    private fun netBytes(ctx: Context, type: Int, start: Long, end: Long): Long? = try {
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val b: NetworkStats.Bucket = nsm.querySummaryForDevice(type, null, start, end)
        b.rxBytes + b.txBytes
    } catch (e: Exception) {
        null
    }

    fun appIcon(ctx: Context, pkg: String, px: Int): Bitmap? = try {
        val d = ctx.packageManager.getApplicationIcon(pkg)
        Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, px, px); d.draw(Canvas(b)) }
    } catch (e: Exception) {
        null
    }

    fun installed(ctx: Context, pkg: String) = try { ctx.packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
}
