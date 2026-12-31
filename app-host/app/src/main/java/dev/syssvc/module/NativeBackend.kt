package dev.syssvc.module

import android.util.Log

/**
 * JNI bridge. Every call is forwarded to native_bridge.cpp; ids must match
 * ModuleRegistry. Safe to use on a device without the .so — it just logs.
 */
class NativeBackend : CheatBackend {

    companion object {
        private const val TAG = "syssvc-jni"
        val loaded: Boolean = runCatching { System.loadLibrary("syssvc"); true }
            .onFailure { Log.w(TAG, "libsyssvc missing — falling back to logs") }
            .getOrDefault(false)
    }

    private var attached = false

    override fun attach(pkg: String?) {
        if (!loaded || attached) return
        runCatching { nativeAttach(pkg ?: "") }
        attached = true
    }

    override fun onToggle(id: String, on: Boolean) {
        if (loaded) runCatching { nativeToggle(id, on) } else Log.i(TAG, "toggle $id=$on")
    }

    override fun onValue(id: String, value: Int) {
        if (loaded) runCatching { nativeValue(id, value) } else Log.i(TAG, "value $id=$value")
    }

    override fun onChoice(id: String, option: String) {
        if (loaded) runCatching { nativeChoice(id, option) } else Log.i(TAG, "choice $id=$option")
    }

    override fun onFire(id: String) {
        if (loaded) runCatching { nativeFire(id) } else Log.i(TAG, "fire $id")
    }

    override fun release() {
        if (loaded && attached) runCatching { nativeDetach() }
        attached = false
    }

    private external fun nativeAttach(pkg: String)
    private external fun nativeDetach()
    private external fun nativeToggle(id: String, on: Boolean)
    private external fun nativeValue(id: String, value: Int)
    private external fun nativeChoice(id: String, option: String)
    private external fun nativeFire(id: String)
}