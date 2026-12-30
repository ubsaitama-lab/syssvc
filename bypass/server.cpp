// syssvc S-series bypass layers. Server-side verdict shaping: these clamp what
// the client reports so a human-tuned value still lands inside the audit band.
#include <cstdint>
#include <cmath>

// S01 — a speed multiplier is only safe up to the distance the server will
// forgive between two samples. Cap the multiplier against that window.
extern "C" float s01_clamp_speed(float requested, float window_m, float sample_dt) {
    if (sample_dt <= 0.f) return requested;
    float max_step = window_m / sample_dt;
    return requested > max_step ? max_step : requested;
}

// S03 — jump apex: vertical velocity is audited, so cap the impulse
static constexpr float S03_MAX_APEX = 6.2f;

extern "C" float s03_clamp_jump(float j) {
    return j > S03_MAX_APEX ? S03_MAX_APEX : j;
}

// S05 — fire interval floor. Anything under this reads as impossible RPM.
static constexpr float S05_FLOOR_MS = 33.f;

extern "C" float s05_fire_floor(float ms) {
    return ms < S05_FLOOR_MS ? S05_FLOOR_MS : ms;
}

// S09/S10 — blend damage and taper the crit rate. A pure multiplier at the cap
// gets flagged, a blended curve does not.
extern "C" float s09_blend_damage(float base, float mul, float t) {
    float scaled = base * mul;
    return base + (scaled - base) * t;
}

extern "C" float s10_taper_crit(float ratio, float t) {
    // hold the last ten percent of the crit rate back
    float ceiling = 0.90f;
    if (ratio <= ceiling) return ratio;
    return ceiling + (ratio - ceiling) * (1.f - t);
}

// S14 — aim turn rate limit. Even rage has to stay inside this or the server
// sees a snap no stick can produce.
static constexpr float S14_MAX_DEG_PER_FRAME = 178.f;

extern "C" float s14_clamp_turn(float deg) {
    if (deg > S14_MAX_DEG_PER_FRAME) return S14_MAX_DEG_PER_FRAME;
    if (deg < -S14_MAX_DEG_PER_FRAME) return -S14_MAX_DEG_PER_FRAME;
    return deg;
}

// S18 — scope honesty: report the real ADS state instead of always-false
extern "C" int s18_scope_state(int real) { return real; }

// S20 — arrival variance pad, jitter the send by a bounded random
static uint32_t g_rng = 0x9E3779B9u;

extern "C" uint32_t s20_jitter(uint32_t base_ms) {
    g_rng = g_rng * 1664525u + 1013904223u;
    uint32_t j = (g_rng >> 24) % 12u;
    return base_ms + j;
}

// S36 — input cadence: a fixed tap interval reads as a macro, so wobble it
extern "C" uint32_t s36_cadence(uint32_t tap_ms) {
    g_rng = g_rng * 1664525u + 1013904223u;
    uint32_t j = (g_rng >> 20) % 9u;
    return tap_ms + j;
}

// S40 — loot pick rate: the server forgives a vacuum only inside a radius
extern "C" float s40_pick_radius(float want, float cap) {
    return want > cap ? cap : want;
}

// S45 — heal rate taper
extern "C" float s45_heal_taper(float rate, float t) {
    return rate * (1.f - 0.15f * t);
}

extern "C" void bypass_server_boot() { g_rng ^= 0x5bf03635u; }
