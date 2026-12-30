// C++17 | espdata.cpp | bone pump: resolve bone rows at runtime, hand resolved table to the drawer side
#include "common.hpp"
#include "feat_rows.h"
#include <cstring>

struct BoneRow { const char* cls; const char* fld; unsigned off; };

extern "C" int esp_collect(const Il2cppApi& a, BoneRow* io_rows, int io_cap) {
    int n = 0;
    for (unsigned i = 0; i < FEAT_ROW_COUNT && n < io_cap; i++) {
        const FeatRow& r = FEAT_ROWS[i];
        if (strcmp(r.family, "bones")) continue;
        void* img = find_image(a, "Assembly-CSharp.dll");
        if (!img) continue;
        void* k = a.class_from_name(img, r.ns, r.klass);
        if (!k) continue;
        void* f = a.field_from_name(k, r.field);
        if (!f) continue;
        io_rows[n].cls = r.klass;
        io_rows[n].fld = r.field;
        io_rows[n].off = (unsigned)(a.field_get_offset ? a.field_get_offset(f) : r.off);
        n++;
    }
    SVI("esp: %d bone rows resolvable", n);
    return n;
}
