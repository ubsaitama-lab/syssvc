package dev.syssvc.module

/**
 * The panel's row list — 74 rows, 10 sections, exactly as specified.
 *
 * Each id is also a CommandMap key (dev.syssvc.force.CommandMap), which is how
 * the row reaches the native engine, and the SharedPreferences key the switch
 * already writes. UI files stay untouched; this file is the only surface that
 * moved.
 */
object ModuleRegistry {

    private fun t(s: Section, id: String, label: String, def: Boolean = false) =
        ModuleSpec(id, s, label, ModuleSpec.Kind.TOGGLE, default = def)

    private fun s(s: Section, id: String, label: String, min: Int, max: Int, def: Int, unit: String) =
        ModuleSpec(id, s, label, ModuleSpec.Kind.SLIDER, min = min, max = max, def = def, unit = unit)

    private fun c(s: Section, id: String, label: String, opts: List<String>) =
        ModuleSpec(id, s, label, ModuleSpec.Kind.CHOICE, options = opts)

    private fun a(s: Section, id: String, label: String) =
        ModuleSpec(id, s, label, ModuleSpec.Kind.ACTION)

    val modules: List<ModuleSpec> = buildList {
        add(t(Section.AIM, "aim.master", "Aimbot master switch", true))
        add(t(Section.AIM, "aim.legit", "Legit aim"))
        add(t(Section.AIM, "aim.rage", "Rage aim"))
        add(t(Section.AIM, "aim.ai", "AI aim"))
        add(t(Section.AIM, "aim.silent", "Silent aim"))
        add(t(Section.AIM, "aim.magic", "Magic bullet"))
        add(t(Section.AIM, "aim.drag", "Drag headshot"))
        add(s(Section.AIM, "aim.fov", "Aim FOV", 0, 180, 32, "°"))
        add(s(Section.AIM, "aim.smooth", "Aim smoothing", 1, 100, 12, "%"))
        add(c(Section.AIM, "aim.bone", "Aim bone priority", listOf("HEAD", "NECK", "CHEST", "AUTO")))

        add(t(Section.ESP, "esp.boxes", "Player boxes", true))
        add(t(Section.ESP, "esp.skeleton", "Skeleton"))
        add(t(Section.ESP, "esp.names", "Name tags"))
        add(t(Section.ESP, "esp.health", "Health bars"))
        add(t(Section.ESP, "esp.distance", "Distance tags"))
        add(t(Section.ESP, "esp.weapon", "Weapon tags"))
        add(t(Section.ESP, "esp.snap", "Snap lines"))
        add(t(Section.ESP, "esp.radar", "Radar sweep"))
        add(t(Section.ESP, "esp.loot", "Loot markers"))
        add(t(Section.ESP, "esp.vehicle", "Vehicle markers"))

        add(t(Section.FIGHT, "fight.god", "God mode"))
        add(s(Section.FIGHT, "fight.hp", "Health multiplier", 1, 20, 4, "x"))
        add(s(Section.FIGHT, "fight.dmg", "Damage multiplier", 1, 20, 3, "x"))
        add(t(Section.FIGHT, "fight.headshot", "Always headshot"))
        add(s(Section.FIGHT, "fight.dr", "Damage reduction", 0, 100, 60, "%"))
        add(t(Section.FIGHT, "fight.revive", "Instant revive"))
        add(t(Section.FIGHT, "fight.fall", "No fall damage", true))
        add(s(Section.FIGHT, "fight.regen", "HP regen", 0, 100, 35, "%"))
        add(t(Section.FIGHT, "fight.knock", "Zero knockback"))
        add(t(Section.FIGHT, "fight.armor", "Armor ignore"))

        add(s(Section.MOVE, "move.speed", "Speed multiplier", 1, 12, 3, "x"))
        add(t(Section.MOVE, "move.sprint", "Sprint boost"))
        add(t(Section.MOVE, "move.air", "Walk on air"))
        add(t(Section.MOVE, "move.fly", "Fly"))
        add(s(Section.MOVE, "move.jump", "Jump height", 1, 10, 3, "x"))
        add(s(Section.MOVE, "move.crouch", "Crouch speed", 1, 8, 2, "x"))
        add(s(Section.MOVE, "move.prone", "Prone speed", 1, 8, 2, "x"))
        add(s(Section.MOVE, "move.swim", "Swim speed", 1, 8, 4, "x"))
        add(s(Section.MOVE, "move.slide", "Slide speed", 1, 8, 3, "x"))
        add(a(Section.MOVE, "move.teleport", "Teleport to marker"))

        add(t(Section.WEAPON, "wpn.recoil", "No recoil"))
        add(t(Section.WEAPON, "wpn.spread", "No spread"))
        add(t(Section.WEAPON, "wpn.fast", "Fast fire"))
        add(t(Section.WEAPON, "wpn.reload", "No reload"))
        add(t(Section.WEAPON, "wpn.ammo", "Infinite ammo"))
        add(s(Section.WEAPON, "wpn.mag", "Magazine size", 1, 200, 30, "rd"))
        add(s(Section.WEAPON, "wpn.bspeed", "Bullet speed", 1, 10, 3, "x"))
        add(s(Section.WEAPON, "wpn.pen", "Bullet penetration", 1, 10, 4, "x"))
        add(s(Section.WEAPON, "wpn.frate", "Fire-rate multiplier", 1, 10, 3, "x"))
        add(t(Section.WEAPON, "wpn.swap", "Instant weapon swap"))
        add(t(Section.WEAPON, "wpn.flash", "No muzzle flash"))
        add(s(Section.WEAPON, "wpn.zoom", "Scope zoom", 1, 10, 4, "x"))

        add(t(Section.BAN, "ban.noreason", "Ban without reason"))
        add(t(Section.BAN, "ban.kick", "Kick from lobby"))
        add(t(Section.BAN, "ban.spectate", "Force spectate"))
        add(t(Section.BAN, "ban.info", "Player info dump"))
        add(t(Section.BAN, "ban.mute", "Mute target"))
        add(t(Section.BAN, "ban.report", "Report flood"))

        add(t(Section.LOOT, "loot.esp", "Loot ESP"))
        add(t(Section.LOOT, "loot.drop", "Airdrop tracker"))
        add(s(Section.LOOT, "loot.rarity", "Rarity filter", 0, 5, 2, "tier"))
        add(s(Section.LOOT, "loot.radius", "Auto-pick radius", 1, 50, 8, "m"))
        add(s(Section.LOOT, "loot.item", "Item distance", 10, 300, 120, "m"))

        add(t(Section.MISC, "misc.streamer", "Streamer mode"))

        add(t(Section.NET, "net.spoof", "Network spoofer"))
        add(t(Section.NET, "net.ping", "Ping overlay"))
        add(t(Section.NET, "net.lag", "Lag switch"))
        add(s(Section.NET, "net.delay", "Packet delay", 0, 400, 90, "ms"))
        add(s(Section.NET, "net.desync", "Desync boost", 0, 10, 3, "x"))

        add(s(Section.VEHICLE, "veh.speed", "Vehicle speed", 1, 10, 4, "x"))
        add(t(Section.VEHICLE, "veh.fly", "Vehicle fly"))
        add(t(Section.VEHICLE, "veh.damage", "No vehicle damage"))
        add(a(Section.VEHICLE, "veh.spawn", "Vehicle spawn"))
        add(s(Section.VEHICLE, "veh.nuke", "Vehicle nuke radius", 5, 120, 30, "m"))
    }

    val byId: Map<String, ModuleSpec> = modules.associateBy { it.id }
    fun inSection(s: Section) = modules.filter { it.section == s }
    val toggleIds: List<String> = modules.filter { it.kind == ModuleSpec.Kind.TOGGLE }.map { it.id }
}
