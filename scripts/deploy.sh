#!/data/data/com.termux/files/usr/bin/bash
# scripts/deploy.sh — stage the .so into /data/local/tmp through rish (Shizuku, uid 2000)
set -e
cd "$(dirname "$0")/../so"
[ -f libsyssvc.so ] || { echo "no libsyssvc.so -- run scripts/build_so.sh first"; exit 1; }
RISH="$(command -v rish 2>/dev/null || true)"
[ -x ~/rish/rish ] && RISH=~/rish/rish
if [ -z "$RISH" ]; then
  echo "rish not found. Copy by hand in MT Manager shell:"
  echo "  cp /path/to/libsyssvc.so /data/local/tmp/ && chmod 0755 /data/local/tmp/libsyssvc.so"
  exit 1
fi
"$RISH" -c 'mkdir -p /data/local/tmp && chown shell:shell /data/local/tmp && cat > /data/local/tmp/libsyssvc.so' < libsyssvc.so
"$RISH" -c 'chmod 0755 /data/local/tmp/libsyssvc.so && id'
echo "deployed: /data/local/tmp/libsyssvc.so"
