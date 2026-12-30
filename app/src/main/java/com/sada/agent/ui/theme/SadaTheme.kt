package com.sada.agent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

object SadaColors {
    val Background = Color(0xFF0A1214)
    val Surface = Color(0xFF111D21)
    val SurfaceHigh = Color(0xFF18292E)
    val Primary = Color(0xFF2DD4BF)
    val PrimaryDark = Color(0xFF0F766E)
    val Secondary = Color(0xFF38BDF8)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Error = Color(0xFFF87171)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val Border = Color(0xFF1E353B)
}

private val SadaDarkScheme = darkColorScheme(
    primary = SadaColors.Primary,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = SadaColors.PrimaryDark,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = SadaColors.Secondary,
    background = SadaColors.Background,
    onBackground = SadaColors.TextPrimary,
    surface = SadaColors.Surface,
    onSurface = SadaColors.TextPrimary,
    surfaceVariant = SadaColors.SurfaceHigh,
    onSurfaceVariant = SadaColors.TextSecondary,
    outline = SadaColors.Border,
    error = SadaColors.Error
)

@Composable
fun SadaTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = SadaDarkScheme,
            content = content
        )
    }
}
