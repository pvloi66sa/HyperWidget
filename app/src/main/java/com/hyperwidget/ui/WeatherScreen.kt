package com.hyperwidget.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.hyperwidget.R
import com.hyperwidget.core.Fmt
import com.hyperwidget.core.Palette
import com.hyperwidget.core.Phase
import com.hyperwidget.core.Scene
import com.hyperwidget.core.Settings
import com.hyperwidget.core.Sky
import com.hyperwidget.data.WeatherRepo
import com.hyperwidget.data.Wx
import com.hyperwidget.data.WxCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val GLASS = Color.White.copy(alpha = 0.14f)
private val SOFT = Color.White.copy(alpha = 0.75f)

/** Full-screen live weather: animated sky behind glass cards. */
@Composable
fun WeatherScreen(a: MainActivity, v: Int, back: () -> Unit) {
    val wx = remember(v) { WeatherRepo.cached(a) }
    val s = remember(v) { Settings(a) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val code = wx?.code ?: 1
    val sky = Scene.sky(code)
    val phase = Scene.phase(wx?.isDay ?: true, wx?.today?.sunrise ?: 0, wx?.today?.sunset ?: 0)

    // light status-bar icons over the sky while this screen is shown
    val view = LocalView.current
    DisposableEffect(Unit) {
        val win = (view.context as? Activity)?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, view) }
        val before = ctl?.isAppearanceLightStatusBars
        ctl?.isAppearanceLightStatusBars = false
        onDispose { if (before != null) ctl.isAppearanceLightStatusBars = before }
    }

    Box(Modifier.fillMaxSize()) {
        LiveSky(sky, phase, Modifier.fillMaxSize())
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 8.dp, bottom = bottom + 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundBtn(R.drawable.ic_chev_left, "Quay lại", back)
                    Spacer(Modifier.weight(1f))
                    RoundBtn(R.drawable.ic_refresh, "Cập nhật") {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    if (com.hyperwidget.data.LocationSync.enabled(a)) com.hyperwidget.data.LocationSync.update(a, 5 * 60_000L)
                                    WeatherRepo.refresh(a)
                                }
                                busy = false
                                a.bump()
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    RoundBtn(R.drawable.ic_place, "Đổi vị trí") { a.sub.value = "location" }
                }
            }
            if (wx == null) {
                item { Hero(null, s, busy, a) }
                return@LazyColumn
            }
            item { Hero(wx, s, busy, a) }
            rainSoonText(a, wx, s)?.let { t -> item { GlassCard { Text(t, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium) } } }
            item { HourlyCard(a, wx, s) }
            item { DailyCard(wx, s) }
            item { DetailsGrid(wx, s) }
            item { SunCard(a, wx, s) }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nguồn: ${wx.source.ifEmpty { "Open-Meteo" }}", color = SOFT, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text("Cập nhật ${Fmt.time(a, s, wx.fetched)} (${Fmt.ago(wx.ageMin())}) · Chạm ↻ để tải lại", color = SOFT, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.clip(CircleShape).background(GLASS).clickable { a.sub.value = "location" }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Text("Nguồn dự báo & vị trí", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    if (com.hyperwidget.data.Device.installed(a, "com.miui.weather2")) {
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.clip(CircleShape).background(GLASS).clickable {
                            a.packageManager.getLaunchIntentForPackage("com.miui.weather2")?.let { a.startActivity(it) }
                        }.padding(horizontal = 16.dp, vertical = 9.dp)) { Text("Mở Thời tiết Xiaomi", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: Int, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(GLASS).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), desc, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(GLASS).padding(16.dp)) { content() }
}

@Composable
private fun Hero(wx: Wx?, s: Settings, busy: Boolean, a: MainActivity) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(wx?.place?.substringBefore(",") ?: "Thời tiết", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Medium)
        Text(if (wx != null) Fmt.temp(s, wx.temp) else "--°", color = Color.White, fontSize = 96.sp, fontWeight = FontWeight.Thin)
        Text(
            if (busy) "Đang cập nhật…" else if (wx != null) WxCode.text(wx.code) else "Chưa có dữ liệu — bấm ↻ để tải",
            color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium,
        )
        wx?.today?.let {
            Text("C:${Fmt.temp(s, it.max)}  T:${Fmt.temp(s, it.min)} · Cảm giác ${Fmt.temp(s, wx.feels)}", color = SOFT, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        val note = when {
            wx == null -> null
            wx.ageMin() >= 120 -> "Dữ liệu từ ${Fmt.ago(wx.ageMin())} · bấm ↻ để cập nhật"
            wx.obs != null -> "Trạm ${wx.obs.station} (${wx.obs.km} km) đo ${Fmt.temp(s, wx.obs.temp)} lúc ${Fmt.time(a, s, wx.obs.time * 1000)}"
            else -> null
        }
        if (note != null) Box(Modifier.padding(top = 10.dp).clip(CircleShape).background(GLASS).padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(note, color = Color.White, fontSize = 12.5.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

private fun rainSoonText(a: MainActivity, w: Wx, s: Settings): String? {
    val rain = setOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99)
    if (w.code in rain) {
        val stop = w.upcoming().drop(1).take(12).firstOrNull { it.code !in rain && it.pop < 40 } ?: return "☔ Đang mưa, có thể kéo dài nhiều giờ tới."
        return "☔ Đang mưa, dự kiến tạnh khoảng ${Fmt.hourLabel(a, s, stop.time * 1000)}."
    }
    val h = w.upcoming().drop(1).take(12).firstOrNull { it.pop >= 60 && it.code in rain } ?: return null
    return "🌂 Có thể mưa lúc ${Fmt.hourLabel(a, s, h.time * 1000)} (${h.pop}%). Nhớ mang ô."
}

@Composable
private fun HourlyCard(a: MainActivity, w: Wx, s: Settings) {
    val hours = w.upcoming().take(24)
    if (hours.isEmpty()) return
    GlassCard {
        Column {
            Text("DỰ BÁO THEO GIỜ", color = SOFT, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            val col = 58.dp
            Box(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState())) {
                val temps = hours.map { it.temp }
                Canvas(Modifier.width(col * hours.size).height(150.dp)) {
                    val mn = temps.min(); val mx = temps.max(); val span = (mx - mn).coerceAtLeast(1.0)
                    val cw = size.width / hours.size
                    val top = 78.dp.toPx(); val bot = 112.dp.toPx()
                    val pts = temps.mapIndexed { i, t -> Offset(cw * i + cw / 2, (bot - (t - mn) / span * (bot - top)).toFloat()) }
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            val p0 = pts[i - 1]; val p1 = pts[i]; val cx = (p0.x + p1.x) / 2
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(path, Brush.horizontalGradient(temps.map { Color(Palette.temp(it)) }.ifEmpty { listOf(Color.White, Color.White) }.let { if (it.size == 1) it + it else it }), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    pts.forEach { drawCircle(Color.White, 3.dp.toPx(), it) }
                }
                Row {
                    hours.forEachIndexed { i, h ->
                        Column(Modifier.width(col), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (i == 0) "Bây giờ" else Fmt.hourLabel(a, s, h.time * 1000), color = SOFT, fontSize = 12.sp)
                            Image(painterResource(WxCode.icon(h.code, h.day)), null, Modifier.padding(top = 6.dp).size(30.dp))
                            Text(if (h.pop >= 20) "${h.pop}%" else " ", color = Color(0xFF9FD3FF), fontSize = 11.sp)
                            Spacer(Modifier.height(64.dp))
                            Text(Fmt.temp(s, h.temp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(if (h.rain >= 0.2 && h.code in 51..99) "%.1f mm".format(java.util.Locale.US, h.rain) else " ", color = Color(0xFF9FD3FF), fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCard(w: Wx, s: Settings) {
    if (w.days.isEmpty()) return
    val wMin = w.days.minOf { it.min }; val wMax = w.days.maxOf { it.max }
    GlassCard {
        Column {
            Text("DỰ BÁO 7 NGÀY", color = SOFT, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            w.days.forEachIndexed { i, d ->
                val c = Calendar.getInstance().apply { timeInMillis = d.time * 1000 }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (Fmt.isToday(d.time * 1000)) "Hôm nay" else Fmt.weekday(c), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(82.dp))
                    Image(painterResource(WxCode.icon(d.code, true)), null, Modifier.size(28.dp))
                    Text(if (d.pop >= 20) "${d.pop}%" else "", color = Color(0xFF9FD3FF), fontSize = 12.sp, modifier = Modifier.width(40.dp).padding(start = 4.dp))
                    Text(Fmt.temp(s, d.min), color = SOFT, fontSize = 15.sp, modifier = Modifier.width(38.dp))
                    Canvas(Modifier.weight(1f).height(6.dp).padding(horizontal = 6.dp)) {
                        val span = (wMax - wMin).coerceAtLeast(1.0)
                        drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                        val x1 = ((d.min - wMin) / span * size.width).toFloat(); val x2 = ((d.max - wMin) / span * size.width).toFloat()
                        drawRoundRect(
                            Brush.horizontalGradient(listOf(Color(Palette.temp(d.min)), Color(Palette.temp(d.max))), x1, x2),
                            topLeft = Offset(x1, 0f), size = Size((x2 - x1).coerceAtLeast(size.height), size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height),
                        )
                        if (i == 0) drawCircle(Color.White, size.height * 0.9f, Offset(((w.temp - wMin) / span * size.width).toFloat().coerceIn(0f, size.width), size.height / 2))
                    }
                    Text(Fmt.temp(s, d.max), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(34.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailsGrid(w: Wx, s: Settings) {
    val d = w.today
    val tiles = buildList {
        add(Triple("CẢM GIÁC", Fmt.temp(s, w.feels), if (w.feels > w.temp + 2) "Oi bức hơn thực tế" else if (w.feels < w.temp - 2) "Mát hơn thực tế" else "Gần với nhiệt độ thật"))
        add(Triple("ĐỘ ẨM", "${w.humidity}%", if (w.humidity >= 80) "Ẩm ướt" else if (w.humidity <= 40) "Hanh khô" else "Dễ chịu"))
        add(Triple("GIÓ", "${w.wind.roundToInt()} km/h", "Hướng ${Fmt.windDir(w.windDir)}"))
        if (d != null) add(Triple("CHỈ SỐ UV", "${d.uv.roundToInt()}", WxCode.uvText(d.uv)))
        w.aqi?.let { add(Triple("KHÔNG KHÍ", "AQI $it", WxCode.aqiText(it) + (w.pm25?.let { p -> " · PM2.5 ${p.roundToInt()}" } ?: ""))) }
        if (d != null) add(Triple("KHẢ NĂNG MƯA", "${d.pop}%", if (d.pop >= 60) "Nên mang ô" else "Ít khả năng mưa"))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (k, value, note) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(GLASS).padding(16.dp)) {
                        Text(k, color = SOFT, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                        Text(value, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 6.dp))
                        Text(note, color = SOFT, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SunCard(a: MainActivity, w: Wx, s: Settings) {
    val d = w.today ?: return
    if (d.sunrise <= 0 || d.sunset <= 0) return
    GlassCard {
        Column {
            Text("MẶT TRỜI", color = SOFT, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            val now = System.currentTimeMillis() / 1000
            val f = ((now - d.sunrise).toFloat() / (d.sunset - d.sunrise)).coerceIn(-0.05f, 1.05f)
            Canvas(Modifier.fillMaxWidth().height(110.dp).padding(top = 12.dp)) {
                val l = 12.dp.toPx(); val r = size.width - 12.dp.toPx(); val base = size.height - 8.dp.toPx(); val hgt = size.height - 18.dp.toPx()
                val arc = Path().apply {
                    moveTo(l, base)
                    for (i in 1..60) { val t = i / 60f; lineTo(l + (r - l) * t, base - hgt * sin(PI * t).toFloat()) }
                }
                drawPath(arc, Color.White.copy(alpha = 0.35f), style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f))))
                drawLine(Color.White.copy(alpha = 0.3f), Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
                if (f in 0f..1f) {
                    val p = Offset(l + (r - l) * f, base - hgt * sin(PI * f).toFloat())
                    drawCircle(Brush.radialGradient(listOf(Color(0xAAFFE08A), Color.Transparent), p, 26.dp.toPx()), 26.dp.toPx(), p)
                    drawCircle(Color(0xFFFFD54F), 8.dp.toPx(), p)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text("Mọc ${Fmt.time(a, s, d.sunrise * 1000)}", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                val len = (d.sunset - d.sunrise) / 60
                Text("Ngày dài ${len / 60}g ${len % 60}p", color = SOFT, fontSize = 13.sp)
                Text("Lặn ${Fmt.time(a, s, d.sunset * 1000)}", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

// ---------------------------------------------------------------------- live sky

private class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

/** Set false to draw a single still frame (screenshot tests). */
var liveSkyAnimates = true

/** Animated sky: gradient + glow + weather particles driven by the frame clock. */
@Composable
fun LiveSky(sky: Sky, phase: Phase, modifier: Modifier = Modifier, timeOverride: Float? = null) {
    var t by remember { mutableFloatStateOf(timeOverride ?: 1.3f) }
    if (timeOverride == null && liveSkyAnimates) LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1_000_000_000f }
    }
    val cols = remember(sky, phase) { Scene.colors(sky, phase).map { Color(it) } }
    val rnd = remember(sky) { Random(42) }
    val parts = remember(sky) {
        val n = when (sky) { Sky.DRIZZLE -> 70; Sky.RAIN -> 130; Sky.HEAVY, Sky.STORM -> 220; Sky.SNOW -> 110; Sky.CLEAR, Sky.PARTLY -> 140; else -> 0 }
        List(n) { Particle(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 0.8f, 0.5f + rnd.nextFloat(), rnd.nextFloat() * 6.28f) }
    }
    val clouds = remember(sky) { List(if (sky == Sky.CLEAR) 0 else if (sky == Sky.PARTLY) 3 else 6) { Particle(rnd.nextFloat(), 0.04f + rnd.nextFloat() * 0.3f, 0.2f + rnd.nextFloat() * 0.5f, 0.7f + rnd.nextFloat() * 0.8f, 0f) } }
    val night = phase == Phase.NIGHT
    Box(modifier) {
        // 1) sky, light and stars
        Canvas(Modifier.fillMaxSize()) {
            val time = t
            drawRect(Brush.verticalGradient(cols))
            val glow = when (phase) { Phase.DAY -> Color(0xFFFFF3C4); Phase.GOLDEN -> Color(0xFFFFC27A); Phase.NIGHT -> Color(0xFFB9C8FF) }
            val strength = when (sky) { Sky.CLEAR -> 1f; Sky.PARTLY -> 0.8f; Sky.CLOUDY, Sky.FOG, Sky.SNOW -> 0.35f; else -> 0.12f }
            val lc = Offset(size.width * 0.82f, size.height * 0.1f)
            val pulse = 1f + 0.05f * sin(time * 0.8f)
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f * strength), glow.copy(alpha = 0.15f * strength), Color.Transparent), lc, size.width * 0.9f * pulse), size.width * 0.9f * pulse, lc)
            if (sky == Sky.CLEAR || sky == Sky.PARTLY) { if (night) stars(parts, time) else sunRays(lc, time, strength) }
            if (night && (sky == Sky.CLEAR || sky == Sky.PARTLY)) meteor(time)
        }
        // 2) clouds and fog, softened by a blur
        if (clouds.isNotEmpty() || sky == Sky.FOG) Canvas(Modifier.fillMaxSize().blur(14.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)) {
            clouds.forEach { c -> cloud(c, t, night, sky) }
            if (sky == Sky.FOG) fog(t)
        }
        // 3) falling weather and lightning, crisp
        Canvas(Modifier.fillMaxSize()) {
            when (sky) {
                Sky.DRIZZLE -> rain(parts, t, 0.6f, 0.35f, 1.3f)
                Sky.RAIN -> rain(parts, t, 1f, 0.45f, 1.8f)
                Sky.HEAVY -> rain(parts, t, 1.3f, 0.55f, 2.1f)
                Sky.STORM -> { rain(parts, t, 1.3f, 0.55f, 2.1f); lightning(t) }
                Sky.SNOW -> snow(parts, t)
                else -> {}
            }
        }
    }
}

private fun DrawScope.rain(ps: List<Particle>, t: Float, len: Float, alpha: Float, speedK: Float) {
    val h = size.height; val w = size.width
    val L = 26.dp.toPx() * len
    for (p in ps) {
        val y = ((p.y * (h + L) + t * h * 0.9f * p.speed * speedK) % (h + L)) - L
        val x = (p.x * (w + 60f) - y * 0.18f) % (w + 60f)
        drawLine(Color.White.copy(alpha = alpha * (0.6f + 0.4f * p.size / 1.5f)), Offset(x, y), Offset(x - L * 0.18f, y + L * p.size.coerceAtMost(1.2f)), 1.4.dp.toPx() * p.size.coerceAtMost(1.2f), StrokeCap.Round)
    }
}

private fun DrawScope.snow(ps: List<Particle>, t: Float) {
    val h = size.height; val w = size.width
    for (p in ps) {
        val y = (p.y * h + t * h * 0.06f * p.speed) % (h + 10f)
        val x = (p.x * w + sin(t * 0.9f * p.speed + p.phase) * 18.dp.toPx() + w) % w
        drawCircle(Color.White.copy(alpha = 0.55f + 0.35f * (p.size - 0.5f)), 1.6.dp.toPx() * p.size, Offset(x, y))
    }
}

private fun DrawScope.stars(ps: List<Particle>, t: Float) {
    for (p in ps) {
        val a = 0.25f + 0.75f * abs(sin(t * 0.7f * p.speed + p.phase))
        drawCircle(Color.White.copy(alpha = a * (1f - p.y * 0.4f)), 1.1.dp.toPx() * p.size, Offset(p.x * size.width, p.y * size.height * 0.7f))
    }
}

private fun DrawScope.meteor(t: Float) {
    val period = 9f
    val k = (t % period) / 0.9f
    if (k > 1f) return
    val cycle = (t / period).toInt()
    val r = Random(cycle)
    val sx = size.width * (0.3f + r.nextFloat() * 0.6f); val sy = size.height * (0.05f + r.nextFloat() * 0.2f)
    val dx = -size.width * 0.35f; val dy = size.height * 0.12f
    val head = Offset(sx + dx * k, sy + dy * k)
    val tail = Offset(sx + dx * (k - 0.25f).coerceAtLeast(0f), sy + dy * (k - 0.25f).coerceAtLeast(0f))
    drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f * (1 - k))), tail, head), tail, head, 2.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.sunRays(c: Offset, t: Float, strength: Float) {
    rotate(t * 3f, c) {
        for (i in 0 until 12) {
            val ang = i * PI.toFloat() / 6f
            val end = Offset(c.x + cos(ang) * size.width * 0.9f, c.y + sin(ang) * size.width * 0.9f)
            drawLine(Brush.linearGradient(listOf(Color(0x33FFF6D0), Color.Transparent), c, end), c, end, (if (i % 2 == 0) 26 else 12).dp.toPx() * strength, StrokeCap.Round)
        }
    }
}

private fun DrawScope.cloud(c: Particle, t: Float, night: Boolean, sky: Sky) {
    val dark = sky == Sky.RAIN || sky == Sky.HEAVY || sky == Sky.STORM || sky == Sky.DRIZZLE
    val base = when { night && dark -> Color(0xFF1B2433); night -> Color(0xFF3A4660); dark -> Color(0xFF5D6E84); else -> Color.White }
    val s = size.width * 0.28f * c.size
    val x = ((c.x * (size.width + 2 * s) + t * 8.dp.toPx() * c.speed) % (size.width + 2 * s)) - s
    val y = size.height * c.y
    val col = base.copy(alpha = if (dark) 0.6f else 0.42f)
    val brush = Brush.verticalGradient(listOf(col, col.copy(alpha = col.alpha * 0.35f)), y - s * 0.6f, y + s * 0.7f)
    val shape = Path()
    for ((dx, dy, r) in listOf(Triple(0f, 0f, 0.55f), Triple(-0.55f, 0.15f, 0.42f), Triple(0.6f, 0.12f, 0.45f), Triple(-0.8f, 0.32f, 0.3f), Triple(0f, 0.3f, 0.42f), Triple(0.82f, 0.3f, 0.32f))) {
        val cx = x + dx * s; val cy = y + dy * s; val rr = s * r
        shape.addOval(androidx.compose.ui.geometry.Rect(cx - rr, cy - rr, cx + rr, cy + rr))
    }
    drawPath(shape, brush)
}

private fun DrawScope.fog(t: Float) {
    // Soft drifting banks: rows of large radial puffs, each row sliding at its own pace.
    val w = size.width; val h = size.height
    for (row in 0 until 4) {
        val y = h * (0.32f + row * 0.16f)
        val r = w * (0.42f - row * 0.03f)
        val drift = (t * (6f + row * 3f)).dp.toPx() * (if (row % 2 == 0) 1 else -1)
        val a = 0.2f - row * 0.03f
        for (i in -1..3) {
            val x = ((i * w * 0.55f + drift) % (w * 1.65f) + w * 1.65f) % (w * 1.65f) - w * 0.3f
            val c = Offset(x, y + sin(t * 0.3f + i + row) * 10.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = a * 0.4f), Color.Transparent), c, r), r, c)
        }
    }
}

private fun DrawScope.lightning(t: Float) {
    val period = 5.5f
    val k = t % period
    if (k > 0.35f) return
    val flash = if (k < 0.08f) 0.45f else if (k in 0.14f..0.22f) 0.3f else 0.06f
    drawRect(Color(0xFFE9E4FF).copy(alpha = flash))
    if (k < 0.22f) {
        val r = Random((t / period).toInt())
        var x = size.width * (0.25f + r.nextFloat() * 0.5f); var y = 0f
        val bolt = Path().apply { moveTo(x, y) }
        val branch = Path()
        var n = 0
        while (y < size.height * 0.55f) {
            x += (r.nextFloat() - 0.5f) * 60.dp.toPx(); y += 28.dp.toPx(); bolt.lineTo(x, y)
            if (++n == 3) { branch.moveTo(x, y); var bx = x; var by = y; repeat(3) { bx += (if (r.nextBoolean()) 1 else -1) * (14 + r.nextFloat() * 22).dp.toPx(); by += 24.dp.toPx(); branch.lineTo(bx, by) } }
        }
        val glow = Color(0xFFC9C2FF)
        drawPath(bolt, glow.copy(alpha = 0.25f), style = Stroke(14.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(branch, glow.copy(alpha = 0.18f), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(branch, Color.White.copy(alpha = 0.7f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawPath(bolt, Color.White.copy(alpha = 0.95f), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
