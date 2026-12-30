// il2cpp base + static field resolution. Base comes from the maps line of the
// already-loaded libil2cpp.so, so no dlopen and no symbol table read is needed.
#pragma once
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <string>
#include "mem.hpp"

namespace il2 {

static inline uintptr_t base() {
    static uintptr_t cached = 0;
    if (cached) return cached;
    FILE* f = fopen("/proc/self/maps", "re");
    if (!f) return 0;
    char line[512];
    while (fgets(line, sizeof(line), f)) {
        if (!strstr(line, "libil2cpp.so")) continue;
        if (!strstr(line, "r-xp")) continue;
        unsigned long lo = 0;
        if (sscanf(line, "%lx-", &lo) == 1) { cached = static_cast<uintptr_t>(lo); break; }
    }
    fclose(f);
    return cached;
}

static inline bool ready() { return base() != 0; }

// GameFacade static field address
static inline uintptr_t facade_field(uintptr_t off) {
    return base() + 0x00000000ull + off; // patched at boot by resolve_static()
}

} // namespace il2

// GameFacade static-block address, resolved once per process
static inline uintptr_t g_facade_block = 0;
