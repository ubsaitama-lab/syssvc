package dev.syssvc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

/** Digital-rain ground. Translucent wipe + fixed glyph runs. */
class MatrixRainView(ctx: Context) : View(ctx) {

    private val glyphs = "アイウエオカキクケコサシスセソタチツテト0123456789ABCDEF<>[]{}/\\|*#$%&@".toCharArray()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 26f }
    private val fade = Paint().apply { color = Color.argb(22, 4, 6, 10) }
    private var head = FloatArray(0)
    private var speed = FloatArray(0)

    private fun seed(w: Int) {
        val cols = (w / paint.textSize).toInt().coerceAtLeast(1)
        head = FloatArray(cols) { -Random.nextFloat() * 900f }
        speed = FloatArray(cols) { 8f + Random.nextFloat() * 18f }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = seed(w)

    override fun onDraw(canvas: Canvas) {
        if (head.isEmpty()) seed(width)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fade)
        for (i in head.indices) {
            val x = i * paint.textSize
            paint.color = Color.argb(255, 200, 248, 255)
            canvas.drawText(glyphs.random().toString(), x, head[i], paint)
            for (k in 1..6) {
                paint.color = Color.argb((190 - k * 26).coerceAtLeast(20), 79, 210, 255)
                canvas.drawText(glyphs.random().toString(), x, head[i] - k * paint.textSize, paint)
            }
            head[i] += speed[i]
            if (head[i] > height + 200) head[i] = -Random.nextFloat() * 400f
        }
        postInvalidateOnAnimation()
    }
}