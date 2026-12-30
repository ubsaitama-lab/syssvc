// must match game/Unity layouts, per-build. Regenerate from offsets.json.
#pragma once
#include <cstdint>

namespace dict {
// Il2Cpp Dictionary<,> — .NET mono layout, 64-bit
constexpr uintptr_t BUCKETS   = 0x10;
constexpr uintptr_t ENTRIES   = 0x18;
constexpr uintptr_t COUNT     = 0x20;
constexpr size_t    ENTRY_STRIDE = 0x18;
constexpr uintptr_t E_HASH    = 0x00;
constexpr uintptr_t E_NEXT    = 0x04;
constexpr uintptr_t E_KEY     = 0x08;
constexpr uintptr_t E_VALUE   = 0x10;
} // namespace dict

namespace unity {
// Camera -> m_Transform, classic Unity internals. per_build.
constexpr uintptr_t CAM_TRANSFORM = 0x8;
// Transform -> localPosition / localRotation (Quaternion)
constexpr uintptr_t TR_POS        = 0x38;
constexpr uintptr_t TR_ROT        = 0x44;
// GameObject -> m_Component -> component list
constexpr uintptr_t GO_COMPONENTS = 0x30;
constexpr uintptr_t COMP_STRIDE   = 0x8;
} // namespace unity

namespace plr {
// ReplicationEntity identity fields, per_build
constexpr uintptr_t ENTITY_ID  = 0x18;
constexpr uintptr_t IS_LOCAL   = 0x30;
} // namespace plr
