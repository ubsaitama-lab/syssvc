# Rattle scaffold

Rattle is a proof-chain / constraint language: you state what a value must satisfy
and it emits the chain that drives it there. That is a close match for the aim
math, where every write is a constraint (`head bone`, `inside FOV`, `settle in N
frames`) rather than a line of arithmetic.

**Not in the APK.** x86-64 research preview — it emits for the host, not for
arm64 Android, so nothing it produces can load in Free Fire today.

## What is ported here

`aim_chain.rattle` — the rage aim constraint set written out declaratively:
target is the head bone, the FOV gate is removed rather than widened, settling
frames are zero. Reads as a spec of what `native/units/aim.cpp::rage_tick` does
imperatively.

## What is wrong with it for shipping

- x86-64 output only; no aarch64 backend
- no JNI, no ndk integration
- the solver runs at build time, so a per-build offset change means a rebuild of
  the chain, not a value edit

A declarative aim spec is still worth having in the tree: when the address layer
moves, the constraints do not. Only the constants under them move.

## Build check

```
rattle check aim_chain.rattle --goal head
```
