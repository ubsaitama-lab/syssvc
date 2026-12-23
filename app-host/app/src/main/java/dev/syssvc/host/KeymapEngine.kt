package dev.syssvc.host

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/**
 * Hardware keys. A tap fires the bind; holding keeps the volume rocker behaving
 * like a volume rocker (repeat only after [LONG_MS], so a tap is never swallowed
 * into a volume change and a hold is never a bind).
 */
object KeymapEngine {
    private const val LONG_MS = 420L
    private val handler = Handler(Looper.getMainLooper())
    private val held = HashSet<Int>()

    fun handle(e: KeyEvent): Boolean {
        val code = e.keyCode
        val bound = Prefs.bindGet("k:$code") != null
        if (!bound) return false

        when (e.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!held.add(code)) return true
                handler.postDelayed({ if (held.contains(code)) held.remove(code) }, LONG_MS)
                return true
            }
            KeyEvent.ACTION_UP -> {
                val stillDown = held.remove(code)
                if (stillDown) TapBus.post("k:$code")
                return true
            }
        }
        return false
    }
}
