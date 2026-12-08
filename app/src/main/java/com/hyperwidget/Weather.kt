package com.hyperwidget

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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

    /** Thành phố đang chọn: một trong [CITIES], hoặc thành phố tìm được (city = -1). */
    fun selectedCity(sp: SharedPreferences): City {
        val i = sp.getInt("city", 0)
        if (i < 0 && sp.contains("clat")) {
            return City(sp.getString("cname", null) ?: "?", sp.getFloat("clat", 0f).toDouble(), sp.getFloat("clon", 0f).toDouble())
        }
        return CITIES[i.coerceIn(0, CITIES.size - 1)]
    }

    fun place(ctx: Context): String {
        val sp = Prefs.sp(ctx)
        return if (sp.getBoolean("gps", false)) {
            val n = sp.getString("gname", null)?.substringBefore(",")?.trim().orEmpty()
            if (n.isEmpty() || n.first().isDigit()) "Vị trí của tôi" else n
        } else selectedCity(sp).name.substringBefore(",")
    }

    /** Mức AQI theo cách gọi của Việt Nam. */
    fun aqiLevel(v: Int) = when {
        v <= 50 -> "Tốt"
        v <= 100 -> "Trung bình"
        v <= 150 -> "Kém"
        v <= 200 -> "Xấu"
        v <= 300 -> "Rất xấu"
        else -> "Nguy hại"
    }

    /** Tìm thành phố bất kỳ (Open-Meteo Geocoding, miễn phí). Chạy trên luồng nền. */
    fun search(query: String): List<City> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val j = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=10&language=vi&format=json") ?: return emptyList())
        val arr = j.optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val parts = listOfNotNull(
                o.optString("name").ifEmpty { null },
                o.optString("admin1").ifEmpty { null },
                o.optString("country").takeIf { it.isNotEmpty() && o.optString("country_code") != "VN" }
            ).distinct()
            City(parts.joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }

    private fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Gọi Open-Meteo (thời tiết + chất lượng không khí) và lưu cache. Chạy trên luồng nền. */
    fun refresh(ctx: Context): Boolean {
        val sp = Prefs.sp(ctx)
        val useGps = sp.getBoolean("gps", false)
        if (useGps) followLocation(ctx)
        val c = selectedCity(sp)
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
        return try {
            val j = JSONObject(get(url) ?: return false)
            val cur = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            val e = sp.edit()
                .putInt("t", Math.round(cur.getDouble("temperature_2m")).toInt())
                .putInt("code", cur.getInt("weather_code"))
                .putBoolean("day", cur.optInt("is_day", 1) == 1)
                .putInt("hi", Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)).toInt())
                .putInt("lo", Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)).toInt())
                .putInt("rain", d.getJSONArray("precipitation_probability_max").optInt(0))
                .putLong("ts", System.currentTimeMillis())
            // Chất lượng không khí: lỗi thì chỉ bỏ qua phần này, không ảnh hưởng thời tiết.
            val aqiUrl = String.format(
                Locale.US,
                "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.4f&longitude=%.4f&current=us_aqi",
                lat, lon
            )
            val aqi = get(aqiUrl)?.let {
                runCatching { JSONObject(it).getJSONObject("current").getDouble("us_aqi") }.getOrNull()
            }
            if (aqi != null) e.putInt("aqi", Math.round(aqi).toInt()) else e.remove("aqi")
            e.apply()
            true
        } catch (e: Exception) {
            false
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
