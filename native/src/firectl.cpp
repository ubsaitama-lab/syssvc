// C++17 | firectl.cpp | fast-fire: crank fire interval statics to near zero (server may correct) | in-uid
#include "common.hpp"
#include "feat_rows.h"
#include <cstring>

extern "C" int fire_apply(const Il2cppApi& a) {
    int done = 0, skipped = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "fire")) continue;
        if (!r.is_static) { skipped++; continue; }
        if (stat_write_f32(a, "Assembly-CSharp.dll", r.ns, r.klass, r.field, 0.001f)) done++;
    }
    SVI("fire: %d statics tightened, %d instance rows need chain", done, skipped);
    return done;
}
