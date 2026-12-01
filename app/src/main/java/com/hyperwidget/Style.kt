package com.hyperwidget

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    fun sp(ctx: Context): SharedPreferences = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
}

/** Màu dùng cho một lần vẽ widget. */
class Palette(
    val ink: Int,      // chữ chính
    val mute: Int,     // chữ phụ
    val acc: Int,      // màu nhấn
    val bg: Int,       // drawable nền
    val today: Int     // drawable ô "hôm nay"
)

/**
 * Hệ màu theo Apple Human Interface Guidelines:
 * label / secondaryLabel và các system color cho Light & Dark.
 */
object Style {
    const val LIGHT = 0
    const val DARK = 1
    const val GLASS = 2
    val THEMES = listOf("Sáng", "Tối", "Kính")

    val ACC_LIGHT = intArrayOf(0xFFFF3B30.toInt(), 0xFF007AFF.toInt(), 0xFF34C759.toInt(), 0xFFAF52DE.toInt(), 0xFFFF9500.toInt())
    val ACC_DARK = intArrayOf(0xFFFF453A.toInt(), 0xFF0A84FF.toInt(), 0xFF30D158.toInt(), 0xFFBF5AF2.toInt(), 0xFFFF9F0A.toInt())
    private val TODAY = intArrayOf(R.drawable.today_0, R.drawable.today_1, R.drawable.today_2, R.drawable.today_3, R.drawable.today_4)

    fun theme(sp: SharedPreferences) = sp.getInt("theme", GLASS).coerceIn(LIGHT, GLASS)
    fun accent(sp: SharedPreferences) = sp.getInt("acc", 0).coerceIn(0, ACC_LIGHT.size - 1)

    fun palette(ctx: Context): Palette {
        val sp = Prefs.sp(ctx)
        val a = accent(sp)
        return when (theme(sp)) {
            LIGHT -> Palette(0xFF000000.toInt(), 0x993C3C43.toInt(), ACC_LIGHT[a], R.drawable.bg_light, TODAY[a])
            DARK -> Palette(0xFFFFFFFF.toInt(), 0x99EBEBF5.toInt(), ACC_DARK[a], R.drawable.bg_dark, TODAY[a])
            else -> Palette(0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), ACC_DARK[a], R.drawable.bg_glass, TODAY[a])
        }
    }
}
