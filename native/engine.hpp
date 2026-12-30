// Engine core: unit registry, world snapshot, and the tick that drives every
// enabled unit. Units are pure functions over the snapshot, so a bad pointer in
// one unit never takes the tick down.
#pragma once
#include <cstdint>
#include <vector>
#include <cstring>
#include <cmath>
#include "mem.hpp"
#include "il2.hpp"
#include "offsets.hpp"

struct Vec3 { float x, y, z; };

struct Entity {
    uintptr_t addr = 0;
    uint32_t  id = 0;
    Vec3      pos{};
    Vec3      head{};
    float     dist = 0.f;
    bool      dead = false;
    bool      visible = false;
};

struct World {
    uintptr_t match = 0;
    uintptr_t local = 0;
    uintptr_t camera = 0;
    Vec3      local_pos{};
    Vec3      cam_pos{};
    float     cam_fov = 0.f;
    std::vector<Entity> enemies;
    uint64_t  stamp = 0;
};

extern World g_world;

// panel values pushed down from Kotlin
extern int   g_val_aim_fov;
extern int   g_val_aim_smooth;
extern int   g_val_aim_bone;
extern int   g_val_fight_hp;
extern int   g_val_fight_dmg;
extern int   g_val_fight_dr;
extern int   g_val_fight_regen;
extern int   g_val_move_speed;
extern int   g_val_move_jump;
extern int   g_val_move_crouch;
extern int   g_val_move_prone;
extern int   g_val_move_swim;
extern int   g_val_move_slide;
extern int   g_val_wpn_mag;
extern int   g_val_wpn_bspeed;
extern int   g_val_wpn_pen;
extern int   g_val_wpn_rate;
extern int   g_val_wpn_zoom;
extern int   g_val_loot_radius;
extern int   g_val_loot_dist;
extern int   g_val_net_delay;
extern int   g_val_net_desync;
extern int   g_val_veh_speed;
extern int   g_val_veh_nuke;

enum class Kind : uint8_t { Toggle, Slider, Action };

struct Unit {
    const char* id;
    Kind        kind;
    void      (*enable)();
    void      (*disable)();
    void      (*set)(int);
    void      (*tick)();
    void      (*run)();
    bool        on;
};

void  unit_register(const Unit& u);
Unit* unit_find(const char* id);
void  engine_refresh_world();
void  engine_apply_all_on_boot();

// target selection shared by every aim unit
bool  world_best_target(float fov_deg, Entity& out);
void  aim_write_angles(const Entity& e, float smoothing, int bone);
