package com.hyperwidget.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One forecast hour from one model in common units (°C, %, km/h, mm). NaN or -1 means missing. */
class Pt(val t: Long) {
    var temp = Double.NaN
    var feels = Double.NaN
    var hum = Double.NaN
    var wind = Double.NaN
    var dir = Double.NaN
    var cloud = Double.NaN
    var rain = Double.NaN
    var uv = Double.NaN
    var code = -1
    var pop = -1
    /** Extremes of a longer block that starts here (MET Norway's 6-hour steps). */
    var tmax = Double.NaN
    var tmin = Double.NaN
}

/** One model run: hourly points plus what the provider knows about the place. */
class Member(
    val name: String,
    val pts: Map<Long, Pt>,
    val elevation: Double = Double.NaN,
    val utcOffset: Int? = null,
    /** Local day start (epoch s) → sunrise and sunset (epoch s). */
    val sun: Map<Long, Pair<Long, Long>> = emptyMap(),
    /** Local day start (epoch s) → maximum UV index. */
    val uv: Map<Long, Double> = emptyMap(),
    /** Gives temperature, humidity and wind when present; the other members then only vote on rain and cloud. */
    val lead: Boolean = false,
)

private fun JSONArray.num(i: Int): Double = if (isNull(i)) Double.NaN else optDouble(i, Double.NaN)

/** Open-Meteo: one request returns several global models side by side. */
object OpenMeteo {
    /**
     * Models asked for in automatic mode, with the names shown to the user. Checked against a week of
     * airport readings at Nội Bài, Đà Nẵng and Tân Sơn Nhất (Dec 2026, day-ahead forecasts):
     * Open-Meteo's own pick ("best_match") had the smallest temperature error (1.0 °C, every blend of
     * models was worse), while a majority vote of the four global models called rain right 88% of hours
     * against 75% for best_match alone (24 false alarms instead of 93). So best_match leads temperature
     * and the four vote on rain.
     */
    val MODELS = linkedMapOf(
        "best_match" to "Open-Meteo", "ecmwf_ifs025" to "ECMWF", "icon_seamless" to "ICON", "gfs_seamless" to "GFS", "ukmo_seamless" to "UKMO",
    )
    private const val HOURLY = "temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,wind_direction_10m," +
        "cloud_cover,precipitation,weather_code,precipitation_probability"

    fun url(lat: Double, lon: Double, models: Collection<String>?): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${f4(lat)}&longitude=${f4(lon)}&timezone=auto&timeformat=unixtime" +
            "&hourly=$HOURLY&daily=sunrise,sunset,uv_index_max&forecast_days=8" +
            (if (models.isNullOrEmpty()) "" else "&models=" + models.joinToString(","))

    /**
     * Reads a forecast for one or many models. With several models every variable comes back once per model,
     * suffixed with the model's name ("temperature_2m_gfs_seamless"); with one, unsuffixed.
     */
    fun parse(text: String): List<Member> {
        val j = JSONObject(text)
        if (j.optBoolean("error")) throw IllegalStateException(j.optString("reason"))
        val h = j.getJSONObject("hourly")
        val times = h.getJSONArray("time")
        val offset = if (j.has("utc_offset_seconds")) j.getInt("utc_offset_seconds") else null
        val elevation = j.optDouble("elevation", Double.NaN)
        val suffixes = h.keys().asSequence().filter { it == "temperature_2m" || it.startsWith("temperature_2m_") }
            .map { it.removePrefix("temperature_2m").removePrefix("_") }.toList()
        val daily = j.optJSONObject("daily")
        return suffixes.mapNotNull { suf ->
            fun key(v: String) = if (suf.isEmpty()) v else "${v}_$suf"
            fun arr(v: String): JSONArray? = h.optJSONArray(key(v))
            val temp = arr("temperature_2m") ?: return@mapNotNull null
            val feels = arr("apparent_temperature"); val hum = arr("relative_humidity_2m")
            val wind = arr("wind_speed_10m"); val dir = arr("wind_direction_10m"); val cloud = arr("cloud_cover")
            val rain = arr("precipitation"); val code = arr("weather_code"); val pop = arr("precipitation_probability")
            val pts = LinkedHashMap<Long, Pt>()
            for (i in 0 until times.length()) {
                val t = temp.num(i)
                if (t.isNaN()) continue
                val p = Pt(times.getLong(i))
                p.temp = t
                p.feels = feels?.num(i) ?: Double.NaN
                p.hum = hum?.num(i) ?: Double.NaN
                p.wind = wind?.num(i) ?: Double.NaN
                p.dir = dir?.num(i) ?: Double.NaN
                p.cloud = cloud?.num(i) ?: Double.NaN
                p.rain = rain?.num(i) ?: Double.NaN
                p.code = code?.num(i)?.takeIf { !it.isNaN() }?.toInt() ?: -1
                p.pop = pop?.num(i)?.takeIf { !it.isNaN() }?.roundToInt() ?: -1
                pts[p.t] = p
            }
            if (pts.isEmpty()) return@mapNotNull null
            val sun = HashMap<Long, Pair<Long, Long>>()
            val uv = HashMap<Long, Double>()
            if (daily != null) {
                val dt = daily.getJSONArray("time")
                val rise = daily.optJSONArray(key("sunrise")) ?: daily.optJSONArray("sunrise")
                val set = daily.optJSONArray(key("sunset")) ?: daily.optJSONArray("sunset")
                val u = daily.optJSONArray(key("uv_index_max")) ?: daily.optJSONArray("uv_index_max")
                for (i in 0 until dt.length()) {
                    val d = dt.getLong(i)
                    val r = rise?.num(i) ?: Double.NaN
                    val s = set?.num(i) ?: Double.NaN
                    if (!r.isNaN() && !s.isNaN() && r > 0 && s > 0) sun[d] = r.toLong() to s.toLong()
                    u?.num(i)?.takeIf { !it.isNaN() }?.let { uv[d] = it }
                }
            }
            Member(
                MODELS[suf] ?: if (suf.isEmpty()) "Open-Meteo" else suf.substringBefore('_').uppercase(Locale.ROOT),
                pts, elevation, offset, sun, uv, lead = suf.isEmpty() || suf == "best_match",
            )
        }
    }
}

/** MET Norway's Locationforecast: free, keyless, ECMWF-based, independent of Open-Meteo's limits. */
object MetNo {
    fun url(lat: Double, lon: Double) = "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=${f4(lat)}&lon=${f4(lon)}"

    /** WMO code for a MET symbol; rain strength is decided later from the amount. */
    fun code(symbol: String): Int {
        val s = symbol.substringBefore('_')
        return when {
            "thunder" in s -> 95
            "sleet" in s -> 66
            "snow" in s -> if ("showers" in s) 85 else if (s.startsWith("light")) 71 else if (s.startsWith("heavy")) 75 else 73
            "rain" in s -> if ("showers" in s) 81 else 63
            s == "fog" -> 45
            s == "cloudy" -> 3
            s == "partlycloudy" -> 2
            s == "fair" -> 1
            s == "clearsky" -> 0
            else -> 3
        }
    }

    fun parse(text: String): Member {
        val j = JSONObject(text)
        val ts = j.getJSONObject("properties").getJSONArray("timeseries")
        val elevation = j.optJSONObject("geometry")?.optJSONArray("coordinates")?.optDouble(2, Double.NaN) ?: Double.NaN
        val pts = LinkedHashMap<Long, Pt>()
        for (i in 0 until ts.length()) {
            val e = ts.getJSONObject(i)
            val t = Instant.parse(e.getString("time")).epochSecond
            val data = e.getJSONObject("data")
            val inst = data.getJSONObject("instant").getJSONObject("details")
            fun base(at: Long) = Pt(at).apply {
                temp = inst.optDouble("air_temperature", Double.NaN)
                feels = inst.optDouble("apparent_air_temperature", Double.NaN)
                hum = inst.optDouble("relative_humidity", Double.NaN)
                wind = inst.optDouble("wind_speed", Double.NaN) * 3.6
                dir = inst.optDouble("wind_from_direction", Double.NaN)
                cloud = inst.optDouble("cloud_area_fraction", Double.NaN)
                uv = inst.optDouble("ultraviolet_index_clear_sky", Double.NaN)
            }
            val n1 = data.optJSONObject("next_1_hours")
            val n6 = data.optJSONObject("next_6_hours")
            if (n1 != null) {
                val p = base(t)
                val d = n1.optJSONObject("details")
                p.rain = d?.optDouble("precipitation_amount", Double.NaN) ?: Double.NaN
                p.pop = d?.optDouble("probability_of_precipitation", Double.NaN)?.takeIf { !it.isNaN() }?.roundToInt() ?: -1
                p.code = n1.optJSONObject("summary")?.optString("symbol_code")?.let { code(it) } ?: -1
                pts[t] = p
            } else if (n6 != null) {
                // After about 2.5 days the steps are 6 hours: spread each block over its hours.
                val d = n6.optJSONObject("details")
                val next = if (i + 1 < ts.length()) ts.getJSONObject(i + 1) else null
                val nextTemp = next?.getJSONObject("data")?.getJSONObject("instant")?.getJSONObject("details")?.optDouble("air_temperature", Double.NaN) ?: Double.NaN
                val amount = d?.optDouble("precipitation_amount", Double.NaN) ?: Double.NaN
                val c = n6.optJSONObject("summary")?.optString("symbol_code")?.let { code(it) } ?: -1
                for (k in 0 until 6) {
                    val p = base(t + k * 3600L)
                    if (!nextTemp.isNaN()) p.temp += (nextTemp - p.temp) * k / 6.0
                    p.feels = Double.NaN
                    p.rain = amount / 6
                    p.code = c
                    p.pop = d?.optDouble("probability_of_precipitation", Double.NaN)?.takeIf { !it.isNaN() }?.roundToInt() ?: -1
                    if (k == 0) {
                        p.tmax = d?.optDouble("air_temperature_max", Double.NaN) ?: Double.NaN
                        p.tmin = d?.optDouble("air_temperature_min", Double.NaN) ?: Double.NaN
                    }
                    pts[p.t] = p
                }
            }
        }
        return Member("MET Norway", pts, elevation)
    }
}

/** Sunrise and sunset from the sun's position (for sources that do not give them). */
object SunCalc {
    private const val RAD = PI / 180

    /** Sunrise and sunset in epoch seconds for the day whose local noon is near [noon], or null in polar day/night. */
    fun times(noon: Long, lat: Double, lon: Double): Pair<Long, Long>? {
        val jd = noon / 86400.0 + 2440587.5
        val n = Math.ceil(jd - 2451545.0 + 0.0008)
        val jStar = n - lon / 360
        val m = (357.5291 + 0.98560028 * jStar).mod(360.0)
        val c = 1.9148 * sin(m * RAD) + 0.02 * sin(2 * m * RAD) + 0.0003 * sin(3 * m * RAD)
        val lambda = (m + c + 180 + 102.9372).mod(360.0)
        val transit = 2451545.0 + jStar + 0.0053 * sin(m * RAD) - 0.0069 * sin(2 * lambda * RAD)
        val dec = asin(sin(lambda * RAD) * sin(23.4397 * RAD))
        val cosH = (sin(-0.833 * RAD) - sin(lat * RAD) * sin(dec)) / (cos(lat * RAD) * cos(dec))
        if (cosH < -1 || cosH > 1) return null
        val h = acos(cosH) / RAD
        fun epoch(j: Double) = ((j - 2440587.5) * 86400).roundToLong()
        return epoch(transit - h / 360) to epoch(transit + h / 360)
    }

    private fun Double.roundToLong() = Math.round(this)
}

/** Airport weather stations that publish hourly reports (METAR) in Vietnam. */
object Stations {
    data class St(val id: String, val name: String, val lat: Double, val lon: Double, val elev: Double)

    val ALL = listOf(
        St("VVNB", "Nội Bài", 21.218, 105.805, 6.0), St("VVCI", "Cát Bi", 20.823, 106.727, 6.0),
        St("VVVD", "Vân Đồn", 21.118, 107.414, 8.0), St("VVPB", "Phú Bài", 16.399, 107.699, 15.0),
        St("VVDN", "Đà Nẵng", 16.044, 108.199, 7.0), St("VVCR", "Cam Ranh", 11.998, 109.219, 12.0),
        St("VVDL", "Liên Khương", 11.7506, 108.367, 962.0), St("VVTS", "Tân Sơn Nhất", 10.817, 106.667, 10.0),
        St("VVCT", "Cần Thơ", 10.085, 105.712, 6.0), St("VVPQ", "Phú Quốc", 10.169, 103.995, 8.0),
    )

    /** Stations within [maxKm], nearest first. */
    fun near(lat: Double, lon: Double, maxKm: Double = 60.0): List<Pair<St, Double>> =
        ALL.map { it to km(lat, lon, it.lat, it.lon) }.filter { it.second <= maxKm }.sortedBy { it.second }

    fun url(ids: List<String>) = "https://aviationweather.gov/api/data/metar?ids=${ids.joinToString(",")}&format=json&hours=3"

    /** The freshest report from the nearest station that sent one within [maxAgeMin]. */
    fun parse(text: String, near: List<Pair<St, Double>>, now: Long, maxAgeMin: Int = 100): Pair<St, Obs>? {
        val arr = JSONArray(text)
        val latest = HashMap<String, JSONObject>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("icaoId")
            if (latest[id]?.let { it.optLong("obsTime") >= o.optLong("obsTime") } == true) continue
            latest[id] = o
        }
        for ((st, km) in near) {
            val o = latest[st.id] ?: continue
            val t = o.optLong("obsTime")
            if (now / 1000 - t > maxAgeMin * 60 || o.isNull("temp")) continue
            return st to Obs(st.name, km.roundToInt(), t, o.getDouble("temp"), code(o.optString("wxString").takeIf { !o.isNull("wxString") }, o.optJSONArray("clouds"), o.optString("rawOb")))
        }
        return null
    }

    /** WMO code for a METAR: present weather first ("-RA", "TSRA", "FG"), else cloud cover. */
    fun code(wx: String?, clouds: JSONArray?, raw: String = ""): Int? {
        val tokens = wx?.split(' ')?.filter { it.isNotBlank() && !it.startsWith("VC") } ?: emptyList()
        for (tk in tokens) {
            val light = tk.startsWith("-"); val heavy = tk.startsWith("+")
            val w = tk.trimStart('-', '+')
            when {
                "TS" in w -> return if ("GR" in w) 96 else 95
                "SN" in w -> return if (light) 71 else if (heavy) 75 else 73
                "SHRA" in w -> return if (light) 80 else if (heavy) 82 else 81
                "RA" in w -> return if (light) 61 else if (heavy) 65 else 63
                "DZ" in w -> return if (light) 51 else if (heavy) 55 else 53
                w == "FG" || w.endsWith("FG") -> return 45
            }
        }
        if ("CAVOK" in raw || " NSC" in raw || " SKC" in raw || " CLR" in raw) return 0
        if (clouds == null || clouds.length() == 0) return null
        var worst = 0
        for (i in 0 until clouds.length()) {
            worst = maxOf(worst, when (clouds.getJSONObject(i).optString("cover")) { "FEW" -> 1; "SCT" -> 2; "BKN" -> 2; "OVC", "VV" -> 3; else -> 0 })
        }
        return worst
    }

    fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = PI / 180
        val dLat = (lat2 - lat1) * r; val dLon = (lon2 - lon1) * r
        val a = sin(dLat / 2).let { it * it } + cos(lat1 * r) * cos(lat2 * r) * sin(dLon / 2).let { it * it }
        return 6371 * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}

/**
 * Merges several models into one forecast. Temperatures, humidity and wind are the median of the
 * models (a consensus is usually closer than any single model); rain is only shown when most models
 * agree on a measurable amount, and its strength follows the amount, not each model's own label.
 */
object Blend {
    private val WET = (51..67) + (80..82) + (95..99)
    private val SNOWY = (71..77) + (85..86)

    /** Rain strength by hourly amount (WMO: light < 2.5 mm/h, heavy ≥ 7.6 mm/h). */
    private fun rainCode(mm: Double, showers: Boolean): Int = when {
        mm < 2.5 -> if (showers) 80 else 61
        mm < 7.6 -> if (showers) 81 else 63
        else -> if (showers) 82 else 65
    }

    /** A model's chance of rain: its own probability, or one estimated from its amount. */
    private fun popOf(p: Pt): Double = when {
        p.pop >= 0 -> p.pop.toDouble()
        p.rain.isNaN() -> if (p.code in WET) 60.0 else 5.0
        p.rain < 0.1 -> 5.0
        else -> 35.0 + 45.0 * (p.rain / 3.0).coerceAtMost(1.0)
    }

    private fun median(xs: List<Double>): Double {
        val v = xs.filter { !it.isNaN() }.sorted()
        if (v.isEmpty()) return Double.NaN
        return if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
    }

    class H(val t: Long) {
        var temp = 0.0; var feels = 0.0; var hum = -1; var wind = -1.0; var dir = -1; var cloud = Double.NaN
        var rain = 0.0; var pop = 0; var code = 3; var uv = Double.NaN; var tmax = Double.NaN; var tmin = Double.NaN
        /** What the sky would be without rain: from cloud cover. */
        var dry = 2
    }

    /**
     * Merges one hour. [lead], when given, supplies temperature, humidity and wind; [voters] decide rain,
     * cloud and the weather code (they are the lead itself when there is nothing else).
     */
    fun hour(t: Long, voters: List<Pt>, lead: Pt? = null): H {
        val h = H(t)
        val ps = voters.ifEmpty { listOfNotNull(lead) }
        val warm = if (lead != null) listOf(lead) else ps
        h.temp = median(warm.map { it.temp })
        h.feels = median(warm.map { it.feels }).let { if (it.isNaN()) h.temp else it }
        median(warm.map { it.hum }).takeIf { !it.isNaN() }?.let { h.hum = it.roundToInt() }
        median(warm.map { it.wind }).takeIf { !it.isNaN() }?.let { h.wind = it }
        val dirs = warm.filter { !it.dir.isNaN() }
        if (dirs.isNotEmpty()) {
            val x = dirs.sumOf { cos(it.dir * PI / 180) }; val y = dirs.sumOf { sin(it.dir * PI / 180) }
            h.dir = ((atan2(y, x) * 180 / PI + 360) % 360).roundToInt()
        }
        ps.map { it.cloud }.filter { !it.isNaN() }.takeIf { it.isNotEmpty() }?.let { h.cloud = it.average() }
        h.uv = median(ps.map { if (it.uv.isNaN()) it.uv else it.uv * (1 - 0.5 * ((if (it.cloud.isNaN()) 0.0 else it.cloud) / 100).let { c -> c * c }) })
        h.tmax = median(warm.map { it.tmax }); h.tmin = median(warm.map { it.tmin })
        val rainMed = median(ps.map { if (it.rain.isNaN()) (if (it.code in WET) 0.5 else 0.0) else it.rain })
        h.rain = if (rainMed.isNaN()) 0.0 else rainMed
        h.pop = ps.map { popOf(it) }.average().roundToInt().coerceIn(0, 100)
        val wet = ps.filter { (if (it.rain.isNaN()) it.code in WET else it.rain >= 0.15) }
        val n = ps.size
        h.dry = if (!h.cloud.isNaN()) {
            when { h.cloud < 20 -> 0; h.cloud < 45 -> 1; h.cloud < 75 -> 2; else -> 3 }
        } else {
            median(ps.map { if (it.code in 0..3) it.code.toDouble() else Double.NaN }).takeIf { !it.isNaN() }?.roundToInt() ?: 2
        }
        h.code = if (wet.size * 2 > n) {
            val codes = wet.map { it.code }
            when {
                codes.count { it in 95..99 } * 3 >= n -> 95
                codes.count { it in SNOWY } * 2 > wet.size && h.temp < 3 -> if (h.rain < 1) 71 else 73
                codes.count { it in 51..57 } * 2 > wet.size && h.rain < 1 -> if (h.rain < 0.3) 51 else 53
                else -> rainCode(h.rain, codes.count { it in 80..82 || it in 95..99 } * 2 >= wet.size)
            }
        } else if (ps.count { it.code == 45 || it.code == 48 } * 2 > n) {
            45
        } else {
            h.dry
        }
        return h
    }

    /** One representative code for a day: the weather of most of its daytime, not its worst hour. */
    fun dayCode(hs: List<H>, offset: Int): Int {
        val daytime = hs.filter { ((it.t + offset) % 86400) / 3600 in 6..20 }.ifEmpty { hs }
        val storm = daytime.count { it.code in 95..99 }
        val wet = daytime.filter { it.code in WET }
        val sum = wet.sumOf { it.rain }
        if (storm >= 1 && daytime.maxOf { it.pop } >= 50) return 95
        if (wet.isNotEmpty() && sum >= 0.5) {
            val drizzle = wet.count { it.code in 51..57 } * 2 > wet.size
            if (drizzle && sum < 5) return 53
            val showers = wet.size <= 6
            // Vietnamese daily scale: light < 16 mm, moderate 16–50, heavy 51–100, very heavy > 100
            return when {
                sum > 100 -> 82
                sum > 50 -> 65
                sum >= 16 -> if (showers) 81 else 63
                else -> if (showers) 80 else 61
            }
        }
        if (daytime.count { it.code == 45 } >= 3) return 45
        val c = daytime.map { it.cloud }.filter { !it.isNaN() }
        if (c.isEmpty()) return daytime.groupingBy { it.code }.eachCount().maxByOrNull { it.value }?.key ?: 2
        val m = c.average()
        return when { m < 20 -> 0; m < 45 -> 1; m < 75 -> 2; else -> 3 }
    }

    /**
     * Builds the forecast from [members] at [now] (ms). [obs] and [station] correct the first hours
     * toward what a nearby station measured.
     */
    fun build(
        place: String, lat: Double, lon: Double, members: List<Member>, now: Long,
        obs: Obs? = null, stationElev: Double = Double.NaN, aqi: Triple<Int?, Double?, Double?> = Triple(null, null, null),
    ): Wx {
        require(members.isNotEmpty())
        val offset = members.firstNotNullOfOrNull { it.utcOffset } ?: (TimeZone.getDefault().getOffset(now) / 1000)
        val times = members.flatMap { it.pts.keys }.toSortedSet()
        val nowS = now / 1000
        val firstDay = Math.floorDiv(nowS + offset, 86400L) * 86400 - offset
        val leader = members.firstOrNull { it.lead }
        val others = members.filter { !it.lead }
        val hs = times.filter { it >= firstDay - 3600 }.mapNotNull { t ->
            val lead = leader?.pts?.get(t)?.takeIf { !it.temp.isNaN() }
            val voters = others.mapNotNull { it.pts[t] }.filter { !it.temp.isNaN() }
            if (lead == null && voters.isEmpty()) null else hour(t, voters, lead)
        }.toMutableList()
        require(hs.isNotEmpty())

        // Correct toward the station: the measured difference fades out over the next hours.
        var corrected: Obs? = null
        if (obs != null && hs.isNotEmpty()) {
            val elev = members.map { it.elevation }.firstOrNull { !it.isNaN() } ?: Double.NaN
            val dz = if (!elev.isNaN() && !stationElev.isNaN()) elev - stationElev else 0.0
            val lapse = -0.0065 * dz
            val model = interp(hs, obs.time) { it.temp }
            // a station far below or above the place (Liên Khương for Đà Lạt) says little about it: night inversions
            if (!model.isNaN() && abs(dz) <= 250) {
                val weight = (1 - (obs.km - 10) / 80.0).coerceIn(0.35, 1.0)
                val bias = ((obs.temp + lapse - model) * weight).coerceIn(-6.0, 6.0)
                for (h in hs) {
                    if (h.t + 3600 < obs.time) continue
                    val k = exp(-((h.t - obs.time).coerceAtLeast(0)) / (6 * 3600.0))
                    h.temp += bias * k
                    h.feels += bias * k
                }
                corrected = obs
            }
        }

        val days = ArrayList<Day>()
        val byDay = hs.groupBy { Math.floorDiv(it.t + offset, 86400L) * 86400 - offset }
        for ((d, list) in byDay.toSortedMap()) {
            if (d < firstDay || (d > firstDay && list.size < 4)) continue
            val temps = list.map { it.temp } + list.map { it.tmax }.filter { !it.isNaN() } + list.map { it.tmin }.filter { !it.isNaN() }
            val sun = members.firstNotNullOfOrNull { it.sun[d] } ?: SunCalc.times(d + 12 * 3600, lat, lon) ?: (0L to 0L)
            val uv = median(members.mapNotNull { it.uv[d] }).let { u ->
                if (!u.isNaN()) u else list.map { it.uv }.filter { !it.isNaN() }.maxOrNull() ?: Double.NaN
            }
            days += Day(d, dayCode(list, offset), temps.max(), temps.min(), list.maxOf { it.pop }, sun.first, sun.second, uv)
            if (days.size == 7) break
        }
        // days without UV data borrow the nearest known day (same season, same place)
        val known = days.withIndex().filter { !it.value.uv.isNaN() }
        for (i in days.indices) {
            val u = days[i].uv.takeIf { !it.isNaN() } ?: known.minByOrNull { abs(it.index - i) }?.value?.uv ?: 0.0
            days[i] = days[i].copy(uv = (u * 10).roundToInt() / 10.0)
        }
        fun isDay(t: Long): Boolean {
            val d = days.firstOrNull { t >= it.time && t < it.time + 86400 } ?: return ((t + offset) % 86400) / 3600 in 6..17
            return if (d.sunrise > 0 && d.sunset > 0) t in d.sunrise until d.sunset else ((t + offset) % 86400) / 3600 in 6..17
        }
        val cur = hs.lastOrNull { it.t <= nowS } ?: hs.first()
        val seen = corrected?.code?.takeIf { nowS - corrected.time < 90 * 60 && corrected.km <= 40 }
        val upcoming = hs.filter { it.t + 3600 > nowS }.take(48)
        if (seen != null) {
            // What the station sees now outweighs the models for the next couple of hours.
            val seenWet = seen in WET || seen in SNOWY
            upcoming.take(3).forEachIndexed { i, h ->
                if (i == 0) {
                    // a dry report only says "no rain" and "at least this cloudy": airports do not report high cloud
                    h.code = if (seenWet || seen == 45) seen else maxOf(h.dry, seen)
                    h.pop = if (seenWet) maxOf(h.pop, 80) else minOf(h.pop, 20)
                } else if (seenWet && h.code !in WET && i == 1) {
                    h.pop = maxOf(h.pop, 55)
                    if (h.pop >= 55) h.code = seen
                } else if (!seenWet && h.code in WET) {
                    h.pop = (h.pop * (if (i == 1) 0.5 else 0.75)).roundToInt()
                    if (h.pop < 40) h.code = h.dry
                }
            }
        }
        val hours = upcoming.map { Hour(it.t, it.temp, it.code, it.pop, isDay(it.t), it.feels, it.hum, it.wind, it.rain) }
        val temp = interp(hs, nowS) { it.temp }
        val feels = interp(hs, nowS) { it.feels }
        val code = hours.firstOrNull()?.code ?: cur.code
        val source = members.joinToString(" · ") { it.name }
        return Wx(
            place, now, temp, feels, code, isDay(nowS), cur.hum.coerceAtLeast(0), cur.wind.coerceAtLeast(0.0), cur.dir.coerceAtLeast(0),
            hours, days, aqi.first, aqi.second, aqi.third, source, corrected,
        )
    }

    private fun interp(hs: List<H>, t: Long, v: (H) -> Double): Double {
        val i = hs.indexOfLast { it.t <= t }
        if (i < 0) return v(hs.first())
        val a = hs[i]; val b = hs.getOrNull(i + 1) ?: return v(a)
        val k = ((t - a.t).toDouble() / (b.t - a.t)).coerceIn(0.0, 1.0)
        return v(a) + (v(b) - v(a)) * k
    }
}

internal fun f4(x: Double) = String.format(Locale.US, "%.4f", x)
