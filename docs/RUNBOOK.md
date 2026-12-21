# RUNBOOK — build, wire, deploy

1. **Module APK** (stage 1 unchanged): CI `assembleDebug` compiles the native payload into
   `app/src/main/jniLibs/arm64-v8a/libsyssvc.so` — or in Termux: `sh native/build.sh` then
   deploy to `/data/local/tmp/libsyssvc.so` (mode 755) for the Stage1 fallback path.
2. **Host panel**: `app-host/` is a separate Gradle module, not yet wired into
   settings.gradle.kts (keeps the module CI green). Wire with `include(":app-host")` and add
   the Shizuku deps (`dev.rikka.shizuku:api:13.1.5` + `:provider`), then assembleDebug.
3. **Force-grant**: first connect after install fires `pm grant` + `appops` over uid 2000 —
   no dialogs. Not grantable at shell: `MANAGE_OVERLAY_PERMISSION` UI confirm on some OEMs.
4. **Streamer mode**: API 35 `addScreenRecordingCallback` auto-arms `FLAG_SECURE`; the manual
   bind is MENU+VOL_DOWN. FLAG_SECURE also hides your own screenshots.
5. **The door (unchanged)**: `XposedHook.dex` needs the `getApplicationInfo(String,long,int)`
   patch before any spawn reaches our module. Until then, everything here is staged.
