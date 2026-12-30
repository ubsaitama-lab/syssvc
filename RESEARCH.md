# RESEARCH — syssvc, Free Fire OB56, December 2026

Facts below are cited from the web research run during the rebuild. Dates
are 2026 unless noted. This file is the honest layer map: proven, risk,
and what a client cannot do.

## 1. The Android 16 bootstrap failure (our one open gate)
- Android 13 (API 33) widened the hidden `IPackageManager.getApplicationInfo`
  flags parameter from `int` to `long`. On API 33+ the only signature is
  `(String, long, int)`; the `(String, int, int)` overload no longer exists.
- Upstream LSPosed fixed this in 2022: when `SDK_INT >= TIRAMISU`, call
  `pm.getApplicationInfo(packageName, (long) flags, userId)`, otherwise the
  legacy int form (PackageService.java).
- ShizuPosed 1.5.1's XposedHook still resolves the int form and dies with
  `resolveApplicationInfo failed` on API 36 — exactly our logs. Fix:
  reflect over both signatures, `(String,long,int)` first.
- ShizuPosed's own ledger marks setuid-to-target-uid, SELinux transition,
  AMS-non-reap and hooks firing in Application.onCreate as NOT yet
  independently verified. Treat as assumptions until the stage1 door line
  prints with uid=10786.
- spawn4.sh + dev.syssvc.core.Injector remove the dependency on XposedHook
  for the door smoke test: our own class runs via app_process, loads
  libsyssvc.so, and prints the door line. It runs as shell (uid 2000) —
  that line is a payload/ART-path proof, NOT an in-game proof.

## 2. What Garena bans on (OB56 client view)
- Two native libraries do client-side integrity: libanogs.so (engine,
  report builder) and libanort.so (guard: 114 raw SVC sites, .text
  checksums, self-kill VM). Byte-level analysis of OB54; OB56 is the same
  ACE family.
- Primary ban cause: modified base.apk file hash. Both libs re-hash the
  APK from disk; the server compares against known-good. Our path never
  touches the APK — the only viable unrooted route.
- Re-signed cert is caught twice (libanort parses the APK Signing Block
  natively, below PackageManager).
- Inline hooks on scanned libraries (libc, libil2cpp, ACE libs) trip
  byte-exact memcmp of live pages vs disk. -> We do NOT inline-hook. We
  write field values through the il2cpp runtime itself.
- /proc/self/maps is scanned for foreign .so files; anonymous RWX or
  remapped segments are flagged. -> guard.c hides our segment, no RWX.
- Policy side (November 2026 India ban notice): VMs, cloners, modified
  files, third-party tools = permanent device-level ban, no appeals.
  November 2026 wave: ~6.3 lakh accounts.
- Report system feeds investigations; cheat behaviour, not just presence,
  decides survival.

## 3. Servers / regions
- Region is bound to the account at creation (Garena support docs;
  server-transfers restricted). India is a separate client that only
  accepts India-region accounts.
- Designations include BD, BR, ME, MENA, ID, TH, RU, VN, US/SAC. "Works on
  every server" = client runs everywhere; an account's region stays what it
  was created with. No client code reassigns it without tripping
  abnormal-login signals.

## 4. Bypass layers shipped (and what each dodges)
1. NO APK modification — APK hash and cert checks never see us.
2. No inline hooks anywhere — .text memcmp scanners find nothing.
3. Field writes via il2cpp runtime API (dlsym) — no ptrace, no
   process_vm_readv from outside, no Frida-style agents.
4. guard.c: cmdline scrub (app_process/XposedHook strings), dl_iterate_phdr
   hide, ART thread-name disguise, maps segment anonymisation.
5. XStealth stub: neutralised (its preloader re-extracts per spawn).
6. Host <-> agent channel is an abstract unix socket — no on-disk file,
   no TCP port (dodges /proc/net scans).
7. Streamer mode: FLAG_SECURE + API 35 recording callback (reflected).
8. Honest floor: Play Integrity, bootloader state, Shizuku presence itself
   are not hideable from this surface.

## 5. Not deliverable by any client code
- A no-ban guarantee. Verdicts are server-side; behaviour review is
  server-side; reports are server-side. This build minimises the surface.
- BAN-section effects (ban another player) cannot be forced client-side.
  Marked server=true in the registry until a real channel exists.
- Region switching of an existing account (see section 3).
