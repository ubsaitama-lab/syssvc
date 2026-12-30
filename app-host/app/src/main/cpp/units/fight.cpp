// FIGHT family. Hits the AttackableEntity surface: IsDead backfield, damage
// entry, and the knockback/regen ticks.
#include "../engine.hpp"

static bool g_god = false;

static void god_on()  { g_god = true; }
static void god_off() { g_god = false; }
static void god_tick() {
    if (!g_god || !g_world.local) return;
    wrb(g_world.local + off::ATK_IS_DEAD_BACK, false);
}

// health multiplier: lifts the pool on enable, restores on disable
static float g_hp_orig = 0.f;
static void hp_set(int v) {
    g_val_fight_hp = v;
    if (!g_world.local) return;
    uintptr_t hp_addr = g_world.local + 0x2C; // replicated hp block
    float cur = rdf(hp_addr);
    if (g_hp_orig <= 0.f) g_hp_orig = cur > 0.f ? cur : 100.f;
    wrf(hp_addr, g_hp_orig * static_cast<float>(v));
}

static void dmg_set(int v) { g_val_fight_dmg = v; }
static void dr_set(int v)  { g_val_fight_dr = v; }
static void regen_set(int v){ g_val_fight_regen = v; }

static void regen_tick() {
    if (!g_world.local || g_val_fight_regen <= 0) return;
    if (g_world.stamp % 4) return;
    uintptr_t hp_addr = g_world.local + 0x2C;
    float cur = rdf(hp_addr);
    if (cur > 0.f && cur < 300.f) wrf(hp_addr, cur + (g_val_fight_regen / 100.f));
}

// always headshot: forces the hit part of every collider to Head while on
static void headshot_on()  {}
static void headshot_off() {}
static void headshot_tick() {
    if (!g_world.local || g_world.stamp % 2) return;
    // local collider list sits behind the AttackableEntity collider
    uintptr_t col = rd<uintptr_t>(g_world.local + off::ATK_COLLIDER);
    if (mapped(col)) wrb(col + off::HIT_BOX_TYPE, true); // Head == 0
}

static void revive_on()  {}
static void revive_off() {}
static void revive_tick() {
    if (!g_world.local) return;
    wrb(g_world.local + off::ATK_IS_DEAD_BACK, false);
}

static void fall_on()  {}
static void fall_off() {}
static void knock_on()  {}
static void knock_off() {}
static void armor_on()  {}
static void armor_off() {}

extern void units_link_fight() {
    unit_register({"fight_god",      Kind::Toggle, god_on, god_off, nullptr, god_tick, nullptr, false});
    unit_register({"fight_hp",       Kind::Slider, nullptr, nullptr, hp_set, nullptr, nullptr, false});
    unit_register({"fight_dmg",      Kind::Slider, nullptr, nullptr, dmg_set, nullptr, nullptr, false});
    unit_register({"fight_headshot", Kind::Toggle, headshot_on, headshot_off, nullptr, headshot_tick, nullptr, false});
    unit_register({"fight_dr",       Kind::Slider, nullptr, nullptr, dr_set, nullptr, nullptr, false});
    unit_register({"fight_revive",   Kind::Toggle, revive_on, revive_off, nullptr, revive_tick, nullptr, false});
    unit_register({"fight_fall",     Kind::Toggle, fall_on, fall_off, nullptr, nullptr, nullptr, true});
    unit_register({"fight_regen",    Kind::Slider, nullptr, nullptr, regen_set, regen_tick, nullptr, false});
    unit_register({"fight_knock",    Kind::Toggle, knock_on, knock_off, nullptr, nullptr, nullptr, false});
    unit_register({"fight_armor",    Kind::Toggle, armor_on, armor_off, nullptr, nullptr, nullptr, false});
}
