package com.hyperwidget

import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.Wx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Parses responses shaped like Open-Meteo's (timeformat=unixtime). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherParseTest {
    private val forecast = """
        {"latitude":21.0,"longitude":105.875,"utc_offset_seconds":25200,"timezone":"Asia/Bangkok",
         "current_units":{"time":"unixtime","temperature_2m":"°C"},
         "current":{"time":1797325200,"interval":900,"temperature_2m":24.3,"relative_humidity_2m":71,"apparent_temperature":25.1,"is_day":1,"weather_code":2,"wind_speed_10m":7.4,"wind_direction_10m":95},
         "hourly":{"time":[1797325200,1797328800,1797332400],"temperature_2m":[24.3,25.0,25.6],"weather_code":[2,3,61],"precipitation_probability":[5,10,40],"is_day":[1,1,1]},
         "daily":{"time":[1797267600,1797354000],"weather_code":[61,3],"temperature_2m_max":[26.4,25.1],"temperature_2m_min":[18.2,17.9],
                  "sunrise":[1797292800,1797379200],"sunset":[1797332400,1797418800],"uv_index_max":[5.1,4.8],"precipitation_probability_max":[40,20]}}
    """.trimIndent()
    private val air = """{"current":{"time":1797325200,"interval":3600,"us_aqi":87,"pm2_5":29.4,"pm10":41.0}}"""

    @Test
    fun parseAndRoundTrip() {
        val w = WeatherRepo.parseForecast(forecast, "Hà Nội", air)
        assertEquals(24.3, w.temp, 0.01)
        assertEquals(2, w.code)
        assertEquals(3, w.hours.size)
        assertEquals(2, w.days.size)
        assertEquals(26.4, w.days[0].max, 0.01)
        assertEquals(87, w.aqi)
        val back = Wx.fromJson(w.toJson())
        assertNotNull(back)
        assertEquals(w.hours, back!!.hours)
        assertEquals(w.days, back.days)
        assertEquals(29.4, back.pm25!!, 0.01)
    }

    @Test
    fun missingAirQualityIsFine() {
        val w = WeatherRepo.parseForecast(forecast, "Hà Nội", null)
        assertEquals(null, w.aqi)
    }
}
