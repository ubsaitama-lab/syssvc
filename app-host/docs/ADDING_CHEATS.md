# Adding a cheat

1. Append one line to `ModuleRegistry.modules`:
   `add(t(Section.EXTRA, "extra.quick_scope", "Quick scope"))`
   Helpers: `t` toggle, `s` slider, `c` choice, `a` action.
2. Optional: default hotkey in `ProfileStore.defaultKeymap()`.
3. Handle it in your `CheatBackend.onToggle(id, on)` — or in `NativeBackend`, which
   forwards the id to `nativeToggle()` in `native_bridge.cpp`.
4. Build. Panel, keymap page and profiles pick it up automatically.

New section: add a value to `Section`; the tab bar and pager generate themselves.

Custom logic without touching the backend:
`ModuleSpec(..., onFire = { host -> host.toast("running") })`

## Writing the native side

`native_bridge.cpp` holds `g_hooks`. Fill it:

```cpp
static void quick_scope(bool on) { /* patch */ }

void register_hooks() {
    g_hooks["extra.quick_scope"] = &quick_scope;
}