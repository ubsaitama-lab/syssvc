package dev.syssvc.force

import android.content.Context
import android.content.SharedPreferences

/**
 * Mirrors every panel switch and slider to the daemon the moment it changes.
 * The UI keeps writing the same prefs it always wrote; nothing there changes.
 */
object PrefsBridge {

    private const val FILE = "syssvc_force"

    @Volatile private var sp: SharedPreferences? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun attach(context: Context?) {
        if (context == null || sp != null) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        sp = p
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null) push(key)
        }
        listener = l
        p.registerOnSharedPreferenceChangeListener(l)
    }

    fun install(context: Context?) = attach(context)

    fun start(context: Context? = null) {
        attach(context)
        sync()
    }

    fun detach() {
        val p = sp ?: return
        listener?.let { p.unregisterOnSharedPreferenceChangeListener(it) }
        listener = null
        sp = null
    }

    fun stop() = detach()

    fun sync() {
        val p = sp ?: return
        for (k in p.all.keys) push(k)
    }

    fun syncAll() = sync()

    fun push(key: String): Boolean = Bootstrap.send(command(key))

    fun send(key: String): Boolean = push(key)

    fun push(key: String, value: Any?): Boolean {
        val p = sp ?: return false
        runCatching {
            when (value) {
                null -> p.edit().remove(key).apply()
                is Boolean -> p.edit().putBoolean(key, value).apply()
                is Int -> p.edit().putInt(key, value).apply()
                is Long -> p.edit().putLong(key, value).apply()
                is Float -> p.edit().putFloat(key, value).apply()
                else -> p.edit().putString(key, value.toString()).apply()
            }
        }
        return Bootstrap.send(command(key))
    }

    fun command(key: String): String = "SET $key ${norm(raw(key))}"

    fun raw(key: String): String? {
        val p = sp ?: return null
        return runCatching {
            if (p.contains(key)) p.all[key]?.toString() else null
        }.getOrNull()
    }

    fun readAll(): Map<String, Any> {
        val p = sp ?: return emptyMap()
        val out = LinkedHashMap<String, Any>()
        for ((k, v) in p.all) if (v != null) out[k] = v
        return out
    }

    private fun norm(v: String?): String = when (v) {
        null -> "0"
        "true" -> "1"
        "false" -> "0"
        else -> v
    }
}
