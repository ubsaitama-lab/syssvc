#include "engine.hpp"
#include "layout.hpp"
#include <unordered_map>
#include <mutex>
#include <cstdio>
#include <cstring>
#include <ctime>

World g_world;

int g_val_aim_fov = 32, g_val_aim_smooth = 12, g_val_aim_bone = 0;
int g_val_fight_hp = 4, g_val_fight_dmg = 3, g_val_fight_dr = 60, g_val_fight_regen = 35;
int g_val_move_speed = 3, g_val_move_jump = 3, g_val_move_crouch = 2, g_val_move_prone = 2;
int g_val_move_swim = 4, g_val_move_slide = 3;
int g_val_wpn_mag = 40, g_val_wpn_bspeed = 4, g_val_wpn_pen = 3, g_val_wpn_rate = 6, g_val_wpn_zoom = 8;
int g_val_loot_radius = 8, g_val_loot_dist = 120;
int g_val_net_delay = 120, g_val_net_desync = 40;
int g_val_veh_speed = 4, g_val_veh_nuke = 60;

static std::unordered_map<std::string, Unit> g_units;
static std::mutex g_mu;

void unit_register(const Unit& u) {
    std::lock_guard<std::mutex> lk(g_mu);
    g_units[u.id] = u;
}

Unit* unit_find(const char* id) {
    auto it = g_units.find(id);
    return it == g_units.end() ? nullptr : &it->second;
}

// ---------------------------------------------------------------- world

static uintptr_t match_game() {
    if (!il2::ready()) return 0;
    uintptr_t block = il2::facade_field(0);
    uintptr_t static_base = rd<uintptr_t>(block - off::FACADE_CURRENT_GAME);
    if (!static_base) return 0;
    return rd<uintptr_t>(static_base + off::FACADE_CURRENT_MATCH);
}

static void walk_entities(World& w) {
    uintptr_t dict = rd<uintptr_t>(w.match + off::MATCH_REPL_ENTITIES);
    if (!mapped(dict)) return;
    int count = rd<int>(dict + dict::COUNT);
    if (count <= 0 || count > 512) return;
    uintptr_t entries = rd<uintptr_t>(dict + dict::ENTRIES);
    if (!mapped(entries)) return;

    for (int i = 0; i < count; ++i) {
        uintptr_t e = entries + static_cast<size_t>(i) * dict::ENTRY_STRIDE;
        int hash = rd<int>(e + dict::E_HASH);
        if (hash < 0) continue;
        uintptr_t ent = rd<uintptr_t>(e + dict::E_VALUE);
        if (!mapped(ent)) continue;
        if (ent == w.local) continue;

        // Player subclass gate: AttackableEntity sits at the same base
        bool dead = rdb(ent + off::ATK_IS_DEAD_BACK);

        Entity out{};
        out.addr = ent;
        out.id   = rd<uint32_t>(e + dict::E_KEY);
        out.dead = dead;

        uintptr_t tr = rd<uintptr_t>(ent + unity::CAM_TRANSFORM);
        if (mapped(tr)) {
            out.pos.x = rdf(tr + unity::TR_POS);
            out.pos.y = rdf(tr + unity::TR_POS + 4);
            out.pos.z = rdf(tr + unity::TR_POS + 8);
            out.head = out.pos;
            out.head.y += 1.62f;
        }

        float dx = out.pos.x - w.local_pos.x;
        float dy = out.pos.y - w.local_pos.y;
        float dz = out.pos.z - w.local_pos.z;
        out.dist = std::sqrt(dx * dx + dy * dy + dz * dz);
        if (out.dist > 600.f) continue;
        w.enemies.push_back(out);
    }
}

void engine_refresh_world() {
    World w{};
    w.stamp = static_cast<uint64_t>(clock());
    w.match = match_game();
    if (w.match) {
        w.camera = rd<uintptr_t>(w.match + off::MATCH_CAMERA_MGR);
        if (w.camera) w.cam_fov = rdf(w.camera + off::CAM_FOV_A);

        // local player = replication entity whose IsLocalEntity is true
        uintptr_t dict = rd<uintptr_t>(w.match + off::MATCH_REPL_ENTITIES);
        if (mapped(dict)) {
            int count = rd<int>(dict + dict::COUNT);
            uintptr_t entries = rd<uintptr_t>(dict + dict::ENTRIES);
            if (count > 0 && count < 512 && mapped(entries)) {
                for (int i = 0; i < count; ++i) {
                    uintptr_t e = entries + static_cast<size_t>(i) * dict::ENTRY_STRIDE;
                    if (rd<int>(e + dict::E_HASH) < 0) continue;
                    uintptr_t ent = rd<uintptr_t>(e + dict::E_VALUE);
                    if (mapped(ent) && rdb(ent + plr::IS_LOCAL)) { w.local = ent; break; }
                }
            }
        }
        if (w.local) {
            uintptr_t tr = rd<uintptr_t>(w.local + unity::CAM_TRANSFORM);
            if (mapped(tr)) {
                w.local_pos.x = rdf(tr + unity::TR_POS);
                w.local_pos.y = rdf(tr + unity::TR_POS + 4);
                w.local_pos.z = rdf(tr + unity::TR_POS + 8);
            }
        }
        if (w.camera) {
            uintptr_t ctr = rd<uintptr_t>(w.camera + unity::CAM_TRANSFORM);
            if (mapped(ctr)) {
                w.cam_pos.x = rdf(ctr + unity::TR_POS);
                w.cam_pos.y = rdf(ctr + unity::TR_POS + 4);
                w.cam_pos.z = rdf(ctr + unity::TR_POS + 8);
            }
        }
        walk_entities(w);
    }
    g_world = std::move(w);
}

// --------------------------------------------------------------- targeting

static float angle_to(const Vec3& from, const Vec3& to) {
    float dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
    float flat = std::sqrt(dx * dx + dz * dz);
    return std::atan2(std::sqrt(flat * flat + dy * dy), 1.f) * 180.f / 3.14159265f;
}

bool world_best_target(float fov_deg, Entity& out) {
    bool found = false;
    float best = fov_deg > 0.f ? fov_deg : 1e9f;
    for (const auto& e : g_world.enemies) {
        if (e.dead || !e.addr) continue;
        float a = angle_to(g_world.cam_pos, e.head);
        if (a < best) { best = a; out = e; found = true; }
    }
    return found;
}

void aim_write_angles(const Entity& e, float smoothing, int bone) {
    if (!g_world.camera) return;
    uintptr_t ctr = rd<uintptr_t>(g_world.camera + unity::CAM_TRANSFORM);
    if (!mapped(ctr)) return;

    const Vec3& src = g_world.cam_pos;
    Vec3 tgt = e.head;
    switch (bone) {
        case 1: tgt.y = e.pos.y + 1.52f; break; // neck
        case 2: tgt.y = e.pos.y + 1.30f; break; // chest
        case 3: tgt.y = e.pos.y + 1.02f; break; // hips
        default: break;                        // head
    }

    float dx = tgt.x - src.x, dy = tgt.y - src.y, dz = tgt.z - src.z;
    float flat = std::sqrt(dx * dx + dz * dz);
    float pitch = -std::atan2(dy, flat) * 180.f / 3.14159265f;
    float yaw = std::atan2(dx, dz) * 180.f / 3.14159265f;

    float t = smoothing <= 0.f ? 1.f : smoothing / 100.f;
    float cp = rdf(ctr + unity::TR_ROT);
    float cy = rdf(ctr + unity::TR_ROT + 8);
    float np = cp + (pitch - cp) * t;
    float ny = cy + (yaw - cy) * t;

    wrf(ctr + unity::TR_ROT, np);
    wrf(ctr + unity::TR_ROT + 8, ny);
}

// ----------------------------------------------------------------- dispatch

extern void units_link();
extern "C" void bypass_client_boot();
extern "C" void bypass_server_boot();

void engine_apply_all_on_boot() {
    // bypass layers first: they must be in place before the first tick
    bypass_client_boot();
    bypass_server_boot();
    units_link();
    for (auto& [id, u] : g_units)
        if (u.on && u.enable) u.enable();
}

extern "C" void engine_tick() {
    engine_refresh_world();
    for (auto& [id, u] : g_units)
        if (u.on && u.tick) u.tick();
}

extern "C" void engine_toggle(const char* id, bool on) {
    Unit* u = unit_find(id);
    if (!u) return;
    u->on = on;
    if (on) { if (u->enable) u->enable(); }
    else    { if (u->disable) u->disable(); }
}

extern "C" void engine_set(const char* id, int v) {
    Unit* u = unit_find(id);
    if (!u) return;
    if (u->set) u->set(v);
}

extern "C" void engine_run(const char* id) {
    Unit* u = unit_find(id);
    if (u && u->run) u->run();
}
