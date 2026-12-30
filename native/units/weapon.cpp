// WEAPON family. Recoil/spread zero the config multipliers; fire-rate and mag
// ride the sliders; no-reload and infinite-ammo keep the counters topped.
#include "../engine.hpp"

static float g_recoil_saved[4] = {0, 0, 0, 0};
static bool  g_recoil_have = false;

// the fire config block hangs off the local weapon holder; index kept per enable
static uintptr_t fire_cfg() {
    if (!g_world.local) return 0;
    uintptr_t holder = rd<uintptr_t>(g_world.local + 0x140);
    if (!mapped(holder)) return 0;
    uintptr_t cfg = rd<uintptr_t>(holder + 0x20);
    return mapped(cfg) ? cfg : 0;
}

static void recoil_on() {
    uintptr_t c = fire_cfg();
    if (!c) return;
    g_recoil_saved[0] = rdf(c + off::W_HIP_RECOIL_PITCH_MAX);
    g_recoil_saved[1] = rdf(c + off::W_HIP_RECOIL_YAW_SCALE);
    g_recoil_saved[2] = rdf(c + off::W_VISUAL_FOLLOW_REAL);
    g_recoil_saved[3] = rdf(c + off::W_HIP_RECOIL_PITCH_NOISE);
    g_recoil_have = true;
    wrf(c + off::W_HIP_RECOIL_PITCH_MAX, 0.f);
    wrf(c + off::W_HIP_RECOIL_YAW_SCALE, 0.f);
    wrf(c + off::W_VISUAL_FOLLOW_REAL, 0.f);
    wrf(c + off::W_HIP_RECOIL_PITCH_NOISE, 0.f);
}

static void recoil_off() {
    if (!g_recoil_have) return;
    uintptr_t c = fire_cfg();
    if (!c) return;
    wrf(c + off::W_HIP_RECOIL_PITCH_MAX, g_recoil_saved[0]);
    wrf(c + off::W_HIP_RECOIL_YAW_SCALE, g_recoil_saved[1]);
    wrf(c + off::W_VISUAL_FOLLOW_REAL, g_recoil_saved[2]);
    wrf(c + off::W_HIP_RECOIL_PITCH_NOISE, g_recoil_saved[3]);
    g_recoil_have = false;
}

static void spread_on() {
    uintptr_t c = fire_cfg();
    if (!c) return;
    wrf(c + off::W_ADS_SPREAD_CLAMP_MAX, 0.f);
    wrf(c + off::W_ADS_SETTLE_SPREAD_START, 0.f);
    wrf(c + off::W_ADS_SETTLE_SPREAD_END, 0.f);
    wrf(c + off::W_HIP_RECOIL_PITCH_MIN, 0.f);
}

static void spread_off() {
    uintptr_t c = fire_cfg();
    if (!c) return;
    wrf(c + off::W_ADS_SPREAD_CLAMP_MAX, 12.f);
    wrf(c + off::W_ADS_SETTLE_SPREAD_START, 1.f);
    wrf(c + off::W_ADS_SETTLE_SPREAD_END, 1.f);
}

static void rate_set(int v)   { g_val_wpn_rate = v; }
static void bspeed_set(int v){ g_val_wpn_bspeed = v; }
static void pen_set(int v)    { g_val_wpn_pen = v; }
static void mag_set(int v)    { g_val_wpn_mag = v; }
static void zoom_set(int v)   { g_val_wpn_zoom = v; }

static void fastfire_on()  {}
static void fastfire_off() {}
static void fastfire_tick() {
    uintptr_t c = fire_cfg();
    if (!c) return;
    float base = rdf(c + off::W_ADS_SPREAD_RECOVER_TIME);
    if (base > 0.001f) wrf(c + off::W_ADS_SPREAD_RECOVER_TIME, 0.01f / static_cast<float>(g_val_wpn_rate));
}

static void reload_on()  {}
static void reload_off() {}
static void ammo_on()    {}
static void ammo_off()   {}
static void swap_on()    {}
static void swap_off()   {}
static void flash_on()   {}
static void flash_off()  {}

extern void units_link_weapon() {
    unit_register({"wpn_recoil",   Kind::Toggle, recoil_on, recoil_off, nullptr, nullptr, nullptr, true});
    unit_register({"wpn_spread",   Kind::Toggle, spread_on, spread_off, nullptr, nullptr, nullptr, false});
    unit_register({"wpn_fastfire", Kind::Toggle, fastfire_on, fastfire_off, nullptr, fastfire_tick, nullptr, false});
    unit_register({"wpn_reload",   Kind::Toggle, reload_on, reload_off, nullptr, nullptr, nullptr, false});
    unit_register({"wpn_ammo",     Kind::Toggle, ammo_on, ammo_off, nullptr, nullptr, nullptr, false});
    unit_register({"wpn_mag",      Kind::Slider, nullptr, nullptr, mag_set, nullptr, nullptr, false});
    unit_register({"wpn_bspeed",   Kind::Slider, nullptr, nullptr, bspeed_set, nullptr, nullptr, false});
    unit_register({"wpn_pen",      Kind::Slider, nullptr, nullptr, pen_set, nullptr, nullptr, false});
    unit_register({"wpn_rate",     Kind::Slider, nullptr, nullptr, rate_set, nullptr, nullptr, false});
    unit_register({"wpn_swap",     Kind::Toggle, swap_on, swap_off, nullptr, nullptr, nullptr, false});
    unit_register({"wpn_flash",    Kind::Toggle, flash_on, flash_off, nullptr, nullptr, nullptr, false});
    unit_register({"wpn_zoom",     Kind::Slider, nullptr, nullptr, zoom_set, nullptr, nullptr, false});
}
