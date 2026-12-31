package dev.syssvc.force

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/**
 * The ESP layer. A full-screen non-touchable View that only draws: the daemon
 * does the projection in C and streams finished screen rectangles, so this class
 * never touches game memory and never allocates per frame.
 */
class EspOverlay(ctx: Context) : View(ctx) {

    data class Box(val x1: Int, val y1: Int, val x2: Int, val y2: Int, val hp: Int, val dist: Int)

    private var boxes: List<Box> = emptyList()
    private val frame = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#38F5A0"); isAntiAlias = true }
    private val fill = Paint().apply { style = Paint.Style.FILL; color = Color.parseColor("#38F5A0") }
    private val text = Paint().apply { color = Color.parseColor("#EAFFF6"); textSize = 26f; isAntiAlias = true }

    fun update(list: List<Box>) { boxes = list; invalidate() }
    fun clear() { if (boxes.isNotEmpty()) { boxes = emptyList(); invalidate() } }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val sx = width / 1080f
        val sy = height / 2400f
        for (b in boxes) {
            val l = b.x1 * sx; val r = b.x2 * sx
            val t = b.y1 * sy; val bt = b.y2 * sy
            c.drawRect(l, t, r, bt, frame)
            val h = (bt - t) * (b.hp.coerceIn(0, 100) / 100f)
            c.drawRect(l - 5f, bt, l - 1f, bt - h, fill)
            c.drawText("${b.dist}m", l, t - 6f, text)
        }
    }

    /** Parse one daemon line. 'E n' clears a frame batch, 'B ...' adds a box. */
    fun consume(line: String, buffer: MutableList<Box>, flushHz: Int) {
        when {
            line.startsWith("E ") -> { update(buffer.toList()); buffer.clear() }
            line.startsWith("B ") -> {
                val p = line.removePrefix("B ").trim().split(" ")
                if (p.size >= 6) {
                    val v = p.mapNotNull { it.toIntOrNull() }
                    if (v.size >= 6) buffer.add(Box(v[0], v[1], v[2], v[3], v[4], v[5]))
                }
            }
        }
        if (buffer.size > 80) buffer.clear()
        @Suppress("UNUSED") val keep = flushHz
    }
}
