package dev.syssvc

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

class KeyAccessibilityService : AccessibilityService() {

    companion object {
        var instance: KeyAccessibilityService? = null
            private set

        var lastBeat: Long = 0L
            private set

        private fun beat() { lastBeat = SystemClock.elapsedRealtime() }

        /** Live check: is our service in Android's enabled-accessibility list? */
        fun enabled(ctx: Context): Boolean = runCatching {
            val am = ctx.getSystemService(AccessibilityManager::class.java)
            val list = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK) ?: emptyList()
            list.any { info ->
                val svc = info.resolveInfo?.serviceInfo ?: return@any false
                svc.packageName == ctx.packageName && svc.name == KeyAccessibilityService::class.java.name
            }
        }.getOrDefault(false)

        /** Fresh heartbeat = the system has this service bound right now. */
        fun beating(withinMs: Long = 15_000L): Boolean {
            val i = instance
            return i != null && SystemClock.elapsedRealtime() - lastBeat <= withinMs
        }
    }

    override fun onServiceConnected() { instance = this; beat() }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) { beat() }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    /** Returning false = observe only, so the system still handles the volume step. */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        beat()
        val svc = OverlayService.instance ?: return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> svc.engine?.dispatch(Trigger.Kind.HW, "VOL+")
                KeyEvent.KEYCODE_VOLUME_DOWN -> svc.engine?.dispatch(Trigger.Kind.HW, "VOL-")
                KeyEvent.KEYCODE_POWER -> svc.engine?.dispatch(Trigger.Kind.HW, "PWR")
            }
        }
        return !Prefs.volumePassthrough
    }

    /** Hand a single tap back to the game. */
    fun tap(x: Float, y: Float) {
        val p = Path().apply { moveTo(x, y) }
        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, 40)).build(), null, null
        )
    }

    /** Replay a recorded multi-stroke gesture. */
    fun play(g: dev.syssvc.gesture.Gesture): Boolean {
        if (g.strokes.isEmpty()) return false
        val b = GestureDescription.Builder()
        g.strokes.forEach { s ->
            if (s.points.size < 2) return@forEach
            val path = Path().apply {
                moveTo(s.points[0].x, s.points[0].y)
                s.points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            b.addStroke(GestureDescription.StrokeDescription(path, s.delayMs, s.durationMs.coerceAtLeast(20)))
        }
        return dispatchGesture(b.build(), null, null)
    }
}