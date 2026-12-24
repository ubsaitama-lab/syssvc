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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/**
 * Two screens, one activity.
 *
 * 1. Locked: a HyperOS settings page — title, search pill, grouped white cards
 *    with tinted icon tiles and chevrons. The search field doubles as the code
 *    entry, so the app looks like the real thing until the code is typed.
 * 2. Unlocked (849206): the dark card console — session block and bridge, drawn
 *    to the same geometry as the reference panel.
 *
 * Nothing here may throw: every action ends in the status line instead.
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
                setViewCompositionStrategy(ViewComposeStrategyCompat())
                setContent { Gate(this@MainActivity) }
            }
            setContentView(view)
        } catch (t: Throwable) {
            Log.e("syssvc", "activity build failed", t)
        }
    }

    private fun ViewComposeStrategyCompat() = ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed

    override fun onResume() {
        super.onResume()
        try {
            PermBroker.pulse(this)
            statusText = PermBroker.summary(this)
            val cf = java.io.File(filesDir, "crash.txt")
            if (cf.exists()) {
                val head = cf.readText().lineSequence().take(4).joinToString(" ").take(180)
                statusText = statusText + " · LAST " + head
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

/* ---------- light settings palette ---------- */

private val LBg = Color(0xFFF3F3F6)
private val LCard = Color(0xFFFFFFFF)
private val LInk = Color(0xFF111114)
private val LDim = Color(0xFF8B8B93)

/* ---------- dark console palette ---------- */

private val DBg = Color(0xFF060606)
private val DLine = Color(0xFF1C3149)
private val DBlue = Color(0xFF1D4E8F)
private val DBlueGhost = Color(0xFF14263C)
private val DInk = Color(0xFFF0F4FA)
private val DDim = Color(0xFFA6B8CC)

private val RLg = 18.dp
private val RSm = 10.dp

@Composable
private fun Gate(a: MainActivity) {
    var code by remember { mutableStateOf("") }
    val unlocked = code.trim() == "849206"

    if (unlocked) Console(a) else SettingsPage(a, code) { code = it }
}

/* ================= locked: settings page ================= */

@Composable
private fun SettingsPage(a: MainActivity, code: String, onChange: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(LBg).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text("\u2190", color = LInk, fontSize = 22.sp,
            modifier = Modifier.clickable { a.finish() }.padding(4.dp))
        Spacer(Modifier.height(10.dp))
        Text("Settings", color = LInk, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        SearchPill(code, onChange)
        Spacer(Modifier.height(18.dp))

        Group {
            Row(LInk, "\u2699", LInk) {
                Item("\u25A3", Color(0xFF5B8DEF), "System status", a.statusText.replace(" · ", "  ").take(46)) {
                    a.statusText = PermBroker.summary(a)
                }
                Item("\u24D8", Color(0xFF3ECF8E), "About device", "Build, permissions and storage") {
                    a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))
                }
                Item("\u2713", Color(0xFFE9A13B), "Security status", "Key and gesture bridge") {
                    a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        Group {
            Row(LInk, "\u2699", LInk) {
                Item("\u25CE", Color(0xFF4C6FFF), "Display over other apps", "Draw the panel above the game") {
                    a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
                }
                Item("\u2318", Color(0xFF9B7BFF), "Key and gesture bridge", "Volume keys and recorded touches") {
                    a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
                }
                Item("\u26A1", Color(0xFF3ECF8E), "Battery", "Keep the panel alive in the background") {
                    a.launch(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, null)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Type 849206 in the search field to open the panel.",
            color = LDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun SearchPill(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).background(LCard, RoundedCornerShape(23.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("\u2315", color = LDim, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = LInk, fontSize = 15.sp),
            cursorBrush = SolidColor(Color(0xFF4C6FFF)),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Search settings", color = LDim, fontSize = 15.sp)
                    inner()
                }
            }
        )
        if (value.isNotEmpty()) Text("\u2715", color = LDim, fontSize = 14.sp,
            modifier = Modifier.clickable { onChange("") })
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(LCard, RoundedCornerShape(RLg)).padding(vertical = 6.dp)) {
        content()
    }
}

@Composable
private fun Item(glyph: String, tint: Color, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).background(tint, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) { Text(glyph, color = Color.White, fontSize = 15.sp) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = LInk, fontSize = 15.sp)
            if (sub.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(sub, color = LDim, fontSize = 11.sp)
            }
        }
        Text("\u203A", color = LDim, fontSize = 20.sp)
    }
}

/* ================= unlocked: console ================= */

@Composable
private fun Console(a: MainActivity) {
    val bridge = runCatching { KeyAccessibilityService.enabled(a) }.getOrDefault(false)

    Column(
        Modifier.fillMaxSize().background(DBg).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).background(DBlueGhost, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Text("\u2699", color = DInk, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Text("SYSTEM", color = DInk, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).background(DBlue, RoundedCornerShape(12.dp))
                    .clickable { a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName)) },
                contentAlignment = Alignment.Center
            ) { Text("\u2699", color = DInk, fontSize = 18.sp) }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(DLine))
        Spacer(Modifier.height(20.dp))
        Text("SYSTEM PANEL", color = DInk, fontSize = 23.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp)
        Spacer(Modifier.height(22.dp))

        DarkCard {
            Text("SESSION", color = DDim, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp)
            Spacer(Modifier.height(16.dp))
            FillButton("OPEN FLOATING PANEL") { a.activate() }
            Spacer(Modifier.height(12.dp))
            FillButton("DISPLAY OVER OTHER APPS") {
                a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
            }
        }
        Spacer(Modifier.height(16.dp))

        DarkCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("KEY AND GESTURE BRIDGE", color = DInk, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.background(DBlue, RoundedCornerShape(RSm))
                        .clickable { a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(if (bridge) "ENABLED" else "ENABLE", color = DInk, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(16.dp))
            Text(a.statusText.ifBlank { "Waiting for state." }, color = DDim, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))

        DarkCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("SHORTCUTS", color = DInk, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp, modifier = Modifier.weight(1f))
                Text("\u203A", color = DDim, fontSize = 20.sp)
            }
            Spacer(Modifier.height(12.dp))
            a.let {
                Link("Battery", "Keep the panel alive in the background") {
                    it.launch(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, null)
                }
                Link("Profile storage", "Import and export profiles") {
                    it.statusText = "Profiles: " + ProfileStore.forPackage(null).label
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun DarkCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Color.Transparent, RoundedCornerShape(RLg))
            .border(1.dp, DLine, RoundedCornerShape(RLg)).padding(16.dp)
    ) { content() }
}

@Composable
private fun FillButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp).background(DBlue, RoundedCornerShape(RSm))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = DInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
}

@Composable
private fun Link(title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = DInk, fontSize = 14.sp)
            Text(sub, color = DDim, fontSize = 11.sp)
        }
        Text("\u203A", color = DDim, fontSize = 18.sp)
    }
}

@Composable
private fun Row(tint: Color, glyph: String, ink: Color, content: @Composable () -> Unit) {
    content()
}

@Composable
private fun Arrangement_() = Unit
