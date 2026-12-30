// AIM family. Every unit reads the shared world snapshot from engine_tick.
// Rage is deliberately the fastest path: head bone, no FOV gate, no smoothing,
// fires on the same frame.
#include "../engine.hpp"

static float g_fov_saved = 0.f;
static bool  g_fov_have = false;
static float g_smooth_saved = 0.f;
static bool  g_smooth_have = false;
static int   g_bone_saved = 0;
static bool  g_bone_have = false;

// ---- master: opens/closes the whole aim stack
static void master_on()  { g_world.stamp = 0; }
static void master_off() {}
static void master_tick() { if (!g_world.camera) return; }

// ---- legit: smooth tracking inside FOV
static void legit_on()  { g_smooth_have = true; }
static void legit_off() {}
static void legit_tick() {
    if (!g_world.camera) return;
    Entity t{};
    if (!world_best_target(static_cast<float>(g_val_aim_fov), t)) return;
    aim_write_angles(t, static_cast<float>(g_val_aim_smooth), g_val_aim_bone);
}

// ---- rage: instant head snap, zero smoothing, scope ignored
static void rage_on()  { g_fov_have = false; }
static void rage_off() {}
static void rage_tick() {
    if (!g_world.camera) return;
    Entity t{};
    // fov 0 = no gate at all
    if (!world_best_target(0.f, t)) return;
    aim_write_angles(t, 0.f, 0); // head, no lerp
}

// ---- AI aim: weighted pick (closest angular, then closest range)
static void ai_on()  {}
static void ai_off() {}
static void ai_tick() {
    if (!g_world.camera) return;
    Entity best{};
    float best_score = 1e9f;
    for (const auto& e : g_world.enemies) {
        if (e.dead) continue;
        float dx = e.head.x - g_world.cam_pos.x;
        float dy = e.head.y - g_world.cam_pos.y;
        float dz = e.head.z - g_world.cam_pos.z;
        float ang = std::atan2(std::sqrt(dx * dx + dz * dz), dy) * 180.f / 3.14159f;
        if (ang > static_cast<float>(g_val_aim_fov)) continue;
        float score = ang * 0.7f + e.dist * 0.3f;
        if (score < best_score) { best_score = score; best = e; }
    }
    if (!best.addr) return;
    aim_write_angles(best, static_cast<float>(g_val_aim_smooth) * 0.5f, g_val_aim_bone);
}

// ---- silent: writes the angles only while the fire flag is up, so the view
// does not drag between shots
static void silent_on()  {}
static void silent_off() {}
static void silent_tick() {
    if (!g_world.local) return;
    if (!rdb(g_world.local + off::PLR_UGC_START_FIRING)) return;
    Entity t{};
    if (!world_best_target(0.f, t)) return;
    aim_write_angles(t, 0.f, 0);
}

// ---- magic bullet: rewrites the shot origin onto the target line
static void magic_on()  {}
static void magic_off() {}
static void magic_tick() {
    if (!g_world.local) return;
    if (!rdb(g_world.local + off::PLR_UGC_START_FIRING)) return;
    Entity t{};
    if (!world_best_target(0.f, t)) return;
    uintptr_t tr = rd<uintptr_t>(g_world.local + 0x8);
    if (!mapped(tr)) return;
    wrf(tr + 0x38, t.pos.x);
    wrf(tr + 0x38 + 8, t.pos.z);
}

// ---- drag headshot: snaps only on the fire edge, then leaves the stick alone
static bool g_drag_prev = false;
static void drag_on()  { g_drag_prev = false; }
static void drag_off() {}
static void drag_tick() {
    if (!g_world.local) return;
    bool firing = rdb(g_world.local + off::PLR_UGC_START_FIRING);
    bool edge = firing && !g_drag_prev;
    g_drag_prev = firing;
    if (!edge) return;
    Entity t{};
    if (!world_best_target(0.f, t)) return;
    aim_write_angles(t, 0.f, 0);
}

// ---- sliders
static void fov_set(int v)    { g_val_aim_fov = v; g_fov_have = true; (void)g_fov_saved; }
static void smooth_set(int v) { g_val_aim_smooth = v; g_smooth_have = true; (void)g_smooth_saved; }
static void bone_set(int v)   { g_val_aim_bone = v; g_bone_have = true; (void)g_bone_saved; }

extern void units_link_aim() {
    unit_register({"aim_master", Kind::Toggle, master_on, master_off, nullptr, master_tick, nullptr, true});
    unit_register({"aim_legit",  Kind::Toggle, legit_on,  legit_off,  nullptr, legit_tick,  nullptr, false});
    unit_register({"aim_rage",   Kind::Toggle, rage_on,   rage_off,   nullptr, rage_tick,   nullptr, false});
    unit_register({"aim_ai",     Kind::Toggle, ai_on,     ai_off,     nullptr, ai_tick,     nullptr, false});
    unit_register({"aim_silent", Kind::Toggle, silent_on, silent_off, nullptr, silent_tick, nullptr, false});
    unit_register({"aim_magic",  Kind::Toggle, magic_on,  magic_off,  nullptr, magic_tick,  nullptr, false});
    unit_register({"aim_drag",   Kind::Toggle, drag_on,   drag_off,   nullptr, drag_tick,   nullptr, false});
    unit_register({"aim_fov",    Kind::Slider, nullptr, nullptr, fov_set, nullptr, nullptr, false});
    unit_register({"aim_smooth", Kind::Slider, nullptr, nullptr, smooth_set, nullptr, nullptr, false});
    unit_register({"aim_bone",   Kind::Slider, nullptr, nullptr, bone_set, nullptr, nullptr, false});
}
