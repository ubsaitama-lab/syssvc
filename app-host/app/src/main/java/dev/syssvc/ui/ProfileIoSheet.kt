package dev.syssvc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.syssvc.profile.ProfileStore
import dev.syssvc.ui.theme.*

@Composable
fun ProfileIoSheet(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var buffer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Export the current set, or paste JSON and import.") }

    Column(
        Modifier.fillMaxSize().padding(16.dp)
            .background(Bg, RoundedCornerShape(14.dp))
            .border(1.dp, Accent.copy(alpha = .4f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("PROFILES · IMPORT / EXPORT", color = Ink, fontSize = 12.sp,
                fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            Text("✕", color = Accent, fontSize = 14.sp,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { onClose() } })
        }
        Text(status, color = Dim, fontSize = 9.sp, modifier = Modifier.padding(vertical = 8.dp))

        Row {
            Btn("EXPORT ALL") {
                buffer = ProfileStore.exportAll()
                status = "Exported ${ProfileStore.KNOWN.size + 1} profiles to the box below."
            }
            Spacer(Modifier.width(6.dp))
            Btn("COPY") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("syssvc profiles", buffer.ifEmpty { ProfileStore.exportAll() }))
                status = "Copied to clipboard."
            }
            Spacer(Modifier.width(6.dp))
            Btn("SHARE") {
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, buffer.ifEmpty { ProfileStore.exportAll() })
                }
                ctx.startActivity(Intent.createChooser(i, "Share profiles").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }

        BasicTextField(
            value = buffer, onValueChange = { buffer = it },
            textStyle = TextStyle(color = Ink, fontSize = 9.sp, fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp)
                .border(1.dp, Accent.copy(alpha = .25f), RoundedCornerShape(8.dp)).padding(8.dp)
                .verticalScroll(rememberScrollState()),
            decorationBox = { inner ->
                if (buffer.isEmpty()) Text("paste profile JSON here…", color = Color(0xFF54718C), fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace)
                inner()
            }
        )

        Row(Modifier.padding(top = 10.dp)) {
            Btn("PASTE") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                buffer = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                status = "Pasted from clipboard."
            }
            Spacer(Modifier.width(6.dp))
            Btn("IMPORT ALL", primary = true) {
                status = if (ProfileStore.importAll(buffer)) "Imported. Reopen the panel to see changes."
                else "Import failed — check the JSON."
            }
            Spacer(Modifier.width(6.dp))
            Btn("RESET ALL") { ProfileStore.reset(ProfileStore.DEFAULT); status = "Default profile reset." }
        }
    }
}

@Composable
private fun Btn(t: String, primary: Boolean = false, tap: () -> Unit) {
    Text(t, color = if (primary) Color.White else Accent, fontSize = 9.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .background(if (primary) Accent.copy(alpha = .35f) else Color.Transparent, RoundedCornerShape(6.dp))
            .border(1.dp, Accent.copy(alpha = .4f), RoundedCornerShape(6.dp))
            .padding(9.dp, 6.dp)
            .pointerInput(t) { detectTapGestures { tap() } })
}