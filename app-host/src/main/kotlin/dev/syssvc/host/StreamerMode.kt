// Kotlin | StreamerMode.kt | FLAG_SECURE auto-arm via API 35 screen-recording callback + manual bind
package dev.syssvc.host

import android.content.Context
import android.os.Build
import android.view.WindowManager
import java.util.concurrent.Executors

object StreamerMode {
    private var on = false

    fun init(ctx: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        try {
            val wm = ctx.getSystemService(WindowManager::class.java)
            wm.addScreenRecordingCallback(Executors.newSingleThreadExecutor(),
                                         { on = true }, { on = false })
        } catch (_: Exception) {
            // pre-35 fallback: MENU+VOL_DOWN blind toggle via evdev
        }
    }

    fun toggle() { on = !on }
    fun isOn() = on
}
