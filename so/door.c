/* C · so/door.c · Android 14 arm64-v8a · stage1 door proves in-uid injection, then fires the resolver
   runtime: loaded via System.loadLibrary("syssvc") inside com.dts.freefireth (Shizuposed scope)
   build:   scripts/build_so.sh (clang -shared -fPIC -O2 -s -llog -ldl, NDK r30 in Termux) */
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>
#include <stdarg.h>
#include <stdint.h>

#include "log.h"

static FILE *g_fp;

int stage1_log_open(void) {
    const char *paths[] = {
        "/sdcard/Android/data/com.dts.freefireth/files/door.log",
        "/data/data/com.dts.freefireth/files/door.log",
    };
    for (unsigned i = 0; i < sizeof(paths) / sizeof(paths[0]); i++) {
        g_fp = fopen(paths[i], "a");
        if (g_fp) return 0;
    }
    return -1; /* mirror closed, logcat still works */
}

void stage1_log(int prio, const char *fmt, ...) {
    va_list ap;
    char buf[768];
    va_start(ap, fmt);
    vsnprintf(buf, sizeof(buf), fmt, ap);
    va_end(ap);
    __android_log_write(prio, "stage1", buf);
    if (g_fp) { fprintf(g_fp, "%s\n", buf); fflush(g_fp); }
}

void resolver_run(void *il2cpp_base); /* resolver.c */

/* scan /proc/self/maps for the libil2cpp.so r-xp mapping */
static void *find_il2cpp_base(void) {
    FILE *f = fopen("/proc/self/maps", "r");
    if (!f) return NULL;
    char line[512];
    void *base = NULL;
    while (fgets(line, sizeof(line), f)) {
        unsigned long s = 0, e = 0;
        char perms[8] = {0}, path[300] = {0};
        if (sscanf(line, "%lx-%lx %7s %*s %*s %*s %299s", &s, &e, perms, path) == 4
            && strstr(path, "libil2cpp.so") && strchr(perms, 'x')) {
            base = (void *)(uintptr_t)s;
            break;
        }
    }
    fclose(f);
    return base;
}

/* wait for the engine to map libil2cpp, then run the resolver with the live base */
static void *waiter(void *arg) {
    (void)arg;
    void *b = NULL;
    for (int i = 0; i < 360; i++) {           /* 180 s ceiling, 500 ms poll */
        b = find_il2cpp_base();
        if (b) break;
        usleep(500000);
    }
    if (!b) {
        stage1_log(ANDROID_LOG_ERROR, "resolver aborted: libil2cpp.so never mapped after 180s");
        return NULL;
    }
    stage1_log(ANDROID_LOG_INFO, "resolver libil2cpp base=%p", b);
    resolver_run(b);
    return NULL;
}

JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm;
    (void)reserved;
    stage1_log_open();
    /* THE DOOR. One verdict line: printed with the game's pid and a u0_aNNN uid,
       the module is inside Free Fire's address space and the whole build is unblocked. */
    stage1_log(ANDROID_LOG_INFO, "door pid=%d uid=%d il2cpp=%p",
               (int)getpid(), (int)getuid(), find_il2cpp_base());
    pthread_t t;
    if (pthread_create(&t, NULL, waiter, NULL) != 0) {
        stage1_log(ANDROID_LOG_ERROR, "pthread_create failed for resolver thread");
    } else {
        pthread_detach(t);
    }
    return JNI_VERSION_1_6;
}
