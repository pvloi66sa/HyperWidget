package com.hyperwidget

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.widget.RemoteViews

object Prefs {
    fun sp(ctx: Context): SharedPreferences = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
}

/**
 * Màu cho một lần vẽ widget.
 * Với giao diện Tự động trên Android 12+, [night] chứa bộ màu tối và launcher tự đổi
 * sáng/tối theo hệ thống mà không cần app chạy.
 */
class Palette(
    val ink: Int,      // chữ chính
    val mute: Int,     // chữ phụ
    val acc: Int,      // màu nhấn
    val bg: Int,       // drawable nền
    val today: Int,    // drawable ô "hôm nay"
    private val night: Palette? = null
) {
    fun text(rv: RemoteViews, id: Int, pick: (Palette) -> Int) = set(rv, id, "setTextColor", pick)

    /** Tô màu icon thời tiết theo màu chữ chính. */
    fun tint(rv: RemoteViews, id: Int) = set(rv, id, "setColorFilter") { it.ink }

    private fun set(rv: RemoteViews, id: Int, method: String, pick: (Palette) -> Int) {
        val n = night
        if (n != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) rv.setColorInt(id, method, pick(this), pick(n))
        else rv.setInt(id, method, pick(this))
    }
}

/**
 * Hệ màu theo Apple Human Interface Guidelines:
 * label / secondaryLabel và các system color cho Light & Dark.
 */
object Style {
    const val LIGHT = 0
    const val DARK = 1
    const val GLASS = 2
    const val AUTO = 3

    /** Thứ tự hiển thị trong app → giá trị lưu. */
    val THEMES = listOf("Tự động" to AUTO, "Sáng" to LIGHT, "Tối" to DARK, "Kính" to GLASS)

    val ACC_LIGHT = intArrayOf(0xFFFF3B30.toInt(), 0xFF007AFF.toInt(), 0xFF34C759.toInt(), 0xFFAF52DE.toInt(), 0xFFFF9500.toInt())
    val ACC_DARK = intArrayOf(0xFFFF453A.toInt(), 0xFF0A84FF.toInt(), 0xFF30D158.toInt(), 0xFFBF5AF2.toInt(), 0xFFFF9F0A.toInt())
    private val TODAY = intArrayOf(R.drawable.today_0, R.drawable.today_1, R.drawable.today_2, R.drawable.today_3, R.drawable.today_4)

    fun theme(sp: SharedPreferences) = sp.getInt("theme", AUTO).coerceIn(LIGHT, AUTO)
    fun accent(sp: SharedPreferences) = sp.getInt("acc", 0).coerceIn(0, ACC_LIGHT.size - 1)

    fun palette(ctx: Context): Palette {
        val sp = Prefs.sp(ctx)
        val a = accent(sp)
        val light = Palette(0xFF000000.toInt(), 0x993C3C43.toInt(), ACC_LIGHT[a], R.drawable.bg_light, TODAY[a])
        val dark = Palette(0xFFFFFFFF.toInt(), 0x99EBEBF5.toInt(), ACC_DARK[a], R.drawable.bg_dark, TODAY[a])
        return when (theme(sp)) {
            LIGHT -> light
            DARK -> dark
            GLASS -> Palette(0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), ACC_DARK[a], R.drawable.bg_glass, TODAY[a])
            else -> when {
                // Nền bg_auto có bản drawable-night: launcher tự chọn theo chế độ hiện tại.
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    Palette(light.ink, light.mute, light.acc, R.drawable.bg_auto, TODAY[a], night = dark)
                isNight(ctx) -> dark
                else -> light
            }
        }
    }

    fun isNight(ctx: Context) =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}
