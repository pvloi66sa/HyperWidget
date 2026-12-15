package com.hyperwidget.service

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.hyperwidget.core.Shortcuts
import com.hyperwidget.ui.NoteEditActivity
import com.hyperwidget.ui.QuickTodoActivity

/** Invisible trampoline: turns a widget tap into the best available screen, with fallbacks. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val seg = intent.data?.pathSegments ?: emptyList()
        val key = seg.getOrNull(0) ?: ""
        val extra = seg.getOrNull(1)?.let { Uri.decode(it) } ?: ""
        try {
            route(key, extra)
        } catch (e: Exception) {
            Toast.makeText(this, "Không mở được", Toast.LENGTH_SHORT).show()
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun route(key: String, extra: String) {
        when (key) {
            "note_edit" -> startActivity(Intent(this, NoteEditActivity::class.java).putExtra("widget", extra.toIntOrNull() ?: 0))
            "todo_add" -> startActivity(Intent(this, QuickTodoActivity::class.java))
            "call" -> {
                val uri = Uri.parse("tel:" + extra)
                val i = if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) Intent(Intent.ACTION_CALL, uri) else Intent(Intent.ACTION_DIAL, uri)
                startActivity(i)
            }
            // a card tapped in a swipe-mode stack: "app:<screen>" opens our app, else a launch key
            "card" -> if (extra.startsWith("app:")) {
                startActivity(Intent(this, com.hyperwidget.ui.MainActivity::class.java).setData(Uri.parse("hyper://app/" + extra.removePrefix("app:"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else open(extra)
            "app" -> packageManager.getLaunchIntentForPackage(extra)?.let { startActivity(it) } ?: open("music")
            else -> open(key)
        }
    }

    private fun open(key: String) {
        for (i in Shortcuts.candidates(this, key)) {
            if (i == null) continue
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            } catch (e: Exception) {
                // try the next candidate
            }
        }
        Toast.makeText(this, "Không tìm thấy ứng dụng phù hợp trên máy", Toast.LENGTH_SHORT).show()
    }
}
