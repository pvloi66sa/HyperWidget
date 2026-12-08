package com.hyperwidget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class City(val name: String, val lat: Double, val lon: Double)

object Weather {
    val CITIES = listOf(
        City("Hà Nội", 21.0285, 105.8542), City("TP. Hồ Chí Minh", 10.8231, 106.6297),
        City("Đà Nẵng", 16.0544, 108.2022), City("Huế", 16.4637, 107.5909),
        City("Hải Phòng", 20.8449, 106.6881), City("Cần Thơ", 10.0452, 105.7469),
        City("Nha Trang", 12.2388, 109.1967), City("Đà Lạt", 11.9404, 108.4583),
        City("Vinh", 18.6796, 105.6813), City("Quy Nhơn", 13.7820, 109.2192)
    )

    /** Icon vector + mô tả theo mã WMO của Open-Meteo; ban đêm dùng trăng thay mặt trời. */
    fun describe(code: Int, day: Boolean = true): Pair<Int, String> = when (code) {
        0 -> (if (day) R.drawable.ic_wx_sun else R.drawable.ic_wx_moon) to "Trời quang"
        1 -> (if (day) R.drawable.ic_wx_cloud_sun else R.drawable.ic_wx_cloud_moon) to "Ít mây"
        2 -> (if (day) R.drawable.ic_wx_cloud_sun else R.drawable.ic_wx_cloud_moon) to "Có mây"
        3 -> R.drawable.ic_wx_cloud to "Nhiều mây"
        45, 48 -> R.drawable.ic_wx_fog to "Sương mù"
        in 51..57 -> R.drawable.ic_wx_drizzle to "Mưa phùn"
        in 61..67 -> R.drawable.ic_wx_rain to "Mưa"
        in 71..77, 85, 86 -> R.drawable.ic_wx_snow to "Tuyết"
        in 80..82 -> R.drawable.ic_wx_rain to "Mưa rào"
        in 95..99 -> R.drawable.ic_wx_storm to "Dông"
        else -> R.drawable.ic_wx_cloud_sun to "Có mây"
    }

    fun place(ctx: Context): String {
        val sp = Prefs.sp(ctx)
        return if (sp.getBoolean("gps", false)) {
            val n = sp.getString("gname", null)?.substringBefore(",")?.trim().orEmpty()
            if (n.isEmpty() || n.first().isDigit()) "Vị trí của tôi" else n
        } else CITIES[sp.getInt("city", 0).coerceIn(0, CITIES.size - 1)].name
    }

    /** Gọi Open-Meteo và lưu cache. Trả về true nếu thành công. Chạy trên luồng nền. */
    fun refresh(ctx: Context): Boolean {
        val sp = Prefs.sp(ctx)
        val useGps = sp.getBoolean("gps", false)
        if (useGps) followLocation(ctx)
        val c = CITIES[sp.getInt("city", 0).coerceIn(0, CITIES.size - 1)]
        val lat = if (useGps && sp.contains("glat")) sp.getFloat("glat", 0f).toDouble() else c.lat
        val lon = if (useGps && sp.contains("glon")) sp.getFloat("glon", 0f).toDouble() else c.lon
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=1",
            lat, lon
        )
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val cur = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            sp.edit()
                .putInt("t", Math.round(cur.getDouble("temperature_2m")).toInt())
                .putInt("code", cur.getInt("weather_code"))
                .putBoolean("day", cur.optInt("is_day", 1) == 1)
                .putInt("hi", Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)).toInt())
                .putInt("lo", Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)).toInt())
                .putInt("rain", d.getJSONArray("precipitation_probability_max").optInt(0))
                .putLong("ts", System.currentTimeMillis())
                .apply()
            true
        } catch (e: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Khi bật GPS: lấy vị trí gần nhất mà hệ thống đã có sẵn (không bật GPS, không tốn pin).
     * Chỉ dò lại tên địa danh khi đã di chuyển hơn 3 km.
     */
    private fun followLocation(ctx: Context) {
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = bestLastKnown(lm) ?: return
        val sp = Prefs.sp(ctx)
        val old = Location("").apply {
            latitude = sp.getFloat("glat", 0f).toDouble()
            longitude = sp.getFloat("glon", 0f).toDouble()
        }
        if (sp.contains("glat") && l.distanceTo(old) < 3000) return
        sp.edit().putFloat("glat", l.latitude.toFloat()).putFloat("glon", l.longitude.toFloat()).apply()
        geocode(ctx, l)?.let { sp.edit().putString("gname", it).apply() }
    }

    fun bestLastKnown(lm: LocationManager): Location? {
        var best: Location? = null
        for (p in lm.getProviders(true)) {
            val l = try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null } ?: continue
            if (best == null || l.time > best.time + 120_000 || (l.time >= best.time - 120_000 && l.accuracy < best.accuracy)) best = l
        }
        return best
    }

    @Suppress("DEPRECATION")
    fun geocode(ctx: Context, l: Location): String? = try {
        if (!Geocoder.isPresent()) null
        else Geocoder(ctx, Locale("vi")).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()?.let { a ->
            listOfNotNull(a.subAdminArea ?: a.locality, a.adminArea).distinct().joinToString(", ").ifEmpty { null }
        }
    } catch (e: Exception) {
        null
    }
}
