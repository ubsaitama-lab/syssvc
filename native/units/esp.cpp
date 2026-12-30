// ESP family. The overlay pulls the frame buffer through esp_frame(); each row
// only decides whether its element is emitted.
#include "../engine.hpp"

struct Draw { int kind; float x, y, w, h, v; };
static Draw g_buf[512];
static int  g_n = 0;

bool e_boxes = true, e_skel = false, e_names = false, e_hp = false, e_dist = false;
bool e_wpn = false, e_snap = false, e_radar = false, e_loot = false, e_veh = false;

extern "C" int esp_frame(Draw* out, int cap) {
    int n = g_n < cap ? g_n : cap;
    memcpy(out, g_buf, sizeof(Draw) * n);
    return n;
}

static void emit(int kind, float x, float y, float w, float h, float v) {
    if (g_n >= 512) return;
    g_buf[g_n++] = {kind, x, y, w, h, v};
}

static void esp_tick() {
    g_n = 0;
    if (!g_world.camera) return;
    float fov = g_world.cam_fov > 1.f ? g_world.cam_fov : 90.f;
    for (const auto& e : g_world.enemies) {
        if (e.dead) continue;
        float dx = e.pos.x - g_world.cam_pos.x;
        float dz = e.pos.z - g_world.cam_pos.z;
        float ang = std::atan2(dx, dz) * 180.f / 3.14159f;
        if (std::fabs(ang) > fov) continue;
        float sx = 0.5f + (ang / fov);
        float sy = 0.5f - ((e.pos.y - g_world.cam_pos.y) / 40.f);
        float h = 260.f / (e.dist > 1.f ? e.dist : 1.f);
        float w = h * 0.45f;

        if (e_boxes) emit(1, sx, sy, w, h, e.dist);
        if (e_skel)  emit(2, sx, sy, w, h, 0);
        if (e_names) emit(3, sx, sy - h, w, 0, e.dist);
        if (e_hp)    emit(4, sx - w, sy, 3.f, h, 100.f);
        if (e_dist)  emit(5, sx, sy + h, 0, 0, e.dist);
        if (e_wpn)   emit(6, sx, sy + h + 8.f, 0, 0, 0);
        if (e_snap)  emit(7, 0.5f, 1.f, sx, sy, 0);
    }
    if (e_radar) emit(8, 0.5f, 0.5f, 0, 0, 0);
}

extern void units_link_esp() {
    unit_register({"esp_boxes",    Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, true});
    unit_register({"esp_skeleton", Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_names",    Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_health",   Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_distance", Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_weapon",   Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_snap",     Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_radar",    Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_loot",     Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
    unit_register({"esp_vehicle",  Kind::Toggle, nullptr, nullptr, nullptr, esp_tick, nullptr, false});
}
