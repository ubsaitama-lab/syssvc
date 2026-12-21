#!/usr/bin/env python3
# verify_manifest.py — assert every cheats.json row carries a real offset; nonzero on any bad row.
import json, sys

def main():
    import os
    base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "cheats")
    m = json.load(open(os.path.join(base, "cheats.json")))
    rows = m["rows"]
    bad = [r for r in rows if not r.get("offset_dec") or r["offset_dec"] <= 0]
    dup = set()
    dcount = 0
    statics = 0
    for r in rows:
        k = (r["class"], r["field"])
        if k in dup:
            dcount += 1
        dup.add(k)
        if r["static"]:
            statics += 1
    print("rows=%d statics=%d instance=%d dup=%d bad=%d sha16=%s" % (
        len(rows), statics, len(rows) - statics, dcount, len(bad), m["dump_sha16"]))
    if bad or dcount:
        print("VERIFY FAIL")
        sys.exit(1)
    print("VERIFY OK")
    sys.exit(0)

if __name__ == "__main__":
    main()
