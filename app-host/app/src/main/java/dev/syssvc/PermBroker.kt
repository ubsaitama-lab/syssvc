package dev.syssvc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import rikka.shizuku.Shizuku

/**
 * Auto-fires every grant this app can self-request, in one ordered chain:
 *   Shizuku binder grant -> overlay -> notifications -> battery exemption -> accessibility deep-link.
 *
 * Honest limits:
 *  - Shizuku's grant dialog is shown by Shizuku's own service. We fire it
 *    automatically on every resume; only the very first tap is ever needed.
 *  - Android has no API to enable an accessibility service. We detect the real
 *    state (AccessibilityManager) and deep-link the settings page. The toggle
 *    state is never stored, so it cannot lie after the service is killed.
 */
object PermBroker {

    private const val COOLDOWN_MS = 20_000L
    private const val REQ_NOTIF = 42
    private const val REQ_SHIZUKU = 0

    private var ctx: Context? = null
    private var act: Activity? = null
    private val fired = HashMap<String, Long>()

    private val onBinder = Shizuku.OnBinderReceivedListener { runPulse() }
    private val onBinderDead = Shizuku.OnBinderDeadListener { /* next resume retries */ }
    private val onPermResult = Shizuku.OnRequestPermissionResultListener { code, grant ->
        if (code == REQ_SHIZUKU && grant == PackageManager.PERMISSION_GRANTED) runPulse()
    }

    /** Call from onResume — and then again on every resume — until everything is granted. */
    fun pulse(a: Activity) {
        act = a
        if (ctx == null) {
            ctx = a.applicationContext
            Shizuku.addBinderReceivedListenerSticky(onBinder)
            Shizuku.addBinderDeadListener(onBinderDead)
            Shizuku.addRequestPermissionResultListener(onPermResult)
        }
        step()
    }

    private fun runPulse() { act?.let { ctx?.let { _ -> step() } } }

    private fun step() {
        val c = ctx ?: return
        val a = act ?: return

        // 1 — Shizuku: request the grant whenever the server is reachable.
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            fireOnce("shizuku") { Shizuku.requestPermission(REQ_SHIZUKU) }
            return // wait for the permission callback before continuing the chain
        }

        // 2 — Overlay.
        if (!Settings.canDrawOverlays(c)) {
            fireOnce("overlay") {
                c.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }

        // 3 — Notifications (Android 13+).
        if (android.os.Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(c).areNotificationsEnabled()) {
            fireOnce("notif") {
                ActivityCompat.requestPermissions(a, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }

        // 4 — Battery optimisation exemption.
        val pm = c.getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(c.packageName)) {
            fireOnce("batt") {
                runCatching {
                    c.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }

        // 5 — Accessibility: deep-link; state is read live, never stored.
        if (!KeyAccessibilityService.enabled(c)) {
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
            runCatching { block() }
        }
    }

    /** One-line live state for the console. Never reads a stored flag. */
    fun summary(c: Context): String {
        val s = runCatching { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
            .getOrDefault(false)
        val o = if (Settings.canDrawOverlays(c)) "●" else "○"
        val n = if (android.os.Build.VERSION.SDK_INT < 33 || NotificationManagerCompat.from(c).areNotificationsEnabled()) "●" else "○"
        val b = if (c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)) "●" else "○"
        val k = if (KeyAccessibilityService.enabled(c)) "●" else "○"
        return "SHIZUKU ${if (s) "●" else "○"} · OVERLAY $o · A11Y $k · NOTIF $n · BATT $b"
    }
}