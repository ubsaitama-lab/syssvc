package dev.syssvc.host.profile

/** A named snapshot: which cheats were on, and at what value. */
data class Profile(val name: String, val entries: Map<String, Int>) {
    fun toLine() = "$name|" + entries.entries.joinToString(",") { "${it.key}:${it.value}" }

    companion object {
        fun fromLine(l: String): Profile? {
            val bar = l.indexOf('|')
            if (bar <= 0) return null
            val name = l.substring(0, bar)
            val map = l.substring(bar + 1).split(',').filter { it.contains(':') }
                .associate { it.substringBefore(':') to (it.substringAfter(':').toIntOrNull() ?: 0) }
            return Profile(name, map)
        }
    }
}
