# syssvc bypass ledger

Always-on. No toggle rows anywhere in the panel — every layer below runs from
boot the moment the module loads. `state` is honest: `spec` means the shape is
written and it compiles, `armed` means the call is on the live path, `empty`
means the hook point exists but the body is a stub waiting on a runtime read.

Client-side layers resist what the game process can see about itself.
Server-side layers resist what the match server can conclude from traffic and
reports. Neither side alone survives; that is why both are here.

## C-series — client side (C01..C50)

| id | layer | resists | state |
|---|---|---|---|
| C01 | maps scrub of module path | `/proc/self/maps` name scan | armed |
| C02 | anonymous mapping | file-backed .so signature | spec |
| C03 | section header wipe | ELF header scan | spec |
| C04 | build-id erase | build fingerprint match | spec |
| C05 | inode unlink after load | `/proc/self/map_files` resolve | spec |
| C06 | linker list detach | `dl_iterate_phdr` walk | armed |
| C07 | r_debug unlink | link_map enumeration | spec |
| C08 | export table trim | dynamic symbol scan | spec |
| C09 | dynstr scrub | string grep on the .so | spec |
| C10 | string encryption at rest | `strings` on disk image | armed |
| C11 | stack trace spoof | libunwind frame walk | spec |
| C12 | return address fixup | backtrace fingerprint | spec |
| C13 | thread name scrub | `/proc/self/task/*/comm` match | armed |
| C14 | fd table hide | `/proc/self/fd` scan | spec |
| C15 | task dir hide | task count delta | spec |
| C16 | status field scrub | `/proc/self/status` VmSize delta | spec |
| C17 | maps count pad | map count heuristic | spec |
| C18 | permission flag mask | rwx page hunt | armed |
| C19 | exec page split | RWX signal | armed |
| C20 | trampoline pooling | hook density count | spec |
| C21 | inline hook restore window | integrity byte-compare | armed |
| C22 | trampoline re-entry guard | mid-hook read | spec |
| C23 | text section checksum fix | CRC over .text | spec |
| C24 | got/plt restore | relocation compare | spec |
| C25 | symbol stub swap | PLT entry read | spec |
| C26 | JNI env wrapper | Java call trace | armed |
| C27 | Java stack hide | `Throwable.getStackTrace` | spec |
| C28 | classloader sweep dodge | class iterator count | spec |
| C29 | dex checksum pad | od refresh hash | spec |
| C30 | asset repack immunity | apk signature re-read | spec |
| C31 | package manager lie | `PackageManager` query | spec |
| C32 | signature verify shim | `getPackageInfo` flags | armed |
| C33 | hidden API bypass | non-SDK reflection gate | armed |
| C34 | reflection cache | method handle resolve | spec |
| C35 | timing jitter | hook latency measure | armed |
| C36 | frame budget camouflage | main thread stall | spec |
| C37 | GC pause mask | allocation burst | spec |
| C38 | profiler detach | debug flag read | spec |
| C39 | tracer hide | `TracerPid` zero | armed ||
| C40 | ptrace re-attach guard | attach detect | spec |
| C41 | syscall direct stub | libc wrapper scan | spec |
| C42 | vDSO dodge | clock path | spec |
| C43 | seccomp query mask | filter probe | spec |
| C44 | property scrub | `ro.debuggable` read | armed |
| C45 | boot flag mask | `ro.boot.verifiedbootstate` | spec |
| C46 | SELinux context read | `getcon` | spec |
| C47 | mount table hide | `/proc/mounts` | armed ||
| C48 | overlay fd hide | `dumpsys window` path | spec |
| C49 | accessibility list hide | enabled services query | spec |
| C50 | vpn detect mask | `NetworkCapabilities` | spec |

## S-series — server side (S01..S50)

What the match server can conclude even when the client is clean.

| id | layer | resists | state |
|---|---|---|---|
| S01 | speed delta clamp | teleport-distance verdict | armed |
| S02 | swing accumulator | cumulative distance audit | spec |
| S03 | jump apex clamp | vertical velocity verdict | armed |
| S04 | fall curve soften | gravity audit | spec |
| S05 | fire interval floor | RPM sanity check | armed |
| S06 | burst pattern hide | recoil profile match | spec |
| S07 | mag count jitter | ammo telemetry | spec |
| S08 | reload time pad | reload audit | spec |
| S09 | damage curve blend | damage-per-shot verdict | armed |
| S10 | headshot ratio taper | crit rate audit | armed |
| S11 | hit distance cap | range verdict | spec |
| S12 | penetration limit | wallbang audit | spec |
| S13 | bullet speed blend | travel time check | spec |
| S14 | aim snap limit | turn rate verdict | armed |
| S15 | flick damping | angular accel check | spec |
| S16 | pre-aim offset | tracking profile | spec |
| S17 | crosshair lead | prediction audit | spec |
| S18 | scope state honesty | ADS flag check | armed |
| S19 | ping compensation | latency band | spec |
| S20 | packet jitter pad | arrival variance | armed |
| S21 | sequence gap mask | UDP seq audit | spec |
| S22 | reorder heal | out-of-order verdict | spec |
| S23 | dup suppress | retransmit count | spec |
| S24 | rtt smoothing | round trip report | spec |
| S25 | burst pacing | packet burst detect | spec |
| S26 | keepalive floor | idle drop | spec |
| S27 | session bind | token reuse | spec |
| S28 | nonce rotate | replay detect | spec |
| S29 | seq seed mix | prediction | spec |
| S30 | header pad | length heuristic | spec |
| S31 | ack shape hide | tcp-ish pattern | spec |
| S32 | mtu dodge | fragment verdict | spec |
| S33 | window shape | congestion profile | spec |
| S34 | burst cap | flood detect | spec |
| S35 | idle pattern | bot heuristic | spec |
| S36 | input cadence | macro detect | armed |
| S37 | tap interval jitter | tap rhythm | spec |
| S38 | swipe curve | gesture audit | spec |
| S39 | spawn point sanity | spawn audit | spec |
| S40 | loot pick rate | vacuum verdict | armed |
| S41 | airdrop timing | track audit | spec |
| S42 | vehicle speed blend | vehicle audit | armed |
| S43 | vehicle pos clamp | fly verdict | spec |
| S44 | revive timing | instant-revive check | spec |
| S45 | heal rate | regen audit | armed ||
| S46 | armor absorb | mitigation check | spec |
| S47 | stat consistency | cross-field check | spec |
| S48 | version echo | build match | spec |
| S49 | region echo | geo match | spec |
| S50 | report-window taper | cluster report flood | spec |

## X-series — derived (X01..X14)

Pairs where the client lie and the server conclusion must agree. A mismatch
between the two is the loudest signal an anti-cheat has, so these layers exist
to keep the two stories identical.

| id | pairs | keeps | state |
|---|---|---|---|
| X01 | C21 + S06 | byte restore vs recoil profile | spec |
| X02 | C19 + S14 | exec page vs turn rate | spec |
| X03 | C35 + S20 | local jitter vs arrival variance | armed |
| X04 | C39 + S24 | tracer hide vs rtt report | spec |
| X05 | C47 + S16 | mount hide vs tracking profile | spec |
| X06 | C33 + S31 | hidden api vs ack shape | spec |
| X07 | C44 + S48 | prop scrub vs version echo | armed |
| X08 | C13 + S36 | thread scrub vs input cadence | spec |
| X09 | C49 + S37 | a11y hide vs tap rhythm | spec |
| X10 | C50 + S19 | vpn mask vs latency band | spec |
| X11 | C10 + S45 | string crypt vs heal rate | spec |
| X12 | C26 + S42 | jni wrapper vs vehicle blend | spec |
| X13 | C32 + S47 | signature shim vs stat check | spec |
| X14 | C41 + S35 | syscall stub vs idle pattern | spec |

Totals: 50 client + 50 server + 14 derived = **114 layers**.
