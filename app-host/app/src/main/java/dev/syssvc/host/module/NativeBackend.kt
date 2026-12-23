package dev.syssvc.host.module

/** Talks to the agent inside Free Fire over the abstract socket. */
class NativeBackend : CheatBackend {
    private external fun nativeConnect(): Boolean
    private external fun nativeDisconnect()
    private external fun nativeAttached(): Boolean
    private external fun nativePing(): Boolean
    private external fun nativeRead(offset: Int): Long
    private external fun nativeWrite(offset: Int, value: Long): Boolean

    override val attached get() = runCatching { nativeAttached() }.getOrDefault(false)

    override fun connect() = runCatching { nativeConnect() }.getOrDefault(false)
    override fun disconnect() = runCatching { nativeDisconnect() }.let { }
    override fun read(m: ModuleSpec) = runCatching { nativeRead(m.offset.toInt()) }.getOrDefault(-1L)
    override fun write(m: ModuleSpec, value: Long) =
        runCatching { nativeWrite(m.offset.toInt(), value) }.getOrDefault(false)

    /** Keeping the original word is the point: a switch restores it on off. */
    private val saved = HashMap<String, Long>()

    override fun set(m: ModuleSpec, on: Boolean) {
        if (!m.bound) return
        if (on) {
            if (!saved.containsKey(m.id)) saved[m.id] = read(m)
            write(m, if (m.kind == Kind.SLIDER) m.def.toLong() else 1L)
        } else {
            saved.remove(m.id)?.let { write(m, it) }
        }
    }

    override fun isOn(m: ModuleSpec) = Prefs0.on(m.id)

    /** Reads the current word back; the row shows it live when attached. */
    fun peek(m: ModuleSpec): Long? = if (attached && m.bound) read(m) else null

    companion object {
        init { System.loadLibrary("native_bridge") }
    }
}

/** Bridge to Prefs without dragging Context in here. */
internal object Prefs0 {
    fun on(id: String) = dev.syssvc.host.Prefs.on(id)
}
