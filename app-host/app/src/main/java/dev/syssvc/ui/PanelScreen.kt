package dev.syssvc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.module.ModuleRegistry
import dev.syssvc.module.ModuleSpec
import dev.syssvc.module.Section
import dev.syssvc.profile.Profile
import dev.syssvc.ui.theme.*
import kotlinx.coroutines.delay

/* ---- hacker palette: neon green on wet asphalt ---- */
private val Ne = Color(0xFF3BFF8B)
private val NeDim = Color(0x993BFF8B)
private val NeLine = Color(0x663BFF8B)
private val PanelCard = Color(0xB30A1210)
private val PanelGround = Color(0xEE05080A)

/**
 * The floating menu. Digital rain runs underneath the whole panel; sections are
 * switched with a plain index (no pager, no animation scope) so a tap can never
 * throw. Every row re-reads the engine whenever `rev` is bumped, which is what
 * makes a toggle flip on the spot.
 */
@Composable
fun PanelScreen(
    engine: KeymapEngine,
    profile: Profile,
    link: () -> Boolean,
    onGear: () -> Unit,
    onHide: () -> Unit,
    onStreamer: () -> Unit,
    onBall: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onListen: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    val rev = remember { mutableIntStateOf(0) }
    var bound by remember { mutableStateOf(false) }
    val sections: List<Section> = Section.entries
    val idx = page.coerceIn(0, sections.size - 1)
    val current = sections[idx]

    LaunchedEffect(Unit) {
        while (true) {
            bound = runCatching { link() }.getOrDefault(false)
            delay(1200)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(PanelGround)
            .border(1.dp, NeLine, RoundedCornerShape(14.dp))
    ) {
        MatrixRain(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Color(0x9E040706)))
        Column(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectDragGestures { _, d -> onDrag(d.x, d.y) } }
        ) {
            Header(onGear, onStreamer, onHide, onBall)
            Box(Modifier.fillMaxWidth().height(1.dp).background(NeLine))
            ProfileBar(engine.profile, engine) { rev.intValue = rev.intValue + 1 }
            FilterField(query) { query = it }
            SectionRail(sections, idx) { page = it }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(current) {
                    if (current == Section.KEYMAPPING) {
                        KeymapPage(engine, onListen, rev)
                    } else {
                        ModulePage(current, query, engine, rev)
                    }
                }
            }
            Footer(bound)
        }
    }
}

/* ------------------------------------------------------------------ rain */

/** Neon green glyph rain. Fixed grid, bright head, fading tail, ~24 fps. */
@Composable
private fun MatrixRain(modifier: Modifier = Modifier) {
    val glyphs = remember {
        "アイウエオカキクケコサシスセソタチツテト0123456789ABCDEF<>/\\|=*+-:.$#@".toCharArray()
    }
    val rnd = remember { java.util.Random() }
    val paint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 34f
        }
    }
    val cell = 34f
    var w by remember { mutableFloatStateOf(0f) }
    var h by remember { mutableFloatStateOf(0f) }
    var heads by remember { mutableStateOf(FloatArray(0)) }
    var speeds by remember { mutableStateOf(FloatArray(0)) }
    var frame by remember { mutableIntStateOf(0) }

    fun seed(width: Float, height: Float) {
        val n = (width / cell).toInt().coerceAtLeast(1)
        heads = FloatArray(n) { -rnd.nextFloat() * height }
        speeds = FloatArray(n) { 4f + rnd.nextFloat() * 8f }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (now - last < 36_000_000L) continue
            last = now
            val hh = h
            val cur = heads
            if (cur.isNotEmpty() && hh > 0f) {
                val sp = speeds
                for (i in cur.indices) {
                    cur[i] += sp[i]
                    if (cur[i] > hh + 220f) {
                        cur[i] = -rnd.nextFloat() * hh * 0.7f
                        sp[i] = 4f + rnd.nextFloat() * 8f
                    }
                }
                heads = cur
            }
            frame++
        }
    }

    Canvas(
        modifier.onSizeChanged { sz ->
            val nw = sz.width.toFloat()
            val nh = sz.height.toFloat()
            if (nw != w || nh != h) {
                w = nw; h = nh
                seed(nw, nh)
            }
        }
    ) {
        frame
        drawRect(Color(0xFF05080A))
        val headsNow = heads
        if (headsNow.isEmpty()) return@Canvas
        val nc = drawContext.canvas.nativeCanvas
        for (i in headsNow.indices) {
            val x = i * cell
            val head = headsNow[i]
            for (k in 1..10) {
                val y = head - k * cell
                if (y < -cell) continue
                paint.color = android.graphics.Color.argb(
                    (185 - k * 17).coerceAtLeast(22), 59, 255, 139
                )
                nc.drawText(glyphs[rnd.nextInt(glyphs.size)].toString(), x, y, paint)
            }
            paint.color = android.graphics.Color.argb(255, 214, 255, 226)
            nc.drawText(glyphs[rnd.nextInt(glyphs.size)].toString(), x, head, paint)
        }
    }
}

/* --------------------------------------------------------------- header */

@Composable
private fun Header(onGear: () -> Unit, onStreamer: () -> Unit, onHide: () -> Unit, onBall: () -> Unit) {
    Column(Modifier.padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 6.dp)) {
        Text(
            "▛▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▜",
            color = NeDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1
        )
        Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "FLOATING MENU", color = Ne, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Chip("⚙", onGear)
            Chip("◍", onStreamer)
            Chip("✕", onHide)
            Chip("▁", onBall)
        }
    }
}

@Composable
private fun Chip(t: String, tap: () -> Unit) {
    Box(
        Modifier.padding(start = 6.dp).size(22.dp)
            .background(Color(0x33143018), CircleShape)
            .border(1.dp, NeLine, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            t, color = Ne, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxSize().pointerInput(t) { detectTapGestures { tap() } }
        )
    }
}

/* ------------------------------------------------------------ page body */

@Composable
private fun KeymapPage(engine: KeymapEngine, onListen: (String) -> Unit, rev: MutableIntState) {
    KeymapScreen(engine, onListen, rev.intValue) { rev.intValue = rev.intValue + 1 }
}

@Composable
private fun ModulePage(sec: Section, query: String, engine: KeymapEngine, rev: MutableIntState) {
    val rv = rev.intValue
    val rows = ModuleRegistry.inSection(sec)
        .filter { query.isEmpty() || it.label.contains(query, true) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)
    ) {
        SectionHeader(sec.title, rows.size)
        if (rows.isEmpty()) {
            Text(
                "// no matches", color = Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(10.dp)
            )
        } else {
            Column(
                Modifier.fillMaxWidth()
                    .background(PanelCard, RoundedCornerShape(RSm))
                    .border(1.dp, NeLine.copy(alpha = .5f), RoundedCornerShape(RSm))
            ) {
                rows.forEach { spec ->
                    ModuleRow(spec, engine, rv) { rev.intValue = rev.intValue + 1 }
                    Box(Modifier.fillMaxWidth().padding(start = 10.dp).height(1.dp).background(Color(0x2E3BFF8B)))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp, start = 3.dp, end = 2.dp)) {
        Text(
            "▸ $title", color = Ne, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
        )
        Text(count.toString().padStart(2, '0'), color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ModuleRow(spec: ModuleSpec, engine: KeymapEngine, rev: Int, onChange: () -> Unit) {
    /* rev is the refresh key: it changes on every toggle/slider move, so the row
       re-reads the engine instead of showing what it saw when the panel opened. */
    val on = remember(spec.id, rev) { engine.isOn(spec.id) }
    val value = remember(spec.id, rev) { engine.valueOf(spec.id) }
    val choice = remember(spec.id, rev) { engine.choiceOf(spec.id) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            spec.label, color = Color(0xFFE8FFF0), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(5.dp))
        when (spec.kind) {
            ModuleSpec.Kind.TOGGLE -> SwitchDot(on) { engine.toggle(spec.id); onChange() }
            ModuleSpec.Kind.SLIDER -> ValueSlider(value, spec.min, spec.max) {
                engine.setValue(spec.id, it); onChange()
            }
            ModuleSpec.Kind.CHOICE -> {
                val opts = spec.options
                val label = if (opts.isEmpty()) "—" else opts[choice % opts.size]
                Pill(label) {
                    if (opts.isNotEmpty()) {
                        engine.setChoice(spec.id, (choice + 1) % opts.size)
                        onChange()
                    }
                }
            }
            ModuleSpec.Kind.ACTION -> Pill("RUN") { engine.run(spec); onChange() }
        }
    }
}

@Composable
private fun SwitchDot(on: Boolean, tap: () -> Unit) {
    Box(
        Modifier.size(31.dp, 17.dp)
            .background(if (on) Ne.copy(alpha = .28f) else Color(0xFF0B1712), RoundedCornerShape(9.dp))
            .border(1.dp, if (on) Ne else NeLine, RoundedCornerShape(9.dp))
            .pointerInput(on) { detectTapGestures { tap() } },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier.padding(2.dp).size(12.dp)
                .background(if (on) Ne else Color(0xFF4F7A62), CircleShape)
        )
    }
}

@Composable
private fun ValueSlider(v: Int, min: Int, max: Int, set: (Int) -> Unit) {
    val lo = minOf(min, max)
    val hi = maxOf(maxOf(min, max), lo + 1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = v.coerceIn(lo, hi).toFloat(), valueRange = lo.toFloat()..hi.toFloat(),
            onValueChange = { set(it.toInt()) }, modifier = Modifier.width(84.dp)
        )
        Text(
            v.toString(), color = Ne, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(22.dp)
        )
    }
}

@Composable
private fun Pill(text: String, tap: () -> Unit) {
    Text(
        text, color = Ne, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.background(Ne.copy(alpha = .12f), RoundedCornerShape(5.dp))
            .border(1.dp, NeLine, RoundedCornerShape(5.dp))
            .pointerInput(text) { detectTapGestures { tap() } }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
private fun FilterField(v: String, set: (String) -> Unit) {
    BasicTextField(
        value = v, onValueChange = set, singleLine = true,
        textStyle = TextStyle(color = Color(0xFFE8FFF0), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp)
            .background(Color(0x66081010), RoundedCornerShape(7.dp))
            .border(1.dp, NeLine, RoundedCornerShape(7.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        decorationBox = { inner ->
            if (v.isEmpty()) {
                Text(
                    "filter modules…", color = Color(0xFF4F7A62), fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            inner()
        }
    )
}

@Composable
private fun SectionRail(sections: List<Section>, active: Int, pick: (Int) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        items(sections.size) { i ->
            val on = i == active
            Text(
                sections[i].title, fontSize = 8.sp, fontFamily = FontFamily.Monospace,
                color = if (on) Color(0xFF05100A) else NeDim,
                modifier = Modifier.padding(end = 4.dp)
                    .background(if (on) Ne else Color(0x33060F0A), RoundedCornerShape(5.dp))
                    .border(1.dp, if (on) Ne else NeLine, RoundedCornerShape(5.dp))
                    .pointerInput(i) { detectTapGestures { pick(i) } }
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun Footer(bound: Boolean) {
    Row(
        Modifier.fillMaxWidth().background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("● ONLINE", color = Ok, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(10.dp))
        Text(
            if (bound) "LINK BOUND" else "LINK UNBOUND",
            color = if (bound) Ne else Warn, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        Text("KEYMAP", color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}
