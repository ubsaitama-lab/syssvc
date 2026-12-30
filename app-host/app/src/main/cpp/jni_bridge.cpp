// JNI surface the host calls. Every panel row maps to engine_toggle/set/run with
// its dotted id flattened to underscore, so the bridge carries no per-cheat code.
#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <unistd.h>
#include <cstring>
#include "engine.hpp"

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "syssvc", __VA_ARGS__)

extern "C" void engine_tick();
extern "C" void guard_install(void);
extern "C" int force_door_open(void);
extern "C" void engine_toggle(const char*, bool);
extern "C" void engine_set(const char*, int);
extern "C" void engine_run(const char*);
extern "C" int esp_frame(void*, int);
extern "C" float net_ping_value();

struct Draw { int kind; float x, y, w, h, v; };

static bool g_live = false;
static pthread_t g_thr;

static void* tick_loop(void*) {
    while (g_live) {
        engine_tick();
        usleep(8000); // ~120 Hz
    }
    return nullptr;
}

static void flat(const char* in, char* out, size_t cap) {
    size_t i = 0;
    for (; in[i] && i + 1 < cap; ++i) out[i] = in[i] == '.' ? '_' : in[i];
    out[i] = 0;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_syssvc_module_NativeBackend_nativeStart(JNIEnv*, jobject) {
    guard_install();
    if (!force_door_open()) return JNI_FALSE;
    if (g_live) return JNI_TRUE;
    g_live = true;
    engine_apply_all_on_boot();
    pthread_create(&g_thr, nullptr, tick_loop, nullptr);
    LOG("engine up, il2cpp base %p", reinterpret_cast<void*>(il2::base()));
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeStop(JNIEnv*, jobject) {
    g_live = false;
    pthread_join(g_thr, nullptr);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeToggle(JNIEnv* env, jobject, jstring id, jboolean on) {
    const char* s = env->GetStringUTFChars(id, nullptr);
    char f[96]; flat(s, f, sizeof(f));
    engine_toggle(f, on);
    env->ReleaseStringUTFChars(id, s);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeSet(JNIEnv* env, jobject, jstring id, jint v) {
    const char* s = env->GetStringUTFChars(id, nullptr);
    char f[96]; flat(s, f, sizeof(f));
    engine_set(f, v);
    env->ReleaseStringUTFChars(id, s);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeRun(JNIEnv* env, jobject, jstring id) {
    const char* s = env->GetStringUTFChars(id, nullptr);
    char f[96]; flat(s, f, sizeof(f));
    engine_run(f);
    env->ReleaseStringUTFChars(id, s);
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_syssvc_module_NativeBackend_nativeEspFrame(JNIEnv* env, jobject, jfloatArray buf) {
    Draw local[512];
    int n = esp_frame(local, 512);
    jfloat* raw = env->GetFloatArrayElements(buf, nullptr);
    if (raw) {
        memcpy(raw, local, sizeof(Draw) * static_cast<size_t>(n));
        env->ReleaseFloatArrayElements(buf, raw, 0);
    }
    return n;
}

extern "C" JNIEXPORT jfloat JNICALL
Java_dev_syssvc_module_NativeBackend_nativePing(JNIEnv*, jobject) {
    return net_ping_value();
}
