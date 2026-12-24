package dev.syssvc

import dev.syssvc.module.CheatBackend
import dev.syssvc.module.ModuleHost
import dev.syssvc.module.ModuleRegistry
import dev.syssvc.module.ModuleSpec
import dev.syssvc.profile.Profile
import dev.syssvc.profile.ProfileStore

class KeymapEngine(
    private val host: ModuleHost,
    private val backend: CheatBackend
) {
    var profile: Profile = ProfileStore.get(ProfileStore.DEFAULT)
        private set

    var onChanged: (() -> Unit)? = null
    var onVisibility: ((Boolean) -> Unit)? = null
    var onStreamer: ((Boolean) -> Unit)? = null
    var onProfile: ((Profile) -> Unit)? = null
    var onOpen: ((String) -> Unit)? = null
    var visible = true

    fun useProfile(p: Profile) {
        profile = p
        onProfile?.invoke(p)
        onChanged?.invoke()
    }

    fun isOn(id: String) = profile.states[id] ?: ModuleRegistry.byId[id]?.default ?: false
    fun valueOf(id: String) = profile.values[id] ?: ModuleRegistry.byId[id]?.def ?: 0
    fun choiceOf(id: String) = profile.choices[id] ?: 0

    fun toggle(id: String) {
        val now = !isOn(id)
        profile.states[id] = now
        backend.onToggle(id, now)
        if (id == "misc.streamer") onStreamer?.invoke(now)
        ProfileStore.persist(); onChanged?.invoke()
    }

    fun setValue(id: String, v: Int) {
        profile.values[id] = v
        backend.onValue(id, v)
        ProfileStore.persist(); onChanged?.invoke()
    }

    fun setChoice(id: String, i: Int) {
        profile.choices[id] = i
        backend.onChoice(id, ModuleRegistry.byId[id]?.options?.getOrNull(i) ?: "")
        ProfileStore.persist(); onChanged?.invoke()
    }

    fun run(spec: ModuleSpec) {
        when (spec.id) {
            "misc.profiles" -> { onOpen?.invoke("profiles"); return }
            "misc.recorder" -> { onOpen?.invoke("recorder"); return }
        }
        spec.onFire?.invoke(host)
        backend.onFire(spec.id)
        host.toast("EXEC · ${spec.label}")
    }

    fun rebind(action: String, t: Trigger) {
        profile.keymap[action] = t
        ProfileStore.persist(); onChanged?.invoke()
    }

    fun fire(action: String) {
        when (action) {
            "TOGGLE_OVERLAY" -> { visible = !visible; onVisibility?.invoke(visible) }
            "PANIC" -> { ModuleRegistry.toggleIds.forEach { if (isOn(it)) toggle(it) }; host.toast("PANIC · ALL OFF") }
            "STREAMER" -> toggle("misc.streamer")
            else -> {
                val spec = ModuleRegistry.byId[action]
                when (spec?.kind) {
                    ModuleSpec.Kind.TOGGLE -> toggle(action)
                    ModuleSpec.Kind.ACTION -> spec?.let { run(it) }
                    else -> host.toast("KEY → $action")
                }
            }
        }
    }

    fun dispatch(kind: Trigger.Kind, value: String): Boolean {
        val hit = profile.keymap.entries.firstOrNull { it.value.kind == kind && it.value.value == value } ?: return false
        fire(hit.key)
        return true
    }

    fun resetProfile() {
        ProfileStore.reset(profile.id)
        profile = ProfileStore.get(profile.id)
        onChanged?.invoke()
    }
}