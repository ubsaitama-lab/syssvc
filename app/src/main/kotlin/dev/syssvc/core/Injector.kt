// Kotlin | dev.syssvc.core.Injector | our own boot entry for app_process,
// so the door test no longer waits on a patched XposedHook.dex.
package dev.syssvc.core

class Injector {
    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            val uid = android.os.Process.myUid()
            android.util.Log.i("stage1", "core injector: entry uid=$uid args=${args.joinToString(",")}")
            try {
                System.load("/data/local/tmp/libsyssvc.so")
                android.util.Log.i("stage1", "core injector: payload loaded from /data/local/tmp")
            } catch (t: Throwable) {
                android.util.Log.e("stage1", "core injector: load failed: ${t.message}")
            }
        }
    }
}
