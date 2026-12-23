// native_bridge.cpp — thin client to the in-game agent (abstract unix socket).
// The app process is a foreign uid; it can never touch Free Fire memory directly.
// Everything here is "ask the agent that lives inside the game".
#include "cheat_api.h"
#include <sys/socket.h>
#include <sys/un.h>
#include <unistd.h>
#include <cstdio>
#include <cstring>
#include <cerrno>
#include <cstdlib>
#include <android/log.h>

#define TAG "syssvc-bridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

const char* kSocketName = "dev.syssvc.host.agent";
agent_link g_link;

bool agent_link::connect() {
    if (up) return true;
    int s = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (s < 0) return false;
    sockaddr_un a{};
    a.sun_family = AF_UNIX;
    a.sun_path[0] = '\0';                       // abstract namespace
    strncpy(a.sun_path + 1, kSocketName, sizeof(a.sun_path) - 2);
    socklen_t len = offsetof(sockaddr_un, sun_path) + 1 + strlen(kSocketName);
    if (::connect(s, reinterpret_cast<sockaddr*>(&a), len) != 0) {
        LOGI("connect(%s) failed: %s", kSocketName, strerror(errno));
        ::close(s);
        return false;
    }
    fd = s;
    up = true;
    LOGI("agent attached");
    return true;
}

void agent_link::drop() {
    if (fd >= 0) ::close(fd);
    fd = -1;
    up = false;
}

// verbs: A(hello) P(ping) R <hex off>  W <hex off> <dec val>
bool agent_link::cmd(const char* verb, uint32_t offset, int64_t value, int64_t* out) {
    if (!up && !connect()) return false;
    char req[64];
    int n;
    if (offset) n = snprintf(req, sizeof req, "%s %08x %lld\n", verb, offset, (long long)value);
    else        n = snprintf(req, sizeof req, "%s\n", verb);
    if (::write(fd, req, n) != n) { drop(); return false; }

    char rep[64];
    ssize_t got = ::read(fd, rep, sizeof rep - 1);
    if (got <= 0) { drop(); return false; }
    rep[got] = 0;
    if (out) *out = strtoll(rep + 2, nullptr, 16);
    return true;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativeConnect(JNIEnv*, jobject) {
    return g_link.connect() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativeDisconnect(JNIEnv*, jobject) { g_link.drop(); }

JNIEXPORT jboolean JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativeAttached(JNIEnv*, jobject) { return g_link.up ? JNI_TRUE : JNI_FALSE; }

JNIEXPORT jboolean JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativePing(JNIEnv*, jobject) {
    int64_t v = 0;
    return g_link.cmd("P", 0, 0, &v) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativeRead(JNIEnv*, jobject, jint offset) {
    int64_t v = -1;
    if (!g_link.cmd("R", static_cast<uint32_t>(offset), 0, &v)) return -1;
    return v;
}

JNIEXPORT jboolean JNICALL
Java_dev_syssvc_host_module_NativeBackend_nativeWrite(JNIEnv*, jobject, jint offset, jlong value) {
    return g_link.cmd("W", static_cast<uint32_t>(offset), value, nullptr) ? JNI_TRUE : JNI_FALSE;
}
}
