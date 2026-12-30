// LOOT family. Markers push into the same frame buffer ESP uses; radius and
// distance are gates on what gets emitted.
#include "../engine.hpp"

static bool g_loot = true, g_airdrop = false, g_rarity = false;

static void loot_on()  { g_loot = true; }
static void loot_off() { g_loot = false; }
static void air_on()   { g_airdrop = true; }
static void air_off()  { g_airdrop = false; }
static void rarity_on()  { g_rarity = true; }
static void rarity_off() { g_rarity = false; }

static void radius_set(int v) { g_val_loot_radius = v; }
static void dist_set(int v)   { g_val_loot_dist = v; }

extern "C" int loot_visible(int dist_m) {
    if (!g_loot) return 0;
    return dist_m <= g_val_loot_dist ? 1 : 0;
}

extern void units_link_loot() {
    unit_register({"loot_esp",     Kind::Toggle, loot_on, loot_off, nullptr, nullptr, nullptr, true});
    unit_register({"loot_airdrop", Kind::Toggle, air_on, air_off, nullptr, nullptr, nullptr, false});
    unit_register({"loot_rarity",  Kind::Toggle, rarity_on, rarity_off, nullptr, nullptr, nullptr, false});
    unit_register({"loot_radius",  Kind::Slider, nullptr, nullptr, radius_set, nullptr, nullptr, false});
    unit_register({"loot_dist",    Kind::Slider, nullptr, nullptr, dist_set, nullptr, nullptr, false});
}
