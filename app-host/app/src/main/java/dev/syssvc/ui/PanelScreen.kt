package dev.syssvc.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.module.ModuleRegistry
import dev.syssvc.module.ModuleSpec
import dev.syssvc.module.Section
import dev.syssvc.profile.Profile
import dev.syssvc.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PanelScreen(
    engine: KeymapEngine,
    profile: Profile,
    onGear: () -> Unit,
    onHide: () -> Unit,
    onStreamer: () -> Unit,
    onBall: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onListen: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val sections = Section.entries
    val pager = rememberPagerState { sections.size }

    LaunchedEffect(tick, profile.id) { }

    Column(
        Modifier.fillMaxSize()
            .background(Bg, RoundedCornerShape(16.dp))
            .border(1.dp, Accent.copy(alpha = .45f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) { detectDragGestures { _, d -> onDrag(d.x, d.y) } }
    ) {
        Header(onGear, onStreamer, onHide, onBall)
        ProfileBar(profile, engine)
        FilterField(query) { query = it }
        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
            items(sections.size) { i ->
                val active = i == pager.currentPage
                Text(
                    sections[i].title, fontSize = 8.sp, fontFamily = FontFamily.Monospace,
                    color = if (active) Color.White else Dim,
                    modifier = Modifier.padding(end = 4.dp)
                        .border(1.dp, if (active) Accent else Accent.copy(alpha = .25f), RoundedCornerShape(5.dp))
                        .background(if (active) Accent.copy(alpha = .3f) else Color.Transparent, RoundedCornerShape(5.dp))
                        .padding(7.dp, 4.dp)
                        .pointerInput(i) { detectTapGestures { scopeLaunch(pager, i) } }
                )
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), pageSpacing = 8.dp) { index ->
            val sec = sections[index]
            if (sec == Section.KEYMAPPING) {
                KeymapScreen(engine, onListen)
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    SectionHeader(sec.title, ModuleRegistry.inSection(sec).size)
                    ModuleRegistry.inSection(sec).forEach { spec ->
                        if (query.isEmpty() || spec.label.contains(query, true)) ModuleRow(spec, engine) { tick++ }
                    }
                }
            }
        }
        Footer()
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun scopeLaunch(pager: PagerState, i: Int) {
    uiScope.launch { pager.animateScrollToPage(i) }
}

private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

@Composable
private fun Header(onGear: () -> Unit, onStreamer: () -> Unit, onHide: () -> Unit, onBall: () -> Unit) {
    Column(Modifier.padding(12.dp, 9.dp, 12.dp, 7.dp)) {
        Text("▛▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▜", color = Accent.copy(alpha = .5f),
            fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("FLOATING MENU", color = Color(0xFFEAF7FF), fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Chip("⚙", onGear); Chip("◍", onStreamer); Chip("✕", onHide); Chip("▁", onBall)
        }
    }
}

@Composable
private fun Chip(t: String, tap: () -> Unit) {
    Box(Modifier.padding(start = 6.dp).size(22.dp).border(1.dp, Accent.copy(alpha = .45f), CircleShape),
        contentAlignment = Alignment.Center) {
        Text(t, color = Accent, fontSize = 10.sp,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { tap() } },
            textAlign = TextAlign.Center)
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().background(Accent.copy(alpha = .10f)).padding(12.dp, 6.dp)) {
        Text("▸ $title", color = Color(0xFFCFE9FF), fontSize = 10.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f))
        Text(count.toString().padStart(2, '0'), color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ModuleRow(spec: ModuleSpec, engine: KeymapEngine, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(12.dp, 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(spec.label, color = Ink, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f))
        when (spec.kind) {
            ModuleSpec.Kind.TOGGLE -> SwitchDot(engine.isOn(spec.id)) { engine.toggle(spec.id); onChange() }
            ModuleSpec.Kind.SLIDER -> ValueSlider(engine.valueOf(spec.id), spec.min, spec.max) {
                engine.setValue(spec.id, it); onChange()
            }
            ModuleSpec.Kind.CHOICE -> Pill(spec.options[engine.choiceOf(spec.id) % spec.options.size]) {
                engine.setChoice(spec.id, (engine.choiceOf(spec.id) + 1) % spec.options.size); onChange()
            }
            ModuleSpec.Kind.ACTION -> Pill("RUN") { engine.run(spec); onChange() }
        }
    }
}

@Composable
private fun SwitchDot(on: Boolean, tap: () -> Unit) {
    Box(Modifier.size(30.dp, 16.dp)
        .background(if (on) Accent.copy(alpha = .3f) else Color(0xFF0F1C2D), RoundedCornerShape(9.dp))
        .border(1.dp, if (on) Accent else Accent.copy(alpha = .35f), RoundedCornerShape(9.dp))
        .pointerInput(on) { detectTapGestures { tap() } },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.padding(2.dp).size(11.dp)
            .background(if (on) Accent else Color(0xFF5B7F9C), CircleShape))
    }
}

@Composable
private fun ValueSlider(v: Int, min: Int, max: Int, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(value = v.toFloat(), valueRange = min.toFloat()..max.toFloat(),
            onValueChange = { set(it.toInt()) }, modifier = Modifier.width(88.dp))
        Text(v.toString(), color = Accent, fontSize = 9.sp, modifier = Modifier.width(24.dp))
    }
}

@Composable
private fun Pill(text: String, tap: () -> Unit) {
    Text(text, color = Color(0xFFBFE3FF), fontSize = 9.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.border(1.dp, Accent.copy(alpha = .35f), RoundedCornerShape(5.dp))
            .padding(8.dp, 3.dp)
            .pointerInput(text) { detectTapGestures { tap() } })
}

@Composable
private fun FilterField(v: String, set: (String) -> Unit) {
    BasicTextField(
        value = v, onValueChange = set,
        textStyle = TextStyle(color = Ink, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth().padding(12.dp, 4.dp)
            .border(1.dp, Accent.copy(alpha = .3f), RoundedCornerShape(8.dp)).padding(10.dp, 7.dp),
        decorationBox = { inner ->
            if (v.isEmpty()) Text("filter modules…", color = Color(0xFF54718C), fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace)
            inner()
        }
    )
}

@Composable
private fun Footer() {
    Row(Modifier.fillMaxWidth().padding(12.dp, 6.dp)) {
        Text("● ONLINE", color = Ok, fontSize = 9.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
        Text("KEYMAP", color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}