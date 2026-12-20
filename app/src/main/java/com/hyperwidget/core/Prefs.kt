package com.hyperwidget.core

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val FILE = "cfg"
    fun sp(ctx: Context): SharedPreferences = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun store(ctx: Context, name: String): SharedPreferences = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
}

enum class ThemeMode(val label: String, val hint: String) {
    GLASS("Kính mờ", "Trong suốt, chữ hợp với hình nền"),
    LIGHT("Sáng", "Nền trắng tinh tế"),
    DARK("Tối", "Nền đen sang trọng"),
    AUTO("Tự động", "Theo chế độ sáng/tối"),
    MONET("Màu hình nền", "Phối màu từ hình nền"),
}

/** User-tunable look & behaviour shared by every widget. */
class Settings(private val ctx: Context) {
    private val sp = Prefs.sp(ctx)

    var theme: ThemeMode
        get() = ThemeMode.entries.getOrElse(sp.getInt("theme_mode", 0)) { ThemeMode.GLASS }
        set(v) = sp.edit().putInt("theme_mode", v.ordinal).apply()
    var opacity: Int
        get() = sp.getInt("opacity", 100)
        set(v) = sp.edit().putInt("opacity", v.coerceIn(0, 100)).apply()
    var accent: Int
        get() = sp.getInt("accent_idx", 0)
        set(v) = sp.edit().putInt("accent_idx", v).apply()
    /** 0 = follow system, 1 = 24h, 2 = 12h */
    var clockFormat: Int
        get() = sp.getInt("clock_fmt", 0)
        set(v) = sp.edit().putInt("clock_fmt", v).apply()
    var fahrenheit: Boolean
        get() = sp.getBoolean("unit_f", false)
        set(v) = sp.edit().putBoolean("unit_f", v).apply()
    var weekStartsSunday: Boolean
        get() = sp.getBoolean("week_sun", false)
        set(v) = sp.edit().putBoolean("week_sun", v).apply()
    var weatherFx: Boolean
        get() = sp.getBoolean("wx_fx", true)
        set(v) = sp.edit().putBoolean("wx_fx", v).apply()
    var skyBackground: Boolean
        get() = sp.getBoolean("sky_bg", true)
        set(v) = sp.edit().putBoolean("sky_bg", v).apply()
    var calendarLunar: Boolean
        get() = sp.getBoolean("cal_lunar", true)
        set(v) = sp.edit().putBoolean("cal_lunar", v).apply()
    /** "auto" blends several models, "ecmwf" uses ECMWF alone, "metno" MET Norway alone. */
    var weatherSource: String
        get() = sp.getString("wx_src", "auto") ?: "auto"
        set(v) = sp.edit().putString("wx_src", v).apply()
    /** Correct the first hours toward the nearest airport station's measurement. */
    var weatherStation: Boolean
        get() = sp.getBoolean("wx_station", true)
        set(v) = sp.edit().putBoolean("wx_station", v).apply()
    var weatherInterval: Int
        get() = sp.getInt("wx_interval", 60)
        set(v) = sp.edit().putInt("wx_interval", v).apply()
    var showSeconds: Boolean
        get() = sp.getBoolean("analog_sec", true)
        set(v) = sp.edit().putBoolean("analog_sec", v).apply()
    var calendarOffset: Int
        get() = sp.getInt("cal_off", 0)
        set(v) = sp.edit().putInt("cal_off", v).apply()
    var calendarOffsetMini: Int
        get() = sp.getInt("cal_off_mini", 0)
        set(v) = sp.edit().putInt("cal_off_mini", v).apply()
}
