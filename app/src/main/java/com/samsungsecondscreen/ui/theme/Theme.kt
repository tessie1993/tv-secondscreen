package com.samsungsecondscreen.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MidnightBg = Color(0xFF070B16)
val SlateSurface = Color(0xFF10182B)
val SlateSurfaceHigh = Color(0xFF19243D)
val ElectricBlue = Color(0xFF3B82F6)
val SkyAccent = Color(0xFF38BDF8)
val EmeraldLive = Color(0xFF10B981)
val AmberWarn = Color(0xFFF59E0B)
val CoralError = Color(0xFFEF4444)

private val SamsungDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = SkyAccent,
    onSecondary = Color(0xFF041C2C),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = EmeraldLive,
    background = MidnightBg,
    onBackground = Color(0xFFF1F5F9),
    surface = SlateSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = CoralError
)

@Composable
fun SamsungSecondScreenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SamsungDarkColorScheme,
        content = content
    )
}
