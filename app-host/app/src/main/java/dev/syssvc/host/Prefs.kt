package dev.syssvc.host

import android.content.Context
import android.content.SharedPreferences

/** All persistent state: toggles, binds, panel geometry, gate. */
object Prefs {
    private lateinit var sp: SharedPreferences
    fun init(c: Context) { sp = c.getSharedPreferences("syssvc", Context.MODE_PRIVATE) }

    fun on(id: String) = sp.getBoolean("on:$id", false)
    fun setOn(id: String, v: Boolean) = sp.edit().putBoolean("on:$id", v).apply()

    fun value(id: String, dflt: Int) = sp.getInt("val:$id", dflt)
    fun setValue(id: String, v: Int) = sp.edit().putInt("val:$id", v).apply()

    fun active(): Set<String> = sp.getStringSet("active", emptySet()) ?: emptySet()
    fun setActive(s: Set<String>) = sp.edit().putStringSet("active", s).apply()

    fun ballX(v: Int) = sp.edit().putInt("ball.x", v).apply()
    fun ballY(v: Int) = sp.edit().putInt("ball.y", v).apply()
    fun ballXY(): Pair<Int, Int> = sp.getInt("ball.x", -1) to sp.getInt("ball.y", -1)

    fun binds(): Map<String, String> =
        (sp.getStringSet("binds", emptySet()) ?: emptySet())
            .mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }
            .toMap()
    fun setBinds(m: Map<String, String>) = sp.edit().putStringSet("binds", m.map { "${it.key}=${it.value}" }.toSet()).apply()

    fun gestures(): Map<String, String> =
        (sp.getStringSet("gestures", emptySet()) ?: emptySet())
            .mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }
            .toMap()
    fun setGestures(m: Map<String, String>) = sp.edit().putStringSet("gestures", m.map { "${it.key}=${it.value}" }.toSet()).apply()
}
/** bind helpers — "k:<keycode>" for hardware, "<fingers>-<taps>" for taps */
fun bindGet(key: String): String? = bindMap()[key]
fun gestureGet(key: String): String? = gestureMap()[key]
fun bindMap(): Map<String, String> = binds()
fun gestureMap(): Map<String, String> = gestures()
fun bindPut(key: String, id: String) = setBinds(bindMap() + (key to id))
fun bindDel(key: String) { val m = bindMap().toMutableMap(); m.remove(key); setBinds(m) }
fun gesturePut(key: String, id: String) = setGestures(gestureMap() + (key to id))
fun gestureDel(key: String) { val m = gestureMap().toMutableMap(); m.remove(key); setGestures(m) }
fun boundTo(id: String): List<String> = (bindMap() + gestureMap()).filterValues { it == id }.keys.toList()
}
