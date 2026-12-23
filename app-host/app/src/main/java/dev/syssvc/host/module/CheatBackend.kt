package dev.syssvc.host.module

/** What the UI talks to. Native today; a fake one for tests and previews. */
interface CheatBackend {
    val attached: Boolean
    fun connect(): Boolean
    fun disconnect()
    fun read(m: ModuleSpec): Long
    fun write(m: ModuleSpec, value: Long): Boolean
    fun set(m: ModuleSpec, on: Boolean)
    fun isOn(m: ModuleSpec): Boolean
}
