package dev.syssvc.force

import android.content.Context
import android.util.Base64
import android.util.Log
import java.io.File
import rikka.shizuku.Shizuku

/**
 * Puts the daemon on uid 2000.
 *
 * A third-party uid is denied every memory door, so exec'ing the binary from
 * the app itself only ever returns EACCES. The daemon has to be started by a
 * shell. Three channels are tried in order and the first that answers wins:
 *
 *   SHIZUKU  Shizuku.newProcess — a real shell-uid process, no root
 *   ADB      self-paired wireless debugging, same shell, different door
 *   APP      plain ProcessBuilder — app uid, kept only so the UI still runs
 *
 * The binary is streamed to the shell over its own stdin as base64 and written
 * by the *shell* into /data/local/tmp, so the app never needs write rights in a
 * directory it cannot touch. The socket is abstract, so the shell-uid daemon and
 * the app can still talk afterwards.
 */
object Launch {

    private const val TAG = "syssvc-launch"
    private const val DIR = "/data/local/tmp"
    private const val BIN = ".zxsvc"
    private const val PORT = 43711

    @Volatile var channel: String = ""
        private set
    @Volatile var lastError: String = ""
        private set

    val isShell: Boolean get() = channel == "SHIZUKU" || channel == "ADB"

    fun start(ctx: Context, pid: Int): Boolean {
        lastError = ""
        channel = ""
        val lib = File(ctx.applicationInfo.nativeLibraryDir, "libforcecheat.so")
        if (!lib.exists()) { lastError = "BIN"; return false }

        if (shizuku()) { channel = "SHIZUKU"; return true }
        if (adb()) { channel = "ADB"; return true }
        if (appUid(ctx, lib, pid)) { channel = "APP"; return true }
        if (lastError.isEmpty()) lastError = "NOCHAN"
        return false
    }

    private fun script(pid: Int): String {
        val path = "$DIR/$BIN"
        return buildString {
            append("mkdir -p $DIR\n")
            append("chmod 755 $DIR\n")
            append("exec >/dev/null 2>&1\n")
            append("nohup $path $pid $PORT >/dev/null 2>&1 &\n")
            append("echo started\n")
        }
    }

    private fun shizuku(): Boolean = runCatching {
        if (!Shizuku.pingBinder()) { lastError = "SHIZUKU_BINDER"; return false }
        if (Shizuku.isPreV11() || Shizuku.checkSelfPermission() != 0) {
            lastError = "SHIZUKU_PERM"; return false
        }
        val p = shizukuExec(arrayOf("/system/bin/sh"), null, null)
        val b64 = Base64.encodeToString(payload(ctx), Base64.NO_WRAP)
        if (b64.isEmpty()) { lastError = "BIN_EMPTY"; return false }
        p.outputStream.use { out ->
            if (b64.isNotEmpty()) {
                out.write("cd $DIR && base64 -d > $BIN <<'ZXB'\n".toByteArray())
                out.write(b64.toByteArray())
                out.write("\nZXB\n".toByteArray())
            }
            out.write(script(pid).toByteArray())
            out.flush()
        }
        true
    }.getOrElse {
        lastError = "SHIZUKU_FAIL"
        Log.w(TAG, "shizuku channel failed", it)
        false
    }

    private var cached: ByteArray = ByteArray(0)

    /** Always the real bytes: /data/local/tmp is not reliably stat-able from an app uid. */
    private fun payload(ctx: Context): ByteArray {
        if (cached.isNotEmpty()) return cached
        val lib = File(ctx.applicationInfo.nativeLibraryDir, "libforcecheat.so")
        return runCatching { lib.readBytes() }.getOrElse { ByteArray(0) }.also { cached = it }
    }

    fun loadBinary(ctx: Context) {
        runCatching { payload(ctx) }
    }

    private fun adb(): Boolean = runCatching {
        val sh = AdbShell.open() ?: run { lastError = "ADB_OFF"; return false }
        val b64 = Base64.encodeToString(payload(ctx), Base64.NO_WRAP)
        sh.use { s ->
            if (b64.isNotEmpty()) {
                s.write("cd $DIR && base64 -d > $BIN <<'ZXB'\n")
                s.write(b64 + "\nZXB\n")
            }
            s.write(script(pid))
            s.write("exit\n")
        }
        true
    }.getOrElse {
        lastError = "ADB_FAIL"
        false
    }

    private fun appUid(ctx: Context, lib: File, pid: Int): Boolean = runCatching {
        val bin = File(ctx.filesDir, "forcecheat")
        if (bin.length() != lib.length()) lib.copyTo(bin, overwrite = true)
        bin.setExecutable(true, false)
        ProcessBuilder(bin.absolutePath, pid.toString(), PORT.toString())
            .redirectErrorStream(true).start()
        true
    }.getOrElse {
        lastError = "APP_FAIL"
        false
    }

    private fun shizukuExec(
        cmd: Array<String>,
        env: Array<String>?,
        dir: String?
    ): rikka.shizuku.ShizukuRemoteProcess {
        val c = Class.forName("rikka.shizuku.Shizuku")
        val m = c.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val o = m.invoke(null, cmd, env, dir)
        return o as? rikka.shizuku.ShizukuRemoteProcess
            ?: throw IllegalStateException("newProcess unavailable")
    }

    private var ctx: Context? = null
    private var pid: Int = 0
}
