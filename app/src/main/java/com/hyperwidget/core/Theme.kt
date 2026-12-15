package com.hyperwidget.core

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.core.graphics.ColorUtils

data class Accent(val name: String, val color: Int)

object Accents {
    val LIST = listOf(
        Accent("Xanh HyperOS", 0xFF3482FF.toInt()),
        Accent("Cam Xiaomi", 0xFFFF6900.toInt()),
        Accent("Đỏ son", 0xFFF5484A.toInt()),
        Accent("Hồng đào", 0xFFFF4F8B.toInt()),
        Accent("Tím mộng", 0xFF7C5CFF.toInt()),
        Accent("Ngọc bích", 0xFF10AEB8.toInt()),
        Accent("Xanh lá", 0xFF1DB876.toInt()),
        Accent("Vàng nắng", 0xFFF5A300.toInt()),
    )
}

/**
 * Colours for one rendering of a widget. Everything a renderer needs to colour
 * text, icons, tiles and the background lives here.
 */
data class Pal(
    val bg: Int,
    val ink: Int,
    val sub: Int,
    val faint: Int,
    val tile: Int,
    val accent: Int,
    val onAccent: Int,
    val dark: Boolean,
    val stroke: Boolean,
    val red: Int,
) {
    /** Same palette but forced onto a coloured/photo background: white text. */
    fun onImage(): Pal = copy(
        ink = Color.WHITE, sub = 0xD9FFFFFF.toInt(), faint = 0x33FFFFFF, tile = 0x29FFFFFF,
        dark = true, red = 0xFFFF8A80.toInt(),
    )
}

object Palette {
    private fun alpha(c: Int, a: Float) = ColorUtils.setAlphaComponent(c, (Color.alpha(c) * a).toInt().coerceIn(0, 255))

    fun isNight(ctx: Context) =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** Whether the current wallpaper is light enough that dark text reads better. Cached. */
    fun wallpaperLight(ctx: Context): Boolean {
        val sp = Prefs.sp(ctx)
        if (sp.contains("wp_light")) return sp.getBoolean("wp_light", false)
        return refreshWallpaper(ctx)
    }

    fun refreshWallpaper(ctx: Context): Boolean {
        val light = try {
            val colors = WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            colors != null && (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
        } catch (e: Throwable) {
            false
        }
        Prefs.sp(ctx).edit().putBoolean("wp_light", light).apply()
        return light
    }

    fun accent(ctx: Context, s: Settings): Int {
        val idx = s.accent
        if (idx == Accents.LIST.size) return monet(ctx, android.R.color.system_accent1_500, Accents.LIST[0].color)
        return Accents.LIST.getOrElse(idx) { Accents.LIST[0] }.color
    }

    private fun monet(ctx: Context, res: Int, fallback: Int) = try {
        ctx.getColor(res)
    } catch (e: Throwable) {
        fallback
    }

    fun resolve(ctx: Context, s: Settings = Settings(ctx)): Pal {
        val acc = accent(ctx, s)
        val op = s.opacity / 100f
        val pal = when (s.theme) {
            ThemeMode.LIGHT -> light(acc)
            ThemeMode.DARK -> dark(acc)
            ThemeMode.AUTO -> if (isNight(ctx)) dark(acc) else light(acc)
            ThemeMode.GLASS -> if (wallpaperLight(ctx)) glassLight(acc) else glassDark(acc)
            ThemeMode.MONET -> monetPal(ctx, acc, isNight(ctx))
        }
        return pal.copy(bg = alpha(pal.bg, op))
    }

    fun light(acc: Int) = Pal(
        bg = 0xFFFFFFFF.toInt(), ink = 0xFF15161A.toInt(), sub = 0xFF8A8D95.toInt(), faint = 0xFFE8E9ED.toInt(),
        tile = 0xFFF1F2F5.toInt(), accent = acc, onAccent = Color.WHITE, dark = false, stroke = false, red = 0xFFE5383B.toInt(),
    )

    fun dark(acc: Int) = Pal(
        bg = 0xFF1C1C1F.toInt(), ink = 0xFFF5F6F8.toInt(), sub = 0xFF8E9099.toInt(), faint = 0xFF2F3035.toInt(),
        tile = 0xFF2A2B30.toInt(), accent = acc, onAccent = Color.WHITE, dark = true, stroke = false, red = 0xFFFF6B6B.toInt(),
    )

    fun glassDark(acc: Int) = Pal(
        bg = 0x47000000, ink = Color.WHITE, sub = 0xCCFFFFFF.toInt(), faint = 0x2EFFFFFF,
        tile = 0x29FFFFFF, accent = acc, onAccent = Color.WHITE, dark = true, stroke = true, red = 0xFFFF8A80.toInt(),
    )

    fun glassLight(acc: Int) = Pal(
        bg = 0x99FFFFFF.toInt(), ink = 0xFF111216.toInt(), sub = 0xB3111216.toInt(), faint = 0x1F000000,
        tile = 0x80FFFFFF.toInt(), accent = acc, onAccent = Color.WHITE, dark = false, stroke = true, red = 0xFFD62F35.toInt(),
    )

    private fun monetPal(ctx: Context, acc: Int, night: Boolean): Pal = if (!night) Pal(
        bg = monet(ctx, android.R.color.system_accent1_50, 0xFFEEF2FF.toInt()),
        ink = monet(ctx, android.R.color.system_accent1_900, 0xFF101B3D.toInt()),
        sub = monet(ctx, android.R.color.system_accent2_600, 0xFF5B6380.toInt()),
        faint = monet(ctx, android.R.color.system_accent1_100, 0xFFDCE3FF.toInt()),
        tile = monet(ctx, android.R.color.system_accent1_100, 0xFFDCE3FF.toInt()),
        accent = monet(ctx, android.R.color.system_accent1_600, acc), onAccent = Color.WHITE,
        dark = false, stroke = false, red = 0xFFD62F35.toInt(),
    ) else Pal(
        bg = monet(ctx, android.R.color.system_neutral1_900, 0xFF1A1C24.toInt()),
        ink = monet(ctx, android.R.color.system_accent1_50, 0xFFEEF2FF.toInt()),
        sub = monet(ctx, android.R.color.system_accent2_200, 0xFFB7BEDA.toInt()),
        faint = monet(ctx, android.R.color.system_neutral2_800, 0xFF2D3040.toInt()),
        tile = monet(ctx, android.R.color.system_neutral2_800, 0xFF2D3040.toInt()),
        accent = monet(ctx, android.R.color.system_accent1_300, acc), onAccent = monet(ctx, android.R.color.system_accent1_900, Color.BLACK),
        dark = true, stroke = false, red = 0xFFFF8A80.toInt(),
    )

    /** Temperature to colour, cold blue → warm red. */
    fun temp(c: Double): Int {
        val stops = doubleArrayOf(-5.0, 8.0, 16.0, 22.0, 28.0, 34.0, 40.0)
        val cols = intArrayOf(0xFF6E8BFF.toInt(), 0xFF4FB6FF.toInt(), 0xFF3DD6B5.toInt(), 0xFF9BD84A.toInt(), 0xFFFFC233.toInt(), 0xFFFF8A2B.toInt(), 0xFFF0443A.toInt())
        if (c <= stops.first()) return cols.first()
        for (i in 1 until stops.size) if (c <= stops[i]) {
            val t = ((c - stops[i - 1]) / (stops[i] - stops[i - 1])).toFloat()
            return ColorUtils.blendARGB(cols[i - 1], cols[i], t)
        }
        return cols.last()
    }

    /** US AQI level colour. */
    fun aqi(v: Int): Int = when {
        v <= 50 -> 0xFF2DC26B.toInt()
        v <= 100 -> 0xFFF2C230.toInt()
        v <= 150 -> 0xFFFF8C2B.toInt()
        v <= 200 -> 0xFFF0443A.toInt()
        v <= 300 -> 0xFF9B4DCA.toInt()
        else -> 0xFF8C1C3B.toInt()
    }
}
