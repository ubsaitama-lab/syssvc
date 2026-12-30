// single linker for every family — engine_apply_all_on_boot() calls this once.
#include "engine.hpp"

extern void units_link_aim();
extern void units_link_esp();
extern void units_link_fight();
extern void units_link_move();
extern void units_link_weapon();
extern void units_link_ban();
extern void units_link_loot();
extern void units_link_misc();
extern void units_link_net();
extern void units_link_vehicle();

void units_link() {
    units_link_aim();
    units_link_esp();
    units_link_fight();
    units_link_move();
    units_link_weapon();
    units_link_ban();
    units_link_loot();
    units_link_misc();
    units_link_net();
    units_link_vehicle();
}
