package dev.syssvc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * One on-screen hotspot. It lives in its own small overlay window, so it only
 * gets the touches that land inside it: four-finger play anywhere else on the
 * screen still reaches Free Fire untouched. N fingers landing together M times
 * fires the bound action; one-finger drag moves the hotspot.
 */
class TouchZoneView(ctx: Context) : View(ctx) {

    var fingers = 2
    var taps = 2
    var caption = ""
    var onFire: (() -> Unit)? = null
    var onDrag: ((Float, Float) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 59, 255, 139) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
        color = Color.argb(150, 59, 255, 139)
    }
    private val main = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 59, 255, 139)
        textSize = 12f * d
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 59, 255, 139)
        textSize = 8f * d
        textAlign = Paint.Align.CENTER
    }

    private var peak = 0
    private var streak = 0
    private var lastUp = 0L
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragging = false

    init { isClickable = true }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = minOf(w, h) / 2f - 2f * d
        c.drawCircle(w / 2f, h / 2f, r, fill)
        c.drawCircle(w / 2f, h / 2f, r, ring)
        c.drawText("${fingers}F ×${taps}", w / 2f, h / 2f + 4f * d, main)
        if (caption.isNotEmpty()) c.drawText(caption.take(14), w / 2f, h / 2f + 16f * d, small)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val now = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                peak = 1
                dragging = false
                downRawX = e.rawX; downRawY = e.rawY
                lastRawX = e.rawX; lastRawY = e.rawY
                if (now - lastUp > 900L) streak = 0
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                peak = maxOf(peak, e.pointerCount)
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount == 1) {
                    val dx = (e.rawX - downRawX).toDouble()
                    val dy = (e.rawY - downRawY).toDouble()
                    if (!dragging && hypot(dx, dy) > 14.0 * d) dragging = true
                    if (dragging) {
                        onDrag?.invoke(e.rawX - lastRawX, e.rawY - lastRawY)
                        lastRawX = e.rawX; lastRawY = e.rawY
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    dragging = false
                    onDragEnd?.invoke()
                } else if (peak == fingers) {
                    streak++
                    if (streak >= taps) { streak = 0; onFire?.invoke() }
                } else {
                    streak = 0
                }
                lastUp = now
            }
            MotionEvent.ACTION_CANCEL -> { peak = 0; dragging = false }
        }
        invalidate()
        return true
    }
}
