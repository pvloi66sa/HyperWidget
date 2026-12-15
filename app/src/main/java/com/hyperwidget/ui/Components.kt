package com.hyperwidget.ui

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hyperwidget.R
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.Widgets

@Composable
fun HCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(H.card)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(start = 6.dp, top = 22.dp, bottom = 8.dp), color = H.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun IconTile(icon: Int, c1: Color, c2: Color = c1, size: Dp = 38.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.verticalGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    icon: Int? = null,
    iconColor: Color = H.accent,
    iconColor2: Color = iconColor,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {
        if (onClick != null) Icon(painterResource(R.drawable.ic_chev_right), null, tint = H.sub, modifier = Modifier.size(22.dp))
    },
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconTile(icon, iconColor, iconColor2)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = H.ink, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = H.sub, fontSize = 12.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, icon: Int? = null, iconColor: Color = H.accent, onChange: (Boolean) -> Unit) {
    ListRow(title, subtitle, icon, iconColor, onClick = { onChange(!checked) }) {
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = H.accent, uncheckedTrackColor = H.line, uncheckedBorderColor = Color.Transparent, uncheckedThumbColor = Color.White),
        )
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(H.cardAlt)
            .padding(3.dp),
    ) {
        options.forEachIndexed { i, s ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) H.card else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(s, color = if (on) H.ink else H.sub, fontSize = 13.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) H.ink else H.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(text, color = if (selected) H.bg else H.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Pill(text: String, color: Color, onClick: (() -> Unit)? = null, filled: Boolean = false) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (filled) color else color.copy(alpha = 0.13f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text, color = if (filled) Color.White else color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun Header(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = H.ink)
            if (subtitle != null) Text(subtitle, color = H.sub, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
        }
        action?.invoke()
    }
}

@Composable
fun SubHeader(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(H.card).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_chev_left), "Quay lại", tint = H.ink, modifier = Modifier.size(24.dp)) }
        Text(title, style = MaterialTheme.typography.titleLarge, color = H.ink, modifier = Modifier.weight(1f).padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        action?.invoke()
    }
}

/** Soft "home screen" backdrop so translucent widgets read correctly. */
fun wallpaperBrush(dark: Boolean): Brush = if (dark) Brush.linearGradient(
    listOf(Color(0xFF1B2B6B), Color(0xFF5B2A86), Color(0xFFB24A5E), Color(0xFFE08A3C)), Offset.Zero, Offset(900f, 1400f),
) else Brush.linearGradient(listOf(Color(0xFF8EC5FC), Color(0xFFB8A8F5), Color(0xFFF6B7C8)), Offset.Zero, Offset(900f, 1200f))

/** Live RemoteViews preview of a widget, scaled to fit the available width. */
@Composable
fun WidgetPreview(kind: Kind, version: Int, maxWidth: Dp? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val avail = maxWidth ?: this.maxWidth
        val w = kind.defW.dp
        val h = kind.defH.dp
        val scale = minOf(1f, avail / w)
        Box(Modifier.size(w * scale, h * scale), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx -> FrameLayout(ctx) },
                update = { fl -> render(fl.context, fl, kind, version) },
                modifier = Modifier.requiredSize(w, h).graphicsLayer(scaleX = scale, scaleY = scale),
            )
        }
    }
}

private fun render(ctx: Context, fl: FrameLayout, kind: Kind, version: Int) {
    if (fl.tag == version) return
    fl.tag = version
    fl.removeAllViews()
    val v: View = try {
        Widgets.preview(ctx, kind).apply(ctx, fl)
    } catch (e: Throwable) {
        android.widget.TextView(ctx).apply { text = kind.title }
    }
    // Previews are for looking only: taps must not fire the widget's PendingIntents.
    fun strip(x: View) {
        x.setOnClickListener(null); x.isClickable = false
        if (x is android.view.ViewGroup) for (i in 0 until x.childCount) strip(x.getChildAt(i))
    }
    strip(v)
    fl.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
}

@Composable
fun ColorDot(color: Color, selected: Boolean, size: Dp = 38.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .border(if (selected) 2.5.dp else 0.dp, if (selected) H.ink else Color.Transparent, CircleShape)
            .padding(if (selected) 4.dp else 0.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(painterResource(R.drawable.ic_check), null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun Empty(icon: Int, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(H.cardAlt), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = H.sub, modifier = Modifier.size(30.dp))
        }
        Text(text, color = H.sub, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 56.dp).height(0.7.dp).background(H.line))
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun Gap(content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable
fun Swatch(colors: List<Color>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRoundRect(Brush.linearGradient(colors), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f))
    }
}

fun Context.toast(s: String) = android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show()

@Composable
fun ctx(): Context = LocalContext.current

@Composable
fun FullBox(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) { content() }
