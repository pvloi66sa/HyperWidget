package com.hyperwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Settings
import com.hyperwidget.data.Events
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import java.util.Calendar

private val GOOD = Color(0xFF1DB876)
private val BAD = Color(0xFFE5383B)

/** Lịch vạn niên: month grid with lunar days and day quality, plus a full day sheet. */
@Composable
fun CalendarScreen(a: MainActivity, v: Int) {
    val today = Holidays.todayEpoch()
    var selected by rememberSaveable { mutableLongStateOf(today) }
    var monthOff by rememberSaveable { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    val sunFirst = remember(v) { Settings(a).weekStartsSunday }
    val personal = remember(v) { Events.all(a) }

    val first = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, monthOff) }
    val year = first.get(Calendar.YEAR)
    val month = first.get(Calendar.MONTH)
    val firstEpoch = Holidays.epochDay(1, month + 1, year)
    val lead = if (sunFirst) first.get(Calendar.DAY_OF_WEEK) - 1 else (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val start = firstEpoch - lead
    val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (lead + daysInMonth + 6) / 7
    val personalDays = remember(v, monthOff) {
        personal.mapNotNull { it.next(start) }.filter { it in start..start + rows * 7 }.toSet()
    }

    LazyColumn(contentPadding = screenPadding()) {
        item {
            Header("Lịch", "Âm dương · ngày tốt xấu · vuốt để đổi tháng") {
                if (monthOff != 0 || selected != today) Pill("Hôm nay", H.accent, onClick = { monthOff = 0; selected = today })
            }
        }
        item {
            HCard(Modifier.pointerInput(Unit) {
                var dx = 0f
                detectHorizontalDragGestures(onDragEnd = {
                    if (dx < -120) monthOff++ else if (dx > 120) monthOff--
                    dx = 0f
                }) { _, d -> dx += d }
            }, padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Tháng ${month + 1}, $year", color = H.ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        val mid = Lunar.of(Holidays.calOf(firstEpoch + 14))
                        Text("Tháng ${Lunar.monthName(mid.month)} · ${Lunar.yearCanChi(mid.year)} (ÂL)", color = H.sub, fontSize = 12.5.sp, maxLines = 1)
                    }
                    for ((icon, delta) in listOf(R.drawable.ic_chev_left to -1, R.drawable.ic_chev_right to 1)) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(H.cardAlt).clickable { monthOff += delta }, contentAlignment = Alignment.Center) {
                            Icon(painterResource(icon), null, tint = H.ink, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                }
                val names = if (sunFirst) listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7") else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                Row(Modifier.fillMaxWidth()) {
                    names.forEach { n -> Text(n, Modifier.weight(1f), color = if (n == "CN") BAD else H.sub, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        for (c in 0 until 7) {
                            val e = start + r * 7 + c
                            val cal = Holidays.calOf(e)
                            val inMonth = cal.get(Calendar.MONTH) == month
                            val l = Lunar.of(cal)
                            val d = cal.get(Calendar.DAY_OF_MONTH)
                            val hol = Holidays.isMajor(d, cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR), l) ||
                                Holidays.on(d, cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR), l).isNotEmpty()
                            val sunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                            val isToday = e == today
                            val isSel = e == selected
                            val good = Lunar.isHoangDaoDay(l)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(0.82f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isToday) H.accent else Color.Transparent)
                                    .border(if (isSel && !isToday) 1.5.dp else 0.dp, if (isSel && !isToday) H.accent else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable { selected = e; if (!inMonth) monthOff += if (e < firstEpoch) -1 else 1 },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                val fg = when {
                                    isToday -> Color.White
                                    !inMonth -> H.sub.copy(alpha = 0.45f)
                                    hol || sunday -> BAD
                                    else -> H.ink
                                }
                                Text("$d", color = fg, fontSize = 16.sp, fontWeight = if (isToday || isSel) FontWeight.Bold else FontWeight.Medium)
                                Text(
                                    if (l.day == 1) "${l.day}/${l.month}" else "${l.day}",
                                    color = when {
                                        isToday -> Color.White.copy(alpha = 0.85f)
                                        !inMonth -> H.sub.copy(alpha = 0.35f)
                                        l.day == 1 || l.day == 15 -> H.accent
                                        else -> H.sub
                                    },
                                    fontSize = 10.sp,
                                )
                                Row(Modifier.height(6.dp).padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (good && inMonth) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isToday) Color.White else GOOD))
                                    if (e in personalDays) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isToday) Color.White else Color(0xFFFF8A00)))
                                }
                            }
                        }
                    }
                }
                Row(Modifier.padding(start = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(GOOD)); Text(" Ngày hoàng đạo   ", color = H.sub, fontSize = 11.sp)
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF8A00))); Text(" Sự kiện của bạn", color = H.sub, fontSize = 11.sp)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
        item { DaySheet(a, selected, v) { adding = true } }
        item { SectionTitle("Đổi âm lịch sang dương lịch") }
        item { Converter() }
    }
    if (adding) {
        val c = Holidays.calOf(selected)
        EventDialog(
            onDismiss = { adding = false },
            initDay = c.get(Calendar.DAY_OF_MONTH), initMonth = c.get(Calendar.MONTH) + 1, initYear = c.get(Calendar.YEAR),
        ) { e -> Events.save(a, e); adding = false; a.toast("Đã thêm “${e.title}”") }
    }
}

@Composable
private fun DaySheet(a: MainActivity, epoch: Long, v: Int, onAdd: () -> Unit) {
    val c = Holidays.calOf(epoch)
    val l = Lunar.of(c)
    val info = Lunar.dayInfo(l)
    val d = c.get(Calendar.DAY_OF_MONTH)
    val holidays = Holidays.on(d, c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), l)
    val mine = remember(v, epoch) { Events.occurrences(a, epoch).filter { it.epochDay == epoch } }
    val today = Holidays.todayEpoch()
    HCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${Fmt.weekday(c)}, ${Fmt.dm(c)}/${c.get(Calendar.YEAR)}", color = H.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${Lunar.dayWord(l.day)} tháng ${Lunar.monthName(l.month)}${if (l.leap) " nhuận" else ""} năm ${Lunar.yearCanChi(l.year)}",
                    color = H.sub, fontSize = 13.5.sp, modifier = Modifier.padding(top = 2.dp),
                )
                if (epoch != today) Text(
                    if (epoch > today) "Còn ${epoch - today} ngày nữa" else "Đã qua ${today - epoch} ngày",
                    color = H.accent, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp),
                )
            }
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(H.cardAlt), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${l.day}", color = H.accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("ÂM", color = H.sub, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(info.ratingText, when (info.rating) { 1 -> GOOD; -1 -> BAD; else -> H.sub }, filled = info.rating != 0)
            Pill(info.label, if (info.hoangDao) GOOD else BAD)
        }
        val wx = remember(v) { com.hyperwidget.data.WeatherRepo.cached(a) }
        val fc = wx?.days?.firstOrNull { day ->
            val dc = Calendar.getInstance().apply { timeInMillis = day.time * 1000 }
            Holidays.epochDay(dc.get(Calendar.DAY_OF_MONTH), dc.get(Calendar.MONTH) + 1, dc.get(Calendar.YEAR)) == epoch
        }
        if (fc != null) {
            val st = Settings(a)
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(H.cardAlt).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.Image(painterResource(com.hyperwidget.data.WxCode.icon(fc.code, true)), null, Modifier.size(34.dp))
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text("${com.hyperwidget.data.WxCode.text(fc.code)} · ${Fmt.temp(st, fc.min)} – ${Fmt.temp(st, fc.max)}", color = H.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Text("Khả năng mưa ${fc.pop}% · UV ${fc.uv.toInt()} · ${wx.place.substringBefore(",")}", color = H.sub, fontSize = 12.5.sp)
                }
            }
        }
        (holidays.map { "🎌 $it" } + mine.map { "${it.emoji} ${it.title}" }).forEach {
            Text(it, color = H.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
        }
        Fact("Can chi", "Ngày ${Lunar.dayCanChi(l.jd)} · Tháng ${Lunar.monthCanChi(l.month, l.year)} · Năm ${Lunar.yearCanChi(l.year)}")
        Fact("Tiết khí", Lunar.tietKhi(l.jd))
        Fact("Trực ${info.truc}", "Nên: ${info.good}\nKiêng: ${info.bad}")
        Fact("Tuổi xung", "Người tuổi ${info.xung} nên cẩn trọng việc lớn trong ngày")
        Text("Giờ hoàng đạo", color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Lunar.gioHoangDao(l.jd).forEach { (chi, range) ->
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(GOOD.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(chi, color = GOOD, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${range}h", color = H.sub, fontSize = 11.sp)
                }
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("+ Thêm sự kiện ngày này", H.accent, onClick = onAdd, filled = true)
            if (epoch > today) Pill("Đếm ngược", H.accent, onClick = {
                val e = Events.create("Ngày ${Fmt.dm(c)}/${c.get(Calendar.YEAR)}", d, c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), false, false, "⏳")
                Events.save(a, e); Events.pin(a, e.id); a.toast("Widget Đếm ngược sẽ đếm tới ngày này")
            })
        }
        Text("Thông tin ngày tốt xấu theo lịch vạn niên truyền thống, chỉ để tham khảo.", color = H.sub, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Fact(title: String, body: String) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(title, color = H.sub, fontSize = 12.5.sp)
        Text(body, color = H.ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Converter() {
    var d by remember { mutableStateOf("") }
    var m by remember { mutableStateOf("") }
    var y by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR).toString()) }
    var leap by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = H.accent, unfocusedBorderColor = H.line)
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
    HCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(d, { d = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), label = { Text("Ngày") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = colors)
            OutlinedTextField(m, { m = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), label = { Text("Tháng") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = colors)
            OutlinedTextField(y, { y = it.filter(Char::isDigit).take(4) }, Modifier.weight(1.3f), label = { Text("Năm") }, singleLine = true, keyboardOptions = num, shape = RoundedCornerShape(14.dp), colors = colors)
        }
        Spacer(Modifier.height(8.dp))
        Segmented(listOf("Tháng thường", "Tháng nhuận"), if (leap) 1 else 0) { leap = it == 1 }
        val dd = d.toIntOrNull()
        val mm = m.toIntOrNull()
        val yy = y.toIntOrNull()
        val res = if (dd != null && mm != null && yy != null && dd in 1..30 && mm in 1..12 && yy in 1900..2199) Lunar.toSolar(dd, mm, yy, leap) else null
        Text(
            when {
                dd == null || mm == null -> "Nhập ngày, tháng âm lịch (ví dụ ngày giỗ) để xem ngày dương lịch."
                res == null -> if (leap) "Năm $yy không có tháng $mm nhuận." else "Ngày không hợp lệ."
                else -> {
                    val c = Calendar.getInstance().apply { clear(); set(res[2], res[1] - 1, res[0]) }
                    "→ ${Fmt.weekday(c)}, ${res[0]}/${res[1]}/${res[2]} dương lịch"
                }
            },
            color = if (res != null) H.ink else H.sub, fontSize = 15.sp, fontWeight = if (res != null) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(top = 12.dp, start = 4.dp),
        )
    }
}
