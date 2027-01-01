package dev.syssvc.force

import android.content.Context
import android.util.Log
import java.io.File

/**
 * One daemon launch per game process, then a watchdog on the socket only.
 *
 * Launch puts the daemon on shell uid; everything after that is one frame on
 * the abstract socket, so Shizuku and ADB are touched once and never per read.
 * The watchdog floor is 4 s — a tight reattach is the one thing that would make
 * itself visible in the game's own frame times.
 */
object Bootstrap {

    const val TAG = "syssvc-boot"
    private const val RECONNECT_MS = 4000L

    @Volatile private var launchedFor = 0

    fun ensure(ctx: Context, link: ForceLink) {
        ForceLink.held = link
        Launch.loadBinary(ctx)
        val pid = procPid("com.dts.freefireth").let { if (it > 0) it else procPid("com.dts.freefiremax") }
        if (pid <= 0) { Log.w(TAG, "game not running"); return }
        if (pid != launchedFor) {
            if (Launch.start(ctx, pid)) {
                launchedFor = pid
                Log.i(TAG, "daemon via ${Launch.channel}")
            } else {
                Log.w(TAG, "launch failed: ${Launch.lastError}")
            }
        }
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
                    val pid = procPid("com.dts.freefireth")
                    if (pid > 0 && pid != launchedFor) launchedFor = 0
                    ensure(ctx, link)
                }
                runCatching { probe.probe() }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    fun stop(link: ForceLink) {
        link.drop()
        launchedFor = 0
    }

    /** uid of the channel the daemon actually got; APP means EACCES everywhere. */
    fun channel(): String = Launch.channel

    private fun procPid(pkg: String): Int {
        val names = runCatching { File("/proc").list() }.getOrNull() ?: return 0
        for (n in names) {
            val c = n.firstOrNull() ?: continue
            if (c < '0' || c > '9') continue
            val cmd = runCatching { File("/proc/$n/cmdline").readText() }.getOrNull() ?: continue
            if (cmd.startsWith(pkg)) return n.toIntOrNull() ?: 0
        }
        return 0
    }
}
