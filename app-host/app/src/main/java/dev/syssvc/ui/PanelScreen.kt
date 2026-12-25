package dev.syssvc.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.KeymapEngine
import dev.syssvc.R as Res
import dev.syssvc.module.ModuleRegistry
import dev.syssvc.module.ModuleSpec
import dev.syssvc.module.Section
import dev.syssvc.profile.Profile
import dev.syssvc.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val panelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

@OptIn(ExperimentalFoundationApi::class)
private fun jumpTo(pager: PagerState, i: Int) {
    panelScope.launch { pager.animateScrollToPage(i) }
}

/**
 * Reference panel: gear tile header, session card with the two blue buttons,
 * service link card with the live chip, then search, section rail and rows.
 * Every registry control and the keymap page stay wired.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    var tick by remember { mutableIntStateOf(0) }
    var bound by remember { mutableStateOf(link()) }
    val sections = Section.entries
    val pager = rememberPagerState { sections.size }

    LaunchedEffect(tick, profile.id) { }
    LaunchedEffect(Unit) {
        while (true) {
            bound = runCatching { link() }.getOrDefault(false)
            delay(1000)
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(Bg, RoundedCornerShape(R))
            .border(1.dp, CardLine, RoundedCornerShape(R))
            .pointerInput(Unit) { detectDragGestures { _, d -> onDrag(d.x, d.y) } }
    ) {
        Header(onGear)
        Rule()
        Text(
            "System panel", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 2.dp)
        )
        ProfileBar(profile, engine)
        SessionCard(onGear, onStreamer)
        LinkCard(bound, onBall, onHide)
        SearchPill(query) { query = it }
        SectionChips(sections, pager)
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            pageSpacing = 6.dp
        ) { index ->
            val sec = sections[index]
            if (sec == Section.KEYMAPPING) {
                KeymapScreen(engine, onListen)
            } else {
                val rows = ModuleRegistry.inSection(sec)
                    .filter { query.isEmpty() || it.label.contains(query, true) }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 7.dp)
                ) {
                    GroupLabel(sec.title, rows.size)
                    if (rows.isEmpty()) {
                        Text(
                            "No matches", color = Dim, fontSize = 10.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().background(Card, RoundedCornerShape(RSm))
                        ) {
                            rows.forEach { spec ->
                                ModuleRow(spec, engine) { tick++ }
                                Divider()
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        Footer()
    }
}

@Composable
private fun Header(onGear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(Res.drawable.ic_tile_gear), contentDescription = null,
            modifier = Modifier.size(34.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "SYSTEM PANEL", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.size(32.dp).background(BlueBtn, RoundedCornerShape(10.dp))
                .pointerInput(Unit) { detectTapGestures { onGear() } },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(Res.drawable.ic_launcher_gear), contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
            .background(Card, RoundedCornerShape(14.dp))
            .border(1.dp, CardLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        content = content
    )
}

@Composable
private fun CardTitle(t: String) {
    Text(t.uppercase(), color = Dim, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
}

@Composable
private fun WideButton(t: String, tap: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(top = 8.dp)
            .background(BlueBtn, RoundedCornerShape(RSm))
            .pointerInput(t) { detectTapGestures { tap() } }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(t.uppercase(), color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun SessionCard(onGear: () -> Unit, onStreamer: () -> Unit) {
    CardBox {
        CardTitle("Session")
        WideButton("Panel settings", onGear)
        WideButton("Streamer mode", onStreamer)
    }
}

@Composable
private fun LinkCard(bound: Boolean, onBall: () -> Unit, onHide: () -> Unit) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardTitle("Service link")
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .background(if (bound) Ok.copy(alpha = .18f) else Warn.copy(alpha = .18f), RoundedCornerShape(8.dp))
                    .border(1.dp, if (bound) Ok.copy(alpha = .55f) else Warn.copy(alpha = .55f), RoundedCornerShape(8.dp))
                    .pointerInput(bound) { detectTapGestures { onHide() } }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    if (bound) "BOUND" else "UNBOUND", fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                    color = if (bound) Ok else Warn
                )
            }
        }
        Text(
            if (bound) "Module service answered. Switches drive the game."
            else "No answer from the module yet. Switches fall back to native.",
            color = Dim, fontSize = 9.sp, modifier = Modifier.padding(top = 7.dp)
        )
        Row(Modifier.padding(top = 7.dp)) {
            Text(
                "Minimize", color = Accent, fontSize = 9.sp,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { onBall() } }
            )
            Spacer(Modifier.width(14.dp))
            Text(
                "Hide panel", color = Dim, fontSize = 9.sp,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { onHide() } }
            )
        }
    }
}

@Composable
private fun SearchPill(v: String, set: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .background(CardHi, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(Res.drawable.ic_row_globe), contentDescription = null,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(7.dp))
        BasicTextField(
            value = v, onValueChange = set, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 11.sp),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (v.isEmpty()) Text("Search settings", color = Dim, fontSize = 11.sp)
                inner()
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionChips(sections: List<Section>, pager: PagerState) {
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp)) {
        items(sections.size) { i ->
            val active = i == pager.currentPage
            Text(
                sections[i].title, fontSize = 8.5.sp,
                color = if (active) Ink else Dim,
                modifier = Modifier.padding(end = 4.dp)
                    .background(if (active) Accent.copy(alpha = .28f) else Card, RoundedCornerShape(8.dp))
                    .pointerInput(i) { detectTapGestures { jumpTo(pager, i) } }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun GroupLabel(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 6.dp)) {
        Text(title.uppercase(), color = Accent.copy(alpha = .9f), fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(count.toString().padStart(2, '0'), color = Dim, fontSize = 8.5.sp)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(start = 44.dp).height(1.dp).background(Line))
}

private fun sectionIcon(s: Section): Int = when (s) {
    Section.AIM -> Res.drawable.ic_sec_aim
    Section.ESP -> Res.drawable.ic_sec_esp
    Section.FIGHT -> Res.drawable.ic_sec_fight
    Section.MOVE -> Res.drawable.ic_sec_move
    Section.WEAPON -> Res.drawable.ic_sec_weapon
    Section.BAN -> Res.drawable.ic_sec_ban
    Section.LOOT -> Res.drawable.ic_sec_loot
    Section.NET -> Res.drawable.ic_sec_net
    Section.VEHICLE -> Res.drawable.ic_sec_vehicle
    else -> Res.drawable.ic_sec_misc
}

@Composable
private fun IconTile(sec: Section) {
    Box(
        Modifier.size(28.dp).background(CardHi, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(sectionIcon(sec)), contentDescription = null,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun ModuleRow(spec: ModuleSpec, engine: KeymapEngine, onChange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(spec.section)
        Spacer(Modifier.width(9.dp))
        Text(
            spec.label, color = Ink, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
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
    Box(
        Modifier.size(32.dp, 18.dp)
            .background(if (on) Accent else CardHi, RoundedCornerShape(9.dp))
            .pointerInput(on) { detectTapGestures { tap() } },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier.padding(2.dp).size(14.dp)
                .background(if (on) Color(0xFFFFFFFF) else Dim, CircleShape)
        )
    }
}

@Composable
private fun ValueSlider(v: Int, min: Int, max: Int, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = v.toFloat(), valueRange = min.toFloat()..max.toFloat(),
            onValueChange = { set(it.toInt()) }, modifier = Modifier.width(82.dp)
        )
        Text(v.toString(), color = Accent, fontSize = 9.sp, modifier = Modifier.width(22.dp))
    }
}

@Composable
private fun Pill(text: String, tap: () -> Unit) {
    Text(
        text, color = Accent, fontSize = 9.sp,
        modifier = Modifier.background(Accent.copy(alpha = .16f), RoundedCornerShape(8.dp))
            .pointerInput(text) { detectTapGestures { tap() } }
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
private fun Footer() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text("\u25CF ACTIVE", color = Ok, fontSize = 8.5.sp, modifier = Modifier.weight(1f))
        Text("KEY MAP", color = Dim, fontSize = 8.5.sp)
    }
}
