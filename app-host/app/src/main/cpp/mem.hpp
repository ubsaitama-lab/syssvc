// syssvc native engine — safe process memory access (arm64, in-process)
#pragma once
#include <cstdint>
#include <cstring>
#include <cstdio>
#include <unistd.h>
#include <sys/uio.h>

template <typename T>
static inline T rd(uintptr_t a) {
    if (!a) return T{};
    T v{};
    struct iovec local{&v, sizeof(T)};
    struct iovec remote{reinterpret_cast<void*>(a), sizeof(T)};
    ssize_t n = process_vm_readv(getpid(), &local, 1, &remote, 1, 0);
    if (n != static_cast<ssize_t>(sizeof(T))) return T{};
    return v;
}

template <typename T>
static inline bool wr(uintptr_t a, T v) {
    if (!a) return false;
    struct iovec local{&v, sizeof(T)};
    struct iovec remote{reinterpret_cast<void*>(a), sizeof(T)};
    ssize_t n = process_vm_writev(getpid(), &local, 1, &remote, 1, 0);
    return n == static_cast<ssize_t>(sizeof(T));
}

static inline float rdf(uintptr_t a) { return rd<float>(a); }
static inline bool wrf(uintptr_t a, float v) { return wr<float>(a, v); }
static inline bool rdb(uintptr_t a) { return rd<uint8_t>(a); }
static inline bool wrb(uintptr_t a, bool v) { return wr<uint8_t>(a, v ? 1 : 0); }

// page-aligned guard for cold pointers
static inline bool mapped(uintptr_t a) {
    if (!a || (a & 0xFFFFFFFF00000000ull) != 0) return false;
    char buf[8];
    struct iovec local{buf, 1};
    struct iovec remote{reinterpret_cast<void*>(a), 1};
    return process_vm_readv(getpid(), &local, 1, &remote, 1, 0) == 1;
}

// follow a pointer chain safely; first bad link returns 0
template <typename... Offs>
static inline uintptr_t follow(uintptr_t base, Offs... offs) {
    uintptr_t cur = base;
    for (uintptr_t o : {static_cast<uintptr_t>(offs)...}) {
        if (!mapped(cur + o)) return 0;
        cur = rd<uintptr_t>(cur + o);
        if (!mapped(cur)) return 0;
    }
    return cur;
}
