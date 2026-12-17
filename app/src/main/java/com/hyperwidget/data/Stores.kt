package com.hyperwidget.data

import android.content.Context
import com.hyperwidget.core.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.UUID

private fun newId() = UUID.randomUUID().toString().substring(0, 8)

private fun loadArr(ctx: Context, key: String): JSONArray =
    try { JSONArray(Prefs.store(ctx, "data").getString(key, "[]")) } catch (e: Exception) { JSONArray() }

private fun saveArr(ctx: Context, key: String, a: JSONArray) =
    Prefs.store(ctx, "data").edit().putString(key, a.toString()).apply()

// ---------------------------------------------------------------- Notes

data class NoteColor(val name: String, val bg: Int, val ink: Int, val sub: Int)

data class Note(val id: String, val text: String, val color: Int, val updated: Long) {
    val title: String get() = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: ""
    val body: String get() = text.lineSequence().dropWhile { it.isBlank() }.drop(1).joinToString("\n").trim()
}

object Notes {
    val COLORS = listOf(
        NoteColor("Vàng", 0xFFFFF1B8.toInt(), 0xFF3D3000.toInt(), 0xB33D3000.toInt()),
        NoteColor("Bạc hà", 0xFFCDF3E4.toInt(), 0xFF0B3B2C.toInt(), 0xB30B3B2C.toInt()),
        NoteColor("Trời", 0xFFD7E8FF.toInt(), 0xFF0E2A55.toInt(), 0xB30E2A55.toInt()),
        NoteColor("Hồng", 0xFFFFDCE5.toInt(), 0xFF57142A.toInt(), 0xB357142A.toInt()),
        NoteColor("Oải hương", 0xFFE6DEFF.toInt(), 0xFF2D1B66.toInt(), 0xB32D1B66.toInt()),
        NoteColor("Đêm", 0xFF26272D.toInt(), 0xFFF6F6F8.toInt(), 0xB3F6F6F8.toInt()),
        NoteColor("Theo giao diện", 0, 0, 0),
    )

    fun all(ctx: Context): List<Note> {
        val a = loadArr(ctx, "notes")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Note(it.getString("id"), it.optString("text"), it.optInt("color", 0), it.optLong("updated"))
        }.sortedByDescending { it.updated }
    }

    fun get(ctx: Context, id: String?): Note? = id?.let { i -> all(ctx).firstOrNull { it.id == i } }

    fun save(ctx: Context, n: Note): Note {
        val list = all(ctx).filter { it.id != n.id } + n.copy(updated = System.currentTimeMillis())
        saveArr(ctx, "notes", JSONArray().apply {
            list.forEach { put(JSONObject().put("id", it.id).put("text", it.text).put("color", it.color).put("updated", it.updated)) }
        })
        return n
    }

    fun create(ctx: Context, text: String = "", color: Int = 0) = save(ctx, Note(newId(), text, color, System.currentTimeMillis()))

    fun delete(ctx: Context, id: String) {
        saveArr(ctx, "notes", JSONArray().apply {
            all(ctx).filter { it.id != id }.forEach { put(JSONObject().put("id", it.id).put("text", it.text).put("color", it.color).put("updated", it.updated)) }
        })
    }

    fun boundId(ctx: Context, widgetId: Int): String? = Prefs.store(ctx, "data").getString("nb_$widgetId", null)
    fun bind(ctx: Context, widgetId: Int, noteId: String) = Prefs.store(ctx, "data").edit().putString("nb_$widgetId", noteId).apply()
    fun unbind(ctx: Context, widgetId: Int) = Prefs.store(ctx, "data").edit().remove("nb_$widgetId").apply()

    /** Note shown by a widget: the bound one, else the most recent. */
    fun forWidget(ctx: Context, widgetId: Int): Note? = get(ctx, boundId(ctx, widgetId)) ?: all(ctx).firstOrNull()
}

// ---------------------------------------------------------------- To-dos

data class Todo(
    val id: String,
    val text: String,
    val done: Boolean,
    val created: Long,
    val important: Boolean = false,
    /** Due time in epoch millis, 0 = no due date. */
    val due: Long = 0L,
) {
    fun overdue(now: Long = System.currentTimeMillis()) = !done && due in 1 until now
}

object Todos {
    fun all(ctx: Context): List<Todo> {
        val a = loadArr(ctx, "todos")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Todo(it.getString("id"), it.optString("text"), it.optBoolean("done"), it.optLong("created"), it.optBoolean("imp"), it.optLong("due", 0))
        }
    }

    fun get(ctx: Context, id: String) = all(ctx).firstOrNull { it.id == id }

    /** Open items first: dated ones soonest first, then undated (important, newest); completed last. */
    fun sorted(ctx: Context): List<Todo> = all(ctx).sortedWith(
        compareBy<Todo> { it.done }
            .thenBy { if (it.due > 0) 0 else 1 }
            .thenBy { if (it.due > 0) it.due else 0L }
            .thenByDescending { it.important }
            .thenByDescending { it.created },
    )

    private fun write(ctx: Context, list: List<Todo>) {
        saveArr(ctx, "todos", JSONArray().apply {
            list.forEach {
                put(JSONObject().put("id", it.id).put("text", it.text).put("done", it.done).put("created", it.created).put("imp", it.important).put("due", it.due))
            }
        })
        com.hyperwidget.service.TodoAlarms.sync(ctx)
    }

    fun add(ctx: Context, text: String, important: Boolean = false, due: Long = 0L) {
        if (text.isBlank()) return
        write(ctx, all(ctx) + Todo(newId(), text.trim(), false, System.currentTimeMillis(), important, due))
    }

    fun update(ctx: Context, t: Todo) = write(ctx, all(ctx).map { if (it.id == t.id) t else it })
    fun toggle(ctx: Context, id: String) = write(ctx, all(ctx).map { if (it.id == id) it.copy(done = !it.done) else it })
    fun complete(ctx: Context, id: String) = write(ctx, all(ctx).map { if (it.id == id) it.copy(done = true) else it })
    fun delete(ctx: Context, id: String) = write(ctx, all(ctx).filter { it.id != id })
    fun clearDone(ctx: Context) = write(ctx, all(ctx).filter { !it.done })

    /** Quick due presets: tonight 20:00 (or in 1 h if later), tomorrow 08:00. */
    fun tonight(): Long {
        val c = java.util.Calendar.getInstance()
        val t = (c.clone() as java.util.Calendar).apply { set(java.util.Calendar.HOUR_OF_DAY, 20); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
        return if (t.timeInMillis > c.timeInMillis + 30 * 60_000) t.timeInMillis else (c.timeInMillis / 60_000 + 60) * 60_000
    }

    fun tomorrowMorning(): Long = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_MONTH, 1); set(java.util.Calendar.HOUR_OF_DAY, 8); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Compact form for widgets: "15:00" today, "Mai 08:00" tomorrow, else "19/12". */
    fun shortDue(ctx: Context, due: Long, now: Long = System.currentTimeMillis()): String {
        val c = java.util.Calendar.getInstance().apply { timeInMillis = due }
        val dayDiff = Holidays.epochDay(c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.YEAR)) -
            Holidays.todayEpoch(java.util.Calendar.getInstance().apply { timeInMillis = now })
        val time = com.hyperwidget.core.Fmt.time(ctx, com.hyperwidget.core.Settings(ctx), due)
        return when (dayDiff) {
            0L -> time
            1L -> "Mai $time"
            else -> com.hyperwidget.core.Fmt.dm(c)
        }
    }

    /** "Hôm nay 15:00", "Ngày mai 08:00", "T5 19/12 09:00", prefixed "Quá hạn" when late. */
    fun dueLabel(ctx: Context, due: Long, now: Long = System.currentTimeMillis()): String {
        if (due <= 0) return ""
        val s = com.hyperwidget.core.Settings(ctx)
        val c = java.util.Calendar.getInstance().apply { timeInMillis = due }
        val dayDiff = Holidays.epochDay(c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.YEAR)) -
            Holidays.todayEpoch(java.util.Calendar.getInstance().apply { timeInMillis = now })
        val time = com.hyperwidget.core.Fmt.time(ctx, s, due)
        val day = when (dayDiff) {
            0L -> "Hôm nay"
            1L -> "Ngày mai"
            -1L -> "Hôm qua"
            else -> "${com.hyperwidget.core.Fmt.wdShort(c)} ${com.hyperwidget.core.Fmt.dm(c)}"
        }
        return (if (due < now) "Quá hạn · " else "") + "$day $time"
    }
}

// ---------------------------------------------------------------- Personal events / countdowns

data class Event(
    val id: String,
    val title: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val lunar: Boolean,
    val yearly: Boolean,
    val emoji: String,
) {
    /** Next occurrence on or after [fromEpoch], as epoch day; null if it already passed. */
    fun next(fromEpoch: Long): Long? {
        if (!yearly) {
            val s = if (lunar) Lunar.toSolar(day, month, year) ?: return null else intArrayOf(day, month, year)
            val e = Holidays.epochDay(s[0], s[1], s[2])
            return if (e >= fromEpoch) e else null
        }
        val y = Holidays.calOf(fromEpoch).get(Calendar.YEAR)
        for (yy in y - 1..y + 1) {
            val s = if (lunar) Lunar.toSolar(day, month, yy) ?: continue else intArrayOf(day.coerceAtMost(daysIn(month, yy)), month, yy)
            val e = Holidays.epochDay(s[0], s[1], s[2])
            if (e >= fromEpoch) return e
        }
        return null
    }

    /** How many years since the original year (anniversaries/birthdays). */
    fun yearsAt(epoch: Long): Int? {
        if (!yearly || year <= 0) return null
        val c = Holidays.calOf(epoch)
        val n = c.get(Calendar.YEAR) - year
        return n.takeIf { it > 0 }
    }

    private fun daysIn(m: Int, y: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
}

object Events {
    const val TET = "tet"

    fun all(ctx: Context): List<Event> {
        val a = loadArr(ctx, "events")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Event(it.getString("id"), it.optString("title"), it.optInt("d"), it.optInt("m"), it.optInt("y"), it.optBoolean("lunar"), it.optBoolean("yearly", true), it.optString("emoji", "⭐"))
        }
    }

    private fun write(ctx: Context, list: List<Event>) = saveArr(ctx, "events", JSONArray().apply {
        list.forEach {
            put(JSONObject().put("id", it.id).put("title", it.title).put("d", it.day).put("m", it.month).put("y", it.year)
                .put("lunar", it.lunar).put("yearly", it.yearly).put("emoji", it.emoji))
        }
    })

    fun save(ctx: Context, e: Event) = write(ctx, all(ctx).filter { it.id != e.id } + e)
    fun create(title: String, d: Int, m: Int, y: Int, lunar: Boolean, yearly: Boolean, emoji: String) = Event(newId(), title, d, m, y, lunar, yearly, emoji)
    fun delete(ctx: Context, id: String) {
        write(ctx, all(ctx).filter { it.id != id })
        if (pinned(ctx) == id) pin(ctx, TET)
    }

    fun pinned(ctx: Context): String = Prefs.store(ctx, "data").getString("cd_pin", TET) ?: TET
    fun pin(ctx: Context, id: String) = Prefs.store(ctx, "data").edit().putString("cd_pin", id).apply()

    /** Personal events as occurrences. */
    fun occurrences(ctx: Context, fromEpoch: Long): List<Occurrence> = all(ctx).mapNotNull { e ->
        e.next(fromEpoch)?.let { d ->
            val n = e.yearsAt(d)
            Occurrence(if (n != null) "${e.title} ($n năm)" else e.title, d, e.lunar, true, e.emoji, e.id)
        }
    }

    /** Merged personal + public holidays, soonest first. */
    fun upcoming(ctx: Context, fromEpoch: Long, limit: Int): List<Occurrence> =
        (occurrences(ctx, fromEpoch) + Holidays.upcoming(fromEpoch, 400, majorOnly = true))
            .sortedWith(compareBy<Occurrence> { it.epochDay }.thenBy { if (it.eventId != null) 0 else 1 })
            .take(limit)

    /** Per-widget choice: an event id, [TET], or "holiday:<title>". Null = use the default pin. */
    fun widgetTarget(ctx: Context, widgetId: Int): String? = Prefs.store(ctx, "data").getString("cd_w_$widgetId", null)
    fun setWidgetTarget(ctx: Context, widgetId: Int, target: String) = Prefs.store(ctx, "data").edit().putString("cd_w_$widgetId", target).apply()
    fun clearWidgetTarget(ctx: Context, widgetId: Int) = Prefs.store(ctx, "data").edit().remove("cd_w_$widgetId").apply()

    /** The countdown target: this widget's choice, else the default pin, else the next Tết. */
    fun countdown(ctx: Context, fromEpoch: Long, widgetId: Int = 0): Occurrence {
        val id = (if (widgetId != 0) widgetTarget(ctx, widgetId) else null) ?: pinned(ctx)
        if (id.startsWith("holiday:")) {
            val title = id.removePrefix("holiday:")
            Holidays.upcoming(fromEpoch, 400).firstOrNull { it.title == title }?.let { return it }
        }
        if (id != TET) {
            all(ctx).firstOrNull { it.id == id }?.let { e ->
                e.next(fromEpoch)?.let { d -> return Occurrence(e.title, d, e.lunar, true, e.emoji, e.id) }
            }
        }
        return Holidays.nextTet(fromEpoch)
    }
}

// ---------------------------------------------------------------- Quick contacts

data class QuickContact(val name: String, val number: String, val photo: String?)

object Contacts {
    fun all(ctx: Context): List<QuickContact> {
        val a = loadArr(ctx, "contacts")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            QuickContact(it.optString("name"), it.optString("num"), it.optString("photo").takeIf { p -> p.isNotBlank() })
        }
    }

    fun write(ctx: Context, list: List<QuickContact>) = saveArr(ctx, "contacts", JSONArray().apply {
        list.forEach { put(JSONObject().put("name", it.name).put("num", it.number).put("photo", it.photo ?: "")) }
    })

    fun photoFile(ctx: Context, name: String) = File(File(ctx.filesDir, "avatars").apply { mkdirs() }, name)
}

// ---------------------------------------------------------------- Photo frame

object Photos {
    fun dir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }
    fun all(ctx: Context): List<File> = dir(ctx).listFiles()?.filter { it.isFile }?.sortedBy { it.name } ?: emptyList()

    fun index(ctx: Context, widgetId: Int): Int = Prefs.store(ctx, "data").getInt("ph_$widgetId", 0)
    fun step(ctx: Context, widgetId: Int, by: Int = 1) {
        val sp = Prefs.store(ctx, "data")
        sp.edit().putInt("ph_$widgetId", sp.getInt("ph_$widgetId", 0) + by).apply()
    }

    /** Daily rotation + per-widget manual offset + widget id spread. */
    fun pick(ctx: Context, widgetId: Int): File? {
        val list = all(ctx)
        if (list.isEmpty()) return null
        val day = System.currentTimeMillis() / 86_400_000L
        return list[Math.floorMod(day + index(ctx, widgetId) + widgetId.toLong(), list.size.toLong()).toInt()]
    }
}

// ---------------------------------------------------------------- World clock

data class Zone(val id: String, val city: String)

object WorldClock {
    val CATALOG = listOf(
        Zone("Asia/Ho_Chi_Minh", "Hà Nội"), Zone("Asia/Tokyo", "Tokyo"), Zone("Asia/Seoul", "Seoul"),
        Zone("Asia/Shanghai", "Bắc Kinh"), Zone("Asia/Taipei", "Đài Bắc"), Zone("Asia/Hong_Kong", "Hồng Kông"),
        Zone("Asia/Singapore", "Singapore"), Zone("Asia/Bangkok", "Bangkok"), Zone("Asia/Kuala_Lumpur", "Kuala Lumpur"),
        Zone("Asia/Jakarta", "Jakarta"), Zone("Asia/Manila", "Manila"), Zone("Asia/Kolkata", "New Delhi"),
        Zone("Asia/Dubai", "Dubai"), Zone("Asia/Phnom_Penh", "Phnom Penh"), Zone("Asia/Vientiane", "Viêng Chăn"),
        Zone("Australia/Sydney", "Sydney"), Zone("Australia/Melbourne", "Melbourne"), Zone("Pacific/Auckland", "Auckland"),
        Zone("Europe/London", "London"), Zone("Europe/Paris", "Paris"), Zone("Europe/Berlin", "Berlin"),
        Zone("Europe/Prague", "Praha"), Zone("Europe/Warsaw", "Warsaw"), Zone("Europe/Moscow", "Moskva"),
        Zone("Europe/Rome", "Roma"), Zone("Europe/Madrid", "Madrid"), Zone("Europe/Amsterdam", "Amsterdam"),
        Zone("America/New_York", "New York"), Zone("America/Chicago", "Chicago"), Zone("America/Denver", "Denver"),
        Zone("America/Los_Angeles", "Los Angeles"), Zone("America/Toronto", "Toronto"), Zone("America/Vancouver", "Vancouver"),
        Zone("America/Sao_Paulo", "São Paulo"), Zone("America/Mexico_City", "Mexico City"), Zone("Pacific/Honolulu", "Honolulu"),
        Zone("Africa/Cairo", "Cairo"), Zone("Africa/Johannesburg", "Johannesburg"), Zone("UTC", "UTC"),
    )
    private val DEFAULT = listOf("Asia/Tokyo", "Asia/Seoul", "Europe/London", "America/New_York")

    fun selected(ctx: Context): List<Zone> {
        val raw = Prefs.store(ctx, "data").getString("zones", null)
        val ids = raw?.split(",")?.filter { it.isNotBlank() } ?: DEFAULT
        return ids.mapNotNull { id -> CATALOG.firstOrNull { it.id == id } }.take(4)
    }

    fun setSelected(ctx: Context, ids: List<String>) = Prefs.store(ctx, "data").edit().putString("zones", ids.take(4).joinToString(",")).apply()
}
