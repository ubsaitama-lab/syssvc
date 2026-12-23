package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** What floats over the game: a quiet puck. No menu opens from it — binds do. */
@Composable
fun BallScreen(attached: Boolean) {
    val c = if (attached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
            .border(2.dp, c, CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(if (attached) "◈" else "◇", color = c) }
}
