package dev.syssvc.force

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Mirrors every armed row into the daemon the moment it changes.
 *
 * The panel keeps writing SharedPreferences exactly as before — no UI file is
 * touched. This object watches the same store and forwards each edit as a
 * frame, so a switch flips the engine in the same instant it flips on screen.
 */
object PrefsBridge {

    private const val TAG = "syssvc-bridge"
    private const val STORE = "syssvc"

    @Volatile private var link: ForceLink? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun start(ctx: Context, l: ForceLink) {
        link = l
        if (listener != null) return
        val sp = ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val cb = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null) push(key ?: "",(sp ?: "" as android.content.SharedPreferences))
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

    private fun push(key: String, sp: SharedPreferences) {
        val cmd = CommandMap.command(key, sp) ?: return
        ServerPath.carry(key, cmd)
        link?.send(cmd ?: "")
        Log.d(TAG, "$key -> $cmd")
    }

    /** Replay every armed row after a reconnect, so a relaunch never loses state. */
    fun replay(ctx: Context) {
        val sp = ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        sp.all.keys.forEach { push(it ?: "",(sp ?: "" as android.content.SharedPreferences)) }
    }
}
