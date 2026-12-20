package dev.syssvc

import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Kotlin · app/src/main/kotlin/dev/syssvc/Stage1.kt · Android 14 arm64-v8a
 * Entry point listed in BOTH assets/xposed_init and META-INF/xposed/java_init.list.
 * Shizuposed calls this inside com.dts.freefireth; the only job is to load libsyssvc.so,
 * whose JNI_OnLoad prints the door verdict and starts the resolver.
 * Load order: packaged lib first, then the deployed copy at /data/local/tmp.
 */
class Stage1 : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.dts.freefireth") return
        try {
            System.loadLibrary("syssvc")
            Log.i("stage1", "kotlin side: syssvc loaded (packaged)")
            return
        } catch (t1: Throwable) {
            Log.w("stage1", "loadLibrary failed: ${t1.message}; trying /data/local/tmp")
        }
        try {
            System.load("/data/local/tmp/libsyssvc.so")
            Log.i("stage1", "syssvc loaded (deployed copy)")
        } catch (t2: Throwable) {
            Log.e("stage1", "absolute load failed: ${t2.message}")
        }
    }
}
