#!/data/data/com.termux/files/usr/bin/bash
# scripts/build_so.sh — build libsyssvc.so on the phone with Termux NDK r30 clang
cd "$(dirname "$0")/../so"
CC=aarch64-linux-android26-clang
"$CC" -shared -fPIC -O2 -s -fvisibility=hidden -o libsyssvc.so door.c resolver.c -llog -ldl
ls -l libsyssvc.so
