package com.gua.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GuaColors {
    val Background = Color(0xFF0D0F16)
    val Surface = Color(0xFF141722)
    val Elevated = Color(0xFF1C2030)
    val InputBg = Color(0xFF0B0D13)
    val Glass = Color(0xCC141722)
    val Border = Color(0x14FFFFFF)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF8C95AE)
    val Accent = Color(0xFF5865F2)
    val AccentEnd = Color(0xFF7C5CFF)
    val Speaking = Color(0xFF22C55E)
    val LiveRed = Color(0xFFEF4444)
    val DeafenAmber = Color(0xFFF59E0B)
    val SelfName = Color(0xFFF472B6)
}

private val GuaDarkScheme = darkColorScheme(
    primary = GuaColors.Accent,
    onPrimary = Color.White,
    background = GuaColors.Background,
    onBackground = GuaColors.TextPrimary,
    surface = GuaColors.Surface,
    onSurface = GuaColors.TextPrimary,
    surfaceVariant = GuaColors.Elevated,
    onSurfaceVariant = GuaColors.TextSecondary,
    error = GuaColors.LiveRed
)

@Composable
fun GuaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GuaDarkScheme,
        content = content
    )
}
