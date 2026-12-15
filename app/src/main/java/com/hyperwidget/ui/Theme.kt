package com.hyperwidget.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class HyperColors(
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val ink: Color,
    val sub: Color,
    val line: Color,
    val accent: Color,
    val good: Color,
    val warn: Color,
    val dark: Boolean,
)

val LocalHyper = staticCompositionLocalOf {
    HyperColors(Color.White, Color.White, Color.White, Color.Black, Color.Gray, Color.LightGray, Color.Blue, Color.Green, Color.Red, false)
}

private val LightH = HyperColors(
    bg = Color(0xFFF4F5F8), card = Color.White, cardAlt = Color(0xFFF0F1F5), ink = Color(0xFF15161A), sub = Color(0xFF80848E),
    line = Color(0xFFE6E8ED), accent = Color(0xFF3482FF), good = Color(0xFF1DB876), warn = Color(0xFFFF8A00), dark = false,
)
private val DarkH = HyperColors(
    bg = Color(0xFF000000), card = Color(0xFF17181B), cardAlt = Color(0xFF222328), ink = Color(0xFFF3F4F6), sub = Color(0xFF8E9099),
    line = Color(0xFF2A2B30), accent = Color(0xFF4C8DFF), good = Color(0xFF34D399), warn = Color(0xFFFFA94D), dark = true,
)

@Composable
fun HyperTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val h = if (dark) DarkH else LightH
    val scheme = if (dark) darkColorScheme(
        primary = h.accent, background = h.bg, surface = h.card, onSurface = h.ink, onBackground = h.ink,
        surfaceVariant = h.cardAlt, onSurfaceVariant = h.sub, outline = h.line, secondaryContainer = Color(0xFF1E2A44), onSecondaryContainer = Color(0xFFCFE0FF),
        surfaceContainer = h.card, surfaceContainerHigh = h.cardAlt, surfaceContainerHighest = h.cardAlt,
    ) else lightColorScheme(
        primary = h.accent, background = h.bg, surface = h.card, onSurface = h.ink, onBackground = h.ink,
        surfaceVariant = h.cardAlt, onSurfaceVariant = h.sub, outline = h.line, secondaryContainer = Color(0xFFE3EDFF), onSecondaryContainer = Color(0xFF0F3E8C),
        surfaceContainer = h.card, surfaceContainerHigh = h.cardAlt, surfaceContainerHighest = h.cardAlt,
    )
    val base = Typography()
    val typo = base.copy(
        headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontSize = 14.sp),
        bodySmall = TextStyle(fontSize = 12.5.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalHyper provides h) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}

val H: HyperColors @Composable get() = LocalHyper.current
