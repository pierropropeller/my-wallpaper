package com.mollydrop.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFA8466B)
val AccentSoft = Color(0xFFF6E3EA)

private val Light = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = Color(0xFF4A1028),
    secondaryContainer = AccentSoft,
    onSecondaryContainer = Color(0xFF4A1028),
    background = Color(0xFFFBF8F9),
    onBackground = Color(0xFF1F1A1C),
    surface = Color(0xFFFBF8F9),
    onSurface = Color(0xFF1F1A1C),
    surfaceVariant = Color(0xFFEFE7EA),
    onSurfaceVariant = Color(0xFF5F5559),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF5EFF1),
    outline = Color(0xFFD9CED2),
    outlineVariant = Color(0xFFE9E1E4),
    error = Color(0xFF8A2C3A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF2B8CB),
    onPrimary = Color(0xFF4A1028),
    primaryContainer = Color(0xFF6B2C45),
    onPrimaryContainer = Color(0xFFFFD9E3),
    secondaryContainer = Color(0xFF4A3540),
    onSecondaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF17121A),
    onBackground = Color(0xFFEDE0E4),
    surface = Color(0xFF17121A),
    onSurface = Color(0xFFEDE0E4),
    surfaceVariant = Color(0xFF2B2229),
    onSurfaceVariant = Color(0xFFCDBFC4),
    surfaceContainer = Color(0xFF221B21),
    surfaceContainerLow = Color(0xFF221B21),
    surfaceContainerHigh = Color(0xFF2B2229),
    outline = Color(0xFF6E6268),
    outlineVariant = Color(0xFF3D3339),
)

@Composable
fun MollyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
