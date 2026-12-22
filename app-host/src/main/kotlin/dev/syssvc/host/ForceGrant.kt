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
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.READ_LOGS")

    fun hook(ctx: Context) {
        if (!Shizuku.pingBinder()) return
        Shizuku.addBinderReceivedListenerSticky { grant() }
        if (Shizuku.pingBinder()) grant()
    }

    /** every permission, no dialogs */
    private fun grant() {
        for (p in PERMS) sh("pm grant $VIP $p")
        sh("appops set $VIP android:system_alert_window allow")
        sh("appops set $VIP android:project_media allow")
    }

    /**
     * Shizuku.newProcess is private in 13.1.5 — reflect it.
     * Silent no-op on any failure, never a crash.
     */
    private fun sh(cmd: String) {
        try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
            p?.waitFor()
        } catch (_: Throwable) {
        }
    }
}
