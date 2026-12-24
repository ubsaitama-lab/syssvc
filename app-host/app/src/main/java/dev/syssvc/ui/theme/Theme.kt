package dev.syssvc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xF20A0F18)
val Accent = Color(0xFF4FD2FF)
val Ink = Color(0xFFC9E8FF)
val Dim = Color(0xFF7FA8C8)
val Ok = Color(0xFF6FE0A8)
val Warn = Color(0xFFFFD479)

@Composable
fun SyssvcTheme(accent: Color = Accent, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = accent, background = Bg, surface = Bg, onSurface = Ink)
    ) { content() }
}