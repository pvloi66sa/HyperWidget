package com.hyperwidget.data

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import com.hyperwidget.core.Prefs
import com.hyperwidget.service.Scheduler
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Keeps the weather location current, also while the app is closed:
 *  - an active fix on every scheduled refresh (needs "Allow all the time" on Android 10+),
 *  - passive updates for free whenever another app (Maps, Grab…) gets a fix,
 *  - a short active fix when the app is opened.
 * The stored place is what WeatherRepo reads (glat/glon/gname).
 */
object LocationSync {
    enum class Result { MOVED, SAME, FAILED }

    /** Weather follows the device when it has moved at least this far. */
    private const val MOVE_METERS = 2_000f

    fun foreground(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun background(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun enabled(ctx: Context) = Prefs.sp(ctx).getBoolean("gps", false)
    fun lastFix(ctx: Context): Long = Prefs.sp(ctx).getLong("gtime", 0)

    private fun stored(ctx: Context): Location? {
        val sp = Prefs.sp(ctx)
        if (!sp.contains("glat")) return null
        return Location("stored").apply { latitude = sp.getFloat("glat", 0f).toDouble(); longitude = sp.getFloat("glon", 0f).toDouble() }
    }

    private fun bestCached(lm: LocationManager): Location? {
        var best: Location? = null
        for (p in lm.getProviders(true)) {
            val l = try { lm.getLastKnownLocation(p) } catch (e: Exception) { null } ?: continue
            if (best == null || l.time > best.time + 120_000 || (l.time > best.time - 120_000 && l.accuracy < best.accuracy)) best = l
        }
        return best
    }

    /**
     * Blocking; call off the main thread. Reuses a cached fix younger than [maxAgeMs],
     * otherwise asks for a fresh one (network first, then GPS) for up to 20 s.
     */
    fun update(ctx: Context, maxAgeMs: Long): Result {
        if (!foreground(ctx)) return Result.FAILED
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best = bestCached(lm)
        if (best == null || System.currentTimeMillis() - best.time > maxAgeMs) {
            val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .filter { try { lm.isProviderEnabled(it) } catch (e: Exception) { false } }
            for (provider in providers) {
                val fresh = current(ctx, lm, provider) ?: continue
                best = fresh
                break
            }
        }
        val l = best ?: return Result.FAILED
        return accept(ctx, l)
    }

    private fun current(ctx: Context, lm: LocationManager, provider: String): Location? {
        val latch = CountDownLatch(1)
        var out: Location? = null
        return try {
            lm.getCurrentLocation(provider, CancellationSignal(), ctx.mainExecutor) { l -> out = l; latch.countDown() }
            latch.await(20, TimeUnit.SECONDS)
            out
        } catch (e: Exception) {
            null
        }
    }

    /** Store [l] as the weather place. Returns MOVED when it is meaningfully far from the last one. */
    fun accept(ctx: Context, l: Location): Result {
        val prev = stored(ctx)
        val dist = prev?.distanceTo(l) ?: Float.MAX_VALUE
        val sp = Prefs.sp(ctx)
        val e = sp.edit().putFloat("glat", l.latitude.toFloat()).putFloat("glon", l.longitude.toFloat())
            .putLong("gtime", if (l.time > 0) l.time else System.currentTimeMillis())
        // Name the place again only after a real move (geocoding costs a network call).
        if (dist > 1_000f || sp.getString("gname", null).isNullOrBlank()) e.putString("gname", placeName(ctx, l))
        e.apply()
        return if (dist >= MOVE_METERS) Result.MOVED else Result.SAME
    }

    @Suppress("DEPRECATION")
    private fun placeName(ctx: Context, l: Location): String {
        try {
            if (Geocoder.isPresent()) {
                val a = Geocoder(ctx, Locale("vi")).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()
                val n = listOfNotNull(a?.subAdminArea ?: a?.locality ?: a?.subLocality, a?.adminArea).distinct().joinToString(", ")
                if (n.isNotBlank()) return n
            }
        } catch (e: Exception) {
        }
        return String.format(Locale.US, "%.2f, %.2f", l.latitude, l.longitude)
    }

    private fun passiveIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 31, Intent(ctx, LocationReceiver::class.java),
        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Free location updates piggy-backing on other apps; needs background permission to arrive while closed. */
    fun registerPassive(ctx: Context) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!enabled(ctx) || !foreground(ctx)) {
            try { lm.removeUpdates(passiveIntent(ctx)) } catch (e: Exception) {}
            return
        }
        try {
            lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 10 * 60_000L, 1_000f, passiveIntent(ctx))
        } catch (e: Exception) {
        }
    }
}

/** Receives passive location fixes; refreshes weather when the phone has moved. */
class LocationReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        @Suppress("DEPRECATION")
        val l: Location = intent.getParcelableExtra(LocationManager.KEY_LOCATION_CHANGED) ?: return
        if (!LocationSync.enabled(ctx)) return
        val pending = goAsync()
        Thread {
            try {
                if (LocationSync.accept(ctx, l) == LocationSync.Result.MOVED) Scheduler.weatherNow(ctx)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
