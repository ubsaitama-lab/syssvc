// MOVE family. Speed/jump write the local transform deltas; fly/air keep a
// vertical hold while enabled; teleport is a one-shot onto the marker.
#include "../engine.hpp"

static bool g_fly = false, g_air = false;
static float g_hold_y = 0.f;

static void speed_set(int v) { g_val_move_speed = v; }
static void jump_set(int v)  { g_val_move_jump = v; }
static void crouch_set(int v){ g_val_move_crouch = v; }
static void prone_set(int v) { g_val_move_prone = v; }
static void swim_set(int v)  { g_val_move_swim = v; }
static void slide_set(int v) { g_val_move_slide = v; }

static void fly_on()  { g_fly = true; }
static void fly_off() { g_fly = false; }
static void fly_tick() {
    if (!g_fly || !g_world.local) return;
    uintptr_t tr = rd<uintptr_t>(g_world.local + 0x8);
    if (!mapped(tr)) return;
    float y = rdf(tr + 0x38 + 4);
    if (g_hold_y <= 0.f) g_hold_y = y;
    g_hold_y += 0.04f * static_cast<float>(g_val_move_speed);
    wrf(tr + 0x38 + 4, g_hold_y);
}

static void air_on()  { g_air = true; }
static void air_off() { g_air = false; }
static void air_tick() {
    if (!g_air || !g_world.local) return;
    uintptr_t tr = rd<uintptr_t>(g_world.local + 0x8);
    if (!mapped(tr)) return;
    float y = rdf(tr + 0x38 + 4);
    wrf(tr + 0x38 + 4, y + 0.02f);
}

static void sprint_on()  {}
static void sprint_off() {}

static void teleport_run() {
    if (!g_world.local) return;
    Entity t{};
    if (!world_best_target(0.f, t)) return;
    uintptr_t tr = rd<uintptr_t>(g_world.local + 0x8);
    if (!mapped(tr)) return;
    wrf(tr + 0x38, t.pos.x);
    wrf(tr + 0x38 + 4, t.pos.y + 0.5f);
    wrf(tr + 0x38 + 8, t.pos.z);
}

extern void units_link_move() {
    unit_register({"move_speed",  Kind::Slider, nullptr, nullptr, speed_set, nullptr, nullptr, false});
    unit_register({"move_sprint", Kind::Toggle, sprint_on, sprint_off, nullptr, nullptr, nullptr, false});
    unit_register({"move_air",    Kind::Toggle, air_on, air_off, nullptr, air_tick, nullptr, false});
    unit_register({"move_fly",    Kind::Toggle, fly_on, fly_off, nullptr, fly_tick, nullptr, false});
    unit_register({"move_jump",   Kind::Slider, nullptr, nullptr, jump_set, nullptr, nullptr, false});
    unit_register({"move_crouch", Kind::Slider, nullptr, nullptr, crouch_set, nullptr, nullptr, false});
    unit_register({"move_prone",  Kind::Slider, nullptr, nullptr, prone_set, nullptr, nullptr, false});
    unit_register({"move_swim",   Kind::Slider, nullptr, nullptr, swim_set, nullptr, nullptr, false});
    unit_register({"move_slide",  Kind::Slider, nullptr, nullptr, slide_set, nullptr, nullptr, false});
    unit_register({"move_teleport", Kind::Action, nullptr, nullptr, nullptr, nullptr, teleport_run, false});
}
