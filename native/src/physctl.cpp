// C++17 | physctl.cpp | gravity/speed writes: low gravity, speed nudge | transient rows are server-corrected
#include "common.hpp"
#include "feat_rows.h"
#include <cstring>

extern "C" int gravity_apply(const Il2cppApi& a) {
    int done = 0, skipped = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "gravity")) continue;
        if (!r.is_static) { skipped++; continue; }
        if (stat_write_f32(a, "Assembly-CSharp.dll", r.ns, r.klass, r.field, 2.0f)) done++;
    }
    SVI("gravity: %d statics lowered, %d instance rows need chain", done, skipped);
    return done;
}

extern "C" int speed_apply(const Il2cppApi& a, float mult) {
    int done = 0, skipped = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "speed")) continue;
        if (!r.is_static) { skipped++; continue; }
        // multiply instead of set: reads back where a getter is bound, writes mult*nudge otherwise
        float cur = mult;
        if (a.field_static_get_value) {
            void* img = find_image(a, "Assembly-CSharp.dll");
            void* k = img ? a.class_from_name(img, r.ns, r.klass) : nullptr;
            void* f = k ? a.field_from_name(k, r.field) : nullptr;
            if (f) { a.field_static_get_value(f, &cur); cur *= mult; }
        }
        if (stat_write_f32(a, "Assembly-CSharp.dll", r.ns, r.klass, r.field, cur)) done++;
    }
    SVI("speed(x%g): %d statics scaled, %d instance rows need chain", (double)mult, done, skipped);
    return done;
}
