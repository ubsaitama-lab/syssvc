/* C++17 | agent.cpp | abstract-socket server inside the game process for the host app.
 * Verbs mirror the host bridge exactly: A hello · P ping · R <hex> · W <hex> <dec>.
 * Addresses are base-relative until a class resolver binds; beyond the door stage the
 * resolver family supplies the real bases. Data-only word ops; no .text writes. */
#include <cstddef>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <unistd.h>
#include <pthread.h>
#include <sys/socket.h>
#include <sys/un.h>
#include <android/log.h>

#define G_TAG "syssvc-agent"
#define GI(...) __android_log_print(ANDROID_LOG_INFO, G_TAG, __VA_ARGS__)

extern "C" {
uint64_t svc_safe_read_word(uintptr_t addr);
int      svc_safe_write_word(uintptr_t addr, uint64_t v);
void     svc_agent_set_base(uintptr_t b);
}

static volatile uintptr_t g_base = 0;

void svc_agent_set_base(uintptr_t b) { g_base = b; }

static void reply(int fd, const char* body) { (void)::write(fd, body, strlen(body)); }

static void* serve(void*) {
    int s = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (s < 0) return nullptr;
    sockaddr_un a{};
    a.sun_family = AF_UNIX;
    const char* name = "dev.syssvc.host.agent";
    a.sun_path[0] = '\0';
    strncpy(a.sun_path + 1, name, sizeof(a.sun_path) - 2);
    socklen_t len = offsetof(sockaddr_un, sun_path) + 1 + strlen(name);
    if (bind(s, reinterpret_cast<sockaddr*>(&a), len) != 0 || listen(s, 4) != 0) {
        ::close(s);
        GI("bind failed (already serving?)");
        return nullptr;
    }
    GI("serving host protocol on abstract socket");
    for (;;) {
        int c = accept(s, nullptr, nullptr);
        if (c < 0) continue;
        char req[64] = {0};
        ssize_t n = ::read(c, req, sizeof req - 1);
        if (n <= 0) { ::close(c); continue; }
        char out[80];
        char verb = req[0];
        if (verb == 'A' || verb == 'P') {
            snprintf(out, sizeof out, "OK base=%lx\n", (unsigned long)g_base);
        } else if (verb == 'R') {
            uintptr_t off = strtoul(req + 2, nullptr, 16);
            uint64_t v = g_base ? svc_safe_read_word(g_base + off) : 0;
            snprintf(out, sizeof out, "OK %llx\n", (unsigned long long)v);
        } else if (verb == 'W') {
            char* sp = nullptr;
            uintptr_t off = strtoul(req + 2, &sp, 16);
            uint64_t v = strtoull(sp, nullptr, 10);
            int r = g_base ? svc_safe_write_word(g_base + off, v) : -1;
            snprintf(out, sizeof out, "%s\n", r == 0 ? "OK" : "NG");
        } else {
            snprintf(out, sizeof out, "NG bad verb\n");
        }
        ::write(c, out, strlen(out));
        ::close(c);
    }
}

__attribute__((constructor)) static void agent_init(void) {
    pthread_t t;
    if (pthread_create(&t, nullptr, serve, nullptr) == 0) pthread_detach(t);
}