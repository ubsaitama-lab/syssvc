package dev.syssvc.host.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Save current state under a name, or paste a profile block back in. */
@Composable
fun ProfileIoSheet(onSave: (String) -> Unit, onImport: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var pasted by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp)
    ) {
        Text("save as", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
        BasicTextField(name, { name = it }, textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true)
        Text("save", Modifier.clickable { if (name.isNotBlank()) { onSave(name); onDismiss() } },
            color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Text("paste to import", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
        BasicTextField(pasted, { pasted = it }, textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().height(70.dp))
        Text("import", Modifier.clickable { if (pasted.isNotBlank()) { onImport(pasted); onDismiss() } },
            color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
    }
}
