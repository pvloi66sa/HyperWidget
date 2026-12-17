package com.hyperwidget.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hyperwidget.R
import com.hyperwidget.data.Note
import com.hyperwidget.data.Notes
import com.hyperwidget.data.Todos
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets

/** Sticky-note editor card, shared by the app and the widget's quick-edit dialog. */
@Composable
fun NoteEditor(note: Note, onDone: (text: String, color: Int, delete: Boolean) -> Unit) {
    var text by remember { mutableStateOf(note.text) }
    var color by remember { mutableIntStateOf(note.color) }
    val c = Notes.COLORS.getOrElse(color) { Notes.COLORS[0] }
    val bg = if (c.bg == 0) H.card else Color(c.bg)
    val ink = if (c.bg == 0) H.ink else Color(c.ink)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(bg).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (note.id.isBlank()) "Ghi chú mới" else "Sửa ghi chú", color = ink.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (note.id.isNotBlank()) Icon(
                painterResource(R.drawable.ic_delete), "Xóa", tint = ink.copy(alpha = 0.7f),
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { onDone("", color, true) },
            )
        }
        TextField(
            text, { text = it },
            Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 360.dp).focusRequester(focus),
            placeholder = { Text("Dòng đầu là tiêu đề…", color = ink.copy(alpha = 0.45f)) },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = ink, lineHeight = 23.sp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = ink,
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Notes.COLORS.forEachIndexed { i, nc ->
                val dot = if (nc.bg == 0) H.cardAlt else Color(nc.bg)
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(dot)
                        .border(if (i == color) 2.dp else 1.dp, if (i == color) ink else ink.copy(alpha = 0.15f), CircleShape)
                        .clickable { color = i },
                    contentAlignment = Alignment.Center,
                ) { if (nc.bg == 0) Icon(painterResource(R.drawable.ic_palette), null, tint = H.sub, modifier = Modifier.size(14.dp)) }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(CircleShape).background(ink).clickable { onDone(text, color, false) }.padding(horizontal = 18.dp, vertical = 9.dp),
            ) { Text("Lưu", color = bg, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun NoteEditorDialog(note: Note, onDismiss: () -> Unit, onDone: (String, Int, Boolean) -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(16.dp).imePadding()) { NoteEditor(note, onDone) }
    }
}

/** Opened from the Note widget: edit (or create and bind) the note shown by that widget. */
class NoteEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wid = intent.getIntExtra("widget", 0)
        val existing = Notes.forWidget(this, wid)
        val note = existing ?: Note("", "", 0, 0)
        setContent {
            HyperTheme {
                Box(
                    Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { finish() }.navigationBarsPadding().imePadding().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.clickable(interactionSource = null, indication = null) {}) {
                        NoteEditor(note) { text, color, delete ->
                            when {
                                delete -> { Notes.delete(this@NoteEditActivity, note.id); Notes.unbind(this@NoteEditActivity, wid) }
                                text.isBlank() -> {}
                                note.id.isBlank() -> Notes.create(this@NoteEditActivity, text, color).also { if (wid != 0) Notes.bind(this@NoteEditActivity, wid, it.id) }
                                else -> { Notes.save(this@NoteEditActivity, note.copy(text = text, color = color)); if (wid != 0) Notes.bind(this@NoteEditActivity, wid, note.id) }
                            }
                            Thread { Widgets.update(applicationContext, Kind.NOTE) }.start()
                            finish()
                        }
                    }
                }
            }
        }
    }
}

/** Opened by the + on the To-do widget. */
class QuickTodoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperTheme {
                var text by remember { mutableStateOf("") }
                var important by remember { mutableStateOf(false) }
                var due by remember { mutableStateOf(0L) }
                var added by remember { mutableIntStateOf(0) }
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                fun add() {
                    if (text.isBlank()) { finish(); return }
                    Todos.add(this, text, important, due)
                    text = ""; important = false; due = 0L; added++
                    Thread { Widgets.update(applicationContext, Kind.TODO) }.start()
                }
                Box(
                    Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { finish() }.navigationBarsPadding().imePadding().padding(16.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(H.card).clickable(interactionSource = null, indication = null) {}.padding(18.dp),
                    ) {
                        Text(if (added == 0) "Việc cần làm mới" else "Đã thêm $added việc — thêm tiếp?", color = H.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Box(Modifier.padding(top = 8.dp)) { DueChips(due) { due = it } }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                text, { text = it }, Modifier.weight(1f).focusRequester(focus),
                                placeholder = { Text("Ví dụ: Gọi điện cho mẹ") }, singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, color = H.ink),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { add() }),
                            )
                            Icon(
                                painterResource(R.drawable.ic_star), "Quan trọng", tint = if (important) Color(0xFFF5A300) else H.line,
                                modifier = Modifier.size(28.dp).clip(CircleShape).clickable { important = !important },
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.size(42.dp).clip(CircleShape).background(H.accent).clickable { add() }, contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_check), "Thêm", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
