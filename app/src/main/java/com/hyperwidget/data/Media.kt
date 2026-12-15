package com.hyperwidget.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.hyperwidget.core.Prefs
import java.io.File

data class NowPlaying(
    val title: String,
    val artist: String,
    val app: String,
    val pkg: String,
    val playing: Boolean,
    val position: Long,
    val duration: Long,
    val art: Bitmap?,
)

/** Last known media session, written by the notification listener. Persisted so widgets survive restarts. */
object Media {
    @Volatile var current: NowPlaying? = null

    private fun artFile(ctx: Context) = File(ctx.cacheDir, "art.png")

    fun save(ctx: Context, n: NowPlaying?) {
        current = n
        val sp = Prefs.store(ctx, "media").edit()
        if (n == null) {
            sp.clear().apply()
            artFile(ctx).delete()
            return
        }
        sp.putString("t", n.title).putString("a", n.artist).putString("app", n.app).putString("pkg", n.pkg)
            .putBoolean("p", n.playing).putLong("pos", n.position).putLong("dur", n.duration).apply()
        try {
            if (n.art != null) artFile(ctx).outputStream().use { n.art.compress(Bitmap.CompressFormat.PNG, 100, it) } else artFile(ctx).delete()
        } catch (e: Exception) {
        }
    }

    fun load(ctx: Context): NowPlaying? {
        current?.let { return it }
        val sp = Prefs.store(ctx, "media")
        val t = sp.getString("t", null) ?: return null
        val art = try { artFile(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } } catch (e: Exception) { null }
        return NowPlaying(t, sp.getString("a", "") ?: "", sp.getString("app", "") ?: "", sp.getString("pkg", "") ?: "",
            sp.getBoolean("p", false), sp.getLong("pos", 0), sp.getLong("dur", 0), art).also { current = it }
    }
}
