package dev.syssvc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Near-black ground, bordered cards, violet accent — card-stack panel look. */
val Bg = Color(0xFF08070C)
val Card = Color(0xFF14111E)
val CardHi = Color(0xFF1D1930)
val Line = Color(0xFF2A2440)
val Accent = Color(0xFF9B7BFF)
val Ink = Color(0xFFF2EEFF)
val Dim = Color(0xFF8F88A3)
val Ok = Color(0xFF6FE0A8)
val Warn = Color(0xFFFFC46B)
val OnAccent = Color(0xFF0A0812)

val R = 18.dp
val RSm = 10.dp

@Composable
fun SyssvcTheme(accent: Color = Accent, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent, background = Bg, surface = Card,
            onSurface = Ink, onPrimary = OnAccent
        )
    ) { content() }
}
