// MISC family — streamer mode only. It does not hide the overlay here, the host
// owns that; it only records the flag so the native side stops drawing.
#include "../engine.hpp"

static bool g_streamer = false;

extern "C" int streamer_hidden() { return g_streamer ? 1 : 0; }

static void streamer_on()  { g_streamer = true; }
static void streamer_off() { g_streamer = false; }

extern void units_link_misc() {
    unit_register({"misc_streamer", Kind::Toggle, streamer_on, streamer_off, nullptr, nullptr, nullptr, false});
}
