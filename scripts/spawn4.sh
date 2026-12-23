#!/system/bin/sh
# spawn4.sh — boot our own entry class. dex comes from the module APK
# (CI artifact syssvc-core-dex); copy it to /data/local/tmp/syssvc-core.dex.
PKG=com.dts.freefireth
U=$(pm list packages -U $PKG 2>/dev/null | sed -n "s/.*uid:\([0-9]*\).*/\1/p" | head -1)
[ -z "$U" ] && U=$(dumpsys package $PKG 2>/dev/null | sed -n "s/.*userId=\([0-9]*\).*/\1/p" | head -1)
[ -z "$U" ] && { echo "no uid for $PKG"; exit 1; }
echo "target uid=$U"
exec /system/bin/app_process64 -Xverify:none -Xhidden-api-policy:enabled \
  -Xcore-platform-api-policy:enabled \
  -Djava.class.path=/data/local/tmp/syssvc-core.dex \
  /system/bin dev.syssvc.core.Injector "$PKG" 0 "$U"
