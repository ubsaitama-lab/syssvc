package dev.syssvc.force

/**
 * Registry id -> daemon frame. One table, all 74 rows.
 *
 * The switch itself still lives in the profile (KeymapEngine writes it), so this
 * is a pure translation layer: no UI file changes, no second state to drift.
 */
object CommandMap {

    /** id -> frame stem. Kinds decide the suffix. */
    private val BASE: Map<String, String> = mapOf(
        "aim.master" to "AIM", "aim.legit" to "AIM_LEGIT", "aim.rage" to "AIM_RAGE",
        "aim.ai" to "AIM_AI", "aim.silent" to "AIM_SILENT", "aim.magic" to "AIM_MAGIC",
        "aim.drag" to "AIM_DRAG", "aim.fov" to "FOV", "aim.smooth" to "SMOOTH",
        "aim.bone" to "BONE",

        "esp.boxes" to "ESP", "esp.skeleton" to "ESP_SKEL", "esp.names" to "ESP_NAME",
        "esp.health" to "ESP_HP", "esp.distance" to "ESP_DIST", "esp.weapon" to "ESP_WEAPON",
        "esp.snap" to "ESP_SNAP", "esp.radar" to "ESP_RADAR", "esp.loot" to "ESP_LOOT",
        "esp.vehicle" to "ESP_VEH",

        "fight.god" to "GOD", "fight.hp" to "HP_MULT", "fight.dmg" to "DMG_MULT",
        "fight.headshot" to "ALWAYS_HS", "fight.dr" to "DMG_RED", "fight.revive" to "REVIVE",
        "fight.fall" to "NO_FALL", "fight.regen" to "REGEN", "fight.knock" to "NO_KNOCK",
        "fight.armor" to "ARMOR_IGN",

        "move.speed" to "SPEED", "move.sprint" to "SPRINT", "move.air" to "WALK_AIR",
        "move.fly" to "FLY", "move.jump" to "JUMP", "move.crouch" to "CROUCH",
        "move.prone" to "PRONE", "move.swim" to "SWIM", "move.slide" to "SLIDE",
        "move.teleport" to "TELEPORT",

        "wpn.recoil" to "NO_RECOIL", "wpn.spread" to "NO_SPREAD", "wpn.fast" to "FAST_FIRE",
        "wpn.reload" to "NO_RELOAD", "wpn.ammo" to "INF_AMMO", "wpn.mag" to "MAG",
        "wpn.bspeed" to "BSPEED", "wpn.pen" to "PEN", "wpn.frate" to "FRATE",
        "wpn.swap" to "SWAP", "wpn.flash" to "NO_FLASH", "wpn.zoom" to "ZOOM",

        "ban.noreason" to "BAN_NR", "ban.kick" to "BAN_KICK", "ban.spectate" to "BAN_SPEC",
        "ban.info" to "BAN_INFO", "ban.mute" to "BAN_MUTE", "ban.report" to "BAN_REPORT",

        "loot.esp" to "LOOT_ESP", "loot.drop" to "LOOT_DROP", "loot.rarity" to "LOOT_RAR",
        "loot.radius" to "LOOT_RAD", "loot.item" to "LOOT_ITEM",

        "misc.streamer" to "STREAMER",

        "net.spoof" to "NET_SPOOF", "net.ping" to "NET_PING", "net.lag" to "NET_LAG",
        "net.delay" to "NET_DELAY", "net.desync" to "NET_DESYNC",

        "veh.speed" to "VEH_SPEED", "veh.fly" to "VEH_FLY", "veh.damage" to "VEH_GOD",
        "veh.spawn" to "VEH_SPAWN", "veh.nuke" to "NUKE"
    )

    fun toggle(id: String, on: Boolean): String? = BASE[id]?.let { "$it ${if (on) 1 else 0}" }
    fun value(id: String, v: Int): String? = BASE[id]?.let { "$it $v" }
    fun action(id: String): String? = BASE[id]

    fun known(id: String): Boolean = BASE.containsKey(id)
    val ids: Set<String> get() = BASE.keys

    /**
     * Prefs-driven frame: one generic SET line the daemon parses.
     * Booleans normalise to 1/0, numbers pass through, junk falls back to 0.
     */
    fun command(key: String, sp: android.content.SharedPreferences): String? {
        val stem = BASE[key] ?: return null
        val v = if (sp.contains(key)) sp.all[key] else null
        val num = when (v) {
            is Boolean -> if (v) 1 else 0
            is Int -> v
            is Long -> v.toInt()
            is Float -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }
        return "SET $stem $num"
    }
}
