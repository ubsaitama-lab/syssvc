package dev.syssvc

import android.content.Context
import android.content.SharedPreferences

/**
 * All persistent state. Backed by a nullable store so a Service, a broadcast
 * receiver or a cold accessibility bind can never hit an uninitialised field:
 * every getter falls back to its default instead of throwing.
 */
object Prefs {
    @Volatile private var sp: SharedPreferences? = null
    @Volatile private var ctx: Context? = null

    /** Idempotent, thread-safe, callable from anywhere including Application.onCreate. */
    @Synchronized
    fun ensure(c: Context) {
        val app = c.applicationContext ?: c
        if (sp == null) sp = app.getSharedPreferences("syssvc", Context.MODE_PRIVATE)
        if (ctx == null) ctx = app
    }

    fun init(c: Context) = ensure(c)

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        sp?.edit()?.apply(block)?.apply()
    }

    var accent: String
        get() = sp?.getString("accent", null) ?: "#9B7BFF"
        set(v) { edit { putString("accent", v) } }

    var ghost: Boolean
        get() = sp?.getBoolean("ghost", false) ?: false
        set(v) { edit { putBoolean("ghost", v) } }

    var volumePassthrough: Boolean
        get() = sp?.getBoolean("volpass", true) ?: true
        set(v) { edit { putBoolean("volpass", v) } }

    var tapLayer: Boolean
        get() = sp?.getBoolean("taplayer", false) ?: false
        set(v) { edit { putBoolean("taplayer", v) } }

    var autoAttach: Boolean
        get() = sp?.getBoolean("autoattach", true) ?: true
        set(v) { edit { putBoolean("autoattach", v) } }

    var lastProfile: String
        get() = sp?.getString("last_profile", null) ?: "default"
        set(v) { edit { putString("last_profile", v) } }

    /** Live keymap state — read from Android's enabled-services list, never from a stored flag. */
    val keymapLive: Boolean
        get() = ctx?.let { KeyAccessibilityService.enabled(it) } ?: false

    /** True only while the system has the service bound right now. */
    val keymapBeating: Boolean
        get() = KeyAccessibilityService.beating()
}
