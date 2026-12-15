package com.hyperwidget.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Small bitmap painter for things RemoteViews cannot draw: rings, bars, curves, gauges, avatars. */
object Gfx {
    private fun px(ctx: Context, dp: Float) = max(1, (dp * ctx.resources.displayMetrics.density).toInt())
    private fun bmp(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Circular progress ring with rounded caps. [fraction] 0..1. */
    fun ring(ctx: Context, sizeDp: Float, strokeDp: Float, fraction: Float, color: Int, track: Int, color2: Int? = null): Bitmap {
        val s = px(ctx, sizeDp)
        val sw = px(ctx, strokeDp).toFloat()
        val b = bmp(s, s)
        val c = Canvas(b)
        val r = RectF(sw / 2, sw / 2, s - sw / 2, s - sw / 2)
        val p = paint().apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND; this.color = track }
        c.drawArc(r, 0f, 360f, false, p)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            if (color2 != null) {
                val g = SweepGradient(s / 2f, s / 2f, intArrayOf(color2, color, color2), floatArrayOf(0f, f.coerceAtLeast(0.01f), 1f))
                val m = Matrix().apply { setRotate(-90f, s / 2f, s / 2f) }
                g.setLocalMatrix(m)
                p.shader = g
            } else {
                p.color = color
            }
            c.drawArc(r, -90f, max(f * 360f, 0.5f), false, p)
        }
        return b
    }

    /** Horizontal rounded progress bar. */
    fun bar(ctx: Context, wDp: Float, hDp: Float, fraction: Float, color: Int, track: Int): Bitmap {
        val w = px(ctx, wDp)
        val h = px(ctx, hDp)
        val b = bmp(w, h)
        val c = Canvas(b)
        val rad = h / 2f
        val p = paint().apply { this.color = track }
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, p)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            p.color = color
            c.drawRoundRect(RectF(0f, 0f, max(h.toFloat(), w * f), h.toFloat()), rad, rad, p)
        }
        return b
    }

    /** Stacked segments bar (e.g. screen time by app). */
    fun segments(ctx: Context, wDp: Float, hDp: Float, parts: List<Pair<Float, Int>>, track: Int): Bitmap {
        val w = px(ctx, wDp)
        val h = px(ctx, hDp)
        val b = bmp(w, h)
        val c = Canvas(b)
        val rad = h / 2f
        val p = paint().apply { color = track }
        val full = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val clip = Path().apply { addRoundRect(full, rad, rad, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)
        c.drawRect(full, p)
        var x = 0f
        val gap = px(ctx, 2f).toFloat()
        for ((frac, col) in parts) {
            val ww = w * frac.coerceIn(0f, 1f)
            if (ww <= 0.5f) continue
            p.color = col
            c.drawRect(x, 0f, min(w.toFloat(), x + ww), h.toFloat(), p)
            x += ww
            p.color = Color.TRANSPARENT
            p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
            c.drawRect(x, 0f, x + gap, h.toFloat(), p)
            p.xfermode = null
            x += gap
        }
        c.restore()
        return b
    }

    /** Daily temperature range bar like modern weather apps. */
    fun range(ctx: Context, wDp: Float, hDp: Float, weekMin: Double, weekMax: Double, lo: Double, hi: Double, track: Int, now: Double? = null, dot: Int = Color.WHITE): Bitmap {
        val w = px(ctx, wDp)
        val h = px(ctx, hDp)
        val b = bmp(w, h)
        val c = Canvas(b)
        val rad = h / 2f
        val p = paint().apply { color = track }
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, p)
        val span = (weekMax - weekMin).takeIf { it > 0.1 } ?: 1.0
        val x1 = ((lo - weekMin) / span * w).toFloat().coerceIn(0f, w - h.toFloat())
        val x2 = ((hi - weekMin) / span * w).toFloat().coerceIn(x1 + h, w.toFloat())
        p.shader = LinearGradient(x1, 0f, x2, 0f, Palette.temp(lo), Palette.temp(hi), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x1, 0f, x2, h.toFloat()), rad, rad, p)
        p.shader = null
        if (now != null) {
            val x = ((now - weekMin) / span * w).toFloat().coerceIn(rad, w - rad)
            p.color = ColorUtils.setAlphaComponent(Color.BLACK, 60)
            c.drawCircle(x, h / 2f, rad + px(ctx, 1f), p)
            p.color = dot
            c.drawCircle(x, h / 2f, rad, p)
        }
        return b
    }

    /**
     * Smooth temperature curve. Points sit at the centre of [values].size equal columns,
     * so TextViews in a weighted row line up with the dots.
     */
    fun curve(ctx: Context, wDp: Float, hDp: Float, values: List<Double>, color: Int, dotColor: Int = color): Bitmap {
        val w = px(ctx, wDp)
        val h = px(ctx, hDp)
        val b = bmp(w, h)
        if (values.size < 2) return b
        val c = Canvas(b)
        val pad = px(ctx, 4f).toFloat()
        val mn = values.min()
        val mx = values.max()
        val span = (mx - mn).takeIf { it > 0.5 } ?: 1.0
        val col = w.toFloat() / values.size
        val pts = values.mapIndexed { i, v ->
            val x = col * i + col / 2
            val y = (pad + (1 - (v - mn) / span) * (h - 2 * pad)).toFloat()
            x to y
        }
        val path = Path()
        path.moveTo(pts[0].first, pts[0].second)
        for (i in 1 until pts.size) {
            val (x0, y0) = pts[i - 1]
            val (x1, y1) = pts[i]
            val cx = (x0 + x1) / 2
            path.cubicTo(cx, y0, cx, y1, x1, y1)
        }
        val fill = Path(path).apply {
            lineTo(pts.last().first, h.toFloat())
            lineTo(pts.first().first, h.toFloat())
            close()
        }
        val p = paint()
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), ColorUtils.setAlphaComponent(color, 90), ColorUtils.setAlphaComponent(color, 0), Shader.TileMode.CLAMP)
        c.drawPath(fill, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = px(ctx, 2f).toFloat()
        p.strokeCap = Paint.Cap.ROUND
        p.color = color
        c.drawPath(path, p)
        p.style = Paint.Style.FILL
        val r = px(ctx, 2.6f).toFloat()
        for ((x, y) in pts) {
            p.color = dotColor
            c.drawCircle(x, y, r, p)
        }
        return b
    }

    /** AQI semicircle-ish gauge (240°) with a knob at [value]. */
    fun gauge(ctx: Context, sizeDp: Float, strokeDp: Float, value: Int, max: Int, knob: Int, track: Int): Bitmap {
        val s = px(ctx, sizeDp)
        val sw = px(ctx, strokeDp).toFloat()
        val b = bmp(s, s)
        val c = Canvas(b)
        val r = RectF(sw, sw, s - sw, s - sw)
        val p = paint().apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND; color = track }
        val start = 150f
        val sweep = 240f
        c.drawArc(r, start, sweep, false, p)
        val cols = intArrayOf(0xFF2DC26B.toInt(), 0xFFF2C230.toInt(), 0xFFFF8C2B.toInt(), 0xFFF0443A.toInt(), 0xFF9B4DCA.toInt(), 0xFF2DC26B.toInt())
        val pos = floatArrayOf(0f, 0.18f, 0.33f, 0.5f, 0.66f, 1f)
        val g = SweepGradient(s / 2f, s / 2f, cols, pos)
        g.setLocalMatrix(Matrix().apply { setRotate(start, s / 2f, s / 2f) })
        p.shader = g
        c.drawArc(r, start, sweep, false, p)
        p.shader = null
        val f = (value.toFloat() / max).coerceIn(0f, 1f)
        val ang = Math.toRadians((start + sweep * f).toDouble())
        val rr = (s - 2 * sw) / 2f
        val cx = s / 2f + (rr * cos(ang)).toFloat()
        val cy = s / 2f + (rr * sin(ang)).toFloat()
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        c.drawCircle(cx, cy, sw * 0.85f, p)
        p.color = knob
        c.drawCircle(cx, cy, sw * 0.5f, p)
        return b
    }

    private val AVATAR = listOf(
        0xFF5B8CFF.toInt() to 0xFF8A5CFF.toInt(), 0xFFFF7A59.toInt() to 0xFFFF4F8B.toInt(),
        0xFF19C3A5.toInt() to 0xFF2C9CFF.toInt(), 0xFFFFB13D.toInt() to 0xFFFF6A3D.toInt(),
        0xFF8E6CFF.toInt() to 0xFFE45CFF.toInt(), 0xFF2BC46B.toInt() to 0xFF0FAFA0.toInt(),
    )

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "?"
        // Vietnamese names: given name is last word
        val last = parts.last()
        return last.take(1).uppercase()
    }

    /** Circular avatar: photo if given, else gradient with initial. */
    fun avatar(ctx: Context, sizeDp: Float, name: String, photo: Bitmap?): Bitmap {
        val s = px(ctx, sizeDp)
        val b = bmp(s, s)
        val c = Canvas(b)
        val p = paint()
        if (photo != null) {
            val sc = max(s.toFloat() / photo.width, s.toFloat() / photo.height)
            val m = Matrix().apply {
                setScale(sc, sc)
                postTranslate((s - photo.width * sc) / 2f, (s - photo.height * sc) / 2f)
            }
            p.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
            c.drawCircle(s / 2f, s / 2f, s / 2f, p)
            return b
        }
        val (a, z) = AVATAR[abs(name.hashCode()) % AVATAR.size]
        p.shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), a, z, Shader.TileMode.CLAMP)
        c.drawCircle(s / 2f, s / 2f, s / 2f, p)
        p.shader = null
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        p.textSize = s * 0.42f
        val fm = p.fontMetrics
        c.drawText(initials(name), s / 2f, s / 2f - (fm.ascent + fm.descent) / 2, p)
        return b
    }

    /** Scale a bitmap so its longest side is at most [maxPx]. */
    fun fit(src: Bitmap, maxPx: Int): Bitmap {
        val m = max(src.width, src.height)
        if (m <= maxPx) return src
        val sc = maxPx.toFloat() / m
        return Bitmap.createScaledBitmap(src, (src.width * sc).toInt().coerceAtLeast(1), (src.height * sc).toInt().coerceAtLeast(1), true)
    }

    /** Solid colour dot, used for legends. */
    fun dot(ctx: Context, sizeDp: Float, color: Int): Bitmap {
        val s = px(ctx, sizeDp)
        val b = bmp(s, s)
        Canvas(b).drawCircle(s / 2f, s / 2f, s / 2f, paint().apply { this.color = color })
        return b
    }

    /** HyperOS-style app tile: gradient squircle with a white glyph, or a real app icon. */
    fun iconTile(ctx: Context, sizeDp: Float, c1: Int, c2: Int, iconRes: Int, appIcon: android.graphics.drawable.Drawable? = null): Bitmap {
        val s = px(ctx, sizeDp)
        val b = bmp(s, s)
        val c = Canvas(b)
        if (appIcon != null) {
            appIcon.setBounds(0, 0, s, s)
            appIcon.draw(c)
            return b
        }
        val p = paint()
        p.shader = LinearGradient(0f, 0f, 0f, s.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        val rad = s * 0.3f
        c.drawRoundRect(RectF(0f, 0f, s.toFloat(), s.toFloat()), rad, rad, p)
        p.shader = LinearGradient(0f, 0f, 0f, s * 0.5f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, s.toFloat(), s * 0.55f), rad, rad, p)
        val d = ctx.getDrawable(iconRes)?.mutate() ?: return b
        val g = (s * 0.27f).toInt()
        d.setBounds(g, g, s - g, s - g)
        d.setTint(Color.WHITE)
        d.draw(c)
        return b
    }

    /**
     * Moon as seen in Vietnam for lunar [day] (1 = new moon, 15 = full).
     * Dark disc in [shadow], lit part in [light] with a soft glow.
     */
    fun moon(ctx: Context, sizeDp: Float, day: Int, light: Int, shadow: Int): Bitmap {
        val s = px(ctx, sizeDp)
        val b = bmp(s, s)
        val c = Canvas(b)
        val p = paint()
        val r = s * 0.42f
        val cx = s / 2f
        val cy = s / 2f
        p.color = shadow
        c.drawCircle(cx, cy, r, p)
        val phase = ((day - 1).coerceIn(0, 29)) / 29.53f
        if (phase < 0.02f) return b
        val waxing = phase <= 0.5f
        val f = if (waxing) phase else 1f - phase // 0..0.5, 0.25 = half
        val rx = r * kotlin.math.abs(cos(2 * Math.PI * f).toFloat())
        val path = Path()
        val outer = RectF(cx - r, cy - r, cx + r, cy + r)
        val ell = RectF(cx - rx, cy - r, cx + rx, cy + r)
        // lit half on the right (waxing), terminator ellipse closes it
        path.arcTo(outer, -90f, 180f, false)
        if (f < 0.25f) path.arcTo(ell, 90f, -180f, false) else path.arcTo(ell, 90f, 180f, false)
        path.close()
        c.save()
        if (!waxing) c.scale(-1f, 1f, cx, cy)
        p.color = ColorUtils.setAlphaComponent(light, 70)
        p.maskFilter = android.graphics.BlurMaskFilter(s * 0.06f, android.graphics.BlurMaskFilter.Blur.OUTER)
        c.drawPath(path, p)
        p.maskFilter = null
        p.color = light
        c.drawPath(path, p)
        c.restore()
        return b
    }
}
