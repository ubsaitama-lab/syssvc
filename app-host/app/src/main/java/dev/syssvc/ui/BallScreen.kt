package dev.syssvc.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.syssvc.ui.theme.Accent
import dev.syssvc.ui.theme.Ok

/** Minimized state: pulsing orb, not a rectangle. */
@Composable
fun BallScreen(alpha: Float = 1f) {
    val t = rememberInfiniteTransition(label = "pulse")
    val pulse by t.animateFloat(1f, 1.18f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "p")

    Canvas(Modifier.fillMaxSize().padding(4.dp)) {
        val r = size.minDimension / 2f
        drawCircle(Color(0xFF0B1420).copy(alpha = alpha), r, center)
        drawCircle(Accent.copy(alpha = .9f * alpha), r, center, style = Stroke(2f))
        drawCircle(Accent.copy(alpha = .45f * alpha), r * pulse, center, style = Stroke(1.2f))
        drawCircle(Ok.copy(alpha = .7f * alpha), r * .22f, center)
    }
}