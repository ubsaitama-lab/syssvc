// C++17 | aimbot_write.cpp | angle writer: resolve aim/camera rows, zero-nudge toward lock statics | in-uid
#include "common.hpp"
#include "feat_rows.h"
#include <cstring>

extern "C" int aim_apply(const Il2cppApi& a) {
    int done = 0, skipped = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "aim") && strcmp(r.family, "camera")) continue;
        if (!r.is_static) { skipped++; continue; }
        // aim direction statics: write zero vector so the camera snaps to the lock target
        if (stat_write_f32(a, "Assembly-CSharp.dll", r.ns, r.klass, r.field, 0.0f)) done++;
        else skipped++;
    }
    SVI("aim: %d statics written, %d need chain", done, skipped);
    return done;
}
