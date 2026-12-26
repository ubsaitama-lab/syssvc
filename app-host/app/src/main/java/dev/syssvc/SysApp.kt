package dev.syssvc

import android.app.Application
import android.util.Log
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore
import java.io.File

/**
 * Runs before the first activity, service or receiver in this process, so the
 * prefs store exists no matter which entry point Android picks (cold start from
 * the launcher, a boot broadcast, or the accessibility service being bound from
 * Settings while the UI is not open).
 *
 * Also installs a crash trap: the last stack trace is written to
 * filesDir/crash.txt and shown in the activity status line, so a crash can be
 * read on the phone without a logcat session.
 */
class SysApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                File(filesDir, "crash.txt").writeText(
                    android.text.format.DateFormat.format("HH:mm:ss", System.currentTimeMillis()).toString() +
                        "\n" + Log.getStackTraceString(e)
                )
            }
            Log.e("syssvc", "FATAL on " + (t?.name ?: "?"), e)
            previous?.uncaughtException(t, e)
        }
        try {
            CaptureSkip.init()
            Prefs.ensure(this)
            ProfileStore.init(this)
            GestureStore.init(this)
        } catch (t: Throwable) {
            Log.e("syssvc", "bootstrap failed", t)
        }
    }
}
