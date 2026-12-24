package dev.syssvc

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * Full-screen transparent touch surface. Android hands touches to the topmost
 * touchable window, so single-finger taps are replayed via dispatchGesture and
 * only multi-finger taps are swallowed.
 */
class TapLayer(ctx: Context) : View(ctx) {

    var onTap: ((Int) -> Unit)? = null
    var replayTap: ((Float, Float) -> Unit)? = null
    var passThrough: () -> Boolean = { true }

    private val ids = HashSet<Int>()
    private var start = 0L
    private var peak = 0
    private var moved = false
    private var sx = 0f
    private var sy = 0f

    init { isClickable = true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                ids.clear(); ids.add(e.getPointerId(0))
                start = SystemClock.uptimeMillis(); peak = 1; moved = false
                sx = e.x; sy = e.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                ids.add(e.getPointerId(e.actionIndex))
                peak = maxOf(peak, ids.size)
            }
            MotionEvent.ACTION_MOVE -> if (!moved && hypot(e.x - sx, e.y - sy) > 40f) moved = true
            MotionEvent.ACTION_POINTER_UP -> ids.remove(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_UP -> {
                val dt = SystemClock.uptimeMillis() - start
                if (!moved && dt < 320 && peak >= 2) onTap?.invoke(peak)
                else if (!moved && dt < 320 && peak == 1 && passThrough()) replayTap?.invoke(e.rawX, e.rawY)
            }
        }
        return true
    }
}