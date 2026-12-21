// Kotlin | TapCounterOverlay.kt | FLAG_SECURE stick overlay, never steals touches, counts 3+ finger sequences
package dev.syssvc.host

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class TapCounterOverlay(ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var added = false
    private val text = TextView(ctx).apply {
        setTextColor(Color.parseColor("#7C4DFF"))
        textSize = 11f
        text = "3F x0"
    }

    @SuppressLint("RtlHardcoded")
    fun show() {
        if (added) return
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        wm.addView(text, lp)
        added = true
    }

    fun onSequence(fingers: Int, taps: Int) {
        text.text = "•".repeat(fingers.coerceIn(3, 5)) + " " + fingers + "F x" + taps
    }

    fun hide() {
        if (!added) return
        wm.removeView(text)
        added = false
    }
}
