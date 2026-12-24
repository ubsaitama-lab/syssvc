# WHAT_CHANGED — host behaviour patch (no UI changes)

Every change below is behaviour only. No composable, screen route, string, colour,
layout modifier or cheat name/section/order was touched. Checks ran against the
untouched original in home/scratch/orig and the module registry source.

## app/src/main/AndroidManifest.xml
+ `moe.shizuku.manager.permission.API`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
+ `<provider rikka.shizuku.ShizukuProvider authorities="${applicationId}.shizuku">`
  (exact contract from RikkaApps/Shizuku-API; lets Shizuku hand us its binder)

## app/build.gradle.kts  (restored; tree lacked it, zip only carried text exports)
+ shizuku api/provider 13.1.5, compose plugin id, all deps from the original UI build

## NEW dev/syssvc/PermBroker.kt
One ordered chain fired from MainActivity.onResume, with 20s per-item cooldown:
1) Shizuku requestPermission (auto-fired on every resume; auto-continues on grant callback)
2) overlay settings deep-link  3) POST_NOTIFICATIONS request
4) ignore-battery-optimisations deep-link  5) accessibility settings deep-link
`PermBroker.summary()` returns one live ●/○ line per system — nothing stored.

## NEW dev/syssvc/module/ModuleClient.kt
Implements CheatBackend. Binds `dev.syssvc` / `.ForceSvc` by Messenger (codes 1..6),
auto-rebind on disconnect, and falls back to NativeBackend while unbound, so existing
behaviour is preserved even before the module runs.

## dev/syssvc/Prefs.kt
+ `keymapLive` reads `AccessibilityManager.getEnabledAccessibilityServiceList()`
+ `keymapBeating` reads the service instance heartbeat
No stored keymap flag remains anywhere.

## dev/syssvc/KeyAccessibilityService.kt
+ companion: `enabled(ctx)` live check, `beating()` heartbeat (lastBeat timestamp)
+ `onAccessibilityEvent` and `onKeyEvent` refresh the heartbeat
+ `onUnbind`/`onDestroy` clear `instance`

## dev/syssvc/MainActivity.kt
+ `onResume()` calls `PermBroker.pulse(this)` and shows `summary()` in the status line
Launch flow, gate and buttons otherwise byte-identical.

## dev/syssvc/OverlayService.kt
OLD: `private val backend: CheatBackend = NativeBackend()`
NEW: `private val backend: CheatBackend = ModuleClient(this)`
Every toggle/slider/choice/fire already routes through this one object, so all cheat
switches now reach the module without touching PanelScreen or the registry at all.

## NOT changed (verified by diff)
- ui/PanelScreen.kt, ui/KeymapScreen.kt, all res/ files: identical to original
- module/ModuleRegistry.kt: identical (same 96 specs, same sections, same order)
- cpp/*: identical
