#!/data/data/com.termux/files/usr/bin/bash
# scripts/verdict.sh — eat the persisted mirror log, print PASS/FAIL with pid and uid
LOG=/sdcard/Android/data/com.dts.freefireth/files/door.log
if [ ! -f "$LOG" ]; then echo "no mirror log at $LOG"; exit 1; fi
LINE=$(grep -m1 '^door ' "$LOG" 2>/dev/null)
if [ -z "$LINE" ]; then echo "FAIL no door line in mirror"; exit 2; fi
echo "LINE: $LINE"
echo "$LINE" | grep -q 'uid=10' && echo 'FAIL uid is shell(10), module did not cross into the game' && exit 3
PID=$(echo "$LINE" | sed -n 's/.*pid=\([0-9]*\).*/\1/p')
UIDV=$(echo "$LINE" | sed -n 's/.*uid=\([0-9]*\).*/\1/p')
if echo "$UIDV" | grep -qE '^10[0-9]{3,}$'; then
  echo "PASS door opened: pid=$PID uid=$UIDV (u0_a$(($UIDV-10000)))"
else
  echo "UNEXPECTED uid=$UIDV pid=$PID"
fi
grep '^matrix done' "$LOG" | tail -1
