package dev.syssvc.module

import android.util.Log

/**
 * JNI bridge. Every panel row is forwarded to the native engine with its id
 * flattened by the C side, so this class carries no per-cheat code and a new
 * row never needs a change here.
 *
 * Safe to use on a device without the .so — it just logs.
 */
class NativeBackend : CheatBackend {

    companion object {
        private const val TAG = "syssvc-jni"
        val loaded: Boolean = runCatching { System.loadLibrary("syssvc"); true }
            .onFailure { Log.w(TAG, "libsyssvc missing — falling back to logs") }
            .getOrDefault(false)
    }

    private var up = false

    override fun attach(pkg: String?) {
        if (!loaded || up) return
        up = runCatching { nativeStart() }.getOrDefault(false)
        Log.i(TAG, "engine start=$up") 
    }

    override fun onToggle(id: String, on: Boolean) {
        if (loaded && up) runCatching { nativeToggle(id, on) } else Log.i(TAG, "toggle $id=$on")
    }

    override fun onValue(id: String, value: Int) {
        if (loaded && up) runCatching { nativeSet(id, value) } else Log.i(TAG, "value $id=$value")
    }

    override fun onChoice(id: String, option: String) {
        // choices ride the slider channel; index is what the engine wants
        val idx = option.toIntOrNull() ?: 0
        if (loaded && up) runCatching { nativeSet(id, idx) } else Log.i(TAG, "choice $id=$option")
    }

    override fun onFire(id: String) {
        if (loaded && up) runCatching { nativeRun(id) } else Log.i(TAG, "fire $id")
    }

    override fun release() {
        if (loaded && up) runCatching { nativeStop() }
        up = false
    }

    /** Pulls one ESP frame; returns the count, buffer is 6 floats per element. */
    fun espFrame(buf: FloatArray): Int =
        if (loaded && up) runCatching { nativeEspFrame(buf) }.getOrDefault(0) else 0

    fun ping(): Float =
        if (loaded && up) runCatching { nativePing() }.getOrDefault(0f) else 0f

    private external fun nativeStart(): Boolean
    private external fun nativeStop()
    private external fun nativeToggle(id: String, on: Boolean)
    private external fun nativeSet(id: String, value: Int)
    private external fun nativeRun(id: String)
    private external fun nativeEspFrame(buf: FloatArray): Int
    private external fun nativePing(): Float
}
