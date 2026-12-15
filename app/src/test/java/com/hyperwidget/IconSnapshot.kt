package com.hyperwidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "xxhdpi")
class IconSnapshot {
    @Test
    fun launcherIcon() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val out = File(System.getProperty("snapshots.dir") ?: "build/snapshots").apply { mkdirs() }
        val s = 432
        val b = Bitmap.createBitmap(s * 2 + 40, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFFEEEEEE.toInt())
        for ((i, radius) in listOf(0.22f, 0.5f).withIndex()) {
            c.save()
            c.translate(i * (s + 40f), 0f)
            val clip = Path().apply { addRoundRect(0f, 0f, s.toFloat(), s.toFloat(), s * radius, s * radius, Path.Direction.CW) }
            c.clipPath(clip)
            val bg = ctx.getDrawable(R.drawable.ic_launcher_bg)!!
            val fg = ctx.getDrawable(R.drawable.ic_launcher_fg)!!
            // adaptive icons are 108dp with the visible 72dp in the middle
            val pad = (s * 18f / 72f).toInt()
            bg.setBounds(-pad, -pad, s + pad, s + pad); bg.draw(c)
            fg.setBounds(-pad, -pad, s + pad, s + pad); fg.draw(c)
            c.restore()
        }
        File(out, "launcher_icon.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
