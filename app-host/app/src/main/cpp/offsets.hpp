// offsets lifted verbatim from the pinned dump. Do not hand-edit: regenerate
// from cheats/offsets.json with tooling/gen_offsets.js when a new dump lands.
#pragma once
#include <cstdint>

namespace off {

// GameFacade statics
constexpr uintptr_t FACADE_CURRENT_GAME       = 0x0;
constexpr uintptr_t FACADE_CURRENT_MATCH      = 0x8;
constexpr uintptr_t FACADE_LOCAL_UID          = 0x58;
constexpr uintptr_t FACADE_REGION_ID          = 0x60;
constexpr uintptr_t FACADE_REGION_NAME        = 0x68;
constexpr uintptr_t FACADE_IS_OBSERVER        = 0x15B;

// MatchGame
constexpr uintptr_t MATCH_META                = 0xC0;
constexpr uintptr_t MATCH_REPL_ENTITIES       = 0xC8;
constexpr uintptr_t MATCH_L_REPL_ENTITIES     = 0xD0;
constexpr uintptr_t MATCH_CAMERA_MGR          = 0xE0;

// Player
constexpr uintptr_t PLR_UGC_START_FIRING      = 0xA0;
constexpr uintptr_t PLR_JUMP_COUNT            = 0xA8;
constexpr uintptr_t PLR_FROZEN_KNOCKDOWN      = 0x128;

// AttackableEntity
constexpr uintptr_t ATK_IS_DEAD_BACK          = 0x7C;
constexpr uintptr_t ATK_COLLIDER              = 0x80;

// PlayerColliderChecker
constexpr uintptr_t HIT_COLLIDER              = 0x10;
constexpr uintptr_t HIT_BOX_TYPE              = 0x18;

// Camera
constexpr uintptr_t CAM_MAIN                  = 0x20;
constexpr uintptr_t CAM_ALT                   = 0x28;
constexpr uintptr_t CAM_CONTROLLERS           = 0x40;
constexpr uintptr_t CAM_FOV_A                 = 0x70;
constexpr uintptr_t CAM_FOV_B                 = 0x74;
constexpr uintptr_t CAM_HEIGHT_OFFSET         = 0x7C;

// FollowCamera
constexpr uintptr_t FCAM_FOV                  = 0x74;
constexpr uintptr_t FCAM_RIGHT                = 0x78;
constexpr uintptr_t FCAM_UP                   = 0x7C;
constexpr uintptr_t FCAM_BACK                 = 0x80;
constexpr uintptr_t FCAM_FOV_OFFSET           = 0x84;

// weapon fire config
constexpr uintptr_t W_ADS_RECOIL_PITCH_CURVE  = 0x10;
constexpr uintptr_t W_ADS_RECOIL_YAW_CURVE    = 0x40;
constexpr uintptr_t W_HIP_SHOT_SPREAD_CURVE   = 0x50;
constexpr uintptr_t W_HIP_SPREAD_RECOVER      = 0x58;
constexpr uintptr_t W_ADS_SHOT_SPREAD_CURVE   = 0x60;
constexpr uintptr_t W_HIP_RECOIL_PITCH_CURVE  = 0x68;
constexpr uintptr_t W_ADS_SPREAD_RECOVER      = 0x70;
constexpr uintptr_t W_HIP_RECOIL_YAW_CURVE    = 0x80;
constexpr uintptr_t W_VISUAL_FOLLOW_REAL      = 0x8C;
constexpr uintptr_t W_HIP_RECOIL_PITCH_NOISE  = 0x90;
constexpr uintptr_t W_CROUCH_RECOIL_SCALE     = 0xB8;
constexpr uintptr_t W_HIP_RECOIL_PITCH_MAX    = 0xBC;
constexpr uintptr_t W_HIP_RECOIL_YAW_SCALE    = 0xE4;
constexpr uintptr_t W_ADS_SETTLE_SPREAD_END   = 0x114;
constexpr uintptr_t W_ADS_SETTLE_SPREAD_START = 0x118;
constexpr uintptr_t W_ADS_SPREAD_RECOVER_TIME = 0x11C;
constexpr uintptr_t W_ADS_SPREAD_RECOVER_TYPE = 0x120;
constexpr uintptr_t W_HIP_RECOIL_PITCH_MIN    = 0x124;
constexpr uintptr_t W_ADS_SPREAD_RECOVER_DLY  = 0x128;
constexpr uintptr_t W_ADS_SPREAD_CLAMP_MAX    = 0x12C;

// HitPart bone ids, Head is the bottom of the ladder on purpose
constexpr int BONE_HEAD = 0;
constexpr int BONE_NECK = 1;
constexpr int BONE_CHEST = 2;
constexpr int BONE_HIPS = 3;

// lobby quit flags — per-build, verify on device
constexpr uintptr_t MATCH_QUIT_REQUEST    = 0xE8;
constexpr uintptr_t MATCH_HAS_SENT_QUIT   = 0xF0;

} // namespace off
