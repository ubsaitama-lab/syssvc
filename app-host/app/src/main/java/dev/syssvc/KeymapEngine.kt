package dev.syssvc

import dev.syssvc.module.CheatBackend
import dev.syssvc.module.ModuleHost
import dev.syssvc.module.ModuleRegistry
import dev.syssvc.module.ModuleSpec
import dev.syssvc.profile.Profile
import dev.syssvc.profile.ProfileStore
import dev.syssvc.profile.TouchZone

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
    var onZones: (() -> Unit)? = null
    var visible = true

    /** True while the keymap screen waits for the next key press. */
    var captureArmed = false
        private set
    private var pendingAction: String? = null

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

    /* ----------------------------------------------------- hardware binds */

    fun bindings(): List<Pair<String, Trigger>> =
        profile.binds().entries.map { it.key to it.value }

    fun rebind(action: String, t: Trigger) {
        profile.binds()[action] = t
        ProfileStore.persist(); onChanged?.invoke()
    }

    fun clearBind(action: String) {
        profile.binds().remove(action)
        ProfileStore.persist(); onChanged?.invoke()
    }

    /** Wait for the next key / button; the service hands it over through captureSink. */
    fun armCapture(action: String) {
        val svc = KeyAccessibilityService.instance
        if (svc == null) { host.toast("Key service is not bound yet"); return }
        pendingAction = action
        captureArmed = true
        svc.captureSink = { t ->
            val a = pendingAction ?: action
            pendingAction = null
            captureArmed = false
            rebind(a, t)
        }
        onChanged?.invoke()
    }

    fun disarmCapture() {
        KeyAccessibilityService.instance?.captureSink = null
        pendingAction = null
        captureArmed = false
        onChanged?.invoke()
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

    /** count = how many times the same key was pressed inside the 800 ms window. */
    fun dispatch(kind: Trigger.Kind, value: String, count: Int = 1): Boolean {
        val n = if (count < 1) 1 else count
        val hit = profile.binds().entries.firstOrNull {
            it.value.kind == kind && it.value.value == value && it.value.presses() == n
        } ?: return false
        fire(hit.key)
        return true
    }

    /* -------------------------------------------------------- touch zones */

    fun zones(): List<TouchZone> = profile.zoneList()

    fun addZone() {
        profile.zoneList().add(TouchZone(action = "", fingers = 2, taps = 2, x = 0.62f, y = 0.30f))
        ProfileStore.persist(); onZones?.invoke(); onChanged?.invoke()
    }

    fun removeZone(i: Int) {
        val l = profile.zoneList()
        if (i !in l.indices) return
        l.removeAt(i)
        ProfileStore.persist(); onZones?.invoke(); onChanged?.invoke()
    }

    fun setZoneAction(i: Int, action: String) {
        val z = profile.zoneList().getOrNull(i) ?: return
        z.action = action
        ProfileStore.persist(); onZones?.invoke(); onChanged?.invoke()
    }

    fun cycleZoneFingers(i: Int) {
        val z = profile.zoneList().getOrNull(i) ?: return
        z.fingers = if (z.fingers >= 4) 1 else z.fingers + 1
        ProfileStore.persist(); onZones?.invoke(); onChanged?.invoke()
    }

    fun cycleZoneTaps(i: Int) {
        val z = profile.zoneList().getOrNull(i) ?: return
        z.taps = if (z.taps >= 5) 1 else z.taps + 1
        ProfileStore.persist(); onZones?.invoke(); onChanged?.invoke()
    }

    fun moveZone(i: Int, x: Float, y: Float) {
        val z = profile.zoneList().getOrNull(i) ?: return
        z.x = x; z.y = y
        ProfileStore.persist()
    }

    fun fireZone(i: Int) {
        val z = profile.zoneList().getOrNull(i) ?: return
        if (z.action.isNotEmpty()) fire(z.action)
    }

    /* ------------------------------------------------------------- labels */

    fun actionLabel(id: String): String = when (id) {
        "" -> "UNSET"
        "TOGGLE_OVERLAY" -> "Show / hide panel"
        "PANIC" -> "Panic · all off"
        "STREAMER" -> "Streamer mode"
        else -> ModuleRegistry.byId[id]?.label ?: id
    }

    fun actions(): List<String> =
        listOf("STREAMER", "TOGGLE_OVERLAY", "PANIC") + ModuleRegistry.modules.map { it.id }

    fun resetProfile() {
        ProfileStore.reset(profile.id)
        profile = ProfileStore.get(profile.id)
        onZones?.invoke()
        onChanged?.invoke()
    }
}
