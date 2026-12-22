// Kotlin | StreamerMode.kt | FLAG_SECURE auto-arm via API 35 screen-recording callback (reflected)
package dev.syssvc.host

import android.content.Context
import android.os.Build
import java.util.concurrent.Executors

object StreamerMode {
    @Volatile private var on = false
    private var hooked = false

    fun init(ctx: Context) {
        if (hooked) return
        hooked = true
        if (Build.VERSION.SDK_INT < 35) return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE)
            val ex = Executors.newSingleThreadExecutor()
            val sink = java.util.function.Consumer<Int> { state -> on = state != 0 }
            val m = wm.javaClass.methods.firstOrNull {
                it.name == "addScreenRecordingCallback" && it.parameterTypes.size == 2
            } ?: return
            m.invoke(wm, ex, sink)
        } catch (_: Throwable) {
            // pre-35: blind toggle via the evdev bind
        }
    }

    fun toggle() { on = !on }
    fun isOn() = on
}
