package dev.syssvc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.gesture.Gesture
import dev.syssvc.gesture.GestureStore
import dev.syssvc.gesture.Pt
import dev.syssvc.gesture.Stroke
import dev.syssvc.ui.theme.*
import java.util.UUID

/**
 * Records multi-finger paths over a transparent canvas, saves them, and replays
 * them through the accessibility service.
 */
@Composable
fun GestureRecorderScreen(onClose: () -> Unit, onPlay: (Gesture) -> Unit) {
    var recording by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    var saved by remember { mutableStateOf(GestureStore.all()) }
    var name by remember { mutableStateOf("") }
    val strokes = remember { mutableStateListOf<Stroke>() }

    fun reset() { strokes.clear(); live = emptyList() }

    Box(Modifier.fillMaxSize().background(Color(0xF205080D))) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(recording) {
                if (!recording) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        val now = System.currentTimeMillis()
                        when (e.type) {
                            PointerEventType.Press -> {
                                val idx = e.changes.indexOfFirst { it.pressed && it.previousPressed.not() }
                                if (idx >= 0) strokes.add(Stroke(delayMs = 0))
                            }
                            PointerEventType.Move -> e.changes.forEach { c ->
                                if (strokes.isEmpty()) return@forEach
                                val s = strokes[((c.id.value.toLong() % strokes.size).toInt())]
                                if (s.points.size < 400) s.points.add(Pt(c.position.x, c.position.y, now))
                            }
                            PointerEventType.Release -> live = strokes.toList()
                        }
                    }
                }
            }
        ) {
            live.forEach { s ->
                for (i in 1 until s.points.size) {
                    drawLine(
                        Accent, Offset(s.points[i - 1].x, s.points[i - 1].y),
                        Offset(s.points[i].x, s.points[i].y), strokeWidth = 3f, cap = StrokeCap.Round
                    )
                }
            }
        }

        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("GESTURE RECORDER", color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f))
                Btn(if (recording) "STOP" else "RECORD", primary = recording) {
                    recording = !recording
                    if (recording) reset()
                }
                Spacer(Modifier.width(6.dp))
                Btn("CLOSE") { onClose() }
            }
            Text(if (recording) "draw on the canvas — multi-finger supported" else "idle",
                color = Dim, fontSize = 9.sp, modifier = Modifier.padding(vertical = 6.dp))

            Spacer(Modifier.weight(1f))

            if (strokes.isNotEmpty() && !recording) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).background(Color(0xB30A0F18), RoundedCornerShape(6.dp))
                        .border(1.dp, Accent.copy(alpha = .3f), RoundedCornerShape(6.dp)).padding(9.dp, 7.dp)) {
                        if (name.isEmpty()) Text("gesture name", color = Color(0xFF54718C), fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace)
                        androidx.compose.foundation.text.BasicTextField(
                            value = name, onValueChange = { name = it },
                            textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Btn("SAVE", primary = true) {
                        if (strokes.isNotEmpty()) {
                            GestureStore.save(Gesture(UUID.randomUUID().toString(), name.ifBlank { "gesture ${saved.size + 1}" }, strokes.toMutableList()))
                            saved = GestureStore.all(); name = ""; reset()
                        }
                    }
                }
            }

            Text("SAVED", color = Color(0xFF5F8FB5), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            saved.take(5).forEach { g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, color = Ink, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f))
                    Btn("PLAY") { onPlay(g) }
                    Spacer(Modifier.width(6.dp))
                    Btn("DEL") { GestureStore.delete(g.id); saved = GestureStore.all() }
                }
            }
        }
    }
}

@Composable
private fun Btn(t: String, primary: Boolean = false, tap: () -> Unit) {
    Text(t, color = if (primary) Color.Black else Accent, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .background(if (primary) Ok else Color.Transparent, RoundedCornerShape(6.dp))
            .border(1.dp, if (primary) Ok else Accent.copy(alpha = .4f), RoundedCornerShape(6.dp))
            .padding(9.dp, 6.dp)
            .pointerInput(t) { detectTapGestures { tap() } })
}