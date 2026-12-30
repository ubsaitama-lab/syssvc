// Kotlin | dev.syssvc.core.SvcBoot | force-boot entry for app_process64 (scripts/spawn4.sh)
// Purpose: measure every load-bearing assumption of the uid-10786 door and report each
// on logcat tag stage1. Nothing here claims success that it did not measure.
package dev.syssvc.core

import android.util.Log
import java.io.File
import java.lang.reflect.InvocationTargetException

class SvcBoot {
    companion object {
        private const val TAG = "stage1"

        private fun log(msg: String) = Log.i(TAG, msg)

        private fun readProc(path: String): String = try {
            File(path).readText().trim().replace("\n", " ")
        } catch (t: Throwable) {
            "unreadable:${t.message}"
        }

        /** assumption 1: shell -> target app uid. Returns the kernel's verdict, not ours. */
        private fun trySetuid(uid: Int): String = try {
            val c = Class.forName("android.system.Os")
            val m = c.getMethod("setuid", Int::class.javaPrimitiveType)
            m.isAccessible = true
            m.invoke(null, uid)
            "setuid('ok' per kernel)"
        } catch (t: Throwable) {
            val why = if (t is InvocationTargetException) t.targetException?.message ?: "thrown" else t.message
            "setuid refused: $why"
        }

        /** assumption 4b: can we even see the game's Application class from a loader over its own APK. */
        private fun ffClassVisible(apkPath: String?): String {
            if (apkPath.isNullOrBlank()) return "no apk path arg -> skipped"
            return try {
                val loader = dalvik.system.PathClassLoader(apkPath, SvcBoot::class.java.classLoader)
                loader.loadClass("com.dts.freefireth.FFApplication")
                "visible"
            } catch (t: Throwable) {
                // loader still proved itself if a class resolves; record the save-point either way
                System.gc()
                "hidden or load fail: ${t.message}"
            }
        }

        /** payload loader used by the framework entry (Stage1): packaged lib first, deployed copy second. */
        @JvmStatic
        fun loadPayload() {
            try {
                System.loadLibrary("syssvc")
                log("kotlin side: syssvc loaded (packaged)")
                return
            } catch (t1: Throwable) {
                Log.w(TAG, "loadLibrary failed: ${t1.message}; trying /data/local/tmp")
            }
            try {
                System.load("/data/local/tmp/libsyssvc.so")
                log("syssvc loaded (deployed copy)")
            } catch (t2: Throwable) {
                Log.e(TAG, "absolute load failed: ${t2.message}")
            }
        }

        /** assumption 4a: bind the app runtime. Each step gets its own verdict line. */
        private fun bootTarget(): String = try {
            val cls = Class.forName("android.app.ActivityThread")
            val sysMain = cls.getDeclaredMethod("systemMain")
            sysMain.isAccessible = true
            val inst = sysMain.invoke(null)
            log("ledger4a activitythread systemMain ok")
            val attach = cls.getDeclaredMethod("attach", java.lang.Boolean.TYPE)
            attach.isAccessible = true
            attach.invoke(inst, false)
            log("ledger4a activitythread attach(false) ok")
            "both steps closed"
        } catch (t: Throwable) {
            val why = if (t is InvocationTargetException) t.targetException?.message ?: "thrown" else t.message
            "bootstrap returned early: $why"
        }

        @JvmStatic
        fun main(args: Array<String>) {
            val pkg = args.getOrNull(0) ?: "com.dts.freefireth"
            val uidArg = args.getOrNull(2) ?: "-1"
            val uid = uidArg.toIntOrNull() ?: -1
            val apkPath = args.getOrNull(3)

            log("core svc: entry uid=${android.os.Process.myUid()} pkg=$pkg target=$uidArg")

            // ---- assumption 1: uid transition ----
            if (uid > 9999) {
                log("ledger1 setuid($uid) -> ${trySetuid(uid)}; uid now=${android.os.Process.myUid()}")
            } else {
                log("ledger1 no valid target uid given ($uidArg); running as ${android.os.Process.myUid()}")
            }

            // ---- assumption 2: identity after the transition ----
            log("ledger2 ctx=${readProc("/proc/self/attr/current")}")
            log("ledger2 comm=${readProc("/proc/self/comm")} cmdline=${readProc("/proc/self/cmdline")}")
            log("ledger2 status_uid=${readProc("/proc/self/status").split("\n").firstOrNull { it.startsWith("Uid:") } ?: "n/a"}")

            // ---- payload ----
            try {
                System.load("/data/local/tmp/libsyssvc.so")
                log("core svc: payload loaded")
            } catch (t: Throwable) {
                Log.e(TAG, "core svc: payload fail ${t.message}")
            }

            // ---- assumption 3: process survives (observed externally via ps) ----
            log("ledger3 alive pid=${android.os.Process.myPid()} after payload")
            log("ledger4b ffapp [${ffClassVisible(apkPath)}] via apk=$apkPath")

            // ---- assumption 4a: app runtime bootstrap ----
            log("ledger4a ${bootTarget()}")
        }
    }
}