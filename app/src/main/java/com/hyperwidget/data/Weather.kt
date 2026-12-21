package com.hyperwidget.data

import android.content.Context
import com.hyperwidget.R
import com.hyperwidget.core.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class Hour(
    val time: Long, val temp: Double, val code: Int, val pop: Int, val day: Boolean,
    val feels: Double = temp, val hum: Int = -1, val wind: Double = -1.0, val rain: Double = 0.0,
)
data class Day(val time: Long, val code: Int, val max: Double, val min: Double, val pop: Int, val sunrise: Long, val sunset: Long, val uv: Double)

data class Wx(
    val place: String,
    val fetched: Long,
    val temp: Double,
    val feels: Double,
    val code: Int,
    val isDay: Boolean,
    val humidity: Int,
    val wind: Double,
    val windDir: Int,
    val hours: List<Hour>,
    val days: List<Day>,
    val aqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    /** How the forecast was made, e.g. "5 mô hình" or "ECMWF". */
    val source: String = "",
    /** Latest measurement from a nearby weather station, if one was used. */
    val obs: Obs? = null,
) {
    val today: Day? get() = days.firstOrNull()

    /** Minutes since the data was downloaded. */
    fun ageMin(now: Long = System.currentTimeMillis()): Long = (now - fetched) / 60_000

    /** Hourly entries from the current hour onwards; the current hour shows the current conditions. */
    fun upcoming(now: Long = System.currentTimeMillis()): List<Hour> {
        val list = hours.filter { (it.time + 3600) * 1000 > now }
        val first = list.firstOrNull() ?: return list
        if (first.time * 1000 > now || now - fetched > 3 * 3_600_000L) return list
        return listOf(first.copy(temp = temp, code = code, day = isDay)) + list.drop(1)
    }

    /**
     * The forecast as it applies right now. "Current" values were true when downloaded; when the
     * download is older than half an hour they are taken from the hourly forecast for this moment
     * instead, and days and hours that are already over are dropped, so a missed refresh never
     * shows yesterday as "today" or a morning temperature in the evening.
     */
    fun live(now: Long = System.currentTimeMillis()): Wx {
        val ds = days.filter { (it.time + 86_400) * 1000 > now }
        if (now - fetched < 30 * 60_000L) return if (ds.size == days.size) this else copy(days = ds)
        val i = hours.indexOfLast { it.time * 1000 <= now }
        if (i < 0 || now - hours[i].time * 1000 > 3 * 3_600_000L) return copy(days = ds)
        val a = hours[i]
        val b = hours.getOrNull(i + 1)
        val k = if (b == null) 0.0 else ((now / 1000.0 - a.time) / (b.time - a.time)).coerceIn(0.0, 1.0)
        fun mix(x: Double, y: Double?) = if (y == null) x else x + (y - x) * k
        val near = if (b != null && k > 0.5) b else a
        val d = ds.firstOrNull()
        val day = if (d != null && d.sunrise > 0 && d.sunset > 0) now / 1000 in d.sunrise until d.sunset else near.day
        return copy(
            temp = mix(a.temp, b?.temp), feels = mix(a.feels, b?.feels), code = near.code, isDay = day,
            humidity = if (near.hum >= 0) near.hum else humidity, wind = if (near.wind >= 0) near.wind else wind,
            days = ds, obs = null,
        )
    }

    fun toJson(): String = JSONObject().apply {
        put("place", place); put("fetched", fetched); put("temp", temp); put("feels", feels); put("code", code)
        put("isDay", isDay); put("hum", humidity); put("wind", wind); put("windDir", windDir)
        put("aqi", aqi ?: -1); put("pm25", pm25 ?: -1.0); put("pm10", pm10 ?: -1.0)
        put("src", source)
        obs?.let { o -> put("obs", JSONObject().put("st", o.station).put("km", o.km).put("t", o.time).put("temp", o.temp).put("code", o.code ?: -1)) }
        put("hours", JSONArray().apply { hours.forEach { put(JSONArray(listOf(it.time, it.temp, it.code, it.pop, if (it.day) 1 else 0, it.feels, it.hum, it.wind, it.rain))) } })
        put("days", JSONArray().apply { days.forEach { put(JSONArray(listOf(it.time, it.code, it.max, it.min, it.pop, it.sunrise, it.sunset, it.uv))) } })
    }.toString()

    companion object {
        fun fromJson(s: String): Wx? = try {
            val j = JSONObject(s)
            val hs = j.getJSONArray("hours")
            val ds = j.getJSONArray("days")
            Wx(
                j.getString("place"), j.getLong("fetched"), j.getDouble("temp"), j.getDouble("feels"), j.getInt("code"),
                j.getBoolean("isDay"), j.getInt("hum"), j.getDouble("wind"), j.getInt("windDir"),
                (0 until hs.length()).map { i ->
                    hs.getJSONArray(i).let {
                        Hour(
                            it.getLong(0), it.getDouble(1), it.getInt(2), it.getInt(3), it.getInt(4) == 1,
                            it.optDouble(5, it.getDouble(1)), it.optInt(6, -1), it.optDouble(7, -1.0), it.optDouble(8, 0.0),
                        )
                    }
                },
                (0 until ds.length()).map { i -> ds.getJSONArray(i).let { Day(it.getLong(0), it.getInt(1), it.getDouble(2), it.getDouble(3), it.getInt(4), it.getLong(5), it.getLong(6), it.getDouble(7)) } },
                j.getInt("aqi").takeIf { it >= 0 }, j.getDouble("pm25").takeIf { it >= 0 }, j.getDouble("pm10").takeIf { it >= 0 },
                j.optString("src", ""),
                j.optJSONObject("obs")?.let { o -> Obs(o.getString("st"), o.getInt("km"), o.getLong("t"), o.getDouble("temp"), o.optInt("code", -1).takeIf { it >= 0 }) },
            )
        } catch (e: Exception) {
            null
        }
    }
}

data class Place(val name: String, val lat: Double, val lon: Double, val detail: String = "")

/** A weather station reading: [time] in epoch seconds, [code] a WMO weather code when the report names one. */
data class Obs(val station: String, val km: Int, val time: Long, val temp: Double, val code: Int?)

/** WMO weather code → Vietnamese text, icon and sky. */
object WxCode {
    fun text(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Nắng nhẹ"
        2 -> "Có mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55 -> "Mưa phùn"
        56, 57 -> "Mưa phùn lạnh"
        61 -> "Mưa nhỏ"
        63 -> "Mưa vừa"
        65 -> "Mưa to"
        66, 67 -> "Mưa băng"
        71, 73, 75, 77 -> "Có tuyết"
        80 -> "Mưa rào nhẹ"
        81 -> "Mưa rào"
        82 -> "Mưa rất to"
        85, 86 -> "Mưa tuyết"
        95 -> "Có dông"
        96, 99 -> "Dông, mưa đá"
        else -> "Có mây"
    }

    fun icon(code: Int, day: Boolean): Int = when (code) {
        0 -> if (day) R.drawable.wx_clear_day else R.drawable.wx_clear_night
        1, 2 -> if (day) R.drawable.wx_partly_day else R.drawable.wx_partly_night
        3 -> R.drawable.wx_cloudy
        45, 48 -> R.drawable.wx_fog
        51, 53, 55, 56, 57 -> R.drawable.wx_drizzle
        61, 63, 65, 66, 67 -> R.drawable.wx_rain
        80, 81, 82 -> if (day) R.drawable.wx_shower else R.drawable.wx_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.wx_snow
        95, 96, 99 -> R.drawable.wx_storm
        else -> R.drawable.wx_cloudy
    }

    fun sky(code: Int, day: Boolean): Int = when (code) {
        0, 1 -> if (day) R.drawable.sky_clear_day else R.drawable.sky_clear_night
        2, 3 -> if (day) R.drawable.sky_cloudy_day else R.drawable.sky_cloudy_night
        45, 48 -> R.drawable.sky_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> if (day) R.drawable.sky_rain else R.drawable.sky_cloudy_night
        71, 73, 75, 77, 85, 86 -> R.drawable.sky_snow
        95, 96, 99 -> R.drawable.sky_storm
        else -> if (day) R.drawable.sky_cloudy_day else R.drawable.sky_cloudy_night
    }

    fun aqiText(v: Int): String = when {
        v <= 50 -> "Tốt"
        v <= 100 -> "Trung bình"
        v <= 150 -> "Kém"
        v <= 200 -> "Xấu"
        v <= 300 -> "Rất xấu"
        else -> "Nguy hại"
    }

    fun aqiAdvice(v: Int): String = when {
        v <= 50 -> "Không khí trong lành, thoải mái ra ngoài"
        v <= 100 -> "Người nhạy cảm nên hạn chế ở ngoài lâu"
        v <= 150 -> "Nên đeo khẩu trang khi ra ngoài"
        v <= 200 -> "Hạn chế ra ngoài, đóng cửa sổ"
        else -> "Ở trong nhà, dùng máy lọc không khí"
    }

    fun uvText(uv: Double): String = when {
        uv < 3 -> "Thấp"
        uv < 6 -> "Trung bình"
        uv < 8 -> "Cao"
        uv < 11 -> "Rất cao"
        else -> "Cực cao"
    }
}

object WeatherRepo {
    val CITIES = listOf(
        Place("Hà Nội", 21.0285, 105.8542), Place("TP. Hồ Chí Minh", 10.8231, 106.6297),
        Place("Đà Nẵng", 16.0544, 108.2022), Place("Hải Phòng", 20.8449, 106.6881),
        Place("Cần Thơ", 10.0452, 105.7469), Place("Huế", 16.4637, 107.5909),
        Place("Nha Trang", 12.2388, 109.1967), Place("Đà Lạt", 11.9404, 108.4583),
        Place("Vũng Tàu", 10.3460, 107.0843), Place("Quy Nhơn", 13.7765, 109.2237),
        Place("Vinh", 18.6796, 105.6813), Place("Thanh Hóa", 19.8075, 105.7764),
        Place("Hạ Long", 20.9599, 107.0425), Place("Buôn Ma Thuột", 12.6667, 108.0500),
        Place("Biên Hòa", 10.9574, 106.8427), Place("Thủ Dầu Một", 10.9804, 106.6519),
        Place("Phú Quốc", 10.2899, 103.9840), Place("Sa Pa", 22.3364, 103.8438),
        Place("Thái Nguyên", 21.5942, 105.8482), Place("Nam Định", 20.4388, 106.1621),
        Place("Pleiku", 13.9833, 108.0000), Place("Long Xuyên", 10.3864, 105.4352),
        Place("Rạch Giá", 10.0125, 105.0809), Place("Cà Mau", 9.1769, 105.1524),
    )

    private const val KEY = "wx_cache"

    /** The saved forecast exactly as downloaded. */
    fun stored(ctx: Context): Wx? = Prefs.sp(ctx).getString(KEY, null)?.let { Wx.fromJson(it) }

    /** The saved forecast brought up to the present moment (see [Wx.live]). */
    fun cached(ctx: Context): Wx? = stored(ctx)?.live()

    fun save(ctx: Context, wx: Wx) = Prefs.sp(ctx).edit().putString(KEY, wx.toJson()).apply()

    fun place(ctx: Context): Place {
        val sp = Prefs.sp(ctx)
        if (sp.getBoolean("gps", false) && sp.contains("glat")) {
            return Place(sp.getString("gname", null) ?: "Vị trí của bạn", sp.getFloat("glat", 0f).toDouble(), sp.getFloat("glon", 0f).toDouble())
        }
        if (sp.contains("plat")) {
            return Place(sp.getString("pname", "") ?: "", sp.getFloat("plat", 0f).toDouble(), sp.getFloat("plon", 0f).toDouble())
        }
        return CITIES[sp.getInt("city", 0).coerceIn(0, CITIES.size - 1)]
    }

    fun setPlace(ctx: Context, p: Place) {
        Prefs.sp(ctx).edit().putBoolean("gps", false).putString("pname", p.name)
            .putFloat("plat", p.lat.toFloat()).putFloat("plon", p.lon.toFloat()).apply()
    }

    fun isStale(ctx: Context, minutes: Int): Boolean {
        val w = stored(ctx) ?: return true
        return System.currentTimeMillis() - w.fetched > minutes * 60_000L
    }

    private const val UA = "HyperWidget/2 (Android)"

    private fun get(url: String): String = get(url, UA)

    fun parseForecast(text: String, place: String, aqiText: String?): Wx {
        val j = JSONObject(text)
        val cur = j.getJSONObject("current")
        val h = j.getJSONObject("hourly")
        val d = j.getJSONObject("daily")
        val ht = h.getJSONArray("time")
        val hours = (0 until ht.length()).map { i ->
            Hour(
                ht.getLong(i), h.getJSONArray("temperature_2m").optDouble(i, 0.0), h.getJSONArray("weather_code").optInt(i, 0),
                h.getJSONArray("precipitation_probability").optInt(i, 0), h.getJSONArray("is_day").optInt(i, 1) == 1,
            )
        }
        val dt = d.getJSONArray("time")
        val days = (0 until dt.length()).map { i ->
            Day(
                dt.getLong(i), d.getJSONArray("weather_code").optInt(i, 0), d.getJSONArray("temperature_2m_max").optDouble(i, 0.0),
                d.getJSONArray("temperature_2m_min").optDouble(i, 0.0), d.getJSONArray("precipitation_probability_max").optInt(i, 0),
                d.getJSONArray("sunrise").optLong(i, 0), d.getJSONArray("sunset").optLong(i, 0), d.getJSONArray("uv_index_max").optDouble(i, 0.0),
            )
        }
        var aqi: Int? = null
        var pm25: Double? = null
        var pm10: Double? = null
        if (aqiText != null) try {
            val a = JSONObject(aqiText).getJSONObject("current")
            aqi = a.optInt("us_aqi", -1).takeIf { it >= 0 }
            pm25 = a.optDouble("pm2_5", -1.0).takeIf { it >= 0 }
            pm10 = a.optDouble("pm10", -1.0).takeIf { it >= 0 }
        } catch (e: Exception) {
        }
        return Wx(
            place, System.currentTimeMillis(), cur.optDouble("temperature_2m", 0.0), cur.optDouble("apparent_temperature", 0.0),
            cur.optInt("weather_code", 0), cur.optInt("is_day", 1) == 1, cur.optInt("relative_humidity_2m", 0),
            cur.optDouble("wind_speed_10m", 0.0), cur.optInt("wind_direction_10m", 0), hours, days, aqi, pm25, pm10,
        )
    }

    private class Fail(val code: Int) : Exception("HTTP $code")

    private fun get(url: String, ua: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 12000
        conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", ua)
        try {
            if (conn.responseCode !in 200..299) throw Fail(conn.responseCode)
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private const val UA_MET = "HyperWidget/2.8 github.com/pvloi66sa/HyperWidget"

    /** Runs [block] on its own thread; the result is read with [Task.get]. */
    private class Task<T>(block: () -> T) {
        @Volatile private var value: Result<T>? = null
        private val th = Thread { value = runCatching(block) }.apply { start() }
        fun get(): Result<T> { th.join(40_000); return value ?: Result.failure(IllegalStateException("timeout")) }
    }

    /**
     * Downloads the forecast from every source at once and merges them:
     * Open-Meteo (several models in one request), MET Norway, air quality, and the nearest
     * airport station. Any source may fail; one forecast source is enough. When Open-Meteo
     * refuses with "too many requests" (shared mobile IPs hit its free limit) it is rested for an hour.
     */
    fun refresh(ctx: Context): Wx? {
        val sp = Prefs.sp(ctx)
        val s = com.hyperwidget.core.Settings(ctx)
        val p = place(ctx)
        val now = System.currentTimeMillis()
        val src = s.weatherSource
        val omRested = now < sp.getLong("om_rest", 0)
        val useOm = src != "metno" && !omRested
        // MET Norway is the backup for Open-Meteo (and the only source in its own mode)
        val useMet = src == "metno" || omRested
        val near = if (s.weatherStation) Stations.near(p.lat, p.lon) else emptyList()
        val om = if (useOm) Task {
            val models = if (src == "ecmwf") listOf("ecmwf_ifs025") else OpenMeteo.MODELS.keys
            try {
                OpenMeteo.parse(get(OpenMeteo.url(p.lat, p.lon, models), UA))
            } catch (e: Fail) {
                if (e.code == 400) OpenMeteo.parse(get(OpenMeteo.url(p.lat, p.lon, null), UA)) else throw e
            }
        } else null
        val met = if (useMet) Task { MetNo.parse(get(MetNo.url(p.lat, p.lon), UA_MET)) } else null
        val aq = Task { get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${f4(p.lat)}&longitude=${f4(p.lon)}&current=us_aqi,pm2_5,pm10", UA) }
        val station = if (near.isNotEmpty()) Task { Stations.parse(get(Stations.url(near.take(3).map { it.first.id }), UA), near, now) } else null

        val members = ArrayList<Member>()
        val errors = ArrayList<String>()
        if (omRested && src != "metno") errors += "Open-Meteo đang quá tải, tạm dùng MET Norway"
        om?.get()?.onSuccess { members += it }?.onFailure {
            if ((it as? Fail)?.code == 429) sp.edit().putLong("om_rest", now + 3_600_000).apply()
            errors += "Open-Meteo: " + (if ((it as? Fail)?.code == 429) "quá tải (429)" else it.javaClass.simpleName)
        }
        met?.get()?.onSuccess { members += it }?.onFailure { errors += "MET Norway: " + it.javaClass.simpleName }
        // every mode falls back to the other source rather than showing nothing
        if (members.isEmpty() && src != "metno" && !omRested) {
            runCatching { MetNo.parse(get(MetNo.url(p.lat, p.lon), UA_MET)) }
                .onSuccess { members += it; errors += "đang dùng MET Norway" }
                .onFailure { errors += "MET Norway: " + it.javaClass.simpleName }
        }
        if (members.isEmpty() && src == "metno" && !omRested) runCatching { OpenMeteo.parse(get(OpenMeteo.url(p.lat, p.lon, null), UA)) }.onSuccess { members += it }
        if (members.isEmpty()) {
            sp.edit().putString("wx_err", errors.joinToString("; ").ifEmpty { "Không tải được dự báo" }).apply()
            return null
        }
        val air = aq.get().getOrNull()?.let { t ->
            runCatching {
                val a = JSONObject(t).getJSONObject("current")
                Triple(a.optInt("us_aqi", -1).takeIf { it >= 0 }, a.optDouble("pm2_5", -1.0).takeIf { it >= 0 }, a.optDouble("pm10", -1.0).takeIf { it >= 0 })
            }.getOrNull()
        } ?: stored(ctx)?.takeIf { now - it.fetched < 6 * 3_600_000L }?.let { Triple(it.aqi, it.pm25, it.pm10) } ?: Triple(null, null, null)
        val st = station?.get()?.getOrNull()
        return try {
            val wx = Blend.build(p.name, p.lat, p.lon, members, now, st?.second, st?.first?.elev ?: Double.NaN, air)
            save(ctx, wx)
            sp.edit().putLong("wx_ok", now).putString("wx_err", errors.joinToString("; ")).apply()
            wx
        } catch (e: Exception) {
            sp.edit().putString("wx_err", e.javaClass.simpleName + ": " + e.message).apply()
            null
        }
    }

    /** City search (Open-Meteo geocoding, Vietnamese names). */
    fun search(q: String): List<Place> = try {
        val t = get("https://geocoding-api.open-meteo.com/v1/search?count=12&language=vi&format=json&name=" + URLEncoder.encode(q, "UTF-8"))
        val arr = JSONObject(t).optJSONArray("results") ?: JSONArray()
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Place(
                o.getString("name"), o.getDouble("latitude"), o.getDouble("longitude"),
                listOfNotNull(o.optString("admin1").takeIf { it.isNotBlank() }, o.optString("country").takeIf { it.isNotBlank() }).joinToString(", "),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** Plausible demo data so previews look alive before the first fetch. */
    fun sample(): Wx {
        val now = System.currentTimeMillis() / 1000 / 3600 * 3600
        val temps = listOf(27.0, 28.0, 29.5, 30.0, 29.0, 27.5, 26.0, 25.0, 24.5, 24.0, 23.5, 23.0)
        val codes = listOf(1, 1, 2, 2, 3, 80, 61, 3, 2, 1, 0, 0)
        val hours = temps.indices.map {
            Hour(now + it * 3600L, temps[it], codes[it], listOf(0, 0, 10, 20, 40, 70, 60, 30, 10, 0, 0, 0)[it], it < 6, rain = listOf(0.0, 0.0, 0.0, 0.0, 0.0, 1.8, 0.6)[it.coerceAtMost(6)])
        }
        val off = java.util.TimeZone.getDefault().getOffset(now * 1000) / 1000
        val day0 = (now + off) / 86400 * 86400 - off
        val days = listOf(
            Day(day0, 80, 31.0, 23.0, 70, day0 + 22800, day0 + 63600, 9.0), Day(day0 + 86400, 2, 30.0, 22.0, 20, 0, 0, 8.0),
            Day(day0 + 172800, 61, 27.0, 22.0, 80, 0, 0, 5.0), Day(day0 + 259200, 95, 26.0, 21.0, 90, 0, 0, 4.0),
            Day(day0 + 345600, 3, 28.0, 21.0, 30, 0, 0, 7.0), Day(day0 + 432000, 1, 30.0, 22.0, 10, 0, 0, 9.0),
            Day(day0 + 518400, 0, 32.0, 24.0, 0, 0, 0, 10.0),
        )
        return Wx(
            "Hà Nội", System.currentTimeMillis(), 28.0, 31.0, 1, true, 72, 9.0, 120, hours, days, 68, 21.4, 35.0,
            "Open-Meteo · ECMWF · ICON · GFS · UKMO", Obs("Nội Bài", 22, now - 1200, 28.0, 1),
        )
    }
}
