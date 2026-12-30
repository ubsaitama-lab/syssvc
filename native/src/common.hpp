// C++17 | common.hpp | libsyssvc in-uid payload | Android 16 arm64 | shared helpers
#pragma once
#include <android/log.h>
#include <cstddef>
#include <cstdint>
#include <dlfcn.h>

#define SVTAG "syssvc"
#define SVI(...) __android_log_print(ANDROID_LOG_INFO, SVTAG, __VA_ARGS__)
#define SVE(...) __android_log_print(ANDROID_LOG_ERROR, SVTAG, __VA_ARGS__)

struct Il2cppApi {
    void* handle = nullptr;
    void* (*domain_get)() = nullptr;
    void* (*assembly_from_name)(const char*) = nullptr;
    void* (*image_from_assembly)(void*) = nullptr;
    void* (*class_from_name)(void* image, const char* ns, const char* name) = nullptr;
    void* (*field_from_name)(void* klass, const char* name) = nullptr;
    std::size_t (*field_get_offset)(void* field) = nullptr;
    void (*field_static_get_value)(void* field, void* out) = nullptr;
    void (*field_static_set_value)(void* field, void* val) = nullptr;
    bool ok() const { return handle != nullptr; }
};

int  il2_init(Il2cppApi& a);
void* find_image(const Il2cppApi& a, const char* dllName);
bool stat_write_f32(const Il2cppApi& a, const char* dll, const char* ns,
                    const char* cls, const char* fld, float v);
