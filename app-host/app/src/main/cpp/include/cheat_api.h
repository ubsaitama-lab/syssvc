#pragma once
#include <jni.h>
#include <cstdint>

struct agent_link {
    int fd = -1;
    bool up = false;
    bool connect();
    void drop();
    bool cmd(const char* verb, uint32_t offset, int64_t value, int64_t* out);
};

extern agent_link g_link;
extern const char* kSocketName;
