package dev.syssvc.force

import android.content.Context
import android.util.Log

/**
 * Mirrors every panel key into the daemon on change.
 *
 * The panel still writes SharedPreferences exactly as before — no UI file is
 * touched. This object watches the same store and forwards each edit as a
 * frame, so a toggle flips the engine the instant it flips on screen.
 */
object PrefsBridge {

    private const val TAG = "syssvc-bridge"
    private const val STORE = "syssvc"

    @Volatile private var link: ForceLink? = null
    private var listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun start(ctx: Context, l: ForceLink) {
        link = l
        if (listener != null) return
        val sp = ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val cb = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null) push(key, sp)
        }
        listener = cb
        sp.registerOnSharedPreferenceChangeListener(cb)
    }

    fun stop(ctx: Context) {
        val cb = listener ?: return
        runCatching {
            ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(cb)
        }
        listener = null
    }

    private fun push(key: String, sp: android.content.SharedPreferences) {
        val cmd = CommandMap.command(key, sp) ?: return
        link?.send(cmd)
        Log.d(TAG, "$key -> $cmd")
    }

    /** Replay every armed key after a reconnect so a restart never loses state. */
    fun replay(ctx: Context) {
        val sp = ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        sp.all.keys.forEach { push(it, sp) }
    }
}
