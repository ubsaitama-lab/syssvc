package dev.syssvc.profile

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.syssvc.Trigger

object ProfileStore {
    const val DEFAULT = "default"
    const val STORE_VERSION = 2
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
        val loaded: MutableMap<String, Profile>? = if (json == null) null else runCatching<MutableMap<String, Profile>> {
            gson.fromJson<MutableMap<String, Profile>>(json, object : TypeToken<MutableMap<String, Profile>>() {}.type)
        }.getOrNull()
        cache = loaded ?: mutableMapOf()
        cache.getOrPut(DEFAULT) { Profile(DEFAULT, "Default") }
        KNOWN.forEach { (pkg, label) -> cache.getOrPut(pkg) { Profile(pkg, label) } }

        if (sp.getInt("ver", 1) < STORE_VERSION) {
            /* v2: no preset keymap, the user records every binding himself */
            cache.values.forEach { it.keymap = mutableMapOf(); it.zoneList() }
            sp.edit().putInt("ver", STORE_VERSION).apply()
        }
        persist()
    }

    fun get(id: String): Profile = cache.getOrPut(id) { Profile(id, KNOWN[id] ?: id) }

    fun forPackage(pkg: String?): Profile = get(if (pkg != null && KNOWN.containsKey(pkg)) pkg else DEFAULT)

    fun persist() = sp.edit().putString("profiles", gson.toJson(cache)).apply()

    fun reset(id: String) {
        val p = get(id)
        p.keymap = mutableMapOf()
        p.zones = mutableListOf()
        p.states.clear(); p.values.clear(); p.choices.clear()
        persist()
    }

    fun exportAll(): String = gson.toJson(cache)

    fun importAll(json: String): Boolean = runCatching {
        val parsed: MutableMap<String, Profile> =
            gson.fromJson<MutableMap<String, Profile>>(json, object : TypeToken<MutableMap<String, Profile>>() {}.type)
        if (parsed.isEmpty()) return false
        cache = parsed
        cache.getOrPut(DEFAULT) { Profile(DEFAULT, "Default") }
        persist()
        true
    }.getOrDefault(false)

    fun exportOne(id: String): String = gson.toJson(get(id))

    fun importOne(json: String): Boolean = runCatching {
        val p: Profile = gson.fromJson<Profile>(json, Profile::class.java)
        if (p.id.isBlank()) return false
        cache[p.id] = p
        persist()
        true
    }.getOrDefault(false)
}
