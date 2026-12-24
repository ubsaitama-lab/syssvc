package dev.syssvc

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

class KeyAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "syssvc"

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

    override fun onCreate() {
        super.onCreate()
        try {
            Prefs.ensure(this)
        } catch (t: Throwable) {
            Log.e(TAG, "a11y prefs", t)
        }
    }

    override fun onServiceConnected() {
        try {
            super.onServiceConnected()
            Prefs.ensure(this)
            instance = this
            beat()
            applyFlags()
            Log.i(TAG, "key service connected")
        } catch (t: Throwable) {
            Log.e(TAG, "key service connect failed", t)
        }
    }

    /** Force the flags at runtime: an OEM can drop them from the XML. */
    private fun applyFlags() {
        val i = serviceInfo ?: AccessibilityServiceInfo()
        i.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        i.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        i.flags = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
            AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        i.notificationTimeout = 100
        runCatching { serviceInfo = i }.onFailure { Log.e(TAG, "serviceInfo set", it) }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        try { beat() } catch (t: Throwable) { Log.e(TAG, "a11y event", t) }
    }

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
        try {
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
        } catch (t: Throwable) {
            Log.e(TAG, "key event failed", t)
            return false
        }
    }

    /** Hand a single tap back to the game. */
    fun tap(x: Float, y: Float) {
        runCatching {
            val p = Path().apply { moveTo(x, y) }
            dispatchGesture(
                GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(p, 0, 40)).build(), null, null
            )
        }.onFailure { Log.e(TAG, "tap failed", it) }
    }

    /** Replay a recorded multi-stroke gesture. */
    fun play(g: dev.syssvc.gesture.Gesture): Boolean = runCatching {
        if (g.strokes.isEmpty()) return@runCatching false
        val b = GestureDescription.Builder()
        g.strokes.forEach { s ->
            if (s.points.size < 2) return@forEach
            val path = Path().apply {
                moveTo(s.points[0].x, s.points[0].y)
                s.points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            b.addStroke(GestureDescription.StrokeDescription(path, s.delayMs, s.durationMs.coerceAtLeast(20)))
        }
        dispatchGesture(b.build(), null, null)
    }.getOrDefault(false)
}
