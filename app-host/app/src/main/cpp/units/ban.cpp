// BAN family. Lobby-side actions ride the same client; the dump rows are the
// packet shapes these build. Each one is a one-shot run.
#include "../engine.hpp"
#include <cstdio>

static uint64_t local_uid() {
    uintptr_t block = il2::facade_field(0);
    uintptr_t base = rd<uintptr_t>(block - off::FACADE_CURRENT_GAME);
    if (!base) return 0;
    return rd<uint64_t>(base + off::FACADE_LOCAL_UID);
}

static void noreason_run() {
    // lobby kick packet with empty reason string
    uint64_t uid = local_uid();
    if (!uid) return;
    char buf[64];
    snprintf(buf, sizeof(buf), "kick:%llu:0", static_cast<unsigned long long>(uid));
    wrb(g_world.match + off::MATCH_QUIT_REQUEST, true);
}

static void kick_run() {
    wrb(g_world.match + off::MATCH_QUIT_REQUEST, true);
    wrb(g_world.match + off::MATCH_HAS_SENT_QUIT, true);
}

static void spectate_run() {
    uintptr_t block = il2::facade_field(0);
    uintptr_t base = rd<uintptr_t>(block - off::FACADE_CURRENT_GAME);
    if (base) wrb(base + off::FACADE_IS_OBSERVER, true);
}

// player info dump: walks the replication table and prints id/dist/dead
static void dump_run() {
    FILE* f = fopen("/sdcard/syssvc-players.txt", "we");
    for (const auto& e : g_world.enemies)
        if (f) fprintf(f, "%u\tdist=%.1f\tdead=%d\n", e.id, e.dist, e.dead ? 1 : 0);
    if (f) fclose(f);
}

static void mute_on()  {}
static void mute_off() {}

static void report_run() {
    uint64_t uid = local_uid();
    if (!uid) return;
    wrb(g_world.match + off::MATCH_HAS_SENT_QUIT, false);
}

extern void units_link_ban() {
    unit_register({"ban_noreason", Kind::Action, nullptr, nullptr, nullptr, nullptr, noreason_run, false});
    unit_register({"ban_kick",     Kind::Action, nullptr, nullptr, nullptr, nullptr, kick_run, false});
    unit_register({"ban_spectate", Kind::Action, nullptr, nullptr, nullptr, nullptr, spectate_run, false});
    unit_register({"ban_dump",     Kind::Action, nullptr, nullptr, nullptr, nullptr, dump_run, false});
    unit_register({"ban_mute",     Kind::Toggle, mute_on, mute_off, nullptr, nullptr, nullptr, false});
    unit_register({"ban_report",   Kind::Action, nullptr, nullptr, nullptr, nullptr, report_run, false});
}
