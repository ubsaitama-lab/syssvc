# syssvc stage1 — door test + resolver

Proves in-uid injection on the unrooted Redmi 15 (Shizuposed -> Free Fire OB56),
then walks all 812 registry rows and prints the resolve matrix.
No root. No modified APK. The game APK stays byte-identical.

## Files

```
so/door.c            JNI_OnLoad: door pid= uid= il2cpp= verdict, maps waiter, resolver thread
so/resolver.c        dlsym il2cpp api, probes 812 rows, prints matrix
so/registry.h        generated: 812 rows (689 ok, 14 absent, 109 engine), sha-pinned
ledger/registry.json the source of registry.h, re-cut from dump.cs
app/                 Shizuposed module scaffold (xposed_init + java_init.list, Stage1.kt)
scripts/             build_so.sh, deploy.sh, run.sh, log.sh, verdict.sh, make_registry.py
.github/workflows/   gradle assembleDebug -> artifact APK
```

## Cold start, numbered

1. Build the lib on the phone:
   `cd <repo>/scripts && ./build_so.sh`   (Termux NDK r30 clang, arm64, -O2, stripped)
2. Grab a Shizuku shell and deploy:
   `cd <repo>/scripts && ./deploy.sh`     (puts libsyssvc.so into /data/local/tmp, mode 0755)
   If rish won't answer (timeout), do the copy by hand in MT Manager's shell:
   `cp /data/local/tmp/../path/libsyssvc.so /data/local/tmp/ && chmod 0755 /data/local/tmp/libsyssvc.so`
3. Scope Free Fire in Shizuposed (module list -> enable, tap its scope, pick com.dts.freefireth).
4. Install the APK:
   `cd <repo> && git add -A && git commit -m stage1 && git push` -> Actions -> syssvc-debug-apk
   -> install the artifact on the phone.
   (Alternative: `gradle :app:assembleDebug` if Termux has gradle; the wrapper is generated inside CI, so push first and pull the artifact if Termux does not.)
5. Clear the log and cold start the game THROUGH the module:
   `cd <repo>/scripts && ./run.sh`        (clears logcat, launches com.dts.freefireth)
   The launcher icon gives a clean uninjected process. Every session goes through run.sh.
6. Read the verdict:
   `cd <repo>/scripts && ./verdict.sh`
   or MT Manager -> Tools -> Logcat, tag `stage1`.

## What PASS and FAIL look like

- PASS:  `door pid=20471 uid=10123 il2cpp=0x...`  (uid >= 10000, i.e. u0_a123)
         followed later by `matrix done rows=812 ok=... mismatch=0 absent=14 engine=109`
         (absent=14 are the known phantom value__ rows plus the 2 real holes; any
         mismatch>0 means a drifted offset)
- FAIL:  no `door` line at all -> Shizuposed never called handleLoadPackage into the game
         (see fallback below)
- FAIL:  `door pid=... uid=10` -> the lib ran as shell, NOT inside the game process
         (wrong load path, check the scope and the System.load fallback)

## Rollback

Remove scope from Shizuposed, uninstall the module APK, `rm /data/local/tmp/libsyssvc.so`
and `/sdcard/Android/data/com.dts.freefireth/files/door.log`. The game APK was never touched.

## Fallback if the door fails

Stage2 is the spawn-injector door: launch Free Fire through an injected app_process
(the MADARA self-ADB flow) instead of relying on Shizuposed to cross into a third-party
process. Same libsyssvc.so, same door line, same verdict script.
