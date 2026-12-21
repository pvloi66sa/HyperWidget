package com.hyperwidget.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.BuildConfig
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Gfx
import com.hyperwidget.core.Prefs
import com.hyperwidget.core.Shortcuts
import com.hyperwidget.data.Contacts
import com.hyperwidget.data.Event
import com.hyperwidget.data.Events
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.Note
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Photos
import com.hyperwidget.data.Place
import com.hyperwidget.data.QuickContact
import com.hyperwidget.data.Todos
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.WorldClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

@Composable
private fun field(): androidx.compose.material3.TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = H.accent, unfocusedBorderColor = H.line, focusedContainerColor = H.card, unfocusedContainerColor = H.card,
)

// ------------------------------------------------------------------ weather location

@Composable
fun LocationScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sp = Prefs.sp(a)
    var busy by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf<Place>() }
    val gps = remember(v) { sp.getBoolean("gps", false) }
    val wx = remember(v) { WeatherRepo.cached(a) }

    fun refresh(locate: Boolean) {
        busy = true
        scope.launch {
            withContext(Dispatchers.IO) {
                if (locate && !Locator.locate(a)) withContext(Dispatchers.Main) { a.toast("Không xác định được vị trí. Hãy bật dịch vụ vị trí.") }
                WeatherRepo.refresh(a)
            }
            busy = false
            a.bump()
        }
    }

    val bgPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        com.hyperwidget.data.LocationSync.registerPassive(a); a.bump()
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            refresh(true)
            if (!com.hyperwidget.data.LocationSync.background(a)) a.toast("Tiếp theo: chọn “Cho phép mọi lúc” để vị trí tự cập nhật")
        } else a.toast("Chưa được cấp quyền vị trí")
    }
    val bg = remember(v) { com.hyperwidget.data.LocationSync.background(a) }
    val fixAt = remember(v) { com.hyperwidget.data.LocationSync.lastFix(a) }
    val interval = remember(v) { com.hyperwidget.core.Settings(a).weatherInterval }

    LazyColumn(contentPadding = screenPadding(false)) {
        item { SubHeader("Vị trí thời tiết", back) }
        item {
            HCard {
                Text(WeatherRepo.place(a).name, color = H.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                val st = com.hyperwidget.core.Settings(a)
                fun ago(t: Long): String {
                    val m = (System.currentTimeMillis() - t) / 60_000
                    return when { m < 1 -> "vừa xong"; m < 60 -> "$m phút trước"; m < 1440 -> "${m / 60} giờ trước"; else -> "${m / 1440} ngày trước" }
                }
                if (gps) Text(
                    if (fixAt > 0) "Vị trí cập nhật ${ago(fixAt)} (${Fmt.time(a, st, fixAt)})" else "Chưa lấy được vị trí",
                    color = H.sub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    if (wx != null) "Thời tiết cập nhật ${ago(wx.fetched)} (${Fmt.time(a, st, wx.fetched)}) · ${Fmt.temp(st, wx.temp)}" else "Chưa có dữ liệu thời tiết",
                    color = H.sub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                )
                wx?.let { w ->
                    if (w.source.isNotEmpty()) Text("Nguồn: ${w.source}", color = H.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    WeatherRepo.stored(a)?.obs?.let { o ->
                        Text("Trạm ${o.station} (${o.km} km) đo ${Fmt.temp(st, o.temp)} lúc ${Fmt.time(a, st, o.time * 1000)}", color = H.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                sp.getString("wx_err", null)?.takeIf { it.isNotBlank() }?.let { err ->
                    Text("Lần tải gần nhất: $err", color = Color(0xFFE5484D), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                Text(
                    "Tự cập nhật mỗi " + (if (interval >= 60) "${interval / 60} giờ" else "$interval phút") + " (đổi ở tab Giao diện → Thời tiết)",
                    color = H.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(12.dp))
                Pill(if (busy) "Đang cập nhật…" else "Cập nhật ngay", H.accent, onClick = { if (!busy) refresh(gps) }, filled = true)
            }
        }
        item { SectionTitle("Tự động") }
        item {
            HCard(padding = 6.dp) {
                SwitchRow("Theo vị trí hiện tại", "Thời tiết đi theo bạn khi di chuyển", gps, R.drawable.ic_nav, Color(0xFF2FA4FF)) { on ->
                    if (on) {
                        if (Locator.granted(a)) refresh(true)
                        else perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    } else {
                        sp.edit().putBoolean("gps", false).apply()
                        com.hyperwidget.data.LocationSync.registerPassive(a)
                        refresh(false)
                    }
                }
                if (gps) {
                    RowDivider()
                    ListRow(
                        "Cập nhật vị trí khi không mở app",
                        if (bg) "Đã bật “Cho phép mọi lúc”: vị trí tự cập nhật theo lịch và khi bạn di chuyển (tiết kiệm pin: dùng chung vị trí với ứng dụng khác)."
                        else "Cần chọn “Cho phép mọi lúc” trong quyền Vị trí. Nếu không, vị trí chỉ cập nhật khi bạn mở HyperWidget.",
                        R.drawable.ic_location_on, if (bg) Color(0xFF1DB876) else Color(0xFFFF8A00),
                    ) {
                        if (bg) Pill("Đã bật", H.good) else Pill("Bật", H.accent, onClick = {
                            if (Locator.granted(a)) bgPerm.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            else perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }, filled = true)
                    }
                }
            }
        }
        item { SectionTitle("Nguồn dự báo") }
        item {
            val st = com.hyperwidget.core.Settings(a)
            val src = remember(v) { st.weatherSource }
            HCard(padding = 6.dp) {
                Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp)) {
                    Text(
                        when (src) {
                            "ecmwf" -> "Chỉ dùng mô hình châu Âu ECMWF. Nếu không tải được sẽ dùng MET Norway."
                            "metno" -> "Chỉ dùng Viện Khí tượng Na Uy (dựa trên ECMWF, không giới hạn lượt tải)."
                            else -> "Nhiệt độ theo mô hình tốt nhất của Open-Meteo cho từng nơi; chỉ báo mưa khi đa số 4 mô hình ECMWF, ICON, GFS, UKMO cùng dự báo. Đối chiếu 7 ngày với trạm Nội Bài, Đà Nẵng, Tân Sơn Nhất: nhiệt độ lệch trung bình 1°C, báo mưa/không mưa đúng 88% số giờ (một mô hình: 75%). Nếu Open-Meteo quá tải sẽ tự dùng MET Norway."
                        },
                        color = H.sub, fontSize = 12.5.sp, lineHeight = 17.sp,
                    )
                    Row(Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("auto" to "Kết hợp (khuyên dùng)", "ecmwf" to "ECMWF", "metno" to "MET Norway").forEach { (k, label) ->
                            Pill(label, if (src == k) H.accent else H.sub, onClick = { st.weatherSource = k; refresh(gps) }, filled = src == k)
                        }
                    }
                }
                RowDivider()
                SwitchRow(
                    "Hiệu chỉnh theo trạm đo",
                    "Dùng nhiệt độ và thời tiết đo thực tế tại sân bay gần nhất (trong 60 km) cho hiện tại và vài giờ tới",
                    st.weatherStation, R.drawable.ic_place, Color(0xFF1DB876),
                ) { st.weatherStation = it; refresh(gps) }
            }
        }
        item { SectionTitle("Tìm thành phố") }
        item {
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Ví dụ: Hội An, Tokyo, Paris…") }, singleLine = true,
                shape = RoundedCornerShape(18.dp), colors = field(),
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, tint = H.sub) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (q.isNotBlank()) scope.launch {
                        val r = withContext(Dispatchers.IO) { WeatherRepo.search(q) }
                        results.clear(); results.addAll(r)
                        if (r.isEmpty()) a.toast("Không tìm thấy hoặc không có mạng")
                    }
                }),
            )
        }
        if (results.isNotEmpty()) item {
            HCard(Modifier.padding(top = 10.dp), padding = 6.dp) {
                results.forEach { p ->
                    ListRow(p.name, p.detail, onClick = {
                        WeatherRepo.setPlace(a, p); results.clear(); q = ""; refresh(false)
                    })
                }
            }
        }
        item { SectionTitle("Thành phố Việt Nam") }
        item {
            HCard(padding = 6.dp) {
                WeatherRepo.CITIES.forEach { p ->
                    val sel = !gps && WeatherRepo.place(a).name == p.name
                    ListRow(p.name, onClick = { WeatherRepo.setPlace(a, p); refresh(false) }) {
                        if (sel) Icon(painterResource(R.drawable.ic_check), null, tint = H.accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ notes

@Composable
fun NotesScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val notes = remember(v) { Notes.all(a) }
    var editing by remember { mutableStateOf<Note?>(null) }
    LazyColumn(contentPadding = screenPadding(false), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SubHeader("Ghi chú", back) { Pill("+ Ghi chú mới", H.accent, onClick = { editing = Note("", "", 0, 0) }, filled = true) }
        }
        if (notes.isEmpty()) item { Empty(R.drawable.ic_note, "Chưa có ghi chú nào") }
        items(notes, key = { it.id }) { n ->
            val c = Notes.COLORS.getOrElse(n.color) { Notes.COLORS[0] }
            val bg = if (c.bg == 0) H.card else Color(c.bg)
            val ink = if (c.bg == 0) H.ink else Color(c.ink)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg).clickable { editing = n }.padding(16.dp),
            ) {
                Text(n.title.ifBlank { "(Trống)" }, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (n.body.isNotBlank()) Text(n.body, color = ink.copy(alpha = 0.75f), fontSize = 13.5.sp, maxLines = 4, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item { Text("Mẹo: chạm vào widget Ghi chú để sửa nhanh ngay trên màn hình chính.", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(6.dp)) }
    }
    editing?.let { n ->
        NoteEditorDialog(n, onDismiss = { editing = null }) { text, color, delete ->
            if (delete) Notes.delete(a, n.id)
            else if (text.isNotBlank()) {
                if (n.id.isBlank()) Notes.create(a, text, color) else Notes.save(a, n.copy(text = text, color = color))
            }
            editing = null
        }
    }
}

// ------------------------------------------------------------------ countdown target for one widget

@Composable
fun CountdownPicker(a: MainActivity, v: Int, widgetId: Int, back: () -> Unit) {
    val today = Holidays.todayEpoch()
    val current = remember(v) { Events.widgetTarget(a, widgetId) ?: Events.pinned(a) }
    val events = remember(v) { Events.all(a) }
    val holidays = remember(v) { Holidays.upcoming(today, 365, majorOnly = true).distinctBy { it.title }.filter { it.title != "Tết Nguyên Đán" } }
    fun choose(target: String, name: String) {
        Events.setWidgetTarget(a, widgetId, target)
        Thread { com.hyperwidget.widget.Widgets.update(a, com.hyperwidget.widget.Kind.COUNTDOWN) }.start()
        a.toast("Widget sẽ đếm ngược tới $name")
        back()
    }
    @Composable
    fun mark(on: Boolean) {
        if (on) Icon(painterResource(R.drawable.ic_circle_check), null, tint = H.accent, modifier = Modifier.size(24.dp))
        else Icon(painterResource(R.drawable.ic_circle), null, tint = H.line, modifier = Modifier.size(24.dp))
    }
    LazyColumn(contentPadding = screenPadding(false)) {
        item { SubHeader("Đếm ngược cho widget này", back) }
        item { Text("Mỗi widget Đếm ngược có thể đếm tới một ngày khác nhau.", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(6.dp)) }
        item { SectionTitle("Của bạn") }
        item {
            HCard(padding = 6.dp) {
                val tet = Holidays.nextTet(today)
                ListRow("🧧 ${tet.title}", "Còn ${tet.epochDay - today} ngày · tự chuyển sang Tết năm sau", onClick = { choose(Events.TET, tet.title) }) { mark(current == Events.TET) }
                events.forEach { e ->
                    RowDivider()
                    val n = e.next(today)
                    ListRow("${e.emoji} ${e.title}", describe(e) + (n?.let { " · còn ${it - today} ngày" } ?: " · đã qua"), onClick = { choose(e.id, e.title) }) { mark(current == e.id) }
                }
            }
        }
        item { SectionTitle("Ngày lễ") }
        item {
            HCard(padding = 6.dp) {
                holidays.forEachIndexed { i, o ->
                    if (i > 0) RowDivider()
                    val c = Holidays.calOf(o.epochDay)
                    ListRow("${o.emoji} ${o.title}", "${Fmt.dm(c)}/${c.get(Calendar.YEAR)} · còn ${o.epochDay - today} ngày", onClick = { choose("holiday:${o.title}", o.title) }) {
                        mark(current == "holiday:${o.title}")
                    }
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                Pill("+ Tạo sự kiện mới", H.accent, onClick = { a.sub.value = "events" })
            }
        }
    }
}

// ------------------------------------------------------------------ to-dos

/** Opens Android's date then time pickers; calls [onPick] with the chosen epoch millis. */
fun pickDateTime(ctx: android.content.Context, start: Long, onPick: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { if (start > 0) timeInMillis = start else { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0) } }
    android.app.DatePickerDialog(ctx, { _, y, m, d ->
        android.app.TimePickerDialog(ctx, { _, h, min ->
            onPick(Calendar.getInstance().apply { clear(); set(y, m, d, h, min) }.timeInMillis)
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(ctx)).show()
    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

@Composable
fun DueChips(due: Long, onChange: (Long) -> Unit) {
    val ctx = ctx()
    val presets = listOf("Không hạn" to 0L, "Tối nay" to Todos.tonight(), "Sáng mai" to Todos.tomorrowMorning())
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { (label, v) ->
            val on = if (v == 0L) due == 0L else due == v
            Pill(label, if (on) H.accent else H.sub, onClick = { onChange(v) }, filled = on)
        }
        val custom = due != 0L && presets.none { it.second == due }
        Pill(if (custom) "⏰ " + Todos.dueLabel(ctx, due) else "Chọn giờ…", if (custom) H.accent else H.sub, onClick = { pickDateTime(ctx, due) { onChange(it) } }, filled = custom)
    }
}

@Composable
fun TodosScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val list = remember(v) { Todos.sorted(a) }
    var text by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(0L) }
    var editDue by remember { mutableStateOf<com.hyperwidget.data.Todo?>(null) }
    fun add() {
        if (text.isNotBlank()) {
            Todos.add(a, text, due = due)
            if (due > 0 && !com.hyperwidget.service.Reminders.canPost(a)) a.toast("Bật thông báo ở Thiết lập → Nhắc nhở để được nhắc đúng giờ")
            text = ""; due = 0L
        }
    }
    LazyColumn(contentPadding = screenPadding(false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SubHeader("Việc cần làm", back) }
        item {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("Thêm việc mới…") }, singleLine = true,
                shape = RoundedCornerShape(18.dp), colors = field(),
                trailingIcon = {
                    Box(Modifier.padding(end = 6.dp).size(36.dp).clip(CircleShape).background(H.accent).clickable { add() }, contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_add), "Thêm", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
        }
        item { DueChips(due) { due = it } }
        if (list.isEmpty()) item { Empty(R.drawable.ic_checklist, "Không còn việc nào 🎉") }
        items(list, key = { it.id }) { t ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(H.card).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (t.done) R.drawable.ic_circle_check else R.drawable.ic_circle), null,
                    tint = if (t.done) H.accent else if (t.overdue()) Color(0xFFE5383B) else H.sub,
                    modifier = Modifier.size(26.dp).clip(CircleShape).clickable { Todos.toggle(a, t.id) },
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.text, color = if (t.done) H.sub else H.ink, fontSize = 15.sp, textDecoration = if (t.done) TextDecoration.LineThrough else null)
                    if (t.due > 0 && !t.done) Text(
                        "⏰ " + Todos.dueLabel(a, t.due), color = if (t.overdue()) Color(0xFFE5383B) else H.accent, fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (!t.done) {
                    Icon(
                        painterResource(R.drawable.ic_alarm), "Đặt hạn", tint = if (t.due > 0) H.accent else H.line,
                        modifier = Modifier.size(23.dp).clip(CircleShape).clickable { editDue = t },
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Icon(
                    painterResource(R.drawable.ic_star), "Quan trọng", tint = if (t.important) Color(0xFFF5A300) else H.line,
                    modifier = Modifier.size(24.dp).clip(CircleShape).clickable { Todos.update(a, t.copy(important = !t.important)) },
                )
                Spacer(Modifier.width(10.dp))
                Icon(painterResource(R.drawable.ic_delete), "Xóa", tint = H.sub, modifier = Modifier.size(22.dp).clip(CircleShape).clickable { Todos.delete(a, t.id) })
            }
        }
        if (list.any { it.done }) item {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                Pill("Xóa các việc đã xong", Color(0xFFE5383B), onClick = { Todos.clearDone(a) })
            }
        }
    }
    editDue?.let { t ->
        AlertDialog(
            onDismissRequest = { editDue = null },
            containerColor = H.card,
            title = { Text("Hạn cho “${t.text}”") },
            text = { DueChips(t.due) { Todos.update(a, t.copy(due = it)); editDue = null } },
            confirmButton = { TextButton({ editDue = null }) { Text("Đóng") } },
        )
    }
}

// ------------------------------------------------------------------ events & countdown

@Composable
fun EventsScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val events = remember(v) { Events.all(a) }
    val pinned = remember(v) { Events.pinned(a) }
    val today = Holidays.todayEpoch()
    val holidays = remember(v) { Holidays.upcoming(today, 365) }
    var adding by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = screenPadding(false)) {
        item { SubHeader("Sự kiện & đếm ngược", back) { Pill("+ Thêm", H.accent, onClick = { adding = true }, filled = true) } }
        item { SectionTitle("Mặc định cho widget Đếm ngược (chạm vào từng widget để chọn riêng)") }
        item {
            HCard(padding = 6.dp) {
                val tet = Holidays.nextTet(today)
                ListRow("🧧 ${tet.title} (tự động)", "Còn ${tet.epochDay - today} ngày", onClick = { Events.pin(a, Events.TET) }) {
                    if (pinned == Events.TET) Icon(painterResource(R.drawable.ic_circle_check), null, tint = H.accent, modifier = Modifier.size(24.dp))
                }
                events.forEach { e ->
                    RowDivider()
                    val next = e.next(today)
                    ListRow("${e.emoji} ${e.title}", describe(e) + (next?.let { " · còn ${it - today} ngày" } ?: " · đã qua"), onClick = { Events.pin(a, e.id) }) {
                        if (pinned == e.id) Icon(painterResource(R.drawable.ic_circle_check), null, tint = H.accent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Icon(painterResource(R.drawable.ic_delete), "Xóa", tint = H.sub, modifier = Modifier.size(22.dp).clip(CircleShape).clickable { Events.delete(a, e.id) })
                    }
                }
            }
        }
        if (events.isEmpty()) item {
            Text("Thêm sinh nhật, ngày cưới, ngày giỗ (theo âm lịch)… để widget nhắc bạn.", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(8.dp))
        }
        item { SectionTitle("Ngày lễ trong năm") }
        item {
            HCard(padding = 6.dp) {
                holidays.take(24).forEachIndexed { i, o ->
                    if (i > 0) RowDivider()
                    val c = Holidays.calOf(o.epochDay)
                    val l = Lunar.of(c)
                    ListRow(
                        "${o.emoji} ${o.title}",
                        "${Fmt.weekday(c)}, ${Fmt.dm(c)}/${c.get(Calendar.YEAR)} · ${l.day}/${l.month} ÂL",
                    ) {
                        Text(Fmt.daysWord(o.epochDay - today), color = if (o.epochDay - today <= 7) H.accent else H.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
    if (adding) EventDialog(onDismiss = { adding = false }) { e -> Events.save(a, e); adding = false }
}

private fun describe(e: Event) = buildString {
    append("${e.day}/${e.month}")
    if (!e.yearly) append("/${e.year}")
    append(if (e.lunar) " âm lịch" else " dương lịch")
    if (e.yearly) append(" · hằng năm")
}

@Composable
internal fun EventDialog(
    onDismiss: () -> Unit,
    initDay: Int? = null,
    initMonth: Int? = null,
    initYear: Int? = null,
    initLunar: Boolean = false,
    onSave: (Event) -> Unit,
) {
    val now = Calendar.getInstance()
    var title by remember { mutableStateOf("") }
    var d by remember { mutableStateOf((initDay ?: now.get(Calendar.DAY_OF_MONTH)).toString()) }
    var m by remember { mutableStateOf((initMonth ?: (now.get(Calendar.MONTH) + 1)).toString()) }
    var y by remember { mutableStateOf((initYear ?: now.get(Calendar.YEAR)).toString()) }
    var lunar by remember { mutableStateOf(initLunar) }
    var yearly by remember { mutableStateOf(true) }
    val emojis = listOf("🎂", "💍", "💝", "🎓", "✈️", "🏠", "🙏", "🎉", "⭐", "👶")
    var emoji by remember { mutableStateOf(emojis[0]) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = H.card,
        title = { Text("Sự kiện mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, placeholder = { Text("Tên: Sinh nhật mẹ, Ngày cưới…") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = field())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    emojis.forEach { e ->
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(if (e == emoji) H.accent.copy(alpha = 0.18f) else Color.Transparent).clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 16.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
                    OutlinedTextField(d, { d = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), label = { Text("Ngày") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = field())
                    OutlinedTextField(m, { m = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), label = { Text("Tháng") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = field())
                    OutlinedTextField(y, { y = it.filter(Char::isDigit).take(4) }, Modifier.weight(1.3f), label = { Text("Năm") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = field())
                }
                Segmented(listOf("Dương lịch", "Âm lịch"), if (lunar) 1 else 0) { lunar = it == 1 }
                Segmented(listOf("Lặp hằng năm", "Một lần"), if (yearly) 0 else 1) { yearly = it == 0 }
                Text(
                    if (yearly) "Năm dùng để tính số năm kỷ niệm (để 0 nếu không cần)." else "Sự kiện chỉ diễn ra một lần vào ngày trên.",
                    color = H.sub, fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            TextButton({
                val dd = d.toIntOrNull() ?: 0
                val mm = m.toIntOrNull() ?: 0
                val yy = y.toIntOrNull() ?: 0
                if (title.isBlank() || dd !in 1..31 || mm !in 1..12 || (!yearly && yy < 1900)) return@TextButton
                onSave(Events.create(title.trim(), dd, mm, yy, lunar, yearly, emoji))
            }) { Text("Lưu") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Hủy") } },
    )
}

// ------------------------------------------------------------------ quick contacts

@Composable
fun ContactsScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val list = remember(v) { Contacts.all(a) }
    val callGranted = remember(v) { a.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED }
    val callPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { a.bump() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        try {
            a.contentResolver.query(
                uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0) ?: ""
                    val num = c.getString(1) ?: ""
                    var photo: String? = null
                    c.getString(2)?.let { p ->
                        try {
                            val f = "c_${System.currentTimeMillis()}.png"
                            a.contentResolver.openInputStream(Uri.parse(p))?.use { ins ->
                                BitmapFactory.decodeStream(ins)?.let { b -> Contacts.photoFile(a, f).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; photo = f }
                            }
                        } catch (e: Exception) {
                        }
                    }
                    Contacts.write(a, (Contacts.all(a) + QuickContact(name, num, photo)).take(5))
                }
            }
        } catch (e: Exception) {
            a.toast("Không đọc được liên hệ")
        }
    }
    LazyColumn(contentPadding = screenPadding(false)) {
        item {
            SubHeader("Liên hệ nhanh", back) {
                if (list.size < 5) Pill("+ Thêm", H.accent, onClick = {
                    try { pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } catch (e: Exception) { a.toast("Không mở được Danh bạ") }
                }, filled = true)
            }
        }
        item {
            HCard(padding = 6.dp) {
                if (list.isEmpty()) Empty(R.drawable.ic_person, "Chưa có ai — thêm tối đa 5 người")
                list.forEachIndexed { i, c ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val bmp = remember(c) { Gfx.avatar(a, 42f, c.name, c.photo?.let { BitmapFactory.decodeFile(Contacts.photoFile(a, it).path) }) }
                        Image(bmp.asImageBitmap(), null, Modifier.size(42.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(c.name, color = H.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text(c.number, color = H.sub, fontSize = 13.sp)
                        }
                        Icon(painterResource(R.drawable.ic_delete), "Xóa", tint = H.sub, modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                            Contacts.write(a, list.filterIndexed { j, _ -> j != i })
                        })
                    }
                }
            }
        }
        if (BuildConfig.FULL) item { SectionTitle("Cách gọi") }
        if (BuildConfig.FULL) item {
            HCard(padding = 6.dp) {
                SwitchRow("Gọi trực tiếp", if (callGranted) "Chạm vào ảnh là gọi ngay" else "Đang mở bàn phím quay số trước khi gọi", callGranted, R.drawable.ic_phone, Color(0xFF1DB876)) {
                    if (!callGranted) callPerm.launch(Manifest.permission.CALL_PHONE) else a.toast("Tắt trong Cài đặt → Ứng dụng → HyperWidget → Quyền")
                }
            }
        }
    }
}

// ------------------------------------------------------------------ photos

@Composable
fun PhotosScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val files = remember(v) { Photos.all(a) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            withContext(Dispatchers.IO) {
                uris.forEachIndexed { i, u ->
                    try {
                        val src = ImageDecoder.createSource(a.contentResolver, u)
                        val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                            val m = maxOf(info.size.width, info.size.height)
                            if (m > 1440) dec.setTargetSampleSize(m / 1440 + 1)
                            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                        File(Photos.dir(a), "p_${System.currentTimeMillis()}_$i.jpg").outputStream().use { Gfx.fit(bmp, 1440).compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    } catch (e: Exception) {
                    }
                }
            }
            busy = false
            Prefs.store(a, "data").edit().putLong("photos_changed", System.currentTimeMillis()).apply()
        }
    }
    LazyColumn(contentPadding = screenPadding(false), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SubHeader("Khung ảnh", back) {
                Pill(if (busy) "Đang thêm…" else "+ Thêm ảnh", H.accent, onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, filled = true)
            }
        }
        item { Text("Ảnh tự đổi mỗi ngày; chạm vào widget để xem ảnh tiếp theo. Ảnh được lưu riêng trong ứng dụng.", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp)) }
        if (files.isEmpty()) item { Empty(R.drawable.ic_image, "Chưa có ảnh nào") }
        items(files.chunked(3)) { rowFiles ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowFiles.forEach { f ->
                    val thumb = remember(f) { decodeThumb(f) }
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(H.cardAlt)) {
                        thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Crop) }
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                                .clickable { f.delete(); Prefs.store(a, "data").edit().putLong("photos_changed", System.currentTimeMillis()).apply() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(painterResource(R.drawable.ic_close), "Xóa", tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }
                repeat(3 - rowFiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun decodeThumb(f: File): Bitmap? = try {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, o)
    var s = 1
    while (maxOf(o.outWidth, o.outHeight) / s > 400) s *= 2
    BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
} catch (e: Exception) {
    null
}

// ------------------------------------------------------------------ shortcuts

@Composable
fun ShortcutsScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val sel = remember(v) { Shortcuts.selected(a).map { it.key } }
    LazyColumn(contentPadding = screenPadding(false), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { SubHeader("Phím tắt", back) }
        item {
            Text(
                "Chọn tối đa 8 lối tắt theo thứ tự. Widget mini hiện 4 lối tắt đầu tiên. Đã chọn ${sel.size}/8.",
                color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        items(Shortcuts.CATALOG.chunked(4)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s ->
                    val idx = sel.indexOf(s.key)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (idx >= 0) H.accent.copy(alpha = 0.12f) else H.card)
                            .clickable {
                                val n = if (idx >= 0) sel - s.key else if (sel.size < 8) sel + s.key else { a.toast("Tối đa 8 lối tắt"); sel }
                                Shortcuts.setSelected(a, n)
                            }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            val bmp = remember(s.key) {
                                val app = s.appIcon?.let { p -> try { a.packageManager.getApplicationIcon(p) } catch (e: Exception) { null } }
                                Gfx.iconTile(a, 44f, s.c1, s.c2, s.icon, app)
                            }
                            Image(bmp.asImageBitmap(), null, Modifier.size(44.dp))
                            if (idx >= 0) Box(
                                Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(H.accent),
                                contentAlignment = Alignment.Center,
                            ) { Text("${idx + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                        Text(s.label, color = H.ink, fontSize = 11.5.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ------------------------------------------------------------------ world clock

@Composable
fun WorldClockScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val sel = remember(v) { WorldClock.selected(a).map { it.id } }
    LazyColumn(contentPadding = screenPadding(false)) {
        item { SubHeader("Giờ thế giới", back) }
        item { Text("Chọn tối đa 4 thành phố (đã chọn ${sel.size}/4).", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(6.dp)) }
        item {
            HCard(padding = 6.dp) {
                WorldClock.CATALOG.forEach { z ->
                    val on = z.id in sel
                    val tz = java.util.TimeZone.getTimeZone(z.id)
                    val c = Calendar.getInstance(tz)
                    val off = tz.getOffset(System.currentTimeMillis()) / 60000
                    ListRow(
                        z.city, "%02d:%02d · GMT%s%d%s".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), if (off >= 0) "+" else "−", kotlin.math.abs(off) / 60, if (off % 60 != 0) ":%02d".format(kotlin.math.abs(off) % 60) else ""),
                        onClick = {
                            val n = if (on) sel - z.id else if (sel.size < 4) sel + z.id else { a.toast("Tối đa 4 thành phố"); sel }
                            WorldClock.setSelected(a, n)
                        },
                    ) {
                        if (on) Icon(painterResource(R.drawable.ic_circle_check), null, tint = H.accent, modifier = Modifier.size(24.dp))
                        else Icon(painterResource(R.drawable.ic_circle), null, tint = H.line, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ widget stacks

@Composable
fun StacksScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val S = com.hyperwidget.widget.Stacks
    val auto = remember(v) { S.autoMode(a) }
    val swipe = remember(v) { S.swipe(a) }
    LazyColumn(contentPadding = screenPadding(false)) {
        item { SubHeader("Ngăn xếp tiện ích", back) }
        item {
            HCard {
                Text("Gộp nhiều widget cùng cỡ vào một ô", color = H.ink, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Thêm widget “Ngăn xếp 2×2”, “4×2” hoặc “4×4” ra màn hình chính rồi chọn các thẻ bên dưới.",
                    color = H.sub, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        item { SectionTitle("Cách chuyển thẻ") }
        item {
            HCard {
                Segmented(listOf("Chạm cột chấm", "Vuốt (thử nghiệm)"), if (swipe) 1 else 0) { S.setSwipe(a, it == 1) }
                Text(
                    if (!swipe) "Chạm vào cột chấm bên phải để sang thẻ kế tiếp. Các nút trong thẻ (đánh dấu việc, điều khiển nhạc…) vẫn dùng được."
                    else "Vuốt lên hoặc xuống trên widget để đổi thẻ. Chạm vào thẻ sẽ mở màn hình tương ứng; các nút nhỏ trong thẻ không bấm được ở chế độ này. Chế độ thử nghiệm: nếu widget trống hoặc không vuốt được, hãy chọn lại “Chạm cột chấm”.",
                    color = H.sub, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
                )
            }
        }
        item { SectionTitle("Tự đổi thẻ") }
        item {
            HCard {
                Segmented(listOf("Tắt", "Lần lượt", "Thông minh"), auto) { S.setAutoMode(a, it) }
                Text(
                    when (auto) {
                        S.AUTO_ROTATE -> "Khoảng 15 phút chuyển sang thẻ kế tiếp một lần."
                        S.AUTO_SMART -> "Tự hiện thẻ hợp lúc: đang nghe nhạc → Nhạc; sắp có lịch hẹn → Lịch trình; đang sạc hoặc pin yếu → Pin; buổi sáng → Thời tiết; buổi tối → Việc cần làm."
                        else -> "Thẻ chỉ đổi khi bạn chạm hoặc vuốt."
                    },
                    color = H.sub, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
                )
            }
        }
        for (size in com.hyperwidget.widget.StackSize.entries) {
            val chosen = S.cards(a, size)
            item { SectionTitle("Ngăn xếp ${size.label} · ${chosen.size}/${S.MAX} thẻ") }
            item {
                HCard(padding = 6.dp) {
                    chosen.forEachIndexed { i, k ->
                        if (i > 0) RowDivider()
                        ListRow(k.title, null) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(H.accent), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            if (i > 0) Icon(
                                painterResource(R.drawable.ic_chev_left), "Lên trên", tint = H.sub,
                                modifier = Modifier.size(26.dp).graphicsLayer(rotationZ = 90f).clip(CircleShape).clickable {
                                    S.setCards(a, size, chosen.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) })
                                },
                            ) else Spacer(Modifier.width(26.dp))
                            Spacer(Modifier.width(8.dp))
                            Icon(painterResource(R.drawable.ic_close), "Bỏ khỏi ngăn xếp", tint = H.sub, modifier = Modifier.size(22.dp).clip(CircleShape).clickable {
                                if (chosen.size > 1) S.setCards(a, size, chosen - k) else a.toast("Ngăn xếp cần ít nhất 1 thẻ")
                            })
                        }
                    }
                    val rest = S.eligible(size) - chosen.toSet()
                    if (rest.isNotEmpty()) {
                        RowDivider()
                        Text("Thêm thẻ", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp))
                        rest.forEach { k ->
                            ListRow(k.title, k.desc, onClick = {
                                if (chosen.size < S.MAX) S.setCards(a, size, chosen + k) else a.toast("Tối đa 6 thẻ")
                            }) { Icon(painterResource(R.drawable.ic_add), "Thêm", tint = H.accent, modifier = Modifier.size(22.dp)) }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "Về xếp chồng gốc của HyperOS: Xiaomi chỉ cho xếp chồng các widget có trong kho widget của Xiaomi, " +
                    "vì vậy HyperWidget dùng Ngăn xếp riêng này. Bản thử nghiệm “xep-chong” (xem README) thử mở khóa xếp chồng gốc.",
                color = H.sub, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 14.dp),
            )
        }
    }
}
