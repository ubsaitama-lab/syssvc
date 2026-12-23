package dev.syssvc.host

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.host.module.NativeBackend
import dev.syssvc.host.theme.SyssvcTheme
import dev.syssvc.host.ui.PanelScreen

/** Activation first, panel second — same order as the reference. */
class MainActivity : ComponentActivity() {

    private val backend = NativeBackend()

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Prefs.init(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        setContent {
            SyssvcTheme {
                var step by remember { mutableStateOf(0) }
                var attached by remember { mutableStateOf(backend.attached) }
                var streamer by remember { mutableStateOf(false) }

                Surface(color = MaterialTheme.colorScheme.background) {
                    when (step) {
                        0 -> Activation(attached) { step = 1 }
                        else -> PanelScreen(
                            backend = backend,
                            onBound = { },
                            onKeymap = { step = 2 },
                            onOpenConsole = { },
                            streamer = streamer,
                            onStreamer = {
                                streamer = it
                                startService(Intent(this@MainActivity, OverlayService::class.java)
                                    .setAction(if (it) OverlayService.ACT_ON else OverlayService.ACT_OFF))
                            }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun Activation(attached: Boolean, onPanel: () -> Unit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("syssvc", fontSize = 26.sp, color = MaterialTheme.colorScheme.primary)
            Text(if (attached) "agent attached" else "agent not running",
                color = if (attached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                fontSize = 12.sp)

            Spacer(Modifier.height(26.dp))
            Action("Overlay permission") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            Action("Accessibility (keybinds)") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            Action("Start service") {
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
            }
            Action("Shizuku / agent") {
                startActivity(Intent("moe.shizuku.manager.action.MANAGER"))
            }
            Spacer(Modifier.height(22.dp))
            Button(onClick = onPanel, Modifier.fillMaxWidth()) { Text("Open panel") }
        }
    }

    @Composable
    private fun Action(label: String, run: () -> Unit) {
        TextButton(onClick = run, Modifier.fillMaxWidth()) {
            Text(label, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}
