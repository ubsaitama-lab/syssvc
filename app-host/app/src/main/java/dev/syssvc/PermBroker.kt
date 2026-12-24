package dev.syssvc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import rikka.shizuku.Shizuku

/**
 * Auto-fires every grant this app can self-request, in one ordered chain:
 *   Shizuku binder grant -> overlay -> notifications -> battery exemption -> accessibility deep-link.
 *
 * Nothing in here is allowed to throw: a dead binder, a missing intent target or
 * a service that dies mid-connect degrades to a log line under tag "syssvc".
 *
 * The accessibility page is pushed at most once every 15 s AND only while the
 * live service list says the service is neither enabled nor beating, so a
 * successful grant ends the nagging instead of restarting it on every resume.
 */
object PermBroker {

    private const val COOLDOWN_MS = 15_000L
    private const val REQ_NOTIF = 42
    private const val REQ_SHIZUKU = 0

    private var ctx: Context? = null
    private var act: Activity? = null
    private val fired = HashMap<String, Long>()

    @Volatile private var hooked = false

    private val onBinder = Runnable { runCatching { runPulse() }.onFailure { Log.e("syssvc", "binder up", it) } }
    private val onBinderDead = Runnable { /* next resume retries */ }
    private val onPermResult = Shizuku.OnRequestPermissionResultListener { code, grant ->
        if (code == REQ_SHIZUKU && grant == PackageManager.PERMISSION_GRANTED) runCatching { runPulse() }
    }

    /** Call from onResume. Safe to call forever, from any state, never throws. */
    fun pulse(a: Activity) {
        try {
            act = a
            if (!hooked) {
                ctx = a.applicationContext
                Shizuku.addBinderReceivedListenerSticky(onBinder)
                Shizuku.addBinderDeadListener(onBinderDead)
                Shizuku.addRequestPermissionResultListener(onPermResult)
                hooked = true
            }
            step()
        } catch (t: Throwable) {
            Log.e("syssvc", "perm pulse failed", t)
        }
    }

    private fun runPulse() {
        runCatching { step() }.onFailure { Log.e("syssvc", "perm step failed", it) }
    }

    private fun step() {
        val c = ctx ?: return
        val a = act ?: return

        val ping = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = ping && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        // 1 — Shizuku: request the grant whenever the server is reachable.
        if (ping && !granted) {
            fireOnce("shizuku") { Shizuku.requestPermission(REQ_SHIZUKU) }
            return // wait for the permission callback before continuing the chain
        }

        // 2 — Overlay.
        if (!runCatching { Settings.canDrawOverlays(c) }.getOrDefault(false)) {
            fireOnce("overlay") {
                c.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }

        // 3 — Notifications (Android 13+).
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            !runCatching { NotificationManagerCompat.from(c).areNotificationsEnabled() }.getOrDefault(true)
        ) {
            fireOnce("notif") {
                ActivityCompat.requestPermissions(a, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }

        // 4 — Battery optimisation exemption.
        val pm = runCatching { c.getSystemService(PowerManager::class.java) }.getOrNull()
        if (pm != null && !runCatching { pm.isIgnoringBatteryOptimizations(c.packageName) }.getOrDefault(true)) {
            fireOnce("batt") {
                c.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }

        // 5 — Accessibility: only while the system says it is genuinely off.
        val a11yUp = runCatching { KeyAccessibilityService.enabled(c) }.getOrDefault(false) ||
            KeyAccessibilityService.beating()
        if (!a11yUp) {
            fireOnce("a11y") {
                c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun fireOnce(key: String, block: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        val last = fired[key] ?: 0L
        if (now - last > COOLDOWN_MS) {
            fired[key] = now
            runCatching { block() }.onFailure { Log.e("syssvc", "fire $key failed", it) }
        }
    }

    /** One-line live state for the console. Never reads a stored flag, never throws. */
    fun summary(c: Context): String = runCatching {
        val s = Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        val o = if (Settings.canDrawOverlays(c)) "●" else "○"
        val n = if (android.os.Build.VERSION.SDK_INT < 33 || NotificationManagerCompat.from(c).areNotificationsEnabled()) "●" else "○"
        val b = if (c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)) "●" else "○"
        val k = if (KeyAccessibilityService.enabled(c)) "●" else "○"
        "SHIZUKU ${if (s) "●" else "○"} · OVERLAY $o · KEYS $k · NOTIF $n · BATT $b"
    }.getOrDefault("state unavailable")
}
