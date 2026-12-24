package dev.syssvc.profile

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.syssvc.Trigger

object ProfileStore {
    const val DEFAULT = "default"
    val KNOWN = mapOf(
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX"
    )

    private lateinit var sp: android.content.SharedPreferences
    private val gson = Gson()
    private var cache: MutableMap<String, Profile> = mutableMapOf()

    fun init(c: Context) {
        sp = c.getSharedPreferences("syssvc_profiles", Context.MODE_PRIVATE)
        val json = sp.getString("profiles", null)
        cache = if (json == null) mutableMapOf() else gson.fromJson(
            json, object : TypeToken<MutableMap<String, Profile>>() {}.type
        )
        cache.getOrPut(DEFAULT) { Profile(DEFAULT, "Default", defaultKeymap()) }
        KNOWN.forEach { (pkg, label) -> cache.getOrPut(pkg) { Profile(pkg, label, defaultKeymap()) } }
        persist()
    }

    fun get(id: String): Profile = cache.getOrPut(id) { Profile(id, KNOWN[id] ?: id, defaultKeymap()) }

    fun forPackage(pkg: String?): Profile = get(if (pkg != null && KNOWN.containsKey(pkg)) pkg else DEFAULT)

    fun persist() = sp.edit().putString("profiles", gson.toJson(cache)).apply()

    fun reset(id: String) {
        val p = get(id)
        p.keymap = defaultKeymap(); p.states.clear(); p.values.clear(); p.choices.clear()
        persist()
    }

    fun exportAll(): String = gson.toJson(cache)

    fun importAll(json: String): Boolean = runCatching {
        val parsed: MutableMap<String, Profile> =
            gson.fromJson(json, object : TypeToken<MutableMap<String, Profile>>() {}.type)
        if (parsed.isEmpty()) return false
        cache = parsed
        cache.getOrPut(DEFAULT) { Profile(DEFAULT, "Default", defaultKeymap()) }
        persist()
        true
    }.getOrDefault(false)

    fun exportOne(id: String): String = gson.toJson(get(id))

    fun importOne(json: String): Boolean = runCatching {
        val p: Profile = gson.fromJson(json, Profile::class.java)
        if (p.id.isBlank()) return false
        cache[p.id] = p
        persist()
        true
    }.getOrDefault(false)

    private fun defaultKeymap(): MutableMap<String, Trigger> = mutableMapOf(
        "TOGGLE_OVERLAY" to Trigger(Trigger.Kind.TAP, "2"),
        "PANIC" to Trigger(Trigger.Kind.TAP, "3"),
        "esp.boxes" to Trigger(Trigger.Kind.TAP, "4"),
        "aim.master" to Trigger(Trigger.Kind.HW, "VOL+"),
        "move.fly" to Trigger(Trigger.Kind.HW, "VOL-"),
        "STREAMER" to Trigger(Trigger.Kind.HW, "PWR"),
        "wpn.recoil" to Trigger(Trigger.Kind.KEY, "F2"),
        "move.teleport" to Trigger(Trigger.Kind.KEY, "T")
    )
}