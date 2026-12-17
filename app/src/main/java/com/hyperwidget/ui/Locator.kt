package com.hyperwidget.ui

import android.content.Context
import com.hyperwidget.data.LocationSync

/** UI-side shortcut to [LocationSync]. */
object Locator {
    fun granted(ctx: Context) = LocationSync.foreground(ctx)

    /** Blocking; call off the main thread. Takes a fix at most 5 minutes old. */
    fun locate(ctx: Context, then: () -> Unit = {}): Boolean {
        val ok = LocationSync.update(ctx, 5 * 60_000L) != LocationSync.Result.FAILED
        if (ok) {
            com.hyperwidget.core.Prefs.sp(ctx).edit().putBoolean("gps", true).apply()
            LocationSync.registerPassive(ctx)
            then()
        }
        return ok
    }
}
