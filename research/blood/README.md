# Blood scaffold

Blood is the Anomaly/OpenCode language that shipped 22 Dec 2026 — native and WASM
compile, no GC, ownership checked at compile time, MIT. It targets exactly the
shape of work the syssvc memory layer does: single-owner buffers, no allocation
in the hot path, no collector pausing the tick.

**It is not in the APK.** The payload stays Rust + C++. This folder is the port
target, kept compiling in spirit so the move is mechanical when the toolchain
settles.

## Why it is not shipped yet

- pre-alpha at 0.0.19+; the ownership checker still has gaps
- the TLS stack is unaudited
- 0.0.26 broke 0.0.19 code with a silent struct-pattern change two days after launch
- toolchain needs Clang 16+ on a Linux host — no on-phone build

A memory write that fails in Rust gives a Logcat line. One that fails in Blood
gives a compiler complaint about a pre-alpha rule that moved last week. For a
bring-up week, that is the wrong trade.

## What is ported here

`chase.blood` — the pointer-chain walker, the strongest fit in the whole engine.
A chain is owned start to finish, nothing shares, and the compiler proves nothing
escapes. Equivalent to `rust/src/lib.rs::chase`.

`scan.blood` — the 4-byte pattern scan, kept as the buffer-ownership exercise.

## What cannot move yet

- JNI entry (`blood` has no JNI bindings; a C shim would have to front it, which
  means C stays on the bridge no matter what)
- the hook trampolines (needs raw asm and the checker objects to the pointer math)

## Build check

```
bloodc build chase.blood --target aarch64-linux-android
```

Expect breakage. Pin whatever version compiles and note it in the tree before
relying on it.
