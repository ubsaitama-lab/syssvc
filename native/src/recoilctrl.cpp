// C++17 | recoilctrl.cpp | no-recoil: zero every recoil row (statics apply, instance rows chain-gated) | in-uid
#include "common.hpp"
#include "feat_rows.h"
#include <cstring>

extern "C" int recoil_apply(const Il2cppApi& a) {
    int done = 0, skipped = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "recoil")) continue;
        if (!r.is_static) { skipped++; continue; }
        if (stat_write_f32(a, "Assembly-CSharp.dll", r.ns, r.klass, r.field, 0.0f)) done++;
    }
    SVI("recoil: %d statics zeroed, %d instance rows need chain", done, skipped);
    return done;
}
