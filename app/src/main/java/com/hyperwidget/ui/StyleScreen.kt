package com.hyperwidget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.R
import com.hyperwidget.core.Accents
import com.hyperwidget.core.Settings
import com.hyperwidget.core.ThemeMode
import com.hyperwidget.widget.Kind

@Composable
fun StyleScreen(a: MainActivity, v: Int) {
    val s = remember(v) { Settings(a) }
    LazyColumn(contentPadding = screenPadding()) {
        item { Header("Tùy chỉnh", "Áp dụng cho tất cả widget") }
        item {
            // live preview on a wallpaper
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(wallpaperBrush(H.dark))
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WidgetPreview(Kind.CLOCK_WEATHER, v)
                    BoxWithConstraints {
                        val half = (maxWidth - 10.dp) / 2
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.width(half)) { WidgetPreview(Kind.BATTERY, v, half) }
                            Box(Modifier.width(half)) { WidgetPreview(Kind.TODO, v, half) }
                        }
                    }
                }
            }
        }
        item { SectionTitle("Giao diện nền") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeMode.entries.forEach { t ->
                    val on = s.theme == t
                    val sw = when (t) {
                        ThemeMode.GLASS -> listOf(Color(0x66FFFFFF), Color(0x33FFFFFF))
                        ThemeMode.LIGHT -> listOf(Color.White, Color(0xFFF1F2F5))
                        ThemeMode.DARK -> listOf(Color(0xFF26272B), Color(0xFF111113))
                        ThemeMode.AUTO -> listOf(Color.White, Color(0xFF1C1C1F))
                        ThemeMode.MONET -> listOf(Color(0xFFDCE3FF), Color(0xFFFFD8E8))
                    }
                    Column(
                        Modifier
                            .width(112.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(H.card)
                            .border(2.dp, if (on) H.accent else Color.Transparent, RoundedCornerShape(20.dp))
                            .clickable { s.theme = t }
                            .padding(10.dp),
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(14.dp)).background(wallpaperBrush(true)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(70.dp, 40.dp).clip(RoundedCornerShape(12.dp)).background(Brush.verticalGradient(sw)))
                        }
                        Text(t.label, color = H.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                        Text(t.hint, color = H.sub, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        item { SectionTitle("Độ đậm của nền") }
        item {
            HCard {
                var op by remember(v) { mutableFloatStateOf(s.opacity.toFloat()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trong suốt", color = H.sub, fontSize = 12.sp)
                    Slider(
                        op, { op = it }, valueRange = 0f..100f, onValueChangeFinished = { s.opacity = op.toInt() },
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(activeTrackColor = H.accent, thumbColor = H.accent, inactiveTrackColor = H.line),
                    )
                    Text("${op.toInt()}%", color = H.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(44.dp))
                }
            }
        }
        item { SectionTitle("Màu nhấn") }
        item {
            HCard {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Accents.LIST.forEachIndexed { i, acc -> ColorDot(Color(acc.color), s.accent == i) { s.accent = i } }
                    ColorDot(
                        Color(runCatching { a.getColor(android.R.color.system_accent1_500) }.getOrDefault(0xFF888888.toInt())),
                        s.accent == Accents.LIST.size,
                    ) { s.accent = Accents.LIST.size }
                }
                Text(
                    if (s.accent < Accents.LIST.size) Accents.LIST[s.accent].name else "Theo màu hình nền",
                    color = H.sub, fontSize = 12.5.sp, modifier = Modifier.padding(top = 10.dp, start = 2.dp),
                )
            }
        }
        item { SectionTitle("Đồng hồ") }
        item {
            HCard {
                Text("Định dạng giờ", color = H.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
                Segmented(listOf("Theo máy", "24 giờ", "12 giờ"), s.clockFormat) { s.clockFormat = it }
                Spacer(Modifier.height(6.dp))
                SwitchRow("Kim giây", "Hiện kim giây trên đồng hồ kim", s.showSeconds, R.drawable.ic_timer, Color(0xFFFF8A00)) { s.showSeconds = it }
            }
        }
        item { SectionTitle("Thời tiết") }
        item {
            HCard {
                Text("Đơn vị nhiệt độ", color = H.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
                Segmented(listOf("°C", "°F"), if (s.fahrenheit) 1 else 0) { s.fahrenheit = it == 1 }
                Text("Tự cập nhật thời tiết & vị trí", color = H.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp, start = 4.dp))
                val opts = listOf(30, 60, 120, 240)
                Segmented(listOf("30 phút", "1 giờ", "2 giờ", "4 giờ"), opts.indexOf(s.weatherInterval).coerceAtLeast(0)) { s.weatherInterval = opts[it] }
                Spacer(Modifier.height(6.dp))
                SwitchRow("Nền trời theo thời tiết", "Bầu trời, mây, sao, bình minh và hoàng hôn vẽ theo thời tiết thật", s.skyBackground, R.drawable.ic_sun, Color(0xFF2FA4FF)) { s.skyBackground = it }
                RowDivider()
                SwitchRow("Hiệu ứng động", "Mưa rơi, tuyết bay, sao lấp lánh, mây trôi, chớp giông trên widget", s.weatherFx, R.drawable.ic_drop, Color(0xFF7C5CFF)) { s.weatherFx = it }
            }
        }
        item { SectionTitle("Lịch") }
        item {
            HCard {
                SwitchRow("Ngày âm trong lịch tháng", null, s.calendarLunar, R.drawable.ic_moon, Color(0xFFF5A300)) { s.calendarLunar = it }
                RowDivider()
                SwitchRow("Tuần bắt đầu Chủ nhật", null, s.weekStartsSunday, R.drawable.ic_event, Color(0xFFF5484A)) { s.weekStartsSunday = it }
            }
        }
    }
}
