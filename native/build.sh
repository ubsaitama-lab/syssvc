#!/system/bin/sh
# build.sh — Termux clang build of the in-uid payload (arm64)
cd "$(dirname "$0")"
CC=${CC:-clang}
$CC -shared -fPIC -O2 -s -Wl,-soname,libsyssvc.so \
  src/core_common.cpp src/aimbot_write.cpp src/recoilctrl.cpp src/spreadctrl.cpp \
  src/firectl.cpp src/physctl.cpp src/espdata.cpp src/guard.c \
  -llog -o libsyssvc.so || exit 1
ls -l libsyssvc.so
