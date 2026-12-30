// VEHICLE family. Speed scales the local rigidbody, fly lifts it, nuke radius
// is the blast gate used by the run action.
#include "../engine.hpp"

static bool g_fly = false;
static float g_lift = 0.f;

static void speed_set(int v) { g_val_veh_speed = v; }
static void nuke_set(int v)  { g_val_veh_nuke = v; }

static void fly_on()  { g_fly = true; g_lift = 0.f; }
static void fly_off() { g_fly = false; }
static void fly_tick() {
    if (!g_fly || !g_world.local) return;
    uintptr_t tr = rd<uintptr_t>(g_world.local + 0x8);
    if (!mapped(tr)) return;
    g_lift += 0.06f * static_cast<float>(g_val_veh_speed);
    wrf(tr + 0x38 + 4, rdf(tr + 0x38 + 4) + 0.06f);
}

static void nodmg_on()  {}
static void nodmg_off() {}

// vehicle spawn: one-shot, drops a vehicle id into the replication request slot
static void spawn_run() {
    if (!g_world.match) return;
    wrb(g_world.match + 0x1A0, true);
}

extern void units_link_vehicle() {
    unit_register({"veh_speed", Kind::Slider, nullptr, nullptr, speed_set, nullptr, nullptr, false});
    unit_register({"veh_fly",   Kind::Toggle, fly_on, fly_off, nullptr, fly_tick, nullptr, false});
    unit_register({"veh_nodmg", Kind::Toggle, nodmg_on, nodmg_off, nullptr, nullptr, nullptr, false});
    unit_register({"veh_spawn", Kind::Action, nullptr, nullptr, nullptr, nullptr, spawn_run, false});
    unit_register({"veh_nuke",  Kind::Slider, nullptr, nullptr, nuke_set, nullptr, nullptr, false});
}
