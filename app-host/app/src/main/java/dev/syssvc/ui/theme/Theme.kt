package dev.syssvc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Near-black ground, blue session buttons, violet accent — the reference panel look. */
val Bg = Color(0xFF0B0B0F)
val Card = Color(0xFF12121A)
val CardHi = Color(0xFF1A1A24)
val Line = Color(0xFF23232E)
val CardLine = Color(0xFF1E2A40)
val Accent = Color(0xFF7C5CFF)
val BlueBtn = Color(0xFF16357A)
val Ink = Color(0xFFF2F2F7)
val Dim = Color(0xFF8E8E99)
val Ok = Color(0xFF3DDC84)
val Warn = Color(0xFFFFC46B)
val OnAccent = Color(0xFFFFFFFF)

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
