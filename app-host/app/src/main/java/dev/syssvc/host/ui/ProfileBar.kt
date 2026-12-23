package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.host.profile.Profile

@Composable
fun ProfileBar(profiles: List<Profile>, onLoad: (Profile) -> Unit, onManage: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        profiles.forEach { p ->
            Text(p.name, Modifier.padding(6.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).clickable { onLoad(p) }.padding(8.dp),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        Text("+", Modifier.padding(6.dp).clickable { onManage() }.padding(8.dp),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
    }
}
