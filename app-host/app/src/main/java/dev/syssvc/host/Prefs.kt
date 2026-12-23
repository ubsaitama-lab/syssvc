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

    fun binds(): Map<String, String> = decode(sp.getStringSet("binds", emptySet()) ?: emptySet())
    fun setBinds(m: Map<String, String>) = sp.edit().putStringSet("binds", encode(m)).apply()

    fun gestures(): Map<String, String> = decode(sp.getStringSet("gestures", emptySet()) ?: emptySet())
    fun setGestures(m: Map<String, String>) = sp.edit().putStringSet("gestures", encode(m)).apply()

    fun bindGet(key: String): String? = binds()[key]
    fun gestureGet(key: String): String? = gestures()[key]
    fun bindMap(): Map<String, String> = binds()
    fun gestureMap(): Map<String, String> = gestures()
    fun bindPut(key: String, id: String) { setBinds(binds() + (key to id)) }
    fun bindDel(key: String) { val m = binds().toMutableMap(); m.remove(key); setBinds(m) }
    fun gesturePut(key: String, id: String) { setGestures(gestures() + (key to id)) }
    fun gestureDel(key: String) { val m = gestures().toMutableMap(); m.remove(key); setGestures(m) }
    fun boundTo(id: String): List<String> = (binds() + gestures()).filterValues { it == id }.keys.toList()

    private fun decode(rows: Set<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (row in rows) {
            val i = row.indexOf('=')
            if (i in 1 until row.length - 1) out[row.substring(0, i)] = row.substring(i + 1)
        }
        return out
    }

    private fun encode(m: Map<String, String>): Set<String> = m.map { "${it.key}=${it.value}" }.toSet()
}

/* top-level aliases, so a bare call site and Prefs.x() both resolve */
fun bindGet(key: String): String? = Prefs.bindGet(key)
fun gestureGet(key: String): String? = Prefs.gestureGet(key)
fun bindMap(): Map<String, String> = Prefs.binds()
fun gestureMap(): Map<String, String> = Prefs.gestures()
fun bindPut(key: String, id: String) { Prefs.bindPut(key, id) }
fun bindDel(key: String) { Prefs.bindDel(key) }
fun gesturePut(key: String, id: String) { Prefs.gesturePut(key, id) }
fun gestureDel(key: String) { Prefs.gestureDel(key) }
fun boundTo(id: String): List<String> = Prefs.boundTo(id)
