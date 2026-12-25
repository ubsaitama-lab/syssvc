package dev.syssvc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore

/**
 * Two screens, one activity.
 *
 * 1. Locked: a light settings page — big title, search pill, white cards with
 *    tinted icon tiles and chevrons. The search field doubles as the code entry.
 * 2. Unlocked (849206): the dark console — gear tile header, session card with
 *    the two blue buttons, then the service link card.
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

private val LBg = Color(0xFFFAFAFA)
private val LCard = Color(0xFFFFFFFF)
private val LPill = Color(0xFFEFEFF3)
private val LInk = Color(0xFF101014)
private val LDim = Color(0xFF7A7A82)
private val LChev = Color(0xFFB0B0B8)

private val TBlue = Color(0xFF2F6BFF)
private val TGreen = Color(0xFF2ED573)
private val TOrange = Color(0xFFFF9F1A)
private val TRed = Color(0xFFFF4757)
private val TViolet = Color(0xFF7C5CFF)

/* ---------- dark console palette ---------- */

private val DBg = Color(0xFF0B0B0F)
private val DCard = Color(0xFF12121A)
private val DLine = Color(0xFF1E2A40)
private val DBlue = Color(0xFF16357A)
private val DInk = Color(0xFFF2F2F7)
private val DDim = Color(0xFF8E8E99)
private val DOk = Color(0xFF3DDC84)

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
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text("Settings", color = LInk, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        SearchPill(code, onChange)
        Spacer(Modifier.height(16.dp))

        Group {
            Item(R.drawable.ic_row_phone, TBlue, "System status", a.statusText.replace(" · ", "  ").take(44)) {
                a.statusText = PermBroker.summary(a)
            }
            Item(R.drawable.ic_row_shield, TGreen, "About device", "Build, permissions and storage") {
                a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))
            }
            Item(R.drawable.ic_row_lock, TOrange, "Security status", "Key and gesture bridge") {
                a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
            }
        }
        Spacer(Modifier.height(12.dp))

        Group {
            Item(R.drawable.ic_row_globe, TBlue, "Display over other apps", "Draw the panel above the game") {
                a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
            }
            Item(R.drawable.ic_row_volume, TViolet, "Key and gesture bridge", "Volume keys and recorded touches") {
                a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
            }
            Item(R.drawable.ic_row_battery, TGreen, "Battery", "Keep the panel alive in the background") {
                a.launch(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, null)
            }
        }
        Spacer(Modifier.height(12.dp))

        Group {
            Item(R.drawable.ic_row_sun, TBlue, "Floating panel", "Open the panel over the game") { a.activate() }
            Item(R.drawable.ic_row_bell, TRed, "Notifications", "Panel status in the shade") {
                a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Type 849206 in the search field to open the panel.",
            color = LDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SearchPill(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).background(LPill, RoundedCornerShape(23.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_row_globe), contentDescription = null,
            modifier = Modifier.size(15.dp), colorFilter = ColorFilter.tint(LDim)
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = LInk, fontSize = 15.sp),
            cursorBrush = SolidColor(TBlue),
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
    Column(Modifier.fillMaxWidth().background(LCard, RoundedCornerShape(RLg)).padding(vertical = 4.dp)) {
        content()
    }
}

@Composable
private fun Item(icon: Int, tint: Color, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).background(tint, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = LInk, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    sub, color = LDim, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Image(
            painter = painterResource(R.drawable.ic_chev_fwd), contentDescription = null,
            modifier = Modifier.size(14.dp), colorFilter = ColorFilter.tint(LChev)
        )
    }
}

/* ================= unlocked: console ================= */

@Composable
private fun Console(a: MainActivity) {
    val bridge = runCatching { KeyAccessibilityService.enabled(a) }.getOrDefault(false)

    Column(
        Modifier.fillMaxSize().background(DBg).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_tile_gear), contentDescription = null,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text("SYSTEM PANEL", color = DInk, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(40.dp).background(DBlue, RoundedCornerShape(12.dp))
                    .clickable { a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName)) },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_gear), contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(DLine))
        Spacer(Modifier.height(18.dp))
        Text("System panel", color = DInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))

        DarkCard {
            Text("SESSION", color = DDim, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp)
            Spacer(Modifier.height(14.dp))
            FillButton("OPEN FLOATING PANEL") { a.activate() }
            Spacer(Modifier.height(10.dp))
            FillButton("DISPLAY OVER OTHER APPS") {
                a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
            }
        }
        Spacer(Modifier.height(14.dp))

        DarkCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("SERVICE LINK", color = DInk, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.background(if (bridge) DOk.copy(alpha = .18f) else DDim.copy(alpha = .16f), RoundedCornerShape(RSm))
                        .clickable { a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(if (bridge) "ENABLED" else "ENABLE", color = if (bridge) DOk else DDim,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(a.statusText.ifBlank { "Waiting for state." }, color = DDim, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))

        DarkCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("SHORTCUTS", color = DInk, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp, modifier = Modifier.weight(1f))
                Text("\u203A", color = DDim, fontSize = 20.sp)
            }
            Spacer(Modifier.height(10.dp))
            a.let {
                Link("Battery", "Keep the panel alive in the background") {
                    it.launch(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, null)
                }
                Link("Profile storage", "Import and export profiles") {
                    it.statusText = "Profiles: " + ProfileStore.forPackage(null).label
                }
            }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun DarkCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(DCard, RoundedCornerShape(RLg))
            .border(1.dp, DLine, RoundedCornerShape(RLg)).padding(16.dp)
    ) { content() }
}

@Composable
private fun FillButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(46.dp).background(DBlue, RoundedCornerShape(RSm))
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
