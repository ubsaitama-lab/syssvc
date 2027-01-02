package dev.syssvc.force

import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

/**
 * Link to the forcecheat daemon.
 *
 * The daemon's abstract socket @syssvc.force is shell-owned (u:r:shell:s0) and
 * stock SELinux gives untrusted_app no connectto on it, so the app got EACCES
 * and never saw a tier. Loopback TCP 127.0.0.1:43711 is the channel stock
 * policy does allow an app; the daemon bridges each TCP client straight into
 * its abstract listener.
 */
class ForceLink {

    private var sock: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: OutputStreamWriter? = null

    @Volatile
    var connected = false
        private set

    fun connect(): Boolean {
        if (connected) return true
        return runCatching {
            val s = Socket()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(HOST, PORT), 1500)
            sock = s
            reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
            writer = OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8)
            // swallow the daemon's greeting if it sends one; never hang on it
            runCatching {
                s.soTimeout = 400
                reader?.readLine()
            }
            s.soTimeout = 0
            connected = true
            Log.i(TAG, "link up $HOST:$PORT")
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
        sock = null
        reader = null
        writer = null
    }

    /** Send one line, read the first reply line. "" when the link is down. */
    fun request(line: String?): String {
        val w = writer ?: return ""
        val r = reader ?: return ""
        return runCatching {
            w.write(line ?: "")
            w.write("\n")
            w.flush()
            r.readLine() ?: ""
        }.getOrElse {
            drop()
            ""
        }
    }

    fun send(line: String?) {
        request(line)
    }

    /** Blocking read of one line - the ESP reader thread sits on this. */
    fun readLine(): String? = runCatching { reader?.readLine() }.getOrNull()

    companion object {
        /** The live link, so a router can emit without being handed one. */
        @Volatile
        var held: ForceLink? = null

        const val TAG = "syssvc-link"
        const val SOCK = "syssvc.force"
        const val HOST = "127.0.0.1"
        const val PORT = 43711
    }
}
