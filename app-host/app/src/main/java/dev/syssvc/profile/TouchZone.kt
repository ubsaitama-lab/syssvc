package dev.syssvc.profile

/** One on-screen hotspot: N fingers landing together M times fires `action`. */
data class TouchZone(
    var action: String = "",
    var fingers: Int = 2,
    var taps: Int = 2,
    var x: Float = 0.62f,
    var y: Float = 0.30f,
    var size: Int = 92,
    var enabled: Boolean = true
)
