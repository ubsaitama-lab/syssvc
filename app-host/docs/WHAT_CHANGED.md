# Host tree changes

The host is your own tree with a bounded set of repairs and one restyle. The module (`app/`) is untouched.

## Crash hardening

- `Prefs` no longer holds a `lateinit` store. It is nullable, `ensure()` is idempotent and every getter returns its default instead of throwing, so a Service, a receiver or a cold accessibility bind cannot outrun initialisation.
- New `SysApp` (Application) calls `Prefs.ensure` at process start. Registered as `android:name=".SysApp"`.
- `BootReceiver` existed with no manifest entry and never fired. It is registered now, together with `RECEIVE_BOOT_COMPLETED`.
- `KeyAccessibilityService`: `onCreate`, `onServiceConnected`, `onAccessibilityEvent`, `onKeyEvent`, `tap` and `play` are each wrapped; failures log under tag `syssvc` and return a safe value instead of killing the process.
- `OverlayService`: `onCreate` body is guarded, every `WindowManager.addView` (panel, ball, sheets, tap layer) is guarded and destroys its host on failure, and `showPanel` refuses to run without overlay permission.
- `MainActivity`: creation, resume pulse, gate reveal and each button action are guarded; a failure prints the exception name in the status line instead of crashing.

## Permission loop

`PermBroker` pushes the accessibility page at most once per 15 s and only while the live `AccessibilityManager` list says the service is off AND its heartbeat is stale. Granting it ends the nagging instead of restarting it on every reopen. The Shizuku → overlay → notification → battery chain is unchanged in order.

## Disguise

- App label `Settings`, notification title `Settings panel active`, accessibility text reworded to read like a system key bridge.
- No `syssvc` string in the UI. Panel header reads `System panel`.

## Panel restyle (card stack)

The panel is rebuilt on the card layout: header with a tinted glyph tile, title and a filled settings button, a hairline rule, a bold page title, a bordered SESSION card with two full-width buttons, a SERVICE LINK card with a live BOUND/UNBOUND chip and status line, then the search pill, the section rail and the rows in bordered groups.

`link` is polled once a second from `ModuleClient.isBound`, so the chip tells the truth about the module instead of guessing. All 80 registry controls, sliders, choices, the keymap page, profiles, streamer mode and the ball are still wired.

## Still open

Module-side `ForceSvc` is pass 2. Until it exists the chip stays UNBOUND and calls fall through to `NativeBackend`.

## Pass 4 — crash trap, guarded overlay, HyperOS gate

- `SysApp` now installs an uncaught-exception handler: the last trace goes to `filesDir/crash.txt` and the activity prints it into the status line, so a crash is readable on the phone with no logcat.
- `OverlayService`: `accentColor()` falls back to the default violet when a profile accent string is malformed (that `Color.parseColor` threw straight into the show path). `showPanel()` is one try/catch that reports the failing message in a toast instead of killing the process, and `startForeground` has a no-channel fallback plus a refusal toast.
- `MainActivity` rebuilt in Compose as the settings page: header tile + gear, hairline, `Settings` title, search pill (numeric keyboard, gate 849206), status chips, SESSION card with the two filled buttons, KEY AND GESTURE BRIDGE card with a live LIVE/OFF pill, then icon-tile rows with chevrons. No matrix rain, so text no longer sits on top of glyphs.
- `statusText` prints `Overlay failed: …` when the service will not start, so the panel button reports instead of silently dying.

## identical UI pass
- Settings page + dark console restyled to the reference: #FAFAFA ground, white 18dp cards, 36dp tinted tiles, #16357A buttons, #7C5CFF accent.
- 21 vector icons added (row glyphs, section glyphs, chevron); gear tile + launcher gear PNGs generated.
- PanelScreen header uses the gear tile, rows use per-section icons.
- PanelScreen: the resource import is now `import dev.syssvc.R as Res` (icons read `Res.drawable.*`). Theme.kt declares `val R = 18.dp`, so `R` in that file was the corner radius, not the resource class.
