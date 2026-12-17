package com.hyperwidget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.R

private data class Tab(val label: String, val icon: Int)

private val TABS = listOf(
    Tab("Widget", R.drawable.ic_widgets),
    Tab("Lịch", R.drawable.ic_event),
    Tab("Giao diện", R.drawable.ic_palette),
    Tab("Nội dung", R.drawable.ic_note),
    Tab("Thiết lập", R.drawable.ic_settings),
)

/** Content padding for a scrolling screen: below the status bar, above the floating nav bar. */
@Composable
fun screenPadding(withNav: Boolean = true): PaddingValues {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = 16.dp, end = 16.dp, top = top + 8.dp, bottom = bottom + if (withNav) 100.dp else 24.dp)
}

@Composable
fun HyperApp(a: MainActivity) {
    val v = a.version.intValue
    val sub = a.sub.value
    val tab = a.tab.intValue
    BackHandler(enabled = sub != null) { a.sub.value = null }
    BackHandler(enabled = sub == null && tab != 0) { a.tab.intValue = 0 }
    Box(Modifier.fillMaxSize().background(H.bg)) {
        AnimatedContent(targetState = sub ?: "tab$tab", transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "nav") { s ->
            when (s) {
                "tab0" -> GalleryScreen(a, v)
                "tab1" -> CalendarScreen(a, v)
                "tab2" -> StyleScreen(a, v)
                "tab3" -> ContentScreen(a, v)
                "tab4" -> SettingsScreen(a, v)
                else -> SubScreen(a, s, v) { a.sub.value = null }
            }
        }
        if (sub == null) BottomBar(tab) { a.tab.intValue = it }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .shadow(18.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(30.dp))
            .background(H.card)
            .padding(6.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        TABS.forEachIndexed { i, t ->
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (on) H.accent.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable(remember { MutableInteractionSource() }, null) { onSelect(i) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(t.icon), t.label, tint = if (on) H.accent else H.sub, modifier = Modifier.size(22.dp))
                Text(t.label, color = if (on) H.accent else H.sub, fontSize = 10.5.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}
