package dev.syssvc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore
import dev.syssvc.ui.theme.Accent
import dev.syssvc.ui.theme.Bg
import dev.syssvc.ui.theme.Card
import dev.syssvc.ui.theme.Dim
import dev.syssvc.ui.theme.Ink
import dev.syssvc.ui.theme.Line
import dev.syssvc.ui.theme.OnAccent
import dev.syssvc.ui.theme.R
import dev.syssvc.ui.theme.RSm
import dev.syssvc.ui.theme.SyssvcTheme

/**
 * Settings-page shell. Everything is Compose so the rows, tiles and cards match
 * the HyperOS settings pattern; the gate code reveals the session block.
 * Nothing in here may throw: every action ends in the status line instead.
 */
class MainActivity : AppCompatActivity() {

    var statusText by mutableStateOf("")

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        runCatching {
            Prefs.ensure(this); ProfileStore.init(this); GestureStore.init(this)
        }.onFailure { Log.e("syssvc", "activity prefs", it) }
        try {
            val view = ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent { SyssvcTheme { Gate(this@MainActivity) } }
            }
            setContentView(view)
        } catch (t: Throwable) {
            Log.e("syssvc", "activity build failed", t)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            PermBroker.pulse(this)
            statusText = PermBroker.summary(this)
            val cf = java.io.File(filesDir, "crash.txt")
            if (cf.exists()) {
                val head = cf.readText().lineSequence().take(4).joinToString(" ").take(200)
                statusText = statusText + "  ·  LAST " + head
            }
        } catch (t: Throwable) {
            Log.e("syssvc", "resume failed", t)
        }
    }

    fun launch(action: String, data: Uri?) {
        try {
            val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (data != null) i.data = data
            startActivity(i)
        } catch (t: Throwable) {
            Log.e("syssvc", "launch $action", t)
            statusText = "Cannot open " + action.substringAfterLast('.')
        }
    }

    fun activate() {
        try {
            if (!Settings.canDrawOverlays(this)) {
                statusText = "Grant 'Display over other apps' first"
                return
            }
            val pkg = GameWatcher.isGameRunning(this)
            if (pkg != null) GameWatcher.launch(this, pkg)
            startForegroundService(Intent(this, OverlayService::class.java))
            statusText = if (pkg != null) "Starting over $pkg" else "Starting panel"
            moveTaskToBack(true)
        } catch (t: Throwable) {
            Log.e("syssvc", "overlay start failed", t)
            statusText = "Overlay failed: " + (t.message ?: t.javaClass.simpleName)
        }
    }
}

@Composable
private fun Gate(a: MainActivity) {
    var code by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    LaunchedEffect(code) { if (code.trim() == "849206") unlocked = true }

    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Header(a)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Spacer(Modifier.height(18.dp))
        Text("Settings", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(16.dp))
        SearchField(code) { code = it }
        Spacer(Modifier.height(16.dp))
        StatusRow(a.statusText)
        Spacer(Modifier.height(18.dp))
        if (unlocked) {
            SessionCard(a)
            Spacer(Modifier.height(14.dp))
            BridgeCard(a)
            Spacer(Modifier.height(14.dp))
            Tile("\u25CE", "Display over other apps", "Draw the panel above the game") {
                a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
            }
            Spacer(Modifier.height(10.dp))
            Tile("\u2318", "Key and gesture bridge", "Volume keys and recorded touches") {
                a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
            }
            Spacer(Modifier.height(10.dp))
            Tile("\u26A1", "Battery", "Keep the panel alive in the background") {
                a.launch(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, null)
            }
            Spacer(Modifier.height(10.dp))
            Tile("\u24D8", "App info", "Permissions and storage") {
                a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))
            }
        } else {
            Text("Enter the code to unlock the session block.", color = Dim, fontSize = 13.sp)
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun Header(a: MainActivity) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(38.dp).background(Line, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Text("\u2699", color = Ink, fontSize = 18.sp) }
        Spacer(Modifier.width(12.dp))
        Text("System panel", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(38.dp).background(Accent, RoundedCornerShape(11.dp)).clickable { a.activate() },
            contentAlignment = Alignment.Center
        ) { Text("\u25B6", color = OnAccent, fontSize = 15.sp) }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).background(Card, RoundedCornerShape(23.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("\u2315", color = Dim, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Search settings", color = Dim, fontSize = 15.sp)
                    inner()
                }
            }
        )
    }
}

@Composable
private fun StatusRow(status: String) {
    if (status.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        status.split(" \u00B7 ").take(5).forEach { part ->
            Box(
                Modifier.background(Card, RoundedCornerShape(RSm)).padding(horizontal = 8.dp, vertical = 4.dp)
            ) { Text(part.trim(), color = Dim, fontSize = 10.sp) }
        }
    }
}

@Composable
private fun SessionCard(a: MainActivity) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(R))
            .border(1.dp, Line, RoundedCornerShape(R)).padding(14.dp)
    ) {
        Text("SESSION", color = Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Fill("OPEN FLOATING PANEL") { a.activate() }
        Spacer(Modifier.height(8.dp))
        Fill("DISPLAY OVER OTHER APPS") {
            a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
        }
    }
}

@Composable
private fun BridgeCard(a: MainActivity) {
    val live = runCatching { KeyAccessibilityService.enabled(a) }.getOrDefault(false)
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(R))
            .border(1.dp, Line, RoundedCornerShape(R)).padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("KEY AND GESTURE BRIDGE", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Box(Modifier.background(Line, RoundedCornerShape(RSm)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(if (live) "LIVE" else "OFF", color = if (live) Accent else Dim, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Volume keys and recorded touches only work while the bridge is on.",
            color = Dim, fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        Fill("OPEN SETTINGS") { a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) }
    }
}

@Composable
private fun Fill(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(44.dp).background(Accent, RoundedCornerShape(RSm))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = OnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
}

@Composable
private fun Tile(glyph: String, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(R)).clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).background(Line, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) { Text(glyph, color = Ink, fontSize = 16.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 14.sp)
            if (sub.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(sub, color = Dim, fontSize = 11.sp)
            }
        }
        Text("\u203A", color = Dim, fontSize = 18.sp)
    }
}
