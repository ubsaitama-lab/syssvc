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
import dev.syssvc.ui.theme.Accent
import dev.syssvc.ui.theme.Dim
import dev.syssvc.ui.theme.Warn
import kotlinx.coroutines.delay

private val Ne = Color(0xFF3BFF8B)
private val NeDim = Color(0x993BFF8B)
private val NeLine = Color(0x663BFF8B)

/**
 * Keymapping, two tabs. HARDWARE: pick an action, press the key you want, it is
 * saved. SCREEN TOUCH: hotspots that count N fingers x M taps on the game screen.
 * Nothing is preset — an empty profile starts with no bindings at all.
 */
@Composable
fun KeymapScreen(
    engine: KeymapEngine,
    onListen: (String) -> Unit = {},
    rev: Int = 0,
    onChanged: () -> Unit = {}
) {
    var tab by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf("") }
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
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            TabChip("HARDWARE", tab == 0) { tab = 0; picker = "" }
            Spacer(Modifier.width(5.dp))
            TabChip("SCREEN TOUCH", tab == 1) { tab = 1; picker = "" }
        }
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
            if (picker.isNotEmpty()) {
                Picker(engine, rev) { id ->
                    val target = picker
                    picker = ""
                    if (target == "hw") {
                        listening = id
                        engine.armCapture(id)
                    } else {
                        val i = target.removePrefix("zone:").toIntOrNull() ?: -1
                        if (i >= 0) { engine.setZoneAction(i, id); onChanged() }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    if (tab == 0) {
                        HardwareTab(engine, rev, listening, onChanged, { listening = it }, { picker = "hw" })
                    } else {
                        TouchTab(engine, rev, onChanged) { picker = "zone:$it" }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(text: String, on: Boolean, tap: () -> Unit) {
    Text(
        text, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
        color = if (on) Color(0xFF04120A) else NeDim,
        modifier = Modifier
            .background(if (on) Ne else Color(0x33060F0A), RoundedCornerShape(5.dp))
            .border(1.dp, if (on) Ne else NeLine, RoundedCornerShape(5.dp))
            .pointerInput(on) { detectTapGestures { tap() } }
            .padding(horizontal = 9.dp, vertical = 5.dp)
    )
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
private fun TouchTab(engine: KeymapEngine, rev: Int, onChanged: () -> Unit, pick: (Int) -> Unit) {
    val list = remember(rev) { engine.zones().toList() }

    Text(
        "Hotspots sit on the game screen and only take touches inside the circle.",
        color = NeDim, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
    )

    if (list.isEmpty()) {
        Text(
            "No hotspots yet.", color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(10.dp)
        )
    }

    list.forEachIndexed { i, z ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    engine.actionLabel(z.action), color = Color(0xFFE8FFF0), fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Chip("SET", Accent) { pick(i) }
                Spacer(Modifier.width(4.dp))
                Chip("DEL", Warn) { engine.removeZone(i); onChanged() }
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("FINGERS ${z.fingers}") { engine.cycleZoneFingers(i); onChanged() }
                Spacer(Modifier.width(4.dp))
                Chip("TAPS ×${z.taps}") { engine.cycleZoneTaps(i); onChanged() }
                Spacer(Modifier.width(5.dp))
                Text(
                    "drag circle on screen", color = Dim, fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = 10.dp).height(1.dp).background(Color(0x2E3BFF8B)))
    }

    Text(
        "+ ADD HOTSPOT", color = Ne, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            .border(1.dp, NeLine, RoundedCornerShape(5.dp))
            .pointerInput(rev) { detectTapGestures { engine.addZone(); onChanged() } }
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
