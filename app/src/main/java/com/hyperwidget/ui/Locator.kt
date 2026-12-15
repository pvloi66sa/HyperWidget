package com.hyperwidget.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import com.hyperwidget.core.Prefs
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** One-shot device location → stored as the weather place (with Vietnamese place name). */
object Locator {
    fun granted(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Blocking; call off the main thread. Runs [then] after a location was stored. */
    fun locate(ctx: Context, then: () -> Unit = {}): Boolean {
        if (!granted(ctx)) return false
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        for (p in lm.getProviders(true)) {
            val l = try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null } ?: continue
            if (best == null || l.time > best.time + 600_000 || (l.time > best.time - 600_000 && l.accuracy < best.accuracy)) best = l
        }
        if (best == null || System.currentTimeMillis() - best.time > 30 * 60_000) {
            val provider = when {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                val latch = CountDownLatch(1)
                var fresh: Location? = null
                try {
                    lm.getCurrentLocation(provider, CancellationSignal(), ctx.mainExecutor) { l -> fresh = l; latch.countDown() }
                    latch.await(15, TimeUnit.SECONDS)
                } catch (e: SecurityException) {
                }
                if (fresh != null) best = fresh
            }
        }
        val l = best ?: return false
        var name = String.format(Locale.US, "%.2f, %.2f", l.latitude, l.longitude)
        try {
            @Suppress("DEPRECATION")
            val a = Geocoder(ctx, Locale("vi")).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()
            val n = listOfNotNull(a?.subAdminArea ?: a?.locality, a?.adminArea).distinct().joinToString(", ")
            if (n.isNotBlank()) name = n
        } catch (e: Exception) {
        }
        Prefs.sp(ctx).edit().putBoolean("gps", true).putFloat("glat", l.latitude.toFloat()).putFloat("glon", l.longitude.toFloat()).putString("gname", name).apply()
        then()
        return true
    }
}
