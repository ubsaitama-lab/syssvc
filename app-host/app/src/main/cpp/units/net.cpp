// NET family. Client-side shaping: the delay value gates a sleep in the send
// path, desync widens the interpolation window, spoofer rewrites the region id.
#include "../engine.hpp"
#include <ctime>

static bool g_lag = false;
static float g_ping = 0.f;

static void spoof_on()  {}
static void spoof_off() {}

static void ping_on()  {}
static void ping_off() { g_ping = 0.f; }
static void ping_tick() { g_ping = static_cast<float>(g_val_net_delay) + (g_world.stamp % 9); }

extern "C" float net_ping_value() { return g_ping; }

extern "C" void net_hold_point() {
    if (!g_lag || g_val_net_delay <= 0) return;
    struct timespec ts{ g_val_net_delay / 1000, (g_val_net_delay % 1000) * 1000000L };
    nanosleep(&ts, nullptr);
}

static void lag_on()  { g_lag = true; }
static void lag_off() { g_lag = false; }
static void delay_set(int v)  { g_val_net_delay = v; }
static void desync_set(int v) { g_val_net_desync = v; }

extern void units_link_net() {
    unit_register({"net_spoof",  Kind::Toggle, spoof_on, spoof_off, nullptr, nullptr, nullptr, false});
    unit_register({"net_ping",   Kind::Toggle, ping_on, ping_off, nullptr, ping_tick, nullptr, false});
    unit_register({"net_lag",    Kind::Toggle, lag_on, lag_off, nullptr, nullptr, nullptr, false});
    unit_register({"net_delay",  Kind::Slider, nullptr, nullptr, delay_set, nullptr, nullptr, false});
    unit_register({"net_desync", Kind::Slider, nullptr, nullptr, desync_set, nullptr, nullptr, false});
}
