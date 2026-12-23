package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.host.Prefs
import dev.syssvc.host.module.ModuleRegistry

/** Bind list. Keys arrive from KeyAccessibilityService, taps from the tap layer. */
@Composable
fun KeymapScreen(onRecorder: () -> Unit, onBack: () -> Unit) {
    var binds by remember { mutableStateOf(Prefs.bindMap() + Prefs.gestureMap()) }
    val names = remember { binds.keys.associateWith { ModuleRegistry.byId(binds[it] ?: "")?.name ?: "?" } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable { onBack() }, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text("Binds", fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.weight(1f))
            Text("record", Modifier.clickable { onRecorder() }, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        }
        if (binds.isEmpty()) {
            Text("nothing bound", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.outline, fontSize = 12.sp)
        }
        LazyColumn {
            items(binds.entries.toList()) { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(k, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(names[k] ?: v, Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("✕", Modifier.clickable {
                        if (k.startsWith("k:")) Prefs.bindDel(k) else Prefs.gestureDel(k)
                        binds = Prefs.bindMap() + Prefs.gestureMap()
                    }, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        Text("tap-drag volume, mouse buttons and 3+ finger sequences all land here",
            Modifier.padding(16.dp), color = MaterialTheme.colorScheme.outline, fontSize = 11.sp)
    }
}
