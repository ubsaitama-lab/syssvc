package dev.syssvc.force

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Transport to the force daemon.
 *
 * The daemon is started once per boot and holds its own handle on the game
 * process; after that every panel edit is one short loopback frame, so no
 * shell channel is touched per read.
 */
object ForceLink {

    const val TAG = "syssvc.force"
    const val FF_PKG = "com.dts.freefireth"
    const val FF_MAX = "com.dts.freefiremax"
    const val PORT = 43711

    private val launched = AtomicBoolean(false)
    private var app: Context? = null
    private var sock: Socket? = null
    private var src: BufferedReader? = null
    private var watcher: Thread? = null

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
    val isBound: Boolean get() = bound

    fun attach(context: Context?) {
        if (context != null) app = context.applicationContext
    }

    fun start(context: Context?) = start(context, true)
    fun start(pkg: String) = start(app, true)
    fun start() = start(app, true)

    fun start(context: Context?, replay: Boolean) {
        attach(context)
        if (launched.get() && alive()) { if (replay) replay(); return }
        lastError = ""
        val p = resolvePid()
        if (p <= 0) { lastError = "NO GAME"; return }
        pid = p
        if (!open()) launched.set(false) else launched.set(true)
        if (replay) replay()
    }

    fun ensure() = ensure(resolvePid(), false)
    fun ensure(gamePid: Int) = ensure(gamePid, false)

    fun ensure(gamePid: Int, replay: Boolean) {
        if (gamePid <= 0) {
            lastError = "GAME GONE"
            launched.set(false)
            pid = 0
            return
        }
        if (gamePid != pid || !alive()) {
            hardStop()
            pid = gamePid
            start(app, replay)
            return
        }
        if (replay) replay()
    }

    fun watch() = watch(true)

    fun watch(on: Boolean) {
        if (!on) { watcher?.interrupt(); watcher = null; return }
        if (watcher != null) return
        watcher = Thread {
            while (!Thread.currentThread().isInterrupted) {
                runCatching { Thread.sleep(2000) }
                runCatching { ensure(resolvePid(), false) }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    fun watch(handler: (String) -> Unit) {
        watch(true)
        handler(status)
    }

    fun stop() = stop(false)

    fun stop(completely: Boolean) {
        runCatching { src?.close() }
        runCatching { sock?.close() }
        src = null
        sock = null
        if (completely) hardStop()
    }

    fun kill() = stop(true)

    fun replay() {
        runCatching { PrefsBridge.sync() }
    }

    fun send(vararg parts: Any?): Boolean {
        val line = parts.joinToString(" ") { if (it == null) "0" else it.toString() }
        val out = out() ?: run { lastError = "NO LINK"; return false }
        return runCatching {
            out.write((line + "\n").toByteArray())
            out.flush()
            lastError = ""
            true
        }.getOrElse {
            src = null
            sock = null
            lastError = "LINK LOST"
            false
        }
    }

    fun request(vararg parts: Any?): String {
        if (!send(*parts)) return ""
        val r = src ?: return ""
        return runCatching { r.readLine() ?: "" }.getOrDefault("")
    }

    fun probe(): String = request("PROBE")

    fun alive(): Boolean = runCatching { Socket("127.0.0.1", PORT).use { true } }.getOrDefault(false)

    fun resolvePid(): Int {
        val a = pidOf(FF_PKG)
        return if (a > 0) a else pidOf(FF_MAX)
    }

    fun pidOf(target: String): Int {
        val names = runCatching { File("/proc").list() }.getOrNull() ?: return 0
        for (n in names) {
            val c = n.firstOrNull() ?: continue
            if (c < '0' || c > '9') continue
            val cmd = runCatching { File("/proc/$n/cmdline").readText() }.getOrNull() ?: continue
            if (cmd.startsWith(target)) return n.toIntOrNull() ?: 0
        }
        return 0
    }

    private fun hardStop() {
        watcher?.interrupt()
        watcher = null
        launched.set(false)
    }

    private fun out(): OutputStream? {
        sock?.let { return runCatching { it.getOutputStream() }.getOrNull() }
        return if (open()) runCatching { sock?.getOutputStream() }.getOrNull() else null
    }

    private fun open(): Boolean {
        if (sock != null) return true
        val bin = binary() ?: run { lastError = "NO BINARY"; return false }
        val p = pid
        if (p <= 0) { lastError = "NO PID"; return false }
        runCatching { ProcessBuilder(bin.absolutePath, p.toString(), PORT.toString()).start() }
            .onFailure {
                runCatching {
                    ProcessBuilder("/system/bin/sh", "-c", "${bin.absolutePath} $p $PORT").start()
                }
            }
        for (i in 0 until 40) {
            val s = runCatching { Socket("127.0.0.1", PORT).also { it.tcpNoDelay = true } }.getOrNull()
            if (s != null) {
                sock = s
                src = runCatching { s.getInputStream().bufferedReader() }.getOrNull()
                return true
            }
            runCatching { Thread.sleep(50) }
        }
        lastError = "NO LINK"
        return false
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
}
