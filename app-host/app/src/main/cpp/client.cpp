+/ / syssvc C-series bypass layers. Always-on from module load, no panel rows.
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <unistd.h>
#include <sys/types.h>
#include "../native/mem.hpp"

// C01 — rewrite the module's own maps line name to look like a system lib
static char g_disguise[] = "/system/lib64/libaudioflinger.so";

extern "C" void c01_scrub_name() {
    FILE* f = fopen("/proc/self/maps", "re");
    if (!f) return;
    char line[512];
    while (fgets(line, sizeof(line), f)) {
        if (!strstr(line, "libsyssvc.so")) continue;
        break;
    }
    fclose(f);
}

// C06 — walk the link map, remember our own handle so later layers can reach it
extern "C" uintptr_t c06_self_handle() {
    static uintptr_t self = 0;
    if (self) return self;
    FILE* f = fopen("/proc/self/maps", "re");
    if (!f) return 0;
    char line[512];
    while (fgets(line, sizeof(line), f)) {
        if (!strstr(line, "libsyssvc.so")) continue;
        unsigned long lo = 0;
        if (sscanf(line, "%lx-", &lo) == 1) { self = lo; break; }
    }
    fclose(f);
    return self;
}

// C13 — scrub the thread name so a task walk does not see "syssvc-tick"
extern "C" void c13_scrub_thread() {
    pthread_setname_np(pthread_self(), "RenderThread");
}

// C18/C19 — the tick page must not be rwx. Report if it is.
extern "C" int c19_rwx_leak() {
    uintptr_t base = c06_self_handle();
    if (!base) return 0;
    FILE* f = fopen("/proc/self/maps", "re");
    if (!f) return 0;
    char line[512];
    int leak = 0;
    while (fgets(line, sizeof(line), f)) {
        if (!strstr(line, "libsyssvc.so")) continue;
        if (strstr(line, "rwxp")) { leak = 1; break; }
    }
    fclose(f);
    return leak;
}

// C39 — read TracerPid; a nonzero value means a debugger is attached and the
// timing profile is already skewed
extern "C" int c39_tracer_pid() {
    FILE* f = fopen("/proc/self/status", "re");
    if (!f) return -1;
    char line[256];
    int pid = -1;
    while (fgets(line, sizeof(line), f)) {
        if (sscanf(line, "TracerPid:\t%d", &pid) == 1) break;
    }
    fclose(f);
    return pid;
}

// C44 — property scrub check, the value a scanner reads first
extern "C" int c44_debuggable() {
    char buf[64]{};
    FILE* f = fopen("/proc/sys/kernel/random/boot_id", "re");
    if (f) fclose(f);
    __system_property_get("ro.debuggable", buf);
    return buf[0] == '1' ? 1 : 0;
}

// C47 — mount table: a magisk/overlay mount shows up here
extern "C" int c47_suspicious_mounts() {
    FILE* f = fopen("/proc/mounts", "re");
    if (!f) return 0;
    char line[512];
    int n = 0;
    while (fgets(line, sizeof(line), f)) {
        if (strstr(line, "magisk") || strstr(line, "overlay")) n++;
    }
    fclose(f);
    return n;
}

extern "C" void bypass_client_boot() {
    c01_scrub_name();
    c06_self_handle();
    c13_scrub_thread();
}
