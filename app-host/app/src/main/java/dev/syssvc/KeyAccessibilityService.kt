package dev.syssvc

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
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

    /** Set while the keymap screen waits for the next key press; cleared on first hit. */
    var captureSink: ((Trigger) -> Unit)? = null

    private var lastCode = -1
    private var lastAt = 0L
    private var streak = 1
    private var lastPwr = 0L
    private var lastVolDn = 0L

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
        /* Android 14 added mouse motion events for accessibility services (API 34, so reflection). */
        runCatching {
            val m = i.javaClass.getMethod("setMotionEventSources", java.lang.Integer.TYPE)
            m.invoke(i, InputDevice.SOURCE_MOUSE)
            serviceInfo = i
        }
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

    /**
     * Every hardware key comes through here: volume, power, keyboard, gamepad.
     * Returning false keeps the event for the system, so one tap on a bound
     * volume key still changes the volume; a hold (repeatCount > 0) is not a tap.
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        try {
            beat()
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val now = SystemClock.uptimeMillis()
                val code = event.keyCode

                if (code == lastCode && now - lastAt < 800L) streak++ else streak = 1
                lastCode = code
                lastAt = now

                /* screenshot combo (power + vol-down): blank the overlay for a beat */
                if (code == KeyEvent.KEYCODE_POWER) {
                    lastPwr = now
                    if (now - lastVolDn < 650L) OverlayService.instance?.hideForShot()
                }
                if (code == KeyEvent.KEYCODE_VOLUME_DOWN) {
                    lastVolDn = now
                    if (now - lastPwr < 650L) OverlayService.instance?.hideForShot()
                }

                val name = KeyCodes.name(code)
                val sink = captureSink
                if (sink != null) {
                    captureSink = null
                    runCatching { sink(Trigger(Trigger.Kind.HW, name, streak)) }
                    return true
                }
                OverlayService.instance?.engine?.dispatch(Trigger.Kind.HW, name, streak)
            }
            return !Prefs.volumePassthrough
        } catch (t: Throwable) {
            Log.e(TAG, "key event failed", t)
            return false
        }
    }

    /** Mouse buttons (API 34+, only because applyFlags() asked for mouse events). */
    override fun onMotionEvent(event: MotionEvent) {
        try {
            beat()
            if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS) {
                val st = event.buttonState
                val name = when {
                    st and MotionEvent.BUTTON_PRIMARY != 0 -> "M1"
                    st and MotionEvent.BUTTON_SECONDARY != 0 -> "M2"
                    st and MotionEvent.BUTTON_TERTIARY != 0 -> "M3"
                    st and MotionEvent.BUTTON_BACK != 0 -> "M4"
                    st and MotionEvent.BUTTON_FORWARD != 0 -> "M5"
                    else -> null
                } ?: return
                val sink = captureSink
                if (sink != null) {
                    captureSink = null
                    runCatching { sink(Trigger(Trigger.Kind.HW, name, 1)) }
                    return
                }
                OverlayService.instance?.engine?.dispatch(Trigger.Kind.HW, name, 1)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "motion event failed", t)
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
