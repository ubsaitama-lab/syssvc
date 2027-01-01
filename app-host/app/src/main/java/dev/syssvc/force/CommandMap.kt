package dev.syssvc.force

/**
 * Row code -> daemon opcode. One table, all 74 rows.
 *
 * Every id is a four-character code and nothing else; the readable cheat
 * name survives only in ModuleRegistry comments.
 */
object CommandMap {

    private val OP: Map<String, Int> = mapOf(
        "rncj" to 1,
        "mtnk" to 2,
        "eqic" to 3,
        "ikfx" to 4,
        "pqxh" to 5,
        "pjai" to 6,
        "mufn" to 7,
        "nekr" to 8,
        "cryl" to 9,
        "pbwj" to 10,
        "icmy" to 11,
        "qkib" to 12,
        "xcay" to 13,
        "tdjg" to 14,
        "pecp" to 15,
        "tryc" to 16,
        "vptm" to 17,
        "oftq" to 18,
        "edrb" to 19,
        "cfeu" to 20,
        "gjar" to 21,
        "fwgv" to 22,
        "duin" to 23,
        "ykus" to 24,
        "ohaz" to 25,
        "ewqg" to 26,
        "trwa" to 27,
        "uzxj" to 28,
        "oiud" to 29,
        "fmpo" to 30,
        "sgti" to 31,
        "sixb" to 32,
        "jstr" to 33,
        "ciyh" to 34,
        "wgoe" to 35,
        "rvpu" to 36,
        "vnvh" to 37,
        "zrlp" to 38,
        "ntxk" to 39,
        "gaaa" to 40,
        "yvli" to 41,
        "bjhr" to 42,
        "uqih" to 43,
        "esag" to 44,
        "cpjz" to 45,
        "cdcy" to 46,
        "chmk" to 47,
        "utvf" to 48,
        "fpvh" to 49,
        "acli" to 50,
        "lqyx" to 51,
        "hwyp" to 52,
        "gsfg" to 53,
        "tbcy" to 54,
        "xojj" to 55,
        "pbjj" to 56,
        "xlsw" to 57,
        "dnkk" to 58,
        "ueer" to 59,
        "erkt" to 60,
        "wkqj" to 61,
        "rfpp" to 62,
        "ancy" to 63,
        "kszg" to 64,
        "pqud" to 100,
        "rrid" to 101,
        "ilhx" to 102,
        "cqte" to 103,
        "ctvk" to 104,
        "tarr" to 105,
        "kbek" to 106,
        "wbcz" to 107,
        "vjpf" to 108,
        "mupo" to 109,
    )

    fun toggle(id: String, on: Boolean): String? = OP[id]?.let { "$it ${if (on) 1 else 0}" }
    fun value(id: String, v: Int): String? = OP[id]?.let { "$it $v" }
    fun action(id: String): String? = OP[id]?.let { "$it 1" }
    fun known(id: String): Boolean = OP.containsKey(id)
    val ids: Set<String> get() = OP.keys

    /** Pref-driven frame: the generic SET line the daemon parses. */
    fun command(key: String, sp: android.content.SharedPreferences): String? {
        val o = OP[key] ?: return null
        val v = if (sp.contains(key)) sp.all[key] else null
        val num = when (v) {
            is Boolean -> if (v) 1 else 0
            is Int -> v
            is Long -> v.toInt()
            is Float -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }
        return "SET $o $num"
    }
}
