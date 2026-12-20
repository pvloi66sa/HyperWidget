package com.hyperwidget.core

import android.content.Context
import org.json.JSONObject

/**
 * Exports/imports everything the user typed or chose (notes, to-dos, events, contacts,
 * shortcuts, stacks, world clock, reminders, look & feel) as one JSON document.
 * Caches, per-widget bindings (widget ids change after reinstall) and photos are left out.
 */
object Backup {
    private val FILES = listOf(Prefs.FILE, "data")
    private val SKIP = Regex(
        "^(wx_cache|wx_ok|wx_err|om_rest|wp_light|last_day|last_night|live|torch_on|sync_last|gtime|glat|glon|gname|rain_alert|" +
            "todo_alarm_ids|photos_changed|welcome_done|nb_\\d+|ph_\\d+|stk_\\d+|cd_w_\\d+)$",
    )

    fun export(ctx: Context): String {
        val root = JSONObject().put("app", "HyperWidget").put("format", 1).put("created", System.currentTimeMillis())
        val files = JSONObject()
        for (f in FILES) {
            val out = JSONObject()
            for ((k, v) in Prefs.store(ctx, f).all) {
                if (SKIP.matches(k) || v == null) continue
                val t = when (v) {
                    is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"; is Set<*> -> "ss"; else -> continue
                }
                out.put(k, JSONObject().put("t", t).put("v", if (v is Set<*>) org.json.JSONArray(v.toList()) else v))
            }
            files.put(f, out)
        }
        return root.put("prefs", files).toString(2)
    }

    /** Returns the number of values restored; throws on a file that is not a HyperWidget backup. */
    fun import(ctx: Context, text: String): Int {
        val root = JSONObject(text)
        require(root.optString("app") == "HyperWidget") { "Không phải tệp sao lưu HyperWidget" }
        val files = root.getJSONObject("prefs")
        var n = 0
        for (f in FILES) {
            val src = files.optJSONObject(f) ?: continue
            val e = Prefs.store(ctx, f).edit()
            for (k in src.keys()) {
                if (SKIP.matches(k)) continue
                val o = src.getJSONObject(k)
                when (o.getString("t")) {
                    "b" -> e.putBoolean(k, o.getBoolean("v"))
                    "i" -> e.putInt(k, o.getInt("v"))
                    "l" -> e.putLong(k, o.getLong("v"))
                    "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                    "s" -> e.putString(k, o.getString("v"))
                    "ss" -> e.putStringSet(k, o.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
                    else -> continue
                }
                n++
            }
            e.apply()
        }
        return n
    }
}
