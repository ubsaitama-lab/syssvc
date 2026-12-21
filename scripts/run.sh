#!/data/data/com.termux/files/usr/bin/bash
# scripts/run.sh — clear log, then cold-start Free Fire through the module
RISH=rish
if [ -x ~/rish/rish ]; then RISH=~/rish/rish; fi
"$RISH" -c 'logcat -c'
echo "log cleared; launching Free Fire"
am start -n com.dts.freefireth/com.dts.freefireth.FFMainActivity \
  || monkey -p com.dts.freefireth -c android.intent.category.LAUNCHER 1
echo "launched; read scripts/log.sh"
