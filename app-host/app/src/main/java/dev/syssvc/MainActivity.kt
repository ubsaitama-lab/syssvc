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
import androidx.compose.foundation.shape.CircleShape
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
 * 1. Locked: a HyperOS-style settings page — 30sp title, search pill, white
 *    cards with coloured icon tiles, right-hand values and chevrons.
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

    fun open(i: Intent) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            Log.e("syssvc", "open failed", t)
            statusText = "No settings page for that"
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

private val LBg = Color(0xFFF5F5F6)
private val LCard = Color(0xFFFFFFFF)
private val LPill = Color(0xFFEFEFF3)
private val LInk = Color(0xFF101014)
private val LDim = Color(0xFF8A8A93)
private val LChev = Color(0xFFB4B4BC)

private val TBlue = Color(0xFF2F6BFF)
private val TGreen = Color(0xFF2ED573)
private val TOrange = Color(0xFFFF9F1A)
private val TRed = Color(0xFFFF4757)
private val TViolet = Color(0xFF7C5CFF)
private val TSlate = Color(0xFF8A93A3)
private val TCyan = Color(0xFF12B5D6)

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

private class SRow(
    val title: String,
    val icon: Int,
    val tint: Color,
    val value: String = "",
    val badge: Int = 0,
    val tap: () -> Unit
)

@Composable
private fun Gate(a: MainActivity) {
    var code by remember { mutableStateOf("") }
    if (code.trim() == "849206") Console(a) else SettingsPage(a, code) { code = it }
}

/* ================= locked: HyperOS settings page ================= */

private fun globalOn(a: MainActivity, key: String): String = runCatching {
    if (Settings.Global.getInt(a.contentResolver, key, 0) != 0) "On" else "Off"
}.getOrDefault("")

private fun buildCards(a: MainActivity): List<List<SRow>> {
    val missing = (if (!runCatching { Settings.canDrawOverlays(a) }.getOrDefault(false)) 1 else 0) +
        (if (!runCatching { KeyAccessibilityService.enabled(a) }.getOrDefault(false)) 1 else 0)
    val pkg = Uri.parse("package:" + a.packageName)

    val about = listOf(
        SRow("About phone", R.drawable.ic_row_phone, TSlate) { a.launch(Settings.ACTION_DEVICE_INFO_SETTINGS, null) },
        SRow("System apps updater", R.drawable.ic_row_upd, TBlue, "", missing) {
            a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        },
        SRow("Security status", R.drawable.ic_row_shield, TGreen) { a.launch(Settings.ACTION_SECURITY_SETTINGS, null) }
    )

    val net = listOf(
        SRow("Wi-Fi", R.drawable.ic_row_wifi, TBlue, globalOn(a, Settings.Global.WIFI_ON)) {
            a.launch(Settings.ACTION_WIFI_SETTINGS, null)
        },
        SRow("Bluetooth", R.drawable.ic_row_bt, TBlue, globalOn(a, Settings.Global.BLUETOOTH_ON)) {
            a.launch(Settings.ACTION_BLUETOOTH_SETTINGS, null)
        },
        SRow("Mobile networks", R.drawable.ic_row_bars, TGreen) {
            a.launch(Settings.ACTION_DATA_ROAMING_SETTINGS, null)
        },
        SRow("Interconnectivity", R.drawable.ic_row_nodes, TCyan) {
            a.launch(Settings.ACTION_WIRELESS_SETTINGS, null)
        },
        SRow("Portable hotspot", R.drawable.ic_row_hotspot, TBlue) {
            a.launch(Settings.ACTION_WIRELESS_SETTINGS, null)
        },
        SRow("VPN", R.drawable.ic_row_globe, TBlue) { a.launch(Settings.ACTION_VPN_SETTINGS, null) },
        SRow("More connectivity options", R.drawable.ic_row_link, TSlate) {
            a.launch(Settings.ACTION_WIRELESS_SETTINGS, null)
        }
    )

    val look = listOf(
        SRow("Lock screen", R.drawable.ic_row_lock, TGreen) { a.launch(Settings.ACTION_SECURITY_SETTINGS, null) },
        SRow("Notifications & status bar", R.drawable.ic_row_bell, TRed) {
            a.open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName))
        },
        SRow("Home screen", R.drawable.ic_row_home, TBlue) { a.launch(Settings.ACTION_HOME_SETTINGS, null) },
        SRow("Display & brightness", R.drawable.ic_row_sun, TOrange) { a.launch(Settings.ACTION_DISPLAY_SETTINGS, null) },
        SRow("Sound & vibration", R.drawable.ic_row_volume, TRed) { a.launch(Settings.ACTION_SOUND_SETTINGS, null) },
        SRow("Personalization", R.drawable.ic_row_brush, TViolet) { a.launch(Settings.ACTION_DISPLAY_SETTINGS, null) }
    )

    val system = listOf(
        SRow("Fingerprints, face data, and screen lock", R.drawable.ic_row_finger, TGreen) {
            a.launch(Settings.ACTION_SECURITY_SETTINGS, null)
        },
        SRow("Safety & emergency", R.drawable.ic_row_safety, TRed) {
            a.launch(Settings.ACTION_EMERGENCY_SETTINGS, null)
        },
        SRow("Privacy protection", R.drawable.ic_row_guard, TBlue) { a.launch(Settings.ACTION_PRIVACY_SETTINGS, null) },
        SRow("Apps", R.drawable.ic_row_apps, TBlue) { a.launch(Settings.ACTION_APPLICATION_SETTINGS, null) },
        SRow("Battery", R.drawable.ic_row_battery, TGreen) { a.launch(Settings.ACTION_BATTERY_SAVER_SETTINGS, null) }
    )

    val digital = listOf(
        SRow("Digital Wellbeing & parental controls", R.drawable.ic_row_wellbeing, TOrange) {
            a.launch(Settings.ACTION_SETTINGS, null)
        },
        SRow("Xiaomi Account", R.drawable.ic_row_account, TOrange) { a.launch(Settings.ACTION_SYNC_SETTINGS, null) },
        SRow("Accessibility", R.drawable.ic_row_person, TBlue) { a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) },
        SRow("Google services", R.drawable.ic_row_g, TBlue) {
            a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:com.google.android.gms"))
        },
        SRow("Additional settings", R.drawable.ic_row_dots, TSlate) { a.launch(Settings.ACTION_SETTINGS, null) }
    )

    val privacy = listOf(
        SRow("Privacy", R.drawable.ic_row_eye, TGreen) { a.launch(Settings.ACTION_PRIVACY_SETTINGS, null) },
        SRow("Location", R.drawable.ic_row_pin, TBlue) { a.launch(Settings.ACTION_LOCATION_SOURCE_SETTINGS, null) },
        SRow("Feedback", R.drawable.ic_row_chat, TBlue) { a.launch(Settings.ACTION_SETTINGS, null) }
    )

    val panel = listOf(
        SRow("Floating panel", R.drawable.ic_row_sun, TBlue) { a.activate() },
        SRow("Display over other apps", R.drawable.ic_row_globe, TBlue) {
            a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)
        },
        SRow("Key and gesture bridge", R.drawable.ic_row_volume, TViolet) {
            a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
        },
        SRow("Panel status", R.drawable.ic_row_phone, TSlate, if (a.statusText.isBlank()) "Idle" else "Refresh") {
            a.statusText = PermBroker.summary(a)
        }
    )

    return listOf(about, net, look, system, digital, privacy, panel)
}

@Composable
private fun SettingsPage(a: MainActivity, code: String, onChange: (String) -> Unit) {
    val cards = remember(a.statusText) { buildCards(a) }
    Column(Modifier.fillMaxSize().background(LBg).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(28.dp))
        Text(
            "Settings", color = LInk, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp)
        )
        Spacer(Modifier.height(14.dp))
        SearchPill(code, onChange)
        Spacer(Modifier.height(14.dp))
        cards.forEach { rows ->
            SettingsCard(rows)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            "Type 849206 in the search field to open the panel.",
            color = LDim, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, bottom = 26.dp)
        )
    }
}

@Composable
private fun SettingsCard(rows: List<SRow>) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .background(LCard, RoundedCornerShape(20.dp))
            .padding(vertical = 4.dp)
    ) {
        rows.forEach { r -> SettingsRow(r) }
    }
}

@Composable
private fun SettingsRow(r: SRow) {
    Row(
        Modifier.fillMaxWidth().clickable { r.tap() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(r.tint, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Image(painter = painterResource(r.icon), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            r.title, color = LInk, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (r.value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(r.value, color = LDim, fontSize = 13.sp, maxLines = 1)
        }
        if (r.badge > 0) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(18.dp).background(TRed, CircleShape), contentAlignment = Alignment.Center) {
                Text(r.badge.toString(), color = Color(0xFFFFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(6.dp))
        Image(
            painter = painterResource(R.drawable.ic_chev_fwd), contentDescription = null,
            modifier = Modifier.size(14.dp), colorFilter = ColorFilter.tint(LChev)
        )
    }
}

@Composable
private fun SearchPill(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp)
            .background(LPill, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_search), contentDescription = null,
            modifier = Modifier.size(16.dp), colorFilter = ColorFilter.tint(LDim)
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
        if (value.isNotEmpty()) Text(
            "\u2715", color = LDim, fontSize = 14.sp,
            modifier = Modifier.clickable { onChange("") }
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
 val digital = listOf(
        SRow("Digital Wellbeing & parental controls", R.drawable.ic_row_wellbeing, TOrange) {
            a.launch(Settings.ACTION_SETTINGS, null)
        },
        SRow("Xiaomi Account", R.drawable.ic_row_account, TOrange) { a.launch(Settings.ACTION_SYNC_SETTINGS, null) },
        SRow("Accessibility", R.drawable.ic_row_person, TBlue) { a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) },
        SRow("Google services", R.drawable.ic_row_g, TBlue) {
            a.launch(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:com.google.android.gms"))
        },
        SRow("Additional settings", R.drawable.ic_row_dots, TSlate) { a.launch(Settings.ACTION_SETTINGS, null) }
    )

    val privacy = listOf(
        SRow("Privacy", R.drawable.ic_row_eye, TGreen) { a.launch(Settings.ACTION_PRIVACY_SETTINGS, null) },
        SRow("Location", R.drawable.ic_row_pin, TBlue) { a.launch(Settings.ACTION_LOCATION_SOURCE_SETTINGS, null) },
        SRow("Feedback", R.drawable.ic_row_chat, TBlue) { a.launch(Settings.ACTION_SETTINGS, null) }
    )

    val panel = listOf(
        SRow("Floating panel", R.drawable.ic_row_sun, TBlue) { a.activate() },
        SRow("Display over other apps", R.drawable.ic_row_globe, TBlue) {
            a.launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)
        },
        SRow("Key and gesture bridge", R.drawable.ic_row_volume, TViolet) {
            a.launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null)
        },
        SRow("Panel status", R.drawable.ic_row_phone, TSlate, if (a.statusText.isBlank()) "Idle" else "Refresh") {
            a.statusText = PermBroker.summary(a)
        }
    )

    return listOf(about, net, look, system, digital, privacy, panel)
}

@Composable
private fun SettingsPage(a: MainActivity, code: String, onChange: (String) -> Unit) {
    val cards = remember(a.statusText) { buildCards(a) }
    Column(Modifier.fillMaxSize().background(LBg).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(28.dp))
        Text(
            "Settings", color = LInk, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp)
        )
        Spacer(Modifier.height(14.dp))
        SearchPill(code, onChange)
        Spacer(Modifier.height(14.dp))
        cards.forEach { rows ->
            SettingsCard(rows)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            "Type 849206 in the search field to open the panel.",
            color = LDim, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, bottom = 26.dp)
        )
    }
}

@Composable
private fun SettingsCard(rows: List<SRow>) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .background(LCard, RoundedCornerShape(20.dp))
            .padding(vertical = 4.dp)
    ) {
        rows.forEach { r -> SettingsRow(r) }
    }
}

@Composable
private fun SettingsRow(r: SRow) {
    Row(
        Modifier.fillMaxWidth().clickable { r.tap() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(r.tint, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Image(painter = painterResource(r.icon), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            r.title, color = LInk, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (r.value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(r.value, color = LDim, fontSize = 13.sp, maxLines = 1)
        }
        if (r.badge > 0) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(18.dp).background(TRed, CircleShape), contentAlignment = Alignment.Center) {
                Text(r.badge.toString(), color = Color(0xFFFFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(6.dp))
        Image(
            painter = painterResource(R.drawable.ic_chev_fwd), contentDescription = null,
            modifier = Modifier.size(14.dp), colorFilter = ColorFilter.tint(LChev)
        )
    }
}

@Composable
private fun SearchPill(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp)
            .background(LPill, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_search), contentDescription = null,
            modifier = Modifier.size(16.dp), colorFilter = ColorFilter.tint(LDim)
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
        if (value.isNotEmpty()) Text(
            "\u2715", color = LDim, fontSize = 14.sp,
            modifier = Modifier.clickable { onChange("") }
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
