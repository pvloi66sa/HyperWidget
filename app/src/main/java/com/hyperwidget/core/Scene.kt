package com.hyperwidget.core

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Visual family of a WMO code. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, HEAVY, STORM, SNOW }

/** Day phase from sunrise/sunset: golden light within ~1 h of either. */
enum class Phase { DAY, GOLDEN, NIGHT }

object Scene {
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        51, 53, 55, 56, 57 -> Sky.DRIZZLE
        61, 63, 66, 80 -> Sky.RAIN
        65, 67, 81, 82 -> Sky.HEAVY
        95, 96, 99 -> Sky.STORM
        71, 73, 75, 77, 85, 86 -> Sky.SNOW
        else -> Sky.CLOUDY
    }

    fun phase(isDay: Boolean, sunrise: Long, sunset: Long, nowMs: Long = System.currentTimeMillis()): Phase {
        if (sunrise > 0 && sunset > 0) {
            val n = nowMs / 1000
            if (kotlin.math.abs(n - sunrise) < 3600 || kotlin.math.abs(n - sunset) < 3600) return Phase.GOLDEN
        }
        return if (isDay) Phase.DAY else Phase.NIGHT
    }

    /** Three sky colours (top, middle, horizon) for a sky and phase. */
    fun colors(sky: Sky, phase: Phase): IntArray {
        fun c(a: Long, b: Long, d: Long) = intArrayOf(a.toInt(), b.toInt(), d.toInt())
        val night = phase == Phase.NIGHT
        val golden = phase == Phase.GOLDEN
        return when (sky) {
            Sky.CLEAR, Sky.PARTLY -> when {
                golden -> c(0xFF2E4FC9, 0xFFC8608A, 0xFFFFB46B)
                night -> c(0xFF040A22, 0xFF0F1D48, 0xFF233A72)
                else -> c(0xFF1565E8, 0xFF3F95FB, 0xFF9CD1FF)
            }
            Sky.CLOUDY -> when {
                golden -> c(0xFF3B4870, 0xFF8A6E86, 0xFFD39A82)
                night -> c(0xFF0F1622, 0xFF1F2B3D, 0xFF34445A)
                else -> c(0xFF4A6382, 0xFF7890AB, 0xFFAEBDCD)
            }
            Sky.FOG -> if (night) c(0xFF1F262F, 0xFF3A444F, 0xFF59636D) else c(0xFF6A7784, 0xFF95A1AD, 0xFFC4CCD4)
            Sky.DRIZZLE, Sky.RAIN -> if (night) c(0xFF0B1320, 0xFF1A2738, 0xFF2D3D52) else c(0xFF2B3D54, 0xFF4A5F77, 0xFF7489A0)
            Sky.HEAVY -> if (night) c(0xFF070C16, 0xFF141E2D, 0xFF243246) else c(0xFF1F2C3E, 0xFF36485E, 0xFF56697F)
            Sky.STORM -> if (night) c(0xFF0B0A18, 0xFF1D1934, 0xFF35304F) else c(0xFF17152A, 0xFF2E2A4A, 0xFF50496D)
            Sky.SNOW -> if (night) c(0xFF1A2640, 0xFF34496B, 0xFF5A7398) else c(0xFF6C8EB6, 0xFF9CB8D8, 0xFFD6E4F2)
        }
    }

    /**
     * Paints a full weather backdrop: layered sky, sun/moon glow, stars, clouds, fog.
     * Rendered at [scale] px per dp and stretched by the ImageView; everything is soft so it scales well.
     */
    fun render(wDp: Int, hDp: Int, code: Int, phase: Phase, scale: Float = 1.5f, seed: Int = 7): Bitmap {
        val w = max(32, (wDp * scale).toInt())
        val h = max(32, (hDp * scale).toInt())
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val sky = sky(code)
        val col = colors(sky, phase)
        val night = phase == Phase.NIGHT
        p.shader = LinearGradient(0f, 0f, w * 0.25f, h.toFloat(), col, floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        val rnd = Random(seed + code * 31 + phase.ordinal)
        val u = min(w, h).toFloat()

        // light source: sun (day), warm low sun (golden), moon (night)
        val lx = w * 0.82f
        val ly = h * 0.16f
        val glowStrength = when (sky) { Sky.CLEAR -> 1f; Sky.PARTLY -> 0.8f; Sky.CLOUDY, Sky.FOG, Sky.SNOW -> 0.35f; else -> 0.15f }
        val glowColor = when (phase) { Phase.DAY -> 0xFFFFF3C4.toInt(); Phase.GOLDEN -> 0xFFFFC27A.toInt(); Phase.NIGHT -> 0xFFB9C8FF.toInt() }
        val glowR = u * (if (night) 0.75f else 1.05f)
        p.shader = RadialGradient(
            lx, ly, glowR,
            intArrayOf(ColorUtils.setAlphaComponent(glowColor, (150 * glowStrength).toInt()), ColorUtils.setAlphaComponent(glowColor, (45 * glowStrength).toInt()), 0),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        // stars on clear-ish nights
        if (night && (sky == Sky.CLEAR || sky == Sky.PARTLY)) {
            val n = (w * h / (scale * scale * 120f)).toInt().coerceIn(25, 140)
            repeat(n) {
                val x = rnd.nextFloat() * w
                val y = rnd.nextFloat() * h * 0.75f
                val r = (0.35f + rnd.nextFloat() * 0.9f) * scale
                p.color = Color.WHITE
                p.alpha = ((60 + rnd.nextInt(190)) * (1f - y / h * 0.5f)).toInt().coerceIn(20, 255)
                c.drawCircle(x, y, r, p)
            }
        }

        // clouds
        val clouds = when (sky) {
            Sky.CLEAR -> 0
            Sky.PARTLY -> 2
            Sky.CLOUDY, Sky.SNOW -> 5
            Sky.FOG -> 2
            else -> 6
        }
        if (clouds > 0) {
            val dark = sky == Sky.RAIN || sky == Sky.HEAVY || sky == Sky.STORM || sky == Sky.DRIZZLE
            val top = when {
                night -> if (dark) 0xFF1B2433.toInt() else 0xFF3A4660.toInt()
                dark -> 0xFF5D6E84.toInt()
                phase == Phase.GOLDEN -> 0xFFFFE0D0.toInt()
                else -> Color.WHITE
            }
            val alphaBase = if (dark) 150 else if (sky == Sky.PARTLY) 120 else 95
            p.maskFilter = BlurMaskFilter(u * 0.03f, BlurMaskFilter.Blur.NORMAL)
            repeat(clouds) { i ->
                val cx = if (sky == Sky.PARTLY) w * (0.55f + i * 0.28f) else w * (rnd.nextFloat() * 1.1f - 0.05f)
                val cy = h * (if (dark) 0.05f + rnd.nextFloat() * 0.25f else 0.08f + rnd.nextFloat() * 0.35f)
                val s = u * (0.22f + rnd.nextFloat() * 0.18f)
                p.shader = LinearGradient(0f, cy - s, 0f, cy + s * 0.6f, ColorUtils.setAlphaComponent(top, alphaBase), ColorUtils.setAlphaComponent(top, alphaBase / 4), Shader.TileMode.CLAMP)
                // a cloud = a few overlapping puffs on a flat base
                c.drawCircle(cx, cy, s * 0.55f, p)
                c.drawCircle(cx - s * 0.55f, cy + s * 0.15f, s * 0.42f, p)
                c.drawCircle(cx + s * 0.6f, cy + s * 0.12f, s * 0.45f, p)
                c.drawRoundRect(cx - s * 0.95f, cy + s * 0.05f, cx + s * 1.0f, cy + s * 0.5f, s * 0.25f, s * 0.25f, p)
            }
            p.shader = null
            p.maskFilter = null
        }

        // fog bands
        if (sky == Sky.FOG) {
            p.maskFilter = BlurMaskFilter(u * 0.05f, BlurMaskFilter.Blur.NORMAL)
            for (i in 0 until 4) {
                p.color = ColorUtils.setAlphaComponent(Color.WHITE, 55 - i * 6)
                val y = h * (0.35f + i * 0.17f)
                c.drawRoundRect(-w * 0.1f + i * w * 0.07f, y, w * (0.75f + i * 0.1f), y + h * 0.07f, h * 0.05f, h * 0.05f, p)
            }
            p.maskFilter = null
        }

        // storm: a purple glow low on the horizon
        if (sky == Sky.STORM) {
            p.shader = RadialGradient(w * 0.3f, h * 1.05f, u * 0.9f, intArrayOf(0x55A78BFF, 0x00A78BFF), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null
        }

        // pale skies (snow, fog, overcast days) get an even veil so white text keeps its contrast
        val veil = when {
            phase == Phase.NIGHT -> 0
            sky == Sky.SNOW || sky == Sky.FOG -> 0x30
            sky == Sky.CLOUDY || sky == Sky.DRIZZLE -> 0x1C
            sky == Sky.PARTLY -> 0x22
            sky == Sky.CLEAR && phase == Phase.DAY -> 0x12
            else -> 0
        }
        if (veil > 0) c.drawColor(veil shl 24 or 0x1A2433)
        // gentle shade at the bottom so white text stays readable
        p.shader = LinearGradient(0f, h * 0.55f, 0f, h.toFloat(), 0x00000000, 0x2E000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return b
    }
}
