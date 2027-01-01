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
        add(t(Section.AIM, "rncj", "rncj", true))
        add(t(Section.AIM, "mtnk", "mtnk"))
        add(t(Section.AIM, "eqic", "eqic"))
        add(t(Section.AIM, "ikfx", "ikfx"))
        add(t(Section.AIM, "pqxh", "pqxh"))
        add(t(Section.AIM, "pjai", "pjai"))
        add(t(Section.AIM, "mufn", "mufn"))
        add(s(Section.AIM, "nekr", "nekr", 0, 180, 32, "°"))
        add(s(Section.AIM, "cryl", "cryl", 1, 100, 12, "%"))
        add(c(Section.AIM, "pbwj", "pbwj", listOf("HEAD", "NECK", "CHEST", "AUTO")))

        add(t(Section.ESP, "icmy", "icmy", true))
        add(t(Section.ESP, "qkib", "qkib"))
        add(t(Section.ESP, "xcay", "xcay"))
        add(t(Section.ESP, "tdjg", "tdjg"))
        add(t(Section.ESP, "pecp", "pecp"))
        add(t(Section.ESP, "tryc", "tryc"))
        add(t(Section.ESP, "vptm", "vptm"))
        add(t(Section.ESP, "oftq", "oftq"))
        add(t(Section.ESP, "edrb", "edrb"))
        add(t(Section.ESP, "cfeu", "cfeu"))

        add(t(Section.FIGHT, "pqud", "pqud"))
        add(s(Section.FIGHT, "rrid", "rrid", 1, 20, 4, "x"))
        add(s(Section.FIGHT, "ilhx", "ilhx", 1, 20, 3, "x"))
        add(t(Section.FIGHT, "gjar", "gjar"))
        add(s(Section.FIGHT, "fwgv", "fwgv", 0, 100, 60, "%"))
        add(t(Section.FIGHT, "duin", "duin"))
        add(t(Section.FIGHT, "ykus", "ykus", true))
        add(s(Section.FIGHT, "ohaz", "ohaz", 0, 100, 35, "%"))
        add(t(Section.FIGHT, "ewqg", "ewqg"))
        add(t(Section.FIGHT, "trwa", "trwa"))

        add(s(Section.MOVE, "uzxj", "uzxj", 1, 12, 3, "x"))
        add(t(Section.MOVE, "oiud", "oiud"))
        add(t(Section.MOVE, "fmpo", "fmpo"))
        add(t(Section.MOVE, "sgti", "sgti"))
        add(s(Section.MOVE, "sixb", "sixb", 1, 10, 3, "x"))
        add(s(Section.MOVE, "jstr", "jstr", 1, 8, 2, "x"))
        add(s(Section.MOVE, "ciyh", "ciyh", 1, 8, 2, "x"))
        add(s(Section.MOVE, "wgoe", "wgoe", 1, 8, 4, "x"))
        add(s(Section.MOVE, "rvpu", "rvpu", 1, 8, 3, "x"))
        add(a(Section.MOVE, "vnvh", "vnvh"))

        add(t(Section.WEAPON, "zrlp", "zrlp"))
        add(t(Section.WEAPON, "ntxk", "ntxk"))
        add(t(Section.WEAPON, "gaaa", "gaaa"))
        add(t(Section.WEAPON, "yvli", "yvli"))
        add(t(Section.WEAPON, "bjhr", "bjhr"))
        add(s(Section.WEAPON, "uqih", "uqih", 1, 200, 30, "rd"))
        add(s(Section.WEAPON, "esag", "esag", 1, 10, 3, "x"))
        add(s(Section.WEAPON, "cpjz", "cpjz", 1, 10, 4, "x"))
        add(s(Section.WEAPON, "cdcy", "cdcy", 1, 10, 3, "x"))
        add(t(Section.WEAPON, "chmk", "chmk"))
        add(t(Section.WEAPON, "utvf", "utvf"))
        add(s(Section.WEAPON, "fpvh", "fpvh", 1, 10, 4, "x"))

        add(t(Section.BAN, "cqte", "cqte"))
        add(t(Section.BAN, "ctvk", "ctvk"))
        add(t(Section.BAN, "tarr", "tarr"))
        add(t(Section.BAN, "kbek", "kbek"))
        add(t(Section.BAN, "wbcz", "wbcz"))
        add(t(Section.BAN, "vjpf", "vjpf"))

        add(t(Section.LOOT, "acli", "acli"))
        add(t(Section.LOOT, "lqyx", "lqyx"))
        add(s(Section.LOOT, "hwyp", "hwyp", 0, 5, 2, "tier"))
        add(s(Section.LOOT, "gsfg", "gsfg", 1, 50, 8, "m"))
        add(s(Section.LOOT, "tbcy", "tbcy", 10, 300, 120, "m"))

        add(t(Section.MISC, "xojj", "xojj"))

        add(t(Section.NET, "pbjj", "pbjj"))
        add(t(Section.NET, "xlsw", "xlsw"))
        add(t(Section.NET, "dnkk", "dnkk"))
        add(s(Section.NET, "ueer", "ueer", 0, 400, 90, "ms"))
        add(s(Section.NET, "erkt", "erkt", 0, 10, 3, "x"))

        add(s(Section.VEHICLE, "wkqj", "wkqj", 1, 10, 4, "x"))
        add(t(Section.VEHICLE, "rfpp", "rfpp"))
        add(t(Section.VEHICLE, "ancy", "ancy"))
        add(a(Section.VEHICLE, "kszg", "kszg"))
        add(s(Section.VEHICLE, "mupo", "mupo", 5, 120, 30, "m"))
    }

    val byId: Map<String, ModuleSpec> = modules.associateBy { it.id }
    fun inSection(s: Section) = modules.filter { it.section == s }
    val toggleIds: List<String> = modules.filter { it.kind == ModuleSpec.Kind.TOGGLE }.map { it.id }
}
