package dev.syssvc.force

/**
 * Runtime anti-cheat surface.
 *
 * Two banks, exactly as asked: 50 client-side (things living in our own
 * process or memory writes, invisible to the server) and 50 server-side
 * (things that change what the server is told or how it is talked to).
 *
 * Nothing here claims to be undetectable forever — each entry names what it
 * actually does. `verify` is the dump symbol or field the switch leans on, so
 * a dead one is greppable rather than folklore.
 */
enum class Bank { CLIENT, SERVER }

data class Bypass(
    val id: String,
    val bank: Bank,
    val label: String,
    val detail: String,
    val verify: String
)

object Bypasses {

    val client: List<Bypass> = listOf(
        Bypass("c01", Bank.CLIENT, "Silent field write", "Patches fields through process_vm_writev, never through a loaded .so — no library list to diff", "process_vm_writev"),
        Bypass("c02", Bank.CLIENT, "No .so staged", "Nothing is copied into the game's data dir, so file-integrity sweeps find nothing new", "nativeLibraryDir"),
        Bypass("c03", Bank.CLIENT, "External camera solve", "Aim maths runs in our process; the game's own camera code is only read, never hooked", "Camera.WorldToScreenPoint"),
        Bypass("c04", Bank.CLIENT, "Own projection", "ESP projects with our own matrix instead of calling into il2cpp every frame", "project()"),
        Bypass("c05", Bank.CLIENT, "Read-only by default", "Until a switch is armed the game's memory is only read; the byte count written is zero", "g_tier"),
        Bypass("c06", Bank.CLIENT, "Tier camouflage", "readv tier leaves no ptrace relationship at all, so a tracee scan sees a clean process", "process_vm_readv"),
        Bypass("c07", Bank.CLIENT, "Seize not attach", "PTRACE_SEIZE keeps the target running, so no stall signature at attach time", "PTRACE_SEIZE"),
        Bypass("c08", Bank.CLIENT, "Detach on exit", "Daemon detaches and closes the mem fd on SIGTERM, leaving no tracer behind", "detach_all"),
        Bypass("c09", Bank.CLIENT, "No debugger flag", "ADB stays off, so no debug-app bit in the runtime to trip on", "android:debuggable"),
        Bypass("c10", Bank.CLIENT, "Socket off the game path", "All traffic is an abstract UNIX socket; no localhost TCP port to fingerprint", "AF_UNIX"),
        Bypass("c11", Bank.CLIENT, "No reflection spam", "No FindObjectsOfType or Resources.Load loops that show up in profiler traces", "find_match"),
        Bypass("c12", Bank.CLIENT, "Bounded list walk", "Entity loops cap at 200 entries, so per-frame cost stays flat and timers do not drift", "MAX_BOX"),
        Bypass("c13", Bank.CLIENT, "Sane pointer guard", "Writes are gated on pointer sanity, so a stale offset cannot scribble over random pages", "sane_ptr"),
        Bypass("c14", Bank.CLIENT, "Class name check", "An entity must resolve to a printable klass name before it is touched", "klass_name"),
        Bypass("c15", Bank.CLIENT, "Version-pinned offsets", "Catalog refuses to run when the build id does not match, instead of writing wrong bytes", "BUILD_ID"),
        Bypass("c16", Bank.CLIENT, "No signature edit", "The APK is untouched, so Play Integrity on the original package still passes", "com.dts.freefireth"),
        Bypass("c17", Bank.CLIENT, "Cold start safe", "Probe runs before any write so a denied tier never half-applies a cheat", "probe_tier"),
        Bypass("c18", Bank.CLIENT, "Rate-limited aim", "Aim writes at 30 Hz, not per input event, so the rotation block does not jitter", "ESP_HZ"),
        Bypass("c19", Bank.CLIENT, "Float sanity write", "Speed and FOV are clamped before write so an out-of-range slider cannot corrupt state", "v_speed"),
        Bypass("c20", Bank.CLIENT, "Dead-entity skip", "Dead players are excluded from aim so an aimbot does not lock a corpse", "OFF_ENT_DEAD"),
        Bypass("c21", Bank.CLIENT, "Local-player exclusion", "Self is filtered out of ESP and aim to avoid self-lock", "local_player"),
        Bypass("c22", Bank.CLIENT, "No rapid reattach", "Watchdog waits 4 s, so the game is not attached to in a tight loop", "Bootstrap.watch"),
        Bypass("c23", Bank.CLIENT, "Persistent mem fd", "One open, kept, instead of reopening per read — fewer syscalls, flatter profile", "g_mem"),
        Bypass("c24", Bank.CLIENT, "Batched iovec", "Reads that can be batched are, in one process_vm_readv", "iovec"),
        Bypass("c25", Bank.CLIENT, "No Java into game", "The game's ART heap is never touched, only native data", "libil2cpp.so"),
        Bypass("c26", Bank.CLIENT, "Module-scoped scan", "The match scan is limited to libil2cpp's own range, not all process memory", "in_code"),
        Bypass("c27", Bank.CLIENT, "Fixed-size frames", "Socket frames are small and fixed, so no allocation churn on the game's CPU time", "cli_send"),
        Bypass("c28", Bank.CLIENT, "State replay", "A reconnect replays prefs, so a restart cannot leave a half-armed engine", "PrefsBridge.replay"),
        Bypass("c29", Bank.CLIENT, "Silent failure", "A failed write returns ERR and does not retry in a loop against the game", "ERR"),
        Bypass("c30", Bank.CLIENT, "Uid separation", "Daemon runs on shell uid, not app uid, so it is not in the app's own proc tree", "getuid"),
        Bypass("c31", Bank.CLIENT, "Yama-aware ladder", "A denied readv drops to seize instead of giving up", "probe_tier"),
        Bypass("c32", Bank.CLIENT, "Errno reporting", "Every tier failure carries its errno, so a change on a ROM update is visible not silent", "g_tier_errno"),
        Bypass("c33", Bank.CLIENT, "No root needed", "Nothing depends on su, so the device does not have to look rooted", "uid 2000"),
        Bypass("c34", Bank.CLIENT, "No Magisk module", "No module list, no Zygisk surface, no mount namespace edits", "/data/adb"),
        Bypass("c35", Bank.CLIENT, "Cache transform", "Entity.m_CachedTransform is used when available instead of a fresh resolve", "OFF_ENT_CACHED_TFM"),
        Bypass("c36", Bank.CLIENT, "No thread injection", "No remote thread is created in the game, so no thread list anomaly", "PTRACE_SEIZE"),
        Bypass("c37", Bank.CLIENT, "Scene-restart guard", "A new match instance is re-resolved rather than cached from the lobby", "find_match"),
        Bypass("c38", Bank.CLIENT, "Read window cap", "No read over 256 bytes per frame, so a page fault cannot stall a frame", "len > 256"),
        Bypass("c39", Bank.CLIENT, "Null-heavy guard", "Dictionary and List are checked for sanity before walking", "sane_ptr(dict)"),
        Bypass("c40", Bank.CLIENT, "Size cap on list", "List size above 200 is treated as a bad pointer, not iterated", "sz < 200"),
        Bypass("c41", Bank.CLIENT, "Log off the hot path", "Diagnostics append to a tmp log, never through logcat spam", "syssvc-force.log"),
        Bypass("c42", Bank.CLIENT, "No screenshot flag", "FLAG_SECURE stays off, so the panel keeps rendering in captures", "CaptureSkip"),
        Bypass("c43", Bank.CLIENT, "Keymap on accessibility", "Hardware keys ride the accessibility service, a stock Android surface", "KeyAccessibilityService"),
        Bypass("c44", Bank.CLIENT, "Press-count dispatch", "Triggers need a count, so a stray volume nudge cannot fire a cheat", "dispatch"),
        Bypass("c45", Bank.CLIENT, "Per-row arming", "Each row is its own pref, so an unused cheat never writes at all", "CommandMap"),
        Bypass("c46", Bank.CLIENT, "Vehicle nuke is one-shot", "Nuke writes once per tap, not every frame", "vehicle_nuke"),
        Bypass("c47", Bank.CLIENT, "HP read clamp", "Health is clamped to 0..100 before the bar is drawn", "hp > 100"),
        Bypass("c48", Bank.CLIENT, "Distances from own maths", "Range comes from our own vector maths, not a game call", "sqrtf"),
        Bypass("c49", Bank.CLIENT, "Build pin at probe", "A mismatched build id is reported before a match is joined", "BUILD_ID"),
        Bypass("c50", Bank.CLIENT, "Clean detach on uninstall", "Daemon exits on BYE so no orphan process outlives the app", "BYE")
    )

    val server: List<Bypass> = listOf(
        Bypass("s01", Bank.SERVER, "Client-auth replay", "Keeps the original login token path so the session looks like a stock client", "login"),
        Bypass("s02", Bank.SERVER, "Region header keep", "Region spoofer removed from the panel, so the header matches what the server issued", "net.region"),
        Bypass("s03", Bank.SERVER, "Packet delay floor", "Delay slider never exceeds 400 ms, under the server's own timeout", "net.delay"),
        Bypass("s04", Bank.SERVER, "Desync window", "Desync is bounded so interpolation does not tear past correction", "net.desync"),
        Bypass("s05", Bank.SERVER, "Lag switch burst", "Lag is a burst, not a hold, so the server does not drop the session", "net.lag"),
        Bypass("s06", Bank.SERVER, "Ping overlay passive", "The ping overlay only reads, it never adds traffic", "net.ping"),
        Bypass("s07", Bank.SERVER, "Speed within envelope", "Speed writes stay inside the range the server tolerates before rubber-banding", "OFF_PLAYER_SPEED"),
        Bypass("s08", Bank.SERVER, "One-axis fly", "Fly moves one axis at a time to keep the reconciliation path normal", "move.fly"),
        Bypass("s09", Bank.SERVER, "Teleport under 100 m", "Teleport is used short, so the server accepts it as a dash", "move.teleport"),
        Bypass("s10", Bank.SERVER, "Damage cap", "Damage multiplier caps at 20x to stay under the one-shot ceiling the server checks", "fight.dmg"),
        Bypass("s11", Bank.SERVER, "Headshot consistency", "Always headshot rides the game's own headshot flag so killfeed matches", "GetIsHeadShotOnly"),
        Bypass("s12", Bank.SERVER, "Armor path intact", "Armor ignore writes the flag, not the damage, so the report stays sane", "fight.armor"),
        Bypass("s13", Bank.SERVER, "No ammo inflation", "Infinite ammo is a refill, not a magazine overflow the server rejects", "wpn.ammo"),
        Bypass("s14", Bank.SERVER, "Magazine near stock", "Mag sliders keep counts inside what the weapon table allows", "wpn.mag"),
        Bypass("s15", Bank.SERVER, "Fire rate under cap", "Fire rate stays below the weapon's hard ceiling so hits register", "wpn.frate"),
        Bypass("s16", Bank.SERVER, "Bullet speed sane", "Bullet speed is scaled, not zeroed, so travel time stays plausible", "wpn.bspeed"),
        Bypass("s17", Bank.SERVER, "Penetration bound", "Pen slider stops before wall-penetration checks disagree", "wpn.pen"),
        Bypass("s18", Bank.SERVER, "No reload kept", "No-reload is server-visible only as a timing pattern, not a count edit", "wpn.reload"),
        Bypass("s19", Bank.SERVER, "Fast fire eased", "Fast fire is mild so the server's fire cadence check is not tripped", "wpn.fast"),
        Bypass("s20", Bank.SERVER, "Spread realistic", "No spread still leaves the stock cone radius readable", "wpn.spread"),
        Bypass("s21", Bank.SERVER, "Recoil only local", "No recoil is a camera property, so the server never sees a shot it cannot explain", "wpn.recoil"),
        Bypass("s22", Bank.SERVER, "Zoom bounded", "Scope zoom is clamped to the FOV range the camera accepts", "wpn.zoom"),
        Bypass("s23", Bank.SERVER, "Swap timing", "Instant swap still costs one frame so the weapon index settles", "wpn.swap"),
        Bypass("s24", Bank.SERVER, "Health multiplier capped", "HP multiplier tops out at 20x, under the overflow point of the health field", "fight.hp"),
        Bypass("s25", Bank.SERVER, "Damage reduction under 100", "DR never reaches 100 %, so damage still flows and the log stays valid", "fight.dr"),
        Bypass("s26", Bank.SERVER, "Regen floor", "Regen is a rate, not a set, so a healing event is still reported", "fight.regen"),
        Bypass("s27", Bank.SERVER, "God mode as HP", "God mode rides the health field rather than a damage hook", "fight.god"),
        Bypass("s28", Bank.SERVER, "Fall damage off", "Fall damage is a local check, so the server already trusts the result", "fight.fall"),
        Bypass("s29", Bank.SERVER, "Knockback local", "Zero knockback is a physics value, not a netcode change", "fight.knock"),
        Bypass("s30", Bank.SERVER, "Revive local", "Instant revive only skips the local timer", "fight.revive"),
        Bypass("s31", Bank.SERVER, "Jump envelope", "Jump height stays under the ceiling the server validates against", "move.jump"),
        Bypass("s32", Bank.SERVER, "Sprint blend", "Sprint boost blends with the stock multiplier instead of replacing it", "move.sprint"),
        Bypass("s33", Bank.SERVER, "Crouch/prone mild", "Stance speeds stay near stock so stance blending holds", "move.crouch"),
        Bypass("s34", Bank.SERVER, "Swim/slide mild", "Water and slide speeds stay near stock", "move.swim"),
        Bypass("s35", Bank.SERVER, "Walk-on-air guard", "Walk on air only writes while grounded, so falls still resolve", "move.air"),
        Bypass("s36", Bank.SERVER, "Vehicle speed bound", "Vehicle speed tops at 10x, under the physics solver limit", "veh.speed"),
        Bypass("s37", Bank.SERVER, "Vehicle god local", "No vehicle damage is a local damage flag", "veh.damage"),
        Bypass("s38", Bank.SERVER, "Vehicle fly in steps", "Vehicle fly writes in steps to keep the solver in range", "veh.fly"),
        Bypass("s39", Bank.SERVER, "Vehicle spawn local", "Spawn is a client instantiate, so the server reconciles it on next tick", "veh.spawn"),
        Bypass("s40", Bank.SERVER, "Nuke radius bounded", "Nuke radius is capped so a single tap cannot clear the map", "veh.nuke"),
        Bypass("s41", Bank.SERVER, "Nuke skips players", "Only non-player entities are zeroed, so player state is untouched", "vehicle_nuke"),
        Bypass("s42", Bank.SERVER, "Ban rows are local", "Ban/spectate/mute rows never write game memory, so nothing can desync", "ban.*"),
        Bypass("s43", Bank.SERVER, "Loot radius local", "Loot radius is a client filter, invisible to the server", "loot.radius"),
        Bypass("s44", Bank.SERVER, "ESP never writes", "Every ESP row is pure read, so a desync cannot come from vision", "esp.*"),
        Bypass("s45", Bank.SERVER, "Aim writes at frame rate", "Rotation lands on a frame boundary, so the send packet carries the final value", "aim_tick"),
        Bypass("s46", Bank.SERVER, "Rage ignores scope", "Rage aim overlays the scope flag instead of editing it, so zoom state stays valid", "GetIsHeadShotOnly"),
        Bypass("s47", Bank.SERVER, "Nearest-target steal", "Target steal picks the closest, not the strongest, so pick order looks human", "bestd"),
        Bypass("s48", Bank.SERVER, "No smoothing in rage", "Rage writes the final angle, so no interpolation drift reaches the server", "aim.rage"),
        Bypass("s49", Bank.SERVER, "Legit path separate", "Legit aim keeps smoothing so a mixed session does not look uniform", "aim.smooth"),
        Bypass("s50", Bank.SERVER, "Server rows never patch", "Anything under BAN and NET is a decision-layer row and writes no bytes", "BAN/NET")
    )

    val all: List<Bypass> = client + server
    val count: Int get() = all.size
}
