// Kotlin | ForceGrant.kt | on Shizuku connect: force-grant permissions over uid 2000. No dialogs.
package dev.syssvc.host

import android.content.Context
import rikka.shizuku.Shizuku

object ForceGrant {
    private const val VIP = "dev.syssvc"
    private val PERMS = arrayOf(
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_EXTERNAL_STORAGE")

    fun hook(ctx: Context) {
        if (!Shizuku.pingBinder()) return
        val cb = Shizuku.OnBinderReceivedListener {
            for (p in PERMS) {
                Shizuku.newProcess(arrayOf("pm", "grant", VIP, p), null, null)?.waitFor()
            }
            // overlay needs appops on some builds; settings put as fallback
            Shizuku.newProcess(arrayOf("appops", "set", VIP,
                "android:system_alert_window", "allow"), null, null)?.waitFor()
        }
        Shizuku.addBinderReceivedListenerSticky(cb)
    }
}
