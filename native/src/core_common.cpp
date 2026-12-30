// C++17 | core_common.cpp | il2cpp dlsym bind + static field helpers | in-uid
#include "common.hpp"
#include <cstring>

static void* pick(void* h, const char** names, int n) {
    for (int i = 0; i < n; i++) { void* p = dlsym(h, names[i]); if (p) return p; }
    return nullptr;
}

int il2_init(Il2cppApi& a) {
    const char* libs[] = {"libil2cpp.so", "libunity.so"};
    for (auto l : libs) {
        a.handle = dlopen(l, RTLD_NOLOAD);
        if (a.handle) break;
    }
    if (!a.handle) { SVE("no il2cpp handle yet"); return 1; }
    const char* dom[] = {"il2cpp_domain_get"};
    const char* asm_[] = {"il2cpp_domain_assembly_open"};
    const char* img[] = {"il2cpp_assembly_get_image"};
    const char* cfn[] = {"il2cpp_class_from_name"};
    const char* ffn[] = {"il2cpp_class_get_field_from_name"};
    const char* fgo[] = {"il2cpp_field_get_offset"};
    const char* fgv[] = {"il2cpp_field_static_get_value"};
    const char* fsv[] = {"il2cpp_field_static_set_value"};
    a.domain_get       = (void* (*)()) pick(a.handle, dom, 1);
    a.assembly_from_name = (void* (*)(const char*)) pick(a.handle, asm_, 1);
    a.image_from_assembly = (void* (*)(void*)) pick(a.handle, img, 1);
    a.class_from_name  = (void* (*)(void*, const char*, const char*)) pick(a.handle, cfn, 1);
    a.field_from_name  = (void* (*)(void*, const char*)) pick(a.handle, ffn, 1);
    a.field_get_offset = (std::size_t (*)(void*)) pick(a.handle, fgo, 1);
    a.field_static_get_value = (void (*)(void*, void*)) pick(a.handle, fgv, 1);
    a.field_static_set_value = (void (*)(void*, void*)) pick(a.handle, fsv, 1);
    if (!a.class_from_name || !a.field_from_name) { SVE("il2: missing class api"); return 1; }
    SVI("il2: bound, handle=%p", a.handle);
    return 0;
}

void* find_image(const Il2cppApi& a, const char* dllName) {
    if (!a.assembly_from_name) return nullptr;
    void* asm_ = a.assembly_from_name(dllName);
    if (!asm_) { SVE("il2: assembly %s not open", dllName); return nullptr; }
    return a.image_from_assembly ? a.image_from_assembly(asm_) : nullptr;
}

bool stat_write_f32(const Il2cppApi& a, const char* dll, const char* ns,
                    const char* cls, const char* fld, float v) {
    void* img = find_image(a, dll);
    if (!img) return false;
    void* k = a.class_from_name(img, ns, cls);
    if (!k) { SVE("row: class %s absent", cls); return false; }
    void* f = a.field_from_name(k, fld);
    if (!f) { SVE("row: field %s.%s absent", cls, fld); return false; }
    if (a.field_static_set_value) {
        a.field_static_set_value(f, &v);
        SVI("row: set %s.%s = %g", cls, fld, (double)v);
        return true;
    }
    float cur = 0.0f;
    if (a.field_static_get_value) a.field_static_get_value(f, &cur);
    SVI("row: %s.%s read %g (no setter bound)", cls, fld, (double)cur);
    return false;
}
