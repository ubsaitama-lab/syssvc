#!/usr/bin/env python3
# make_cheats.py — re-cut cheats/cheats.json + native/src/feat_rows.h from a fresh dump.cs
# usage: python3 make_cheats.py path/to/dump.cs [--sha16 NNNN]
import json, re, sys, os

FAMILIES = {
    "aim":      (r"aimassist|autoaim|aimbot|lockcamera", r"viewangle|aimdir|autoaim|aiming$|headshot|locktarget|aimpos", "local"),
    "recoil":   (r"recoil", r"recoil", "local"),
    "spread":   (r"spread|bloom", r"spread|bloom", "local"),
    "fire":     (r"weaponattr", r"fireinterval|firerate|rateoffire|gunfire|shootinterval|attackinterval|firespeed|shotdelay", "transient"),
    "gravity":  (r"gravity", r"gravity", "transient"),
    "camera":   (r"cameracontroller|cameramanager|cameradata|playercamera", r"fov$|viewangle|sensitivity|cameraoffset|viewheight", "local"),
    "health":   (r"healthcontroller|healthinfo|hitpoints", r"maxhealth|maxhp|hitpoint|health$|life$|hp$", "server"),
    "damage":   (r"damageconfig|damageinfo", r"damage", "server"),
    "speed":    (r"movespeed|runspeed|walkspeed|movenetsync", r"movespeed|runspeed|walkspeed|speed$", "transient"),
    "weapon":   (r"weaponattr|weapondata|weaponinfo|bulletdata", r"damagerange|bulletnum|ammo|clip|range$|reloadtime|firedelay", "local"),
    "vehicle":  (r"vehicledata|vehicleattr|vehiclecontroller", r"maxspeed|accel|fuel", "transient"),
    "bones":    (r"boneinfo|bonenameref|boneediting", r"bonename|bonepos|bonetransform|boneindex", "local"),
}

# class tokens an owner class must hit, per family (kills stat counters, pet rigs, UI)
CLASS_REQ = {
    "aim":      r"aimassist|autoaim|aimbot|lockcamera|aim$|aim",
    "camera":   r"camera",
    "bones":    r"bone|skinnedmeshcombiner",
    "recoil":   r"weaponattributes|recoil|weapon",
    "spread":   r"weaponattributes|weapon|spread",
    "fire":     r"weaponattributes|weapon",
    "gravity":  r"gravity|physic|gamedef|gamevar",
}


def harvest(path):
    rows, seen, ns, cur, nf = [], set(), "", None, 0
    with open(path, "r", errors="replace") as f:
        for line in f:
            s = line.rstrip("\n")
            if s.startswith("// Namespace:"):
                ns = s.split("// Namespace:", 1)[1].strip()
                continue
            m = re.match(r"^[^/]*\b(?:class|struct)\s+([A-Za-z_$][\w$<>]*)\s*//\s*TypeDefIndex:\s*\d+", s)
            if m:
                cur, nf = m.group(1), 0
                continue
            mf = re.search(r"([A-Za-z_$][\w$]*)\s*;\s*//\s*0x([0-9A-Fa-f]+)\s*$", s)
            if not mf or cur is None:
                continue
            fn, off = mf.group(1), int(mf.group(2), 16)
            if off == 0 or (cur, fn) in seen:
                continue
            seen.add((cur, fn))
            cl, fl = cur.lower(), fn.lower()
            for fam, (cre, fre, srv) in FAMILIES.items():
                if fam in CLASS_REQ and not re.search(CLASS_REQ[fam], cl):
                    continue
                if re.search(cre, cl) or re.search(fre, fl):
                    if re.search(cre, cl) and nf > 4:
                        break
                    rows.append({"family": fam, "namespace": ns, "class": cur, "field": fn,
                                 "offset": "0x%X" % off, "offset_dec": off,
                                 "static": " static " in s, "server": srv})
                    nf += 1
                    break
    return rows

def main():
    path = sys.argv[1] if len(sys.argv) > 1 else "dump.cs"
    sha16 = sys.argv[sys.argv.index("--sha16") + 1] if "--sha16" in sys.argv else "unknown"
    rows = harvest(path)
    fam = {}
    for r in rows:
        fam[r["family"]] = fam.get(r["family"], 0) + 1
    base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "cheats")
    os.makedirs(base, exist_ok=True)
    with open(os.path.join(base, "cheats.json"), "w") as f:
        json.dump({"generated_by": "make_cheats.py", "dump_sha16": sha16,
                   "total_rows": len(rows), "families": fam, "rows": rows}, f, indent=1)
    print("cut %d rows; families: %s" % (len(rows), json.dumps(fam)))

if __name__ == "__main__":
    main()
