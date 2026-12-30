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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.Prefs
import dev.syssvc.ui.theme.Dim
import dev.syssvc.ui.theme.Warn
import kotlinx.coroutines.delay

private val Ne = Color(0xFF3BFF8B)
private val NeDim = Color(0x993BFF8B)
private val NeLine = Color(0x663BFF8B)

/**
 * Hardware keymapping. Pick an action, press the key you want and it is saved.
 * Nothing is preset — an empty profile starts with no bindings at all.
 * `rev` is the engine revision, so the list re-reads the moment a key lands.
 */
@Composable
fun KeymapScreen(
    engine: KeymapEngine,
    onListen: (String) -> Unit = {},
    rev: Int = 0,
    onChanged: () -> Unit = {}
) {
    var picking by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf("") }

    LaunchedEffect(listening) {
        if (listening.isNotEmpty()) {
            var waited = 0
            while (engine.captureArmed && waited < 9000) { delay(120); waited += 120 }
            if (engine.captureArmed) engine.disarmCapture()
            listening = ""
            onChanged()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (listening.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "▲ PRESS ANY KEY…", color = Warn, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )
                Chip("CANCEL") { engine.disarmCapture(); listening = ""; onChanged() }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (picking) {
                Picker(engine, rev) { id ->
                    picking = false
                    listening = id
                    engine.armCapture(id)
                    onListen(id)
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    HardwareTab(engine, rev, listening, onChanged, { listening = it }) { picking = true }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, color: Color = Ne, onLong: () -> Unit = {}, onTap: () -> Unit) {
    Text(
        text, color = color, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = .45f), RoundedCornerShape(5.dp))
            .pointerInput(text) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) }
            .padding(horizontal = 7.dp, vertical = 4.dp)
    )
}

@Composable
private fun HardwareTab(
    engine: KeymapEngine,
    rev: Int,
    listening: String,
    onChanged: () -> Unit,
    listen: (String) -> Unit,
    addBinding: () -> Unit
) {
    val rows = remember(rev) { engine.bindings() }
    val live = remember(rev) { Prefs.keymapBeating }

    Text(
        "SERVICE · " + (if (live) "BOUND" else "not bound"),
        color = if (live) Ne else Warn, fontSize = 8.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
    )
    Text(
        "Press the same key twice quickly to record a ×2 trigger.",
        color = NeDim, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
    )

    if (rows.isEmpty()) {
        Text(
            "No hardware bindings yet.", color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(10.dp)
        )
    }

    rows.forEach { (action, trig) ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                engine.actionLabel(action), color = Color(0xFFE8FFF0), fontSize = 10.sp,
                fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(5.dp))
            Chip(
                if (listening == action) "LISTEN…" else trig.label(), Warn,
                onTap = { listen(action) },
                onLong = { engine.clearBind(action); onChanged() }
            )
            Spacer(Modifier.width(4.dp))
            Chip("×", NeDim) { engine.clearBind(action); onChanged() }
        }
        Box(Modifier.fillMaxWidth().padding(start = 10.dp).height(1.dp).background(Color(0x2E3BFF8B)))
    }

    Text(
        "+ ADD BINDING", color = Ne, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            .border(1.dp, NeLine, RoundedCornerShape(5.dp))
            .pointerInput(rev) { detectTapGestures { addBinding() } }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun Picker(engine: KeymapEngine, rev: Int, onPick: (String) -> Unit) {
    val all = remember { engine.actions() }
    Column(Modifier.fillMaxSize()) {
        Text(
            "PICK AN ACTION", color = NeDim, fontSize = 8.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(10.dp, 4.dp)
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            all.forEach { id ->
                Text(
                    engine.actionLabel(id), color = Color(0xFFE8FFF0), fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .pointerInput(id) { detectTapGestures { onPick(id) } }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
