package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.host.Prefs
import dev.syssvc.host.module.Kind
import dev.syssvc.host.module.ModuleRegistry
import dev.syssvc.host.module.ModuleSpec
import dev.syssvc.host.module.NativeBackend

/** The gate word. Typed, never Entered — the field fires on the sixth digit. */
private const val GATE = "849206"

@Composable
fun PanelScreen(
    backend: NativeBackend,
    onBound: (ModuleSpec) -> Unit,
    onKeymap: () -> Unit,
    onOpenConsole: () -> Unit,
    streamer: Boolean,
    onStreamer: (Boolean) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(false) }
    var cat by remember { mutableStateOf("AIM") }

    LaunchedEffect(query) {
        if (!open && query.trim() == GATE) { open = true; query = "" ; onOpenConsole() }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("⚙", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Text("Settings", fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground)
        }
        Box(
            Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)
        ) {
            if (query.isEmpty()) Text("Search settings", color = MaterialTheme.colorScheme.outline, fontSize = 14.sp)
            BasicTextField(
                value = query, onValueChange = { query = it },
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        if (!open) {
            listOf("Network & internet", "Display", "Battery", "Storage", "Accounts", "Apps", "About phone").forEach {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            Text("type $GATE", Modifier.padding(18.dp), color = MaterialTheme.colorScheme.outline, fontSize = 12.sp)
        } else {
            ConsoleBody(backend, cat, { cat = it }, { onBound(it) }, onKeymap, streamer, onStreamer)
        }
    }
}

@Composable
private fun ColumnScope.ConsoleBody(
    backend: NativeBackend,
    cat: String,
    onCat: (String) -> Unit,
    onLong: (ModuleSpec) -> Unit,
    onKeymap: () -> Unit,
    streamer: Boolean,
    onStreamer: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        ModuleRegistry.categories.forEach { c ->
            Text(
                c, Modifier.padding(horizontal = 12.dp, vertical = 8.dp).clickable { onCat(c) },
                color = if (c == cat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                fontSize = 12.sp, fontFamily = FontFamily.Monospace
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text("${cat.lowercase()} · ${ModuleRegistry.byCategory(cat).size} rows",
            color = MaterialTheme.colorScheme.outline, fontSize = 11.sp)
        Spacer(Modifier.weight(1f))
        Text("binds", Modifier.clickable { onKeymap() }, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
    }

    LazyColumn(Modifier.weight(1f)) {
        items(ModuleRegistry.byCategory(cat)) { m ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).clickable { onLong(m) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!m.bound) Text("· ", color = MaterialTheme.colorScheme.outline)
                        Text(m.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                    }
                    Text("${m.owner.substringAfterLast('.')}.${m.field}".ifBlank { m.family },
                        color = MaterialTheme.colorScheme.outline, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                if (m.kind == Kind.SLIDER) {
                    val v = remember(m.id) { Prefs.value(m.id, m.def) }
                    Text("$v", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                } else {
                    val on = remember(m.id) { Prefs.on(m.id) }
                    Switch(checked = on, enabled = m.bound, onCheckedChange = { now ->
                        Prefs.setOn(m.id, now)
                        if (m.kind == Kind.SWITCH) backend.set(m, now)
                    })
                }
            }
        }
        if (cat == "MISC") {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Streamer mode", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Switch(checked = streamer, onCheckedChange = onStreamer)
                }
            }
        }
    }
}
