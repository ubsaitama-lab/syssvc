package dev.syssvc.host

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

/** Background rain. Nothing functional — it is the panel's backdrop. */
class MatrixRainView(ctx: Context) : View(ctx) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#409B6BFF")
        textSize = 26f
        typeface = android.graphics.Typeface.MONOSPACE
    }
    private val glyphs = "01ｱｲｳｴｵｶｷｸ<>{}[]#$%".toCharArray()
    private var drops = FloatArray(0)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        drops = FloatArray(w / 34) { Random.nextInt(0, h).toFloat() }
    }

    override fun onDraw(canvas: Canvas) {
        if (drops.isEmpty()) return
        var x = 0f
        for (i in drops.indices) {
            val y = drops[i]
            canvas.drawText(glyphs.random().toString(), x, y, paint)
            drops[i] = if (y > height) 0f else y + 22f
            x += 34f
        }
        postInvalidateOnAnimation()
    }
}
