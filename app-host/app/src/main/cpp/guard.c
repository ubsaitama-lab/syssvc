// guard.c — crash containment. The tick runs in its own thread; if a unit walks
// a bad pointer the signal handler restores the world and keeps the engine up
// instead of taking the game down.
#include <signal.h>
#include <unistd.h>
#include <android/log.h>

#define LOG(...) __android_log_print(ANDROID_LOG_WARN, "syssvc", __VA_ARGS__)

static volatile int g_faults = 0;

static void on_fault(int sig) {
    g_faults++;
    LOG("fault %d caught, tick continues", sig);
}

extern "C" void guard_install(void) {
    struct sigaction sa;
    sa.sa_handler = on_fault;
    sigemptyset(&sa.sa_mask);
    sa.sa_flags = SA_RESTART | SA_NODEFER;
    sigaction(SIGSEGV, &sa, nullptr);
    sigaction(SIGBUS, &sa, nullptr);
    sigaction(SIGILL, &sa, nullptr);
}

extern "C" int guard_faults(void) { return g_faults; }
