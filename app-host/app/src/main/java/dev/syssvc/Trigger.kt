package dev.syssvc

/** A single input source that can fire a keymap action. */
data class Trigger(val kind: Kind, val value: String) {
    enum class Kind { TAP, HW, KEY, MOUSE, GESTURE }

    fun label(): String = when (kind) {
        Kind.TAP -> "${value}F TAP"
        Kind.HW -> value
        Kind.KEY -> value
        Kind.MOUSE -> "MOUSE$value"
        Kind.GESTURE -> "GESTURE"
    }
}