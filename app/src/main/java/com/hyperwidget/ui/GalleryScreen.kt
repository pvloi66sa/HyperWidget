package com.hyperwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Settings
import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.WxCode
import com.hyperwidget.widget.Category
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun GalleryScreen(a: MainActivity, v: Int) {
    var cat by rememberSaveable { mutableStateOf(-1) }
    var help by remember { mutableStateOf<Kind?>(null) }
    val kinds = Kind.entries.filter { cat < 0 || it.cat.ordinal == cat }
    val installed = remember(v) { Widgets.installed(a).toSet() }
    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Header("HyperWidget", "${Kind.entries.size} widget đẹp cho HyperOS")
        }
        item { TodayHero(a, v) }
        if (!a.getSharedPreferences("cfg", 0).getBoolean("welcome_done", false)) item { Welcome(a) }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Tất cả", cat < 0) { cat = -1 }
                Category.entries.forEach { c -> Chip(c.label, cat == c.ordinal) { cat = c.ordinal } }
            }
        }
        items(kinds, key = { it.name }) { k ->
            WidgetCard(k, v, k in installed) {
                if (!Widgets.pinSupported(a) || !Widgets.pin(a, k)) help = k
            }
        }
    }
    help?.let { k ->
        AlertDialog(
            onDismissRequest = { help = null },
            confirmButton = { TextButton({ help = null }) { Text("Đã hiểu") } },
            title = { Text("Thêm “${k.title}”") },
            text = {
                Text(
                    "1. Về màn hình chính, chụm hai ngón tay hoặc nhấn giữ vào khoảng trống.\n" +
                        "2. Chọn “Widget”, tìm “HyperWidget”.\n" +
                        "3. Kéo “${k.title}” (${k.cols}×${k.rows}) ra màn hình.\n\n" +
                        "Mẹo: nhấn giữ widget để đổi kích thước.",
                )
            },
        )
    }
}

@Composable
private fun TodayHero(a: MainActivity, v: Int) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val now = Calendar.getInstance()
    val l = Lunar.of(now)
    val wx = remember(v) { WeatherRepo.cached(a) }
    val s = remember(v) { Settings(a) }
    val tet = remember(v) { Holidays.nextTet(Holidays.todayEpoch()) }
    val daysToTet = tet.epochDay - Holidays.todayEpoch()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2F7BFF), Color(0xFF7B4DFF), Color(0xFFE0569B))))
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(Fmt.weekday(now), color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("${now.get(Calendar.DAY_OF_MONTH)} tháng ${now.get(Calendar.MONTH) + 1}", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${Lunar.dayWord(l.day)} tháng ${Lunar.monthName(l.month)}${if (l.leap) " nhuận" else ""} · ${Lunar.yearCanChi(l.year)}",
                        color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = !busy) {
                        if (wx != null) { a.sub.value = "weather"; return@clickable }
                        busy = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (a.getSharedPreferences("cfg", 0).getBoolean("gps", false)) Locator.locate(a)
                                WeatherRepo.refresh(a)
                            }
                            busy = false
                            a.toast(if (WeatherRepo.isStale(a, 2)) "Không tải được thời tiết, kiểm tra mạng" else "Đã cập nhật thời tiết")
                            a.bump()
                        }
                    }.padding(4.dp),
                ) {
                    androidx.compose.foundation.Image(
                        painterResource(if (wx != null) WxCode.icon(wx.code, wx.isDay) else R.drawable.wx_partly_day), null, Modifier.size(52.dp),
                    )
                    Text(if (wx != null) Fmt.temp(s, wx.temp) else "--°", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                    Text(if (busy) "Đang tải…" else wx?.place?.substringBefore(",") ?: "Chạm để tải", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.size(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val di = Lunar.dayInfo(l)
                HeroChip("${if (di.rating > 0) "✅" else if (di.rating < 0) "⚠️" else "◽"} ${di.ratingText} · ${di.label}")
                HeroChip("Ngày ${Lunar.dayCanChi(l.jd)}")
                HeroChip("Tiết ${Lunar.tietKhi(l.jd)}")
                HeroChip("🧧 Tết còn $daysToTet ngày")
                HeroChip("Hoàng đạo: " + Lunar.gioHoangDao(l.jd).joinToString(", ") { it.first })
            }
        }
    }
}

@Composable
private fun Welcome(a: MainActivity) {
    HCard {
        Text("Chào mừng bạn 👋", color = H.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "1. Chọn widget bên dưới và bấm “Thêm” (hoặc nhấn giữ màn hình chính → Widget → HyperWidget).\n" +
                "2. Vào Thiết lập → Tối ưu cho HyperOS, bật Tự khởi động và Tiết kiệm pin “Không giới hạn” để widget luôn chạy đúng giờ.\n" +
                "3. Nội dung → Vị trí thời tiết: bật theo GPS hoặc chọn thành phố của bạn.\n" +
                "4. Tab Tùy chỉnh để đổi giao diện Kính mờ, Sáng, Tối… và màu nhấn.",
            color = H.sub, fontSize = 13.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Tối ưu HyperOS", H.accent, onClick = { a.tab.intValue = 4 }, filled = true)
            Pill("Đã hiểu", H.sub, onClick = {
                a.getSharedPreferences("cfg", 0).edit().putBoolean("welcome_done", true).apply()
            })
        }
    }
}

@Composable
private fun HeroChip(t: String) {
    Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(t, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun WidgetCard(k: Kind, v: Int, installed: Boolean, onAdd: () -> Unit) {
    HCard(padding = 12.dp) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(wallpaperBrush(H.dark))
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(k, v)
        }
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k.title, color = H.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(H.cardAlt).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("${k.cols}×${k.rows}", color = H.sub, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (installed) {
                        Spacer(Modifier.width(6.dp))
                        Icon(painterResource(R.drawable.ic_circle_check), "Đang dùng", tint = H.good, modifier = Modifier.size(16.dp))
                    }
                }
                Text(k.desc, color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Pill("Thêm", H.accent, onClick = onAdd, filled = true)
        }
    }
}
