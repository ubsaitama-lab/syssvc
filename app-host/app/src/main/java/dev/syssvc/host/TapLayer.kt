package dev.syssvc.host

import android.content.Context
import android.view.MotionEvent
import android.view.View

/**
 * Invisible pass-through sheet over the game. Counts how many distinct contacts
 * touched inside [windowMs] and how many times the same count repeated, posts it,
 * and never touches density or sensitivity — it is a plain view, not an input filter.
 */
class TapLayer(ctx: Context) : View(ctx) {

    private val count = HashSet<Int>()
    private var taps = 0
    private var last = 0L
    private val windowMs = 900L

    init {
        isClickable = false
        isFocusable = false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val now = SystemClock()
        if (now - last > windowMs) { taps = 0; count.clear() }
        last = now
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> count.add(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_UP -> {
                if (count.size >= 3) {
                    taps++
                    TapBus.post("${count.size}-$taps")
                    TapBus.post("${count.size}-*")
                }
                count.clear()
            }
        }
        return true
    }

    private fun SystemClock() = android.os.SystemClock.uptimeMillis()
}
