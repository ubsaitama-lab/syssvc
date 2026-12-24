package dev.syssvc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.TapBus
import dev.syssvc.Trigger
import dev.syssvc.ui.theme.Accent
import dev.syssvc.ui.theme.Warn

@Composable
fun KeymapScreen(engine: KeymapEngine, onListen: (String) -> Unit) {
    var taps by remember { mutableIntStateOf(0) }
    var last by remember { mutableStateOf("—") }

    LaunchedEffect(Unit) { TapBus.events.collect { n -> taps++; last = "${n}F" } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(taps.toString(), color = Accent, fontSize = 22.sp, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold)
            Column(Modifier.padding(start = 10.dp)) {
                Text("FINGER TAP COUNTER", color = Color(0xFF6FA8CC), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Text("last gesture · $last", color = Color(0xFF6FA8CC), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            }
        }
        Row(Modifier.padding(horizontal = 10.dp)) {
            listOf("VOL+", "VOL-", "PWR").forEach { hw ->
                Text(hw, color = Warn, fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(end = 5.dp)
                        .background(Color(0xB31E180A), RoundedCornerShape(6.dp))
                        .border(1.dp, Warn.copy(alpha = .45f), RoundedCornerShape(6.dp))
                        .padding(vertical = 7.dp)
                        .pointerInput(hw) { detectTapGestures { engine.dispatch(Trigger.Kind.HW, hw) } })
            }
        }
        Text("A11Y: volume/power need the key-filter flag. Returning false keeps volume working.",
            color = Color(0xFF5F8FB5), fontSize = 8.sp, modifier = Modifier.padding(12.dp, 6.dp))

        Group("TOUCH GESTURES", listOf("TOGGLE_OVERLAY", "PANIC", "esp.boxes"), engine, onListen)
        Group("HARDWARE BUTTONS", listOf("aim.master", "move.fly", "STREAMER"), engine, onListen)
        Group("DEVICE · KEYBOARD / MOUSE", listOf("wpn.recoil", "move.teleport"), engine, onListen)

        Text("RESET KEYMAP", color = Color(0xFF8FD0F5), fontSize = 9.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(12.dp, 8.dp).pointerInput(Unit) { detectTapGestures { engine.resetProfile() } })
    }
}

@Composable
private fun Group(title: String, actions: List<String>, engine: KeymapEngine, onListen: (String) -> Unit) {
    Text(title, color = Color(0xFF5F8FB5), fontSize = 8.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(12.dp, 8.dp, 12.dp, 3.dp))
    actions.forEach { a ->
        Row(Modifier.fillMaxWidth().padding(12.dp, 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(LABEL[a] ?: a, color = Color(0xFFA8C8E2), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f))
            Text(engine.profile.keymap[a]?.label() ?: "UNSET", color = Color(0xFFCFE9FF), fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.border(1.dp, Accent.copy(alpha = .4f), RoundedCornerShape(5.dp))
                    .padding(8.dp, 3.dp)
                    .pointerInput(a) { detectTapGestures { onListen(a) } })
        }
    }
}

private val LABEL = mapOf(
    "TOGGLE_OVERLAY" to "Toggle overlay",
    "PANIC" to "Panic / hide all",
    "STREAMER" to "Streamer mode"
)