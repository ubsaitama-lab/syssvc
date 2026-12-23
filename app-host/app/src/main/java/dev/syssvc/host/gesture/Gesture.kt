package dev.syssvc.host.gesture

/** A tap sequence: [fingers] contacts, [taps] times, within [windowMs]. */
data class Gesture(val fingers: Int, val taps: Int, val windowMs: Int = 700) {
    val key: String get() = "$fingers-$taps"
    fun label() = "$fingers finger × $taps"

    companion object {
        /** Only 3 fingers and up count — a 2 finger tap is the game's, not ours. */
        const val MIN_FINGERS = 3
        fun parse(s: String): Gesture? {
            val p = s.split('-')
            if (p.size != 2) return null
            return Gesture(p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null)
        }
    }
}
