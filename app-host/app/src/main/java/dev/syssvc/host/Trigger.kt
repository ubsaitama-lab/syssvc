package dev.syssvc.host

import dev.syssvc.host.gesture.Gesture
import dev.syssvc.host.module.Kind
import dev.syssvc.host.module.ModuleRegistry
import dev.syssvc.host.module.NativeBackend

/** Bind string -> module. Both hardware keys and tap sequences arrive here. */
object Trigger {

    @Synchronized
    fun fire(bindKey: String, backend: NativeBackend) {
        val id = Prefs.bindGet(bindKey) ?: Prefs.gestureGet(bindKey) ?: return
        val m = ModuleRegistry.byId(id) ?: return
        val now = !Prefs.on(m.id)
        Prefs.setOn(m.id, now)
        if (m.kind == Kind.SWITCH) backend.set(m, now)
        val active = Prefs.active().toMutableSet().apply { if (now) add(m.id) else remove(m.id) }
        Prefs.setActive(active)
    }

    fun onTap(fingers: Int, taps: Int, backend: NativeBackend) {
        if (fingers < Gesture.MIN_FINGERS) return
        fire(Gesture(fingers, taps).key, backend)
    }
}
