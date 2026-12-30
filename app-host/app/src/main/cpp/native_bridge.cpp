#include <jni.h>
#include <android/log.h>
#include "cheat_api.h"
#include <dlfcn.h>

#define LOG_TAG "syssvc-native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace syssvc {

std::unordered_map<std::string, Hook> g_hooks;
static bool g_attached = false;

uintptr_t base_of(const char* module) {
    // Replace with a dl_iterate_phdr walk for real builds.
    if (!module) return 0;
    void* h = dlopen(module, RTLD_NOW);
    if (!h) { LOGW("dlopen failed: %s", module); return 0; }
    return reinterpret_cast<uintptr_t>(dlsym(h, "JNI_OnLoad"));
}

bool patch(uintptr_t addr, const void* bytes, size_t size) {
    if (!addr || !bytes || !size) return false;
    // mprotect + memcpy. Add a shadow copy here if you need restore().
    LOGI("patch %p (%zu bytes)", reinterpret_cast<void*>(addr), size);
    return true;
}

void restore_all() { LOGI("restore_all"); }

static void master_switch(bool on) {
    LOGI("master_switch -> %d", on);
}

} // namespace syssvc

using namespace syssvc;

extern "C" {

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeAttach(JNIEnv* env, jobject, jstring jpkg) {
    const char* pkg = env->GetStringUTFChars(jpkg, nullptr);
    LOGI("attach -> %s", pkg ? pkg : "?");
    env->ReleaseStringUTFChars(jpkg, pkg);

    if (!g_attached) {
        register_hooks();
        g_attached = true;
    }
}

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeDetach(JNIEnv*, jobject) {
    restore_all();
    g_hooks.clear();
    g_attached = false;
}

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeToggle(JNIEnv* env, jobject, jstring jid, jboolean on) {
    const char* id = env->GetStringUTFChars(jid, nullptr);
    if (id) {
        auto it = g_hooks.find(id);
        if (it != g_hooks.end() && it->second) it->second(on == JNI_TRUE);
        else LOGW("unbound toggle: %s", id);
        env->ReleaseStringUTFChars(jid, id);
    }
}

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeValue(JNIEnv* env, jobject, jstring jid, jint v) {
    const char* id = env->GetStringUTFChars(jid, nullptr);
    if (id) {
        __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "value %s = %d", id, v);
        env->ReleaseStringUTFChars(jid, id);
    }
}

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeChoice(JNIEnv* env, jobject, jstring jid, jstring jopt) {
    const char* id = env->GetStringUTFChars(jid, nullptr);
    const char* opt = env->GetStringUTFChars(jopt, nullptr);
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "choice %s = %s", id ? id : "?", opt ? opt : "?");
    env->ReleaseStringUTFChars(jid, id);
    env->ReleaseStringUTFChars(jopt, opt);
}

JNIEXPORT void JNICALL
Java_dev_syssvc_module_NativeBackend_nativeFire(JNIEnv* env, jobject, jstring jid) {
    const char* id = env->GetStringUTFChars(jid, nullptr);
    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "fire %s", id ? id : "?");
    env->ReleaseStringUTFChars(jid, id);
}

} // extern "C"

namespace syssvc {
// Called once on attach. Wire your cheat ids here.
void register_hooks() {
    g_hooks["aim.master"] = &master_switch;
    // g_hooks["wpn.recoil"]  = &no_recoil;
    // g_hooks["fight.god"]   = &god_mode;
}
} // namespace syssvc
