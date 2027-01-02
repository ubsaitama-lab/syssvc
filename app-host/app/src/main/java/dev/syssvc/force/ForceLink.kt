package dev.syssvc.force

import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/**
 * One abstract UNIX socket to the forcecheat daemon.
 *
 * The socket is the whole point of the design: after this connects, nothing
 * else touches Shizuku, ADB or a permission check — reads and writes are
 * frames on a loopback fd the daemon owns.
 *
 * Android's LocalSocket is used because a plain SocketChannel can only open
 * pathname sockets; the daemon binds the abstract namespace (
 * "syssvc.force"), which needs no writable directory and leaves no socket
 * file behind.
 */
class ForceLink {

    private var sock: LocalSocket? = null
    private var reader: BufferedReader? = null
    private var writer: OutputStreamWriter? = null

    @Volatile
    var connected = false
        private set

    fun connect(): Boolean {
        if (connected) return true
        return runCatching {
            val s = LocalSocket()
            s.connect(LocalSocketAddress(SOCK, LocalSocketAddress.Namespace.ABSTRACT))
            sock = s
            reader = BufferedReader(InputStreamReader(s.inputStream, StandardCharsets.UTF_8))
            writer = OutputStreamWriter(s.outputStream, StandardCharsets.UTF_8)
            reader?.readLine()
            connected = true
            Log.i(TAG, "link up")
            true
        }.getOrElse { e ->
            Log.w(TAG, "link failed: ${e.message}")
            drop()
            false
        }
    }

    fun drop() {
        connected = false
        runCatching { sock?.close() }
        sock = null; reader = null; writer = null
    }

    /** Send one line, read the first reply line. Null when the link is down. */
        fun request(line: String?): String = request(line ?: "")
    fun request(line: String): String? {
        val w = writer ?: return null
        val r = reader ?: return null
        return runCatching {
            w.write(line); w.write("\n"); w.flush()
            r.readLine()
        }.getOrElse { drop(); null }
    }

    /** Blocking read of one line — the ESP reader thread sits on this. */
    fun readLine(): String? = runCatching { reader?.readLine() }.getOrNull()

    fun send(line: String) { request(line ?: "") }

    companion object {
        /** The live link, so a router can emit without being handed one. */
        @Volatile var held: ForceLink? = null

        const val TAG = "syssvc-link"
        const val SOCK = "syssvc.force"
    }
}
