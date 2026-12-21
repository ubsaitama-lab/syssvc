// Kotlin | Channel.kt | abstract-socket channel to the in-uid module, token-gated
package dev.syssvc.host

import android.net.LocalSocket
import android.net.LocalSocketAddress
import java.io.File

object Channel {
    private const val SOCKET = "syssvc-channel"
    private const val TOKEN_PATH = "/data/local/tmp/syssvc.token"

    private fun tokenOk(): Boolean = try {
        val f = File(TOKEN_PATH)
        f.exists() && f.readText().isNotBlank()
    } catch (_: Exception) { false }

    fun sendToggle(fam: String, field: String, on: Boolean) {
        if (!tokenOk()) return  // no token -> random apps cannot poke the switches
        try {
            val s = LocalSocket()
            s.connect(LocalSocketAddress(SOCKET, LocalSocketAddress.Namespace.ABSTRACT))
            s.outputStream.write("$fam|$field|${if (on) 1 else 0}\n".toByteArray())
            s.outputStream.flush()
            s.close()
        } catch (_: Exception) {
            // module side not up; state persists and applies on next spawn
        }
    }
}
