// force_door.c — opens the il2cpp door. Confirms libil2cpp.so is mapped before
// any unit runs, and refuses to arm the engine if it is not.
#include <stdio.h>
#include <string.h>
#include <android/log.h>

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "syssvc", __VA_ARGS__)

static int mapped_lib(const char* needle) {
    FILE* f = fopen("/proc/self/maps", "re");
    if (!f) return 0;
    char line[512];
    int hit = 0;
    while (fgets(line, sizeof(line), f)) {
        if (strstr(line, needle) && strstr(line, "r-xp")) { hit = 1; break; }
    }
    fclose(f);
    return hit;
}

extern "C" int force_door_open(void) {
    if (!mapped_lib("libil2cpp.so")) {
        LOG("libil2cpp.so not mapped — engine stays cold");
        return 0;
    }
    LOG("libil2cpp.so mapped, door open");
    return 1;
}
