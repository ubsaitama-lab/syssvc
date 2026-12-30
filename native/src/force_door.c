/* C | force_door.c | in-uid measurements + data-only word ops. No .text writes anywhere.
   Loaded by SvcBoot (System.load) or by the packaged stage entry; constructor runs on load. */
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>
#include <sys/prctl.h>
#include <dlfcn.h>
#include <pthread.h>
#include <android/log.h>

#define F_TAG "stage1"
#define FI(...) __android_log_print(ANDROID_LOG_INFO, F_TAG, __VA_ARGS__)
#define FE(...) __android_log_print(ANDROID_LOG_ERROR, F_TAG, __VA_ARGS__)

/* ---- proc helpers ---- */
static int read_proc(const char *path, char *buf, size_t n) {
    FILE *f = fopen(path, "r");
    if (!f) return -1;
    size_t r = fread(buf, 1, n - 1, f);
    fclose(f);
    if (r > 0 && buf[r - 1] == '\n') r--;
    buf[r] = 0;
    return (int)r;
}

/* ---- data-only word ops: resolve only into writable game mappings ---- */
static int mapping_is_writable(uintptr_t addr) {
    FILE *f = fopen("/proc/self/maps", "r");
    if (!f) return 0;
    char line[512];
    int ok = 0;
    while (fgets(line, sizeof(line), f)) {
        unsigned long s = 0, e = 0;
        char perms[8] = {0};
        if (sscanf(line, "%lx-%lx %7s", &s, &e, perms) == 3 &&
            addr >= s && addr < e && strchr(perms, 'w')) { ok = 1; break; }
    }
    fclose(f);
    return ok;
}

uint64_t svc_safe_read_word(uintptr_t addr) {
    if (!mapping_is_writable(addr)) return 0;
    volatile uint64_t *p = (volatile uint64_t *)addr;
    return *p;
}

int svc_safe_write_word(uintptr_t addr, uint64_t v) {
    if (!mapping_is_writable(addr)) return -1;
    *((volatile uint64_t *)addr) = v;
    return 0;
}

/* ---- il2cpp base from maps (same contract as so/door.c) ---- */
static void *find_il2cpp_base(void) {
    FILE *f = fopen("/proc/self/maps", "r");
    if (!f) return NULL;
    char line[512];
    void *base = NULL;
    while (fgets(line, sizeof(line), f)) {
        unsigned long s = 0, e = 0;
        char perms[8] = {0}, path[300] = {0};
        if (sscanf(line, "%lx-%lx %7s %*s %*s %*s %299s", &s, &e, perms, path) == 4 &&
            strstr(path, "libil2cpp.so") && strchr(perms, 'x')) { base = (void *)(uintptr_t)s; break; }
    }
    fclose(f);
    return base;
}

static void *poll_thread(void *arg) {
    (void)arg;
    void *b = NULL;
    for (int i = 0; i < 360; i++) {
        b = find_il2cpp_base();
        if (b) break;
        usleep(500000);
    }
    if (b) FI("nvo il2cpp base=%p", b);
    else   FI("nvo il2cpp never mapped after 180s");
    return NULL;
}

/* ---- constructor: the measurement block ---- */
__attribute__((constructor)) static void force_init(void) {
    char ctx[256] = {0}, comm[64] = {0}, cmd[256] = {0};

    /* look like the game process to casual observers */
    prctl(PR_SET_NAME, "com.dts.freefireth:svg", 0, 0, 0);

    read_proc("/proc/self/attr/current", ctx, sizeof(ctx));
    read_proc("/proc/self/comm", comm, sizeof(comm));
    read_proc("/proc/self/cmdline", cmd, sizeof(cmd));

    /* THE DOOR LINE — same shape as the original door: pid, uid, il2cpp base.
       PASS criterion unchanged: uid must read 10xxx, not 2000. */
    FI("door pid=%d uid=%d il2cpp=%p", (int)getpid(), (int)getuid(), find_il2cpp_base());
    FI("nvo ctx=%s comm=%s", ctx, comm);
    FI("nvo cmdline=%s", cmd);
    FI("nvo dataops: read/write armed, text untouched");

    pthread_t t;
    if (pthread_create(&t, NULL, poll_thread, NULL) != 0) {
        FE("nvo poll thread create failed");
    } else {
        pthread_detach(t);
    }
}