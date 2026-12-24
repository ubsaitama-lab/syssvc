package dev.syssvc

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private lateinit var sp: SharedPreferences
    private var ctx: Context? = null

    fun init(c: Context) {
        sp = c.getSharedPreferences("syssvc", Context.MODE_PRIVATE)
        ctx = c.applicationContext
    }

    var accent: String
        get() = sp.getString("accent", "#4FD2FF")!!
        set(v) = sp.edit().putString("accent", v).apply()

    var ghost: Boolean
        get() = sp.getBoolean("ghost", false)
        set(v) = sp.edit().putBoolean("ghost", v).apply()

    var volumePassthrough: Boolean
        get() = sp.getBoolean("volpass", true)
        set(v) = sp.edit().putBoolean("volpass", v).apply()

    var tapLayer: Boolean
        get() = sp.getBoolean("taplayer", false)
        set(v) = sp.edit().putBoolean("taplayer", v).apply()

    var autoAttach: Boolean
        get() = sp.getBoolean("autoattach", true)
        set(v) = sp.edit().putBoolean("autoattach", v).apply()

    var lastProfile: String
        get() = sp.getString("last_profile", "default")!!
        set(v) = sp.edit().putString("last_profile", v).apply()

    /** Live keymap state — read from Android's enabled-services list, never from a stored flag. */
    val keymapLive: Boolean
        get() = ctx?.let { KeyAccessibilityService.enabled(it) } ?: false

    /** True only while the system has the service bound right now. */
    val keymapBeating: Boolean
        get() = KeyAccessibilityService.beating()
}