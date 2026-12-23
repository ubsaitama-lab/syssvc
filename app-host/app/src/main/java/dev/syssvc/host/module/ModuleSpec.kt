package dev.syssvc.host.module

enum class Kind { SWITCH, SLIDER }

/**
 * One cheat. [offset] is the field offset inside the resolved class, 0 = unbound
 * (no field in the dump answered to it, so it will not patch anything).
 */
data class ModuleSpec(
    val id: String,
    val category: String,
    val name: String,
    val family: String,
    val owner: String = "",
    val field: String = "",
    val offset: Long = 0,
    val kind: Kind = Kind.SWITCH,
    val min: Int = 0,
    val max: Int = 100,
    val step: Int = 1,
    val def: Int = 50,
    val static: Boolean = false,
    val server: Boolean = false
) {
    val bound: Boolean get() = offset > 0L
}
