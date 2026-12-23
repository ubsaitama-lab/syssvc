package dev.syssvc.host.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF9B6BFF),
    onPrimary = Color(0xFF140F1E),
    secondary = Color(0xFF6B4FC8),
    background = Color(0xFF120F1B),
    surface = Color(0xFF1B1626),
    surfaceVariant = Color(0xFF241C33),
    onBackground = Color(0xFFECE7F5),
    onSurface = Color(0xFFECE7F5),
    outline = Color(0xFF3A2E52)
)

private val Light = lightColorScheme(
    primary = Color(0xFF6B3FD4),
    background = Color(0xFFF6F3FB),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1524)
)

@Composable
fun SyssvcTheme(block: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = block)
}
