package dev.syssvc.gesture

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Pt(val x: Float, val y: Float, val t: Long)

data class Stroke(
    val points: MutableList<Pt> = mutableListOf(),
    val delayMs: Long = 0L,
    val durationMs: Long = 120L
)

data class Gesture(
    val id: String,
    val name: String,
    val strokes: MutableList<Stroke> = mutableListOf(),
    val createdAt: Long = System.currentTimeMillis()
)

/** Persisted gesture library. */
object GestureStore {
    private lateinit var sp: android.content.SharedPreferences
    private val gson = Gson()

    fun init(c: Context) { sp = c.getSharedPreferences("syssvc_gestures", Context.MODE_PRIVATE) }

    fun all(): MutableList<Gesture> {
        val json = sp.getString("list", null) ?: return mutableListOf()
        return runCatching {
            gson.fromJson<MutableList<Gesture>>(json, object : TypeToken<MutableList<Gesture>>() {}.type)
        }.getOrDefault(mutableListOf())
    }

    fun save(g: Gesture) {
        val list = all().filterNot { it.id == g.id }.toMutableList()
        list.add(g)
        sp.edit().putString("list", gson.toJson(list)).apply()
    }

    fun delete(id: String) {
        sp.edit().putString("list", gson.toJson(all().filterNot { it.id == id })).apply()
    }

    fun clear() = sp.edit().remove("list").apply()
}