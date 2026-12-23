# syssvc

Floating panel + keymap + cheat registry for Free Fire, on a non-rooted device,
through Shizuposed (LSPosed-over-Shizuku). No root, no APK patching.

Ten sections, 77 entries. Names front the offset; the offset lives behind the name.

## Layers
- `ui/`      screens: panel, keymap, gestures, profiles
- `module/`  registry + backends (native socket agent)
- `cpp/`     bridge to the in-game agent
- `TapLayer` 3+ finger tap sequences, no density change
- `KeyAccessibilityService` hardware keys, mouse, volume rocker

## Build
CI builds `syssvc.apk` and the module APK (`module/`) on every push.
