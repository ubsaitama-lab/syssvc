package dev.syssvc

/** A single input source that can fire a keymap action. */
data class Trigger(
    val kind: Kind,
    val value: String = "",
    val count: Int = 1,
    val fingers: Int = 0,
    val taps: Int = 0
) {
    enum class Kind { TAP, HW, KEY, MOUSE, GESTURE, TOUCH }

    /** Gson leaves count at 0 for old profiles — treat that as one press. */
    fun presses(): Int = if (count < 1) 1 else count

    fun label(): String = when (kind) {
        Kind.TOUCH -> "${fingers}F ×${taps}"
        Kind.GESTURE -> "GESTURE"
        Kind.TAP -> "${value}F TAP"
        else -> if (presses() > 1) "$value ×${presses()}" else value
    }
}
