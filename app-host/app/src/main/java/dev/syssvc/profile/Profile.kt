package dev.syssvc.profile

import dev.syssvc.Trigger

data class Profile(
    val id: String,
    val label: String,
    var keymap: MutableMap<String, Trigger>? = mutableMapOf(),
    var states: MutableMap<String, Boolean> = mutableMapOf(),
    var values: MutableMap<String, Int> = mutableMapOf(),
    var choices: MutableMap<String, Int> = mutableMapOf(),
    var zones: MutableList<TouchZone>? = mutableListOf(),
    var accent: String = "#4FD2FF"
) {
    /** Gson leaves fields missing from old JSON null, so never touch keymap/zones directly. */
    fun binds(): MutableMap<String, Trigger> =
        keymap ?: mutableMapOf<String, Trigger>().also { keymap = it }

    fun zoneList(): MutableList<TouchZone> =
        zones ?: mutableListOf<TouchZone>().also { zones = it }
}
