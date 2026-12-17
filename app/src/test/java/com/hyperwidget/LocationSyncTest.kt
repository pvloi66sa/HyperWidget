package com.hyperwidget

import android.content.Context
import android.location.Location
import androidx.test.core.app.ApplicationProvider
import com.hyperwidget.core.Prefs
import com.hyperwidget.data.LocationSync
import com.hyperwidget.data.WeatherRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationSyncTest {
    private fun loc(lat: Double, lon: Double) = Location("test").apply { latitude = lat; longitude = lon; time = System.currentTimeMillis() }

    @Test
    fun followsRealMovesOnly() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Prefs.sp(ctx).edit().putBoolean("gps", true).apply()
        // Hoàn Kiếm, Hà Nội
        assertEquals(LocationSync.Result.MOVED, LocationSync.accept(ctx, loc(21.0285, 105.8542)))
        // ~500 m away: same place, no weather refetch needed
        assertEquals(LocationSync.Result.SAME, LocationSync.accept(ctx, loc(21.0320, 105.8580)))
        // Hải Phòng, ~100 km: moved
        assertEquals(LocationSync.Result.MOVED, LocationSync.accept(ctx, loc(20.8449, 106.6881)))
        val p = WeatherRepo.place(ctx)
        assertEquals(20.8449, p.lat, 0.001)
        assertTrue(LocationSync.lastFix(ctx) > 0)
    }
}
