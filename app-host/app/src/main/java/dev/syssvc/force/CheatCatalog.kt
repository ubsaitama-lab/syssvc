package dev.syssvc.force

/**
 * Every runtime value the engine uses, resolved from the pinned dump
 * (sha256 prefix 019aa99cd1a6f25d — Free Fire 1.132.1 / OB56).
 *
 * The native daemon carries the same numbers as #defines; these exist so the
 * Kotlin side can log, probe and sanity-check without a second source of truth.
 * Nothing here is a guess: each line names the dump row it came from.
 */
object CheatCatalog {

    const val BUILD_ID = "019aa99cd1a6f25d"
    const val PKG = "com.dts.freefireth"
    const val PKG_MAX = "com.dts.freefiremax"
    const val MODULE = "libil2cpp.so"

    /* ---- engine calls (script.json, live addresses) ---- */
    const val CAMERA_MAIN = 0x9ed5708L
    const val CAMERA_CURRENT = 0x30b7590L
    const val WORLD_TO_SCREEN = 0x9ed505cL
    const val WORLD_TO_VIEWPORT = 0x9ed5128L
    const val TRANSFORM_GET_POSITION = 0x3482e90L
    const val TRANSFORM_GET_ROTATION = 0x318e56cL
    const val TRANSFORM_GET_FORWARD = 0x9f0f5ecL
    const val TRANSFORM_SET_POSITION = 0x9f2557cL
    const val TRANSFORM_SET_ROTATION = 0x9f25754L
    const val COMPONENT_GET_TRANSFORM = 0x347621cL
    const val OBJECT_GET_NAME = 0x3c5dce0L
    const val BEHAVIOUR_GET_ENABLED = 0x9ee90bcL
    const val QUAT_LOOK_ROTATION = 0x7c17974L
    const val VECTOR3_DISTANCE = 0x9f0f1f0L
    const val GET_IS_HEADSHOT_ONLY = 0x7140ef4L
    const val CAMERA_GET_FOV = 0x9ed3dd0L
    const val CAMERA_GET_WORLD_TO_CAMERA = 0x9ed4db0L

    /* ---- object chain (dump.cs) ---- */
    const val OFF_MATCH_REPL_DICT = 0xC8L      // MatchGame.m_ReplicationEntitis
    const val OFF_MATCH_REPL_LIST = 0xD0L      // MatchGame.m_LReplicationEntitis
    const val OFF_LIST_ITEMS = 0x10L           // List<T>._items
    const val OFF_LIST_SIZE = 0x18L            // List<T>._size
    const val OFF_ENT_POS = 0x218L             // ReplicationEntity.position
    const val OFF_ENT_ROT = 0x220L             // ReplicationEntity.rotation
    const val OFF_ENT_SCALE = 0x228L           // ReplicationEntity.scale
    const val OFF_ENT_DEAD = 0x7CL             // AttackableEntity.AEPALDBECFK
    const val OFF_ENT_CACHED_TFM = 0x38L       // Entity.m_CachedTransform
    const val OFF_PLAYER_SPEED = 0x128L        // Player.Speed
    const val OFF_PLAYER_HP = 0xC4L            // Player.m_HPIntervalValue
    const val OFF_TFM_POS = 0x38L
    const val OFF_TFM_ROT = 0x44L

    /* ---- class hierarchy, for log assertions ---- */
    const val TDI_PLAYER = 34147
    const val TDI_ATTACKABLE = 34237
    const val TDI_COW_REPL = 34238
    const val TDI_ENTITY = 38840
    const val TDI_REPL_ENTITY = 38844

    /** Tier names in ladder order, index = tier number. */
    val TIERS = listOf(
        "vm_readv" to "batched process_vm_readv — no attach, no stop",
        "proc_mem" to "held /proc/<pid>/mem fd — cheap bursts",
        "seize" to "PTRACE_SEIZE — non-stopping, survives yama=2",
        "attach" to "PTRACE_ATTACH — last resort, briefly freezes the game"
    )

    fun tierName(t: Int): String = TIERS.getOrNull(t)?.first ?: "none"

    /** Human line for the console probe card. */
    fun explain(t: Int, errno: Int): String {
        val label = TIERS.getOrNull(t)?.second ?: "tier $t"
        return "$label — ${errnoText(errno)}"
    }

    private fun errnoText(e: Int): String = when (e) {
        0 -> "ok"
        1 -> "EPERM — permission denied"
        2 -> "ENOENT — no such pid/module"
        3 -> "ESRCH — process gone"
        5 -> "EIO — unreadable page"
        13 -> "EACCES — yama or selinux"
        else -> "errno $e"
    }
}
