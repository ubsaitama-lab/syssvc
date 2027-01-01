package dev.syssvc.force

import android.content.Context
import android.util.Log
import java.io.File

/**
 * One-shot daemon launcher plus a reconnect watchdog.
 *
 * The daemon is exec'd out of the app's own storage (a PIE built and packaged
 * as libforcecheat.so, copied to filesDir so the exec bit survives), then
 * everything after that is a frame on the abstract socket. The watchdog only
 * reconnects on a dropped link or a vanished daemon — a tight reattach here
 * would be the one thing that keeps the target process stopped.
 */
object Bootstrap {

    const val TAG = "syssvc-boot"
    private const val BIN = "libforcecheat.so"
    private const val RECONNECT_MS = 4000L

    fun ensure(ctx: Context, link: ForceLink) {
        runCatching { launch(ctx) }
        runCatching { link.connect() }
    }

    fun watch(ctx: Context, link: ForceLink, probe: TransportProbe) {
        Thread {
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(RECONNECT_MS)
                } catch (e: InterruptedException) {
                    break
                }
                if (!link.connected) {
                    if (!alive()) runCatching { launch(ctx) }
                    runCatching { link.connect() }
                }
                runCatching { probe.probe() }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    fun stop(link: ForceLink) {
        link.drop()
    }

    private fun launch(ctx: Context) {
        val lib = File(ctx.applicationInfo.nativeLibraryDir, BIN)
        if (!lib.exists()) {
            Log.w(TAG, "binary missing: ${lib.absolutePath}")
            return
        }
        val bin = File(ctx.filesDir, "forcecheat")
        if (!bin.exists() || bin.length() != lib.length()) {
            runCatching { lib.copyTo(bin, overwrite = true) }
        }
        runCatching { bin.setExecutable(true, true) }
        if (!alive()) {
            runCatching { ProcessBuilder(bin.absolutePath).redirectErrorStream(true).start() }
            Log.i(TAG, "daemon launch attempt")
        }
    }

    /** /proc scan for a forcecheat process so we never double-exec. */
    private fun alive(): Boolean {
        var found = false
        fun scan(pidText: String): Boolean {
            val cmd = runCatching { File("/proc/$pidText/cmdline").readText() }.getOrNull()
            return cmd?.contains("forcecheat") == true
        }
        runCatching { File("/proc").list() }.getOrNull()
            ?.takeWhile { !found }
            ?.forEach { if (!found && scan(it)) found = true }
        return found
    }
}
