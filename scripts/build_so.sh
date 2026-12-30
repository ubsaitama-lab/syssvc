#!/data/data/com.termux/files/usr/bin/bash
# scripts/build_so.sh — build libsyssvc.so on the phone with Termux NDK r30 clang
cd "$(dirname "$0")/../native/src"
CXX=aarch64-linux-android26-clang++
"$CXX" -shared -fPIC -O2 -s -fvisibility=hidden -o /data/data/com.termux/files/home/libsyssvc.so *.cpp *.c -llog -ldl
ls -l /data/data/com.termux/files/home/libsyssvc.so
