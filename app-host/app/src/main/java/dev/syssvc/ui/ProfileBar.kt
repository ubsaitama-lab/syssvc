package dev.syssvc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.profile.Profile
import dev.syssvc.profile.ProfileStore
import dev.syssvc.ui.theme.Accent
import dev.syssvc.ui.theme.Ok

@Composable
fun ProfileBar(profile: Profile, engine: KeymapEngine, onPick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("PROFILE", color = Color(0xFF5F8FB5), fontSize = 8.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(end = 8.dp))
        (listOf(ProfileStore.DEFAULT) + ProfileStore.KNOWN.keys).forEach { id ->
            val p = ProfileStore.get(id)
            val active = p.id == profile.id
            Text(p.label, fontSize = 8.sp, fontFamily = FontFamily.Monospace,
                color = if (active) Color.Black else Color(0xFF9FD8FF),
                modifier = Modifier.padding(end = 4.dp)
                    .background(if (active) Ok else Color.Transparent, RoundedCornerShape(5.dp))
                    .border(1.dp, if (active) Ok else Accent.copy(alpha = .3f), RoundedCornerShape(5.dp))
                    .padding(7.dp, 3.dp)
                    .pointerInput(id) { detectTapGestures { engine.useProfile(p); onPick() } })
        }
    }
}