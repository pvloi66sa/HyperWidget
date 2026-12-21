package com.hyperwidget

import com.hyperwidget.data.Blend
import com.hyperwidget.data.Day
import com.hyperwidget.data.Hour
import com.hyperwidget.data.Member
import com.hyperwidget.data.MetNo
import com.hyperwidget.data.Obs
import com.hyperwidget.data.OpenMeteo
import com.hyperwidget.data.Pt
import com.hyperwidget.data.Stations
import com.hyperwidget.data.SunCalc
import com.hyperwidget.data.Wx
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Forecast sources and the merge, checked with real responses saved from MET Norway and aviationweather.gov. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ForecastTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name).readText()

    /** 2026-12-20 16:00 UTC, when the saved responses were taken. */
    private val t0 = 1797782400L
    private val hanoi = 21.0285 to 105.8542

    @Test
    fun metNoParses() {
        val m = MetNo.parse(res("metno_noibai.json"))
        val first = m.pts[t0]!!
        assertEquals(12.5, first.temp, 0.01)
        assertEquals(3.5 * 3.6, first.wind, 0.01)
        assertEquals(3, first.code) // "cloudy"
        assertEquals(6.0, m.elevation, 0.01)
        // hourly for ~2.5 days, then 6-hour blocks spread over their hours: no gaps
        val ts = m.pts.keys.sorted()
        assertTrue(ts.zipWithNext().all { (a, b) -> b - a == 3600L })
        assertTrue(ts.last() - ts.first() > 8 * 86400)
    }

    @Test
    fun metSymbols() {
        assertEquals(95, MetNo.code("rainandthunder"))
        assertEquals(63, MetNo.code("heavyrain"))
        assertEquals(81, MetNo.code("lightrainshowers_day"))
        assertEquals(1, MetNo.code("fair_night"))
        assertEquals(45, MetNo.code("fog"))
    }

    @Test
    fun nearestStationReport() {
        val near = Stations.near(hanoi.first, hanoi.second)
        assertEquals("VVNB", near.first().first.id)
        val (st, obs) = Stations.parse(res("metar_vn.json"), near, t0 * 1000 + 20 * 60_000)!!
        assertEquals("Nội Bài", st.name)
        assertEquals(14.0, obs.temp, 0.01)
        assertEquals(0, obs.code) // CAVOK
        assertTrue(obs.km in 18..24)
        // too old: nothing
        assertNull(Stations.parse(res("metar_vn.json"), near, t0 * 1000 + 5 * 3_600_000))
        // Huế is far from Hà Nội
        assertTrue(Stations.near(16.4637, 107.5909).first().first.id == "VVPB")
        val hue = Stations.parse(res("metar_vn.json"), Stations.near(16.4637, 107.5909), t0 * 1000)!!
        assertEquals(61, hue.second.code) // "-RA" light rain
    }

    @Test
    fun metarCodes() {
        assertEquals(61, Stations.code("-RA", null))
        assertEquals(63, Stations.code("RA BR", null))
        assertEquals(82, Stations.code("+SHRA", null))
        assertEquals(95, Stations.code("TSRA", null))
        assertEquals(45, Stations.code("FG", null))
        val bkn = JSONArray().put(JSONObject().put("cover", "FEW")).put(JSONObject().put("cover", "BKN"))
        assertEquals(2, Stations.code(null, bkn))
        assertEquals(3, Stations.code("VCSH", JSONArray().put(JSONObject().put("cover", "OVC"))))
        assertNull(Stations.code(null, JSONArray()))
    }

    /** An Open-Meteo answer for several models: each variable once per model, suffixed. */
    private fun multiModel(): String {
        val n = 48
        val start = t0 - 23 * 3600 // local midnight in UTC+7
        val h = JSONObject().put("time", JSONArray((0 until n).map { start + it * 3600L }))
        for ((suf, bias) in listOf("ecmwf_ifs025" to 0.0, "gfs_seamless" to 1.0, "icon_seamless" to -0.5)) {
            h.put("temperature_2m_$suf", JSONArray((0 until n).map { 15.0 + bias + it % 24 / 4.0 }))
            h.put("precipitation_$suf", JSONArray((0 until n).map { if (suf == "gfs_seamless" && it == 20) 3.0 else 0.0 }))
            h.put("cloud_cover_$suf", JSONArray((0 until n).map { 30 }))
            h.put("weather_code_$suf", JSONArray((0 until n).map { if (suf == "gfs_seamless" && it == 20) 63 else 1 }))
            h.put("relative_humidity_2m_$suf", JSONArray((0 until n).map { 60 }))
            h.put("wind_speed_10m_$suf", JSONArray((0 until n).map { 8.0 }))
            h.put("wind_direction_10m_$suf", JSONArray((0 until n).map { 90 }))
            h.put("apparent_temperature_$suf", JSONArray((0 until n).map { 14.0 + bias }))
            h.put("precipitation_probability_$suf", JSONArray((0 until n).map { JSONObject.NULL }))
        }
        // a model that has no data here comes back as nulls and must be ignored
        h.put("temperature_2m_ukmo_seamless", JSONArray((0 until n).map { JSONObject.NULL }))
        val d = JSONObject().put("time", JSONArray(listOf(start, start + 86400)))
            .put("sunrise_ecmwf_ifs025", JSONArray(listOf(start + 23 * 1800, start + 86400 + 23 * 1800)))
            .put("sunset_ecmwf_ifs025", JSONArray(listOf(start + 62 * 1800, start + 86400 + 62 * 1800)))
            .put("uv_index_max_ecmwf_ifs025", JSONArray(listOf(5.0, 6.0)))
        return JSONObject().put("utc_offset_seconds", 25200).put("elevation", 12.0).put("hourly", h).put("daily", d).toString()
    }

    @Test
    fun openMeteoModels() {
        val ms = OpenMeteo.parse(multiModel())
        assertEquals(listOf("ECMWF", "GFS", "ICON"), ms.map { it.name })
        assertEquals(25200, ms[0].utcOffset)
        assertEquals(5.0, ms[0].uv.values.min(), 0.01)
        // the single-model form keeps working
        val single = OpenMeteo.parse(
            """{"utc_offset_seconds":25200,"hourly":{"time":[1797325200,1797328800],"temperature_2m":[24.3,25.0],"weather_code":[2,3]}}""",
        )
        assertEquals(1, single.size)
        assertEquals(24.3, single[0].pts[1797325200L]!!.temp, 0.01)
    }

    @Test
    fun blendUsesMedianAndConsensus() {
        val ms = OpenMeteo.parse(multiModel())
        val w = Blend.build("Hà Nội", hanoi.first, hanoi.second, ms, t0 * 1000)
        // median of 15+x, 16+x, 14.5+x at 23:00 local (hour 23 → +5.75)
        assertEquals(20.75, w.temp, 0.01)
        // one model of three wanted 3 mm of rain at 20:00: the day is not called rainy
        assertTrue(w.days.isNotEmpty())
        assertEquals(t0 - 23 * 3600, w.days[0].time)
        assertEquals(1, w.days[0].code)
        assertEquals("ECMWF · GFS · ICON", w.source)
    }

    private fun member(name: String, rain: List<Double>, code: Int = 61, temp: Double = 25.0): Member {
        val pts = LinkedHashMap<Long, Pt>()
        for (i in rain.indices) {
            val t = t0 - 3600 + i * 3600L
            pts[t] = Pt(t).apply { this.temp = temp; this.rain = rain[i]; this.code = if (rain[i] >= 0.1) code else 2; cloud = 60.0 }
        }
        return Member(name, pts, utcOffset = 25200)
    }

    @Test
    fun rainStrengthFollowsAmount() {
        // three models agree on ~1–2 mm/h: that is light rain, whatever a model calls it
        val ms = listOf(member("A", List(6) { 1.2 }, 65), member("B", List(6) { 1.5 }, 65), member("C", List(6) { 0.8 }, 63))
        val w = Blend.build("Huế", 16.46, 107.59, ms, t0 * 1000)
        assertEquals(61, w.code)
        // only one of three: dry
        val dry = listOf(member("A", List(6) { 3.0 }), member("B", List(6) { 0.0 }), member("C", List(6) { 0.0 }))
        assertTrue(Blend.build("Huế", 16.46, 107.59, dry, t0 * 1000).code in 0..3)
    }

    @Test
    fun stationCorrectsAndFades() {
        val ms = listOf(member("A", List(30) { 0.0 }, temp = 12.5))
        val obs = Obs("Nội Bài", 21, t0, 14.0, 0)
        val w = Blend.build("Hà Nội", hanoi.first, hanoi.second, ms, t0 * 1000 + 10 * 60_000, obs, 6.0)
        val weight = 1 - (21 - 10) / 80.0
        assertEquals(12.5 + 1.5 * weight, w.temp, 0.05)
        // CAVOK only rules out low cloud: the models' cloud cover (60%) stays
        assertEquals(2, w.code)
        assertNotNull(w.obs)
        val later = w.hours.first { it.time == t0 + 12 * 3600 }
        assertTrue(later.temp - 12.5 < 0.25 * 1.5)
    }

    @Test
    fun stationFarBelowIsIgnored() {
        val pts = member("A", List(30) { 0.0 }, temp = 16.0).pts
        val ms = listOf(Member("A", pts, elevation = 1500.0, utcOffset = 25200))
        val w = Blend.build("Đà Lạt", 11.94, 108.46, ms, t0 * 1000, Obs("Liên Khương", 23, t0, 22.0, 2), 962.0)
        assertEquals(16.0, w.temp, 0.01)
        assertNull(w.obs)
    }

    @Test
    fun stationRainOverridesModelsNow() {
        // models: dry now, rain in 1–2 hours; the station reports light rain already
        val rain = listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val ms = listOf(member("A", rain), member("B", rain), member("C", rain))
        val w = Blend.build("Huế", 16.46, 107.59, ms, t0 * 1000 + 10 * 60_000, Obs("Phú Bài", 14, t0, 18.0, 61), 15.0)
        assertEquals(61, w.code)
        assertTrue(w.hours[0].pop >= 80)
        // and the other way round: the models want rain, the station is dry
        val wet = listOf(member("A", List(6) { 1.0 }), member("B", List(6) { 1.0 }), member("C", List(6) { 1.0 }))
        val d = Blend.build("Đà Nẵng", 16.05, 108.2, wet, t0 * 1000 + 10 * 60_000, Obs("Đà Nẵng", 1, t0, 21.0, 2), 7.0)
        assertTrue(d.code in 0..3)
        assertTrue(d.hours[1].pop < d.hours[3].pop)
    }

    @Test
    fun sunTimesHanoi() {
        // 21 Dec 2026, local noon in UTC+7
        val noon = 1797829200L + 5 * 3600 // 2026-12-21 05:00 UTC = 12:00 local
        val (rise, set) = SunCalc.times(noon, hanoi.first, hanoi.second)!!
        val riseLocal = ((rise + 25200) % 86400) / 60.0
        val setLocal = ((set + 25200) % 86400) / 60.0
        assertTrue("sunrise $riseLocal", abs(riseLocal - (6 * 60 + 32)) < 8)
        assertTrue("sunset $setLocal", abs(setLocal - (17 * 60 + 20)) < 8)
    }

    @Test
    fun liveViewOfOldData() {
        val start = t0 - 23 * 3600
        val hours = (0 until 48).map { Hour(start + it * 3600L, 10.0 + it, if (it < 30) 2 else 61, 10, true) }
        val days = listOf(Day(start - 86400, 3, 20.0, 10.0, 0, 0, 0, 3.0), Day(start, 2, 25.0, 12.0, 0, 0, 0, 4.0), Day(start + 86400, 61, 22.0, 15.0, 80, 0, 0, 2.0))
        // downloaded at 20:00 local, looked at 23:30
        val fetched = (t0 - 3 * 3600) * 1000
        val w = Wx("Hà Nội", fetched, 99.0, 99.0, 0, false, 50, 5.0, 0, hours, days, null, null, null)
        val live = w.live(t0 * 1000 + 30 * 60_000)
        assertEquals(10.0 + 23.5, live.temp, 0.01)
        assertEquals(start, live.days.first().time) // yesterday is gone
        assertEquals(w, w.live(fetched + 5 * 60_000).copy(days = w.days)) // fresh data untouched
    }

    /** A real answer for the five models the app asks for (Hà Nội, 21 Dec 2026). */
    @Test
    fun realOpenMeteoModels() {
        val text = res("openmeteo_hanoi_models.json")
        val ms = OpenMeteo.parse(text)
        assertEquals(listOf("Open-Meteo", "ECMWF", "ICON", "GFS", "UKMO"), ms.map { it.name })
        assertEquals(listOf(true, false, false, false, false), ms.map { it.lead })
        // ICON and UKMO stop sooner: their empty hours are left out, not read as 0 °C
        assertTrue(ms.all { m -> m.pts.values.all { !it.temp.isNaN() && it.temp > -5 } })
        assertTrue(ms.first { it.name == "UKMO" }.pts.size < ms.first { it.name == "ECMWF" }.pts.size)
        assertTrue(ms.all { it.sun.isNotEmpty() })
        // only best_match and GFS publish a UV index here
        assertEquals(listOf("Open-Meteo", "GFS"), ms.filter { it.uv.isNotEmpty() }.map { it.name })
        val start = ms[0].pts.keys.min()
        val w = Blend.build("Hà Nội", hanoi.first, hanoi.second, ms, (start + 9 * 3600) * 1000)
        assertEquals(7, w.days.size)
        assertEquals("Open-Meteo · ECMWF · ICON · GFS · UKMO", w.source)
        assertTrue(w.days.all { it.sunrise > it.time && it.sunset > it.sunrise && it.uv > 0 })
        // the temperature is best_match's own
        val best = JSONObject(text).getJSONObject("hourly")
        val i = (0 until best.getJSONArray("time").length()).first { best.getJSONArray("time").getLong(it) == start + 9 * 3600 }
        assertEquals(best.getJSONArray("temperature_2m_best_match").getDouble(i), w.temp, 0.01)
    }

    @Test
    fun leadGivesTemperatureOthersVoteOnRain() {
        val lead = member("L", List(6) { 0.0 }, temp = 20.0).let { Member("L", it.pts, utcOffset = 25200, lead = true) }
        val wet = listOf(member("A", List(6) { 1.0 }, temp = 25.0), member("B", List(6) { 1.2 }, temp = 26.0), member("C", List(6) { 0.0 }, temp = 24.0))
        val w = Blend.build("Huế", 16.46, 107.59, listOf(lead) + wet, t0 * 1000)
        assertEquals(20.0, w.temp, 0.01)
        assertEquals(61, w.code) // two of three voters see rain; the lead's dry hour does not count
        // with no voters the lead decides everything
        assertTrue(Blend.build("Huế", 16.46, 107.59, listOf(lead), t0 * 1000).code in 0..3)
    }
}
