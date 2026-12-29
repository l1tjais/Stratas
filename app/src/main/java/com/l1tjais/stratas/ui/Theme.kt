package com.l1tjais.stratas.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Calm, earthy colors: a forest at dusk with a warm sun. Meant to feel restful, not "sticky".
private val Colors = darkColorScheme(
    primary = Color(0xFF8FD3B0),
    onPrimary = Color(0xFF0B2A1D),
    secondary = Color(0xFFF2C46D),
    onSecondary = Color(0xFF2E2205),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFE8F1EC),
    surface = Color(0xFF0F1412),
    onSurface = Color(0xFFE8F1EC),
    surfaceContainer = Color(0xFF18201D),
    surfaceContainerHigh = Color(0xFF1F2925),
    onSurfaceVariant = Color(0xFFA9B8B0),
    outline = Color(0xFF3A4842),
    error = Color(0xFFFFB4A9),
)

@Composable
fun StratasTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Typography(), content = content)
}
