# FORCE_LEDGER — what the door test measures, and how to read it

Dated 2026-12-23. Every line below prints on logcat tag `stage1`. The test decides
nothing; it only reports what the kernel and the runtime did.

## The four load-bearing assumptions

| # | Assumption | Verdict line | PASS reads | FAIL reads |
|---|------------|--------------|------------|------------|
| 1 | shell may enter the game's uid | `ledger1 setuid(10786) -> … uid now=…` | `uid now=10786` | `uid now=2000` or `setuid refused` |
| 2 | SELinux context follows the uid | `nvo ctx=…` | `u:r:platform_app:s0:…` or any app domain | `u:r:shell:s0` |
| 3 | process survives the transition | `ledger3 alive pid=… after payload` | process visible in `ps -A` after spawn | process gone → AMS/LMKD reaped it |
| 4a | app runtime boots | `ledger4a activitythread attach(false) ok` | both steps closed | `bootstrap returned early: …` |
| 4b | game classes are reachable | `ledger4b ffapp [visible]` | `visible` | `hidden or load fail: …` |

Plus the door line itself, same shape as the original door:

```
door pid=1234 uid=10786 il2cpp=0x7…   ← only this uid value means we are inside
```

`il2cpp=0x(nil)` on the door line is expected — the game library maps later; the
poll thread prints `nvo il2cpp base=…` when it appears.

## Known-bad outcomes and what they mean

- `uid still 2000` + `setuid refused: EPERM` → the RED flag this whole stage exists
  to find: on this ROM the shell app_process is not allowed to drop into app uids.
  Fallback stays as shipped: the framework entry (Stage1) still arms the packaged
  payload if the runtime ever delivers the game process.
- `ctx=shell` after a successful setuid → SELinux domain does not follow uid on
  this ROM; file access inside the game dir will be denied even at the right uid.
- alive but `ActivityThread attach` throws → boot the game via its own launcher
  path normally started by the runtime, and let the payload ride in through Stage1
  instead of the forced bootstrap.

## Run it on the phone

1. Build once in termux (NDK r30):
   `sh scripts/build_so.sh` then copy to `/data/local/tmp/libsyssvc.so` per
   `scripts/deploy.sh`.
2. Get the dex onto the device (`syssvc-core-dex` artifact → rename to
   `syssvc-core.dex` → `/data/local/tmp/`).
3. One line per paste in termux:

```bash
sh ~/rish/rish -c 'cp /sdcard/Download/syssvc-core.dex /data/local/tmp/syssvc-core.dex; chmod 644 /data/local/tmp/syssvc-core.dex'
```

```bash
sh ~/rish/rish -c 'cp /sdcard/Download/libsyssvc.so /data/local/tmp/libsyssvc.so; chmod 755 /data/local/tmp/libsyssvc.so'
```

```bash
sh ~/rish/rish -c 'nohup sh /data/local/tmp/spawn4.sh >/data/local/tmp/spawn4.log 2>&1 & sleep 5; cat /data/local/tmp/spawn4.log'
```

```bash
logcat -d -s stage1 | tail -40
```

## What the ledger deliberately does NOT claim

- It never claims the game's own `Application.onCreate` fired — that line only
  exists when a real runtime (zygote+AMS) started the process, which this test
  cannot force from uid 2000. `ledger4a/4b` measure *our* bootstrap attempt.
- A PASSED ledger still does not promise the verdict from Garena's side; the
  extra library in the maps stays a residual surface.