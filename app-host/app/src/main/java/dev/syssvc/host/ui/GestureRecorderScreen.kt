package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.host.Prefs
import dev.syssvc.host.TapBus
import dev.syssvc.host.gesture.Gesture
import kotlinx.coroutines.flow.collectLatest

/** Watch the last sequence the tap layer produced, then attach it to a cheat. */
@Composable
fun GestureRecorderScreen(moduleId: String, onDone: () -> Unit) {
    var last by remember { mutableStateOf("waiting…") }

    LaunchedEffect(Unit) {
        TapBus.events.collectLatest { k ->
            if (k.endsWith("-*")) return@collectLatest
            Gesture.parse(k)?.let { last = it.label() + "  ($k)" }
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Tap the screen with 3 or more fingers", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
        Spacer(Modifier.height(18.dp))
        Text(last, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary, fontSize = 16.sp)
        Spacer(Modifier.height(28.dp))
        Text("save", Modifier.clickable {
            Gesture.parse(last.substringAfter('(').substringBefore(')'))?.let {
                Prefs.gesturePut(it.key, moduleId)
                onDone()
            }
        }, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
        Spacer(Modifier.height(12.dp))
        Text("cancel", Modifier.clickable { onDone() }, color = MaterialTheme.colorScheme.outline, fontSize = 13.sp)
    }
}
