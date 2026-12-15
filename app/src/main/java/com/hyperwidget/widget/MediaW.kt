package com.hyperwidget.widget

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.provider.Settings
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.hyperwidget.BuildConfig
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Gfx
import com.hyperwidget.core.Pi
import com.hyperwidget.data.Contacts
import com.hyperwidget.data.Device
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.Media
import com.hyperwidget.data.NowPlaying
import com.hyperwidget.data.Photos
import com.hyperwidget.data.QuickContact
import com.hyperwidget.service.LiveService
import java.util.Calendar

object MediaW {
    fun listenerGranted(ctx: android.content.Context): Boolean {
        if (!BuildConfig.FULL) return false
        val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(ctx, LiveService::class.java)
        return flat.split(":").any { ComponentName.unflattenFromString(it) == me }
    }

    private fun artColor(art: Bitmap): Int {
        val one = Bitmap.createScaledBitmap(art, 1, 1, true).getPixel(0, 0)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(one, hsl)
        hsl[1] = (hsl[1] * 1.1f).coerceAtMost(0.75f)
        hsl[2] = hsl[2].coerceIn(0.16f, 0.32f)
        return ColorUtils.HSLToColor(hsl)
    }

    fun music(r: Rc): RemoteViews {
        val rv = r.rv(R.layout.w_music)
        val granted = listenerGranted(r.ctx)
        var np: NowPlaying? = if (granted) Media.load(r.ctx) else null
        if (np == null && r.preview) np = NowPlaying("Nơi này có anh", "Sơn Tùng M-TP", "Spotify", "", true, 0, 0, null)
        val art = np?.art
        val p = if (art != null) {
            rv.bg(r.pal.copy(stroke = false), artColor(art))
            r.pal.onImage()
        } else {
            rv.bg(r.pal)
            r.pal
        }
        rv.show(R.id.m_shade, art != null)
        if (art != null) {
            rv.img(R.id.m_art, Gfx.fit(art, 360))
            rv.setInt(R.id.m_art, "setColorFilter", 0)
            rv.setInt(R.id.m_art, "setImageAlpha", 255)
            rv.show(R.id.m_note, false)
        } else {
            rv.setImageViewResource(R.id.m_art, R.drawable.w_tile)
            rv.tint(p.accent, R.id.m_art)
            rv.show(R.id.m_note, true)
            rv.tint(p.onAccent, R.id.m_note)
        }
        val artDp = (r.hDp - 28).coerceIn(56, 120)
        rv.setViewLayoutWidth(R.id.m_art, artDp.toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.m_art, artDp.toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        val appIcon = np?.pkg?.takeIf { it.isNotBlank() }?.let { Device.appIcon(r.ctx, it, 42) }
        if (appIcon != null) {
            rv.img(R.id.m_app_icon, appIcon)
            rv.setInt(R.id.m_app_icon, "setColorFilter", 0)
        } else {
            rv.setImageViewResource(R.id.m_app_icon, R.drawable.ic_music)
            rv.tint(p.sub, R.id.m_app_icon)
        }
        val musicOn = try { (r.ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager).isMusicActive } catch (e: Exception) { false }
        when {
            !BuildConfig.FULL && !r.preview -> {
                rv.text(R.id.m_app, "Trình phát nhạc", p.sub)
                rv.text(R.id.m_title, if (musicOn) "Đang phát nhạc" else "Nhạc của bạn", p.ink)
                rv.text(R.id.m_artist, if (musicOn) "Điều khiển ứng dụng đang phát" else "Chạm để mở ứng dụng nghe nhạc", p.sub)
                rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "music"))
            }
            !granted && !r.preview -> {
                rv.text(R.id.m_app, "Trình phát nhạc", p.sub)
                rv.text(R.id.m_title, "Điều khiển nhạc", p.ink)
                rv.text(R.id.m_artist, "Chạm để cho phép truy cập thông báo", p.sub)
                rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "notif_access"))
            }
            np == null -> {
                rv.text(R.id.m_app, "Trình phát nhạc", p.sub)
                rv.text(R.id.m_title, "Chưa phát nhạc", p.ink)
                rv.text(R.id.m_artist, "Chạm để mở ứng dụng nghe nhạc", p.sub)
                rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "music"))
            }
            else -> {
                rv.text(R.id.m_app, np.app.ifBlank { "Đang phát" }, p.sub)
                rv.text(R.id.m_title, np.title, p.ink)
                rv.text(R.id.m_artist, np.artist, p.sub)
                rv.setOnClickPendingIntent(android.R.id.background, if (np.pkg.isNotBlank()) Pi.launch(r.ctx, "app", np.pkg) else Pi.launch(r.ctx, "music"))
            }
        }
        val playing = np?.playing ?: musicOn
        rv.setImageViewResource(R.id.m_play, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        rv.tint(if (art != null) Color.WHITE else p.accent, R.id.m_play_bg)
        rv.tint(if (art != null) Color.BLACK else p.onAccent, R.id.m_play)
        rv.tint(p.ink, R.id.m_prev, R.id.m_next)
        rv.setOnClickPendingIntent(R.id.m_prev, Pi.action(r.ctx, "media_prev"))
        rv.setOnClickPendingIntent(R.id.m_play_box, Pi.action(r.ctx, "media_toggle"))
        rv.setOnClickPendingIntent(R.id.m_next, Pi.action(r.ctx, "media_next"))
        return rv
    }

    private val CC = intArrayOf(R.id.cc0, R.id.cc1, R.id.cc2, R.id.cc3, R.id.cc4)
    private val CA = intArrayOf(R.id.ca0, R.id.ca1, R.id.ca2, R.id.ca3, R.id.ca4)
    private val CN = intArrayOf(R.id.cn0, R.id.cn1, R.id.cn2, R.id.cn3, R.id.cn4)

    fun contacts(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_contacts)
        rv.bg(p)
        var list = Contacts.all(r.ctx)
        if (list.isEmpty() && r.preview) list = listOf("Mẹ", "Bố", "Anh Minh", "Thu Hà", "Công ty").map { QuickContact(it, "", null) }
        rv.show(R.id.c_list, list.isNotEmpty())
        rv.show(R.id.c_empty, list.isEmpty())
        if (list.isEmpty()) {
            rv.tint(p.accent, R.id.c_empty_icon)
            rv.text(R.id.c_empty_text, "Chạm để thêm liên hệ nhanh", p.ink)
            rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "contacts"))
            return rv
        }
        val max = if (r.wDp < 250) 3 else 5
        val avatarDp = (r.hDp - 34).coerceIn(32, 52).toFloat()
        for (i in 0 until 5) {
            val c = list.getOrNull(i)
            rv.show(CC[i], c != null && i < max)
            if (c == null) continue
            val photo = c.photo?.let { try { BitmapFactory.decodeFile(Contacts.photoFile(r.ctx, it).path) } catch (e: Exception) { null } }
            rv.img(CA[i], Gfx.avatar(r.ctx, avatarDp, c.name, photo))
            rv.text(CN[i], c.name.split(" ").let { if (it.size > 2) it.takeLast(2).joinToString(" ") else c.name }, p.ink)
            rv.setOnClickPendingIntent(CC[i], Pi.launch(r.ctx, "call", c.number))
        }
        return rv
    }

    fun photo(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_photo)
        rv.bg(p)
        val f = Photos.pick(r.ctx, r.id)
        val bmp = f?.let {
            try {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(it.path, o)
                var sample = 1
                while (maxOf(o.outWidth, o.outHeight) / sample > 1400) sample *= 2
                BitmapFactory.decodeFile(it.path, BitmapFactory.Options().apply { inSampleSize = sample })?.let { b -> Gfx.fit(b, 720) }
            } catch (e: Exception) { null }
        }
        rv.show(R.id.p_img, bmp != null)
        rv.show(R.id.p_shade, bmp != null)
        rv.show(R.id.p_cap, bmp != null && r.hDp >= 110)
        rv.show(R.id.p_empty, bmp == null)
        if (bmp != null) {
            rv.img(R.id.p_img, bmp)
            rv.text(R.id.p_day, Fmt.weekday(r.now), Color.WHITE)
            val l = Lunar.of(r.now)
            rv.text(R.id.p_date, "${r.now.get(Calendar.DAY_OF_MONTH)} tháng ${r.now.get(Calendar.MONTH) + 1} · ${Bits.lunarShort(l)} ÂL", 0xE6FFFFFF.toInt())
            rv.setOnClickPendingIntent(android.R.id.background, Pi.action(r.ctx, "photo_next", widgetId = r.id))
        } else {
            rv.tint(p.accent, R.id.p_empty_icon)
            rv.text(R.id.p_empty_text, "Chạm để chọn ảnh", p.ink)
            rv.setOnClickPendingIntent(android.R.id.background, Pi.app(r.ctx, "photos"))
        }
        return rv
    }

    fun search(r: Rc): RemoteViews {
        val p = r.pal
        val rv = r.rv(R.layout.w_search)
        rv.bg(p)
        rv.tint(p.accent, R.id.s_icon)
        rv.text(R.id.s_hint, "Tìm kiếm trên web", p.sub)
        rv.tint(p.ink, R.id.s_mic, R.id.s_lens)
        rv.setOnClickPendingIntent(R.id.s_query, Pi.launch(r.ctx, "search"))
        rv.setOnClickPendingIntent(android.R.id.background, Pi.launch(r.ctx, "search"))
        rv.setOnClickPendingIntent(R.id.s_mic, Pi.launch(r.ctx, "voice"))
        rv.setOnClickPendingIntent(R.id.s_lens, Pi.launch(r.ctx, "lens"))
        return rv
    }
}
