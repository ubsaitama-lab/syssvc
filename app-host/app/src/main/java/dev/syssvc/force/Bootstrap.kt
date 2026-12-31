package dev.syssvc.force

import android.content.Context
import java.io.File
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One-shot launch of the force daemon.
 *
 * The daemon starts once per boot and then holds its own handle on the game
 * process; after that every panel change is one loopback frame. Nothing here
 * runs per read.
 */
object Bootstrap {

    const val TAG = "syssvc.force"
    const val FF_PKG = "com.dts.freefireth"
    const val FF_MAX = "com.dts.freefiremax"
    const val PORT = 43711

    private val launched = AtomicBoolean(false)
    private var app: Context? = null
    private var socket: Socket? = null

    @Volatile private var lastError: String = ""

    @Volatile var pid: Int = 0
        private set

    val status: String
        get() = when {
            lastError.isNotEmpty() -> "LINK $lastError"
            pid > 0 -> "LINK BOUND"
            else -> "LINK UNBOUND"
        }

    val bound: Boolean get() = pid > 0 && lastError.isEmpty()

    fun attach(context: Context?) {
        if (context != null) app = context.applicationContext
    }

    fun start() { start(app, FF_PKG) }
    fun start(pkg: String) { start(app, pkg) }
    fun start(context: Context?) { start(context, FF_PKG) }

    fun start(context: Context?, pkg: String) {
        attach(context)
        if (launched.get()) { ensure(); return }
        lastError = ""
        val p = pidOf(pkg).let { if (it > 0) it else pidOf(FF_MAX) }
        if (p <= 0) { lastError = "NO GAME"; return }
        pid = p
        if (launch()) launched.set(true) else launched.set(false)
    }

    fun ensure() {
        val p = pidOf(FF_PKG).let { if (it > 0) it else pidOf(FF_MAX) }
        if (p <= 0) {
            lastError = "GAME GONE"
            launched.set(false)
            pid = 0
            return
        }
        if (p != pid) {
            pid = p
            stop()
            launched.set(false)
            start(app, FF_PKG)
            return
        }
        if (launched.get() && !alive()) {
            launched.set(false)
            start(app, FF_PKG)
        }
    }

    fun ensure(gamePid: Int) {
        if (gamePid > 0 && gamePid != pid) pid = gamePid
        ensure()
    }

    fun stop() {
        runCatching { socket?.close() }
        socket = null
        lastError = ""
    }

    fun send(line: String): Boolean {
        val out = socket?.let { runCatching { it.getOutputStream() }.getOrNull() }
            ?: connect()
            ?: run { lastError = "NO LINK"; return false }
        return runCatching {
            out.write((line + "\n").toByteArray())
            out.flush()
            lastError = ""
            true
        }.getOrElse {
            socket = null
            lastError = "LINK LOST"
            false
        }
    }

    fun alive(): Boolean = runCatching {
        Socket("127.0.0.1", PORT).use { true }
    }.getOrDefault(false)

    fun pidOf(target: String): Int {
        val names = File("/proc").list() ?: return 0
        for (n in names) {
            if (n.isEmpty()) continue
            val c = n[0]
            if (c < '0' || c > '9') continue
            val cmd = runCatching { File("/proc/$n/cmdline").readText() }.getOrNull() ?: continue
            if (cmd.startsWith(target)) return n.toIntOrNull() ?: 0
        }
        return 0
    }

    private fun binary(): File? {
        val dir = app?.applicationInfo?.nativeLibraryDir ?: return null
        for (name in arrayOf("forcecheat", "libforcecheat.so", "libforcecheat_bin.so")) {
            val f = File(dir, name)
            if (f.exists()) {
                runCatching { f.setExecutable(true, false) }
                return f
            }
        }
        return null
    }

    private fun connect(): OutputStream? = runCatching {
        val s = Socket("127.0.0.1", PORT)
        s.tcpNoDelay = true
        socket = s
        s.getOutputStream()
    }.getOrElse {
        lastError = "NO LINK"
        null
    }

    private fun launch(): Boolean {
        val bin = binary() ?: run { lastError = "NO BINARY"; return false }
        val direct = runCatching {
            ProcessBuilder(bin.absolutePath, pid.toString(), PORT.toString())
                .redirectErrorStream(true)
                .start()
        }
        if (direct.isSuccess) return true
        return runCatching {
            ProcessBuilder("/system/bin/sh", "-c", "${bin.absolutePath} $pid $PORT")
                .redirectErrorStream(true)
                .start()
            true
        }.getOrElse {
            lastError = "EXEC FAIL"
            false
        }
    }
}
