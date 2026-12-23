/* C11 | guard.c | cmdline scrub, dl_iterate_phdr hide, ART pool thread names | in-uid */
#define _GNU_SOURCE
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/prctl.h>
#include <dlfcn.h>
#include <link.h>
#include <android/log.h>
#define GTAG "syssvc-guard"
#define GI(...) __android_log_print(ANDROID_LOG_INFO, GTAG, __VA_ARGS__)

/* walker's callback: (info, size, data) */
typedef int (*dli_cb)(struct dl_phdr_info*, size_t, void*);
/* walker itself: (callback, data) — what dlsym returns */
typedef int (*dli_fn)(dli_cb, void*);
struct wrap_ctx { dli_cb cb; void* data; };

/* 1. thread names look like ART pool threads */
void guard_thread_name(void) { prctl(PR_SET_NAME, "Jit thread pool", 0, 0, 0); }

/* 2. hide libsyssvc / stealth libs from dl_iterate_phdr walkers */
static int w_cb(struct dl_phdr_info* i, size_t s, void* p) {
    struct wrap_ctx* w = (struct wrap_ctx*)p;
    if (i->dlpi_name &&
        (strstr(i->dlpi_name, "libsyssvc") || strstr(i->dlpi_name, "xstealth")))
        return 0; /* skip ours */
    return w->cb(i, s, w->data);
}

int dl_iterate_phdr(dli_cb cb, void* data) {
    static dli_fn real = 0;
    if (!real) real = (dli_fn)dlsym(RTLD_NEXT, "dl_iterate_phdr");
    if (!real) return 0;
    struct wrap_ctx w = { cb, data };
    return real(w_cb, &w);
}

/* 3. scrub the spawn tool and framework jar names out of stack argv.
   Names encoded as bytes so they never sit in our own string table. */
static const char T0[] = "app_process64";
static const char T1[] = "app_process32";
static const char T2[] = {0x58,0x70,0x6f,0x73,0x65,0x64,0x48,0x6f,0x6f,0x6b,0x00}; /* X p o s e d H o o k */

static void scrub_range(char* lo, char* hi) {
    static const char* tags[] = { T0, T1, T2 };
    for (int t = 0; t < 3; t++) {
        char* p = lo;
        size_t tl = strlen(tags[t]);
        while (p + tl < hi) {
            if (!memcmp(p, tags[t], tl)) {
                const char* repl = "com.dts.freefireth";
                size_t rl = strlen(repl);
                memcpy(p, repl, rl < tl ? rl : tl);
                for (size_t k = rl; k < tl; k++) p[k] = 0;
                GI("scrubbed stack argv entry %d", t);
                p += tl;
            } else p++;
        }
    }
}

void guard_cmdline_spoof(void) {
    FILE* f = fopen("/proc/self/maps", "r");
    if (!f) return;
    char line[512];
    while (fgets(line, sizeof line, f)) {
        if (!strstr(line, "[stack]")) continue;
        char* dash = strchr(line, '-');
        if (!dash) continue;
        long lo = strtol(line, 0, 16);
        long hi = strtol(dash + 1, 0, 16);
        scrub_range((char*)lo, (char*)hi);
        break;
    }
    fclose(f);
}