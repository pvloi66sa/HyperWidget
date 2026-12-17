package com.hyperwidget.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hyperwidget.R
import com.hyperwidget.core.Shortcuts
import com.hyperwidget.data.Contacts
import com.hyperwidget.data.Events
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Photos
import com.hyperwidget.data.Todos
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.WorldClock

@Composable
fun ContentScreen(a: MainActivity, v: Int) {
    val go: (String) -> Unit = { a.sub.value = it }
    val notes = remember(v) { Notes.all(a).size }
    val todos = remember(v) { Todos.all(a).count { !it.done } }
    val events = remember(v) { Events.all(a).size }
    val contacts = remember(v) { Contacts.all(a).size }
    val photos = remember(v) { Photos.all(a).size }
    val place = remember(v) { WeatherRepo.place(a).name }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = screenPadding()) {
        item { Header("Nội dung", "Dữ liệu hiển thị trên widget") }
        item { SectionTitle("Ngăn xếp") }
        item {
            HCard(padding = 6.dp) {
                ListRow(
                    "Ngăn xếp tiện ích",
                    com.hyperwidget.widget.StackSize.entries.joinToString("\n") { sz -> sz.label + ": " + com.hyperwidget.widget.Stacks.cards(a, sz).joinToString(", ") { it.title } },
                    R.drawable.ic_widgets, Color(0xFF7C5CFF), Color(0xFF3D6BFF), onClick = { go("stacks") },
                )
            }
        }
        item { SectionTitle("Thông tin") }
        item {
            HCard(padding = 6.dp) {
                ListRow("Vị trí thời tiết", place, R.drawable.ic_place, Color(0xFF2FA4FF), Color(0xFF1F6FEB), onClick = { go("location") })
                RowDivider()
                ListRow("Giờ thế giới", WorldClock.selected(a).joinToString(", ") { it.city }, R.drawable.ic_globe, Color(0xFF10AEB8), Color(0xFF0E8A93), onClick = { go("worldclock") })
                RowDivider()
                ListRow("Sự kiện & đếm ngược", if (events == 0) "Tết, sinh nhật, kỷ niệm…" else "$events sự kiện của bạn", R.drawable.ic_hourglass, Color(0xFFFF6B5E), Color(0xFFE8383D), onClick = { go("events") })
            }
        }
        item { SectionTitle("Ghi nhớ") }
        item {
            HCard(padding = 6.dp) {
                ListRow("Ghi chú", if (notes == 0) "Chưa có ghi chú" else "$notes ghi chú", R.drawable.ic_note, Color(0xFFFFD04D), Color(0xFFF5A300), onClick = { go("notes") })
                RowDivider()
                ListRow("Việc cần làm", if (todos == 0) "Không còn việc nào" else "$todos việc chưa xong", R.drawable.ic_checklist, Color(0xFF4A8BFF), Color(0xFF2F62F5), onClick = { go("todos") })
            }
        }
        item { SectionTitle("Cá nhân") }
        item {
            HCard(padding = 6.dp) {
                ListRow("Liên hệ nhanh", if (contacts == 0) "Gọi người thân chỉ một chạm" else "$contacts người", R.drawable.ic_phone, Color(0xFF3DD68C), Color(0xFF14A86B), onClick = { go("contacts") })
                RowDivider()
                ListRow("Khung ảnh", if (photos == 0) "Chọn ảnh kỷ niệm" else "$photos ảnh", R.drawable.ic_image, Color(0xFFFF7AA8), Color(0xFFF0457A), onClick = { go("photos") })
                RowDivider()
                ListRow("Phím tắt", Shortcuts.selected(a).joinToString(", ") { it.label }, R.drawable.ic_apps, Color(0xFF9B7BFF), Color(0xFF6A45F0), onClick = { go("shortcuts") })
            }
        }
    }
}


@Composable
fun SubScreen(a: MainActivity, route: String, v: Int, back: () -> Unit) {
    when (route) {
        "weather" -> WeatherScreen(a, v, back)
        "location" -> LocationScreen(a, v, back)
        "notes" -> NotesScreen(a, v, back)
        "todos" -> TodosScreen(a, v, back)
        "events" -> EventsScreen(a, v, back)
        "contacts" -> ContactsScreen(a, v, back)
        "photos" -> PhotosScreen(a, v, back)
        "shortcuts" -> ShortcutsScreen(a, v, back)
        "worldclock" -> WorldClockScreen(a, v, back)
        "stacks" -> StacksScreen(a, v, back)
        else -> if (route.startsWith("countdown:")) CountdownPicker(a, v, route.removePrefix("countdown:").toIntOrNull() ?: 0, back) else NotesScreen(a, v, back)
    }
}
