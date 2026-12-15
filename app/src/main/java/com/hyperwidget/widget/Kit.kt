package com.hyperwidget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Pal
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Settings
import java.util.Calendar

/** Everything one render needs: context, widget id, size, palette and settings. */
class Rc(
    val ctx: Context,
    val id: Int,
    val wDp: Int,
    val hDp: Int,
    val preview: Boolean = false,
) {
    val s = Settings(ctx)
    val pal: Pal = Palette.resolve(ctx, s)
    val now: Calendar = Calendar.getInstance()
    val density = ctx.resources.displayMetrics.density

    fun rv(layout: Int) = RemoteViews(ctx.packageName, layout)

    companion object {
        fun of(ctx: Context, id: Int, kind: Kind): Rc {
            val o: Bundle? = try { AppWidgetManager.getInstance(ctx).getAppWidgetOptions(id) } catch (e: Exception) { null }
            val portrait = ctx.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val w = o?.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
            val h = o?.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            return Rc(ctx, id, if (w > 0) w else kind.defW, if (h > 0) h else kind.defH)
        }
    }
}

private fun opaque(c: Int) = c or 0xFF000000.toInt()

/** Theme background: tinted rounded shape + optional glass edge. */
fun RemoteViews.bg(p: Pal, color: Int = p.bg) {
    setImageViewResource(R.id.bg, R.drawable.w_bg)
    setInt(R.id.bg, "setColorFilter", opaque(color))
    setInt(R.id.bg, "setImageAlpha", Color.alpha(color))
    setViewVisibility(R.id.stroke, if (p.stroke) View.VISIBLE else View.GONE)
}

/** Full-bleed drawable background such as a weather sky gradient. */
fun RemoteViews.sky(res: Int) {
    setImageViewResource(R.id.bg, res)
    setInt(R.id.bg, "setColorFilter", 0)
    setInt(R.id.bg, "setImageAlpha", 255)
    setViewVisibility(R.id.stroke, View.GONE)
}

fun RemoteViews.text(id: Int, t: CharSequence?, color: Int) {
    setTextViewText(id, t ?: "")
    setTextColor(id, color)
}

fun RemoteViews.color(c: Int, vararg ids: Int) = ids.forEach { setTextColor(it, c) }

/** Colour a white vector/shape ImageView; translucent colours use image alpha. */
fun RemoteViews.tint(c: Int, vararg ids: Int) = ids.forEach {
    setInt(it, "setColorFilter", opaque(c))
    setInt(it, "setImageAlpha", Color.alpha(c))
}

fun RemoteViews.show(id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

fun RemoteViews.size(id: Int, sp: Float) = setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp)

fun RemoteViews.img(id: Int, b: Bitmap) = setImageViewBitmap(id, b)

/** TextClock formats honouring the user's 12/24h choice. */
fun RemoteViews.clockFormat(id: Int, r: Rc, h24: String = "HH:mm", h12: String = "h:mm") {
    when (r.s.clockFormat) {
        1 -> { setCharSequence(id, "setFormat12Hour", h24); setCharSequence(id, "setFormat24Hour", h24) }
        2 -> { setCharSequence(id, "setFormat12Hour", h12); setCharSequence(id, "setFormat24Hour", h12) }
        else -> { setCharSequence(id, "setFormat12Hour", h12); setCharSequence(id, "setFormat24Hour", h24) }
    }
}
