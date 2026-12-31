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
 * Started once per boot; the daemon keeps its own handle on the game process
 * after that, so every panel edit is one short loopback frame and no shell
 * channel is touched per read.
 */
object ForceLink {

    const val TAG = "syssvc.force"
    const val FF_PKG = "com.dts.freefireth"
    const val FF_MAX = "com.dts.freefiremax"
    const val PORT = 43711

    private val launched = AtomicBoolean(false)
    private var app: Context? = null
    private var sock: Socket? = null
    private var buf: BufferedReader? = null
    private var watcher: Thread? = null

    @Volatile private var lastError: String = ""

    @Volatile var pid: Int = 0
        private set

    val instance: ForceLink get() = this
    fun get(): ForceLink = this

    val status: String
        get() = when {
            lastError.isNotEmpty() -> "LINK $lastError"
            pid > 0 -> "LINK BOUND"
            else -> "LINK UNBOUND"
        }

    val bound: Boolean get() = pid > 0 && lastError.isEmpty()
    val isBound: Boolean get() = bound
    val isAlive: Boolean get() = sock != null
    val error: String get() = lastError

    val reader: BufferedReader? get() = buf
    val input: BufferedReader? get() = buf
    val source: BufferedReader? get() = buf
    val stream: BufferedReader? get() = buf
    val lines: BufferedReader? get() = buf
    val response: BufferedReader? get() = buf

    fun attach(context: Context?) {
        if (context != null) app = context.applicationContext
    }

    fun attach(service: android.app.Service?) = attach(service as Context?)

    fun readLine(): String = runCatching { buf?.readLine() ?: "" }.getOrDefault("")

    fun start() = start(app, true)
    fun start(context: Context?) = start(context, true)
    fun start(pkg: String) = start(pkg, true)
    fun start(pkg: String, replay: Boolean) {
        val p = pidOf(pkg)
        if (p > 0) pid = p
        start(app, replay)
    }

    fun start(context: Context?, replay: Boolean) {
        attach(context)
        if (launched.get() && alive()) { if (replay) this.replay(); return }
        lastError = ""
        val p = if (pid > 0) pid else resolvePid()
        if (p <= 0) { lastError = "NO GAME"; return }
        pid = p
        launched.set(open())
        if (replay) this.replay()
    }

    fun start(vararg args: Any?) {
        val ctx = args.firstOrNull { it is Context } as Context?
        val flag = args.firstOrNull { it is Boolean } as Boolean? ?: true
        start(ctx, flag)
    }

    fun ensure() = ensure(resolvePid(), false)
    fun ensure(context: Context?) {
        attach(context)
        ensure(resolvePid(), false)
    }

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
        if (replay) this.replay()
    }

    fun ensure(vararg args: Any?) {
        val ctx = args.firstOrNull { it is Context } as Context?
        if (ctx != null) attach(ctx)
        ensure()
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

    fun watch(vararg args: Any?) {
        val h = args.firstOrNull { it is Function1<*, *> }
        if (h != null) {
            @Suppress("UNCHECKED_CAST")
            watch(h as (String) -> Unit)
        } else {
            watch(args.firstOrNull { it is Boolean } as Boolean? ?: true)
        }
    }

    fun stop() = stop(false)
    fun stop(completely: Boolean) {
        runCatching { buf?.close() }
        runCatching { sock?.close() }
        buf = null
        sock = null
        if (completely) hardStop()
    }

    fun stop(vararg args: Any?) = stop(args.firstOrNull { it is Boolean } as Boolean? ?: false)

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
            buf = null
            sock = null
            lastError = "LINK LOST"
            false
        }
    }

    fun request(vararg parts: Any?): String {
        if (!send(*parts)) return ""
        return runCatching { buf?.readLine() ?: "" }.getOrDefault("")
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
                buf = runCatching { s.getInputStream().bufferedReader() }.getOrNull()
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
