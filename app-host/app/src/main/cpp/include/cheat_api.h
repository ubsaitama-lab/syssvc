#pragma once
#include <cstdint>
#include <string>
#include <unordered_map>
#include <functional>

/**
 * Contract between the panel and the native layer.
 * Every module id from ModuleRegistry can be registered here.
 */
namespace syssvc {

using Hook = std::function<void(bool)>;

/** Resolve the base address of a loaded module by name ("libil2cpp.so" etc). */
uintptr_t base_of(const char* module);

/** Patch `size` bytes at `addr`, keeping the original for restore(). */
bool patch(uintptr_t addr, const void* bytes, size_t size);

/** Undo every patch made by patch(). */
void restore_all();

/** Registered hooks, filled by register_hooks(). */
extern std::unordered_map<std::string, Hook> g_hooks;

/** Implemented in native_bridge.cpp — user code goes here. */
void register_hooks();

} // namespace syssvc