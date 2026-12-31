import json, pathlib, re, sys, xml.parsers.expat

ok = True
xmls = ["app/src/main/AndroidManifest.xml",
        "app-host/app/src/main/AndroidManifest.xml",
        "app-host/app/src/main/res/values/strings.xml",
        "app-host/app/src/main/res/values/themes.xml",
        "app-host/app/src/main/res/xml/accessibility_service_config.xml"]
reg_p = "app-host/app/src/main/java/dev/syssvc/module/ModuleRegistry.kt"
grad_p = "app-host/app/build.gradle.kts"

for p in xmls + [reg_p, grad_p]:
    if not pathlib.Path(p).exists():
        print("MISSING", p)
        ok = False

for p in [x for x in xmls if pathlib.Path(x).exists()]:
    d = xml.parsers.expat.ParserCreate()
    try:
        d.Parse(open(p, "rb").read(), True)
        print("parsed:", p)
    except xml.parsers.expat.ExpatError as e:
        print(f"PARSE ERROR {p}:{e.lineno}:{e.offset}: {e}")
        ok = False

for p in sorted([*pathlib.Path(".").glob("cheats/*.json"), *pathlib.Path(".").glob("ledger/*.json")]):
    try:
        json.load(open(p))
        print("parsed:", p)
    except Exception as e:
        print(f"JSON ERROR {p}: {e}")
        ok = False

reg = pathlib.Path(reg_p).read_text() if pathlib.Path(reg_p).exists() else ""
ids = re.findall(r'add\([a-z]\(Section\.[A-Z]+, "([^"]+)"', reg)
sliders = len(re.findall(r'add\(s\(', reg))
servers = len(re.findall(r'add\([a-z]\(Section\.(?:BAN|NET)', reg))
dupes = sorted({i for i in ids if ids.count(i) > 1})
sections = len({m for m in re.findall(r'Section\.([A-Z]+)', reg)} )
cmap = pathlib.Path("app-host/app/src/main/java/dev/syssvc/force/CommandMap.kt").read_text()
unwired = sorted(i for i in ids if f'"{i}"' not in cmap)
print("registry entries:", len(ids), "| sections:", sections, "| sliders:", sliders,
      "| server-path:", servers, "| dupes:", len(dupes), "| unwired:", len(unwired))
if len(ids) != 74:
    print("EXPECTED 74 ROWS, got", len(ids)); ok = False
if sections != 10:
    print("EXPECTED 10 SECTIONS, got", sections); ok = False
if unwired:
    print("UNWIRED IDS:", unwired); ok = False
if "net.region" in ids:
    print("region spoof should be gone"); ok = False
if len(ids) < 74:
    print("REGISTRY SHORT")
    ok = False
if dupes:
    print("DUPES:", dupes[:5])
    ok = False

g = pathlib.Path(grad_p).read_text() if pathlib.Path(grad_p).exists() else ""
for need in ['namespace = "dev.syssvc"', 'applicationId = "dev.syssvc.host"']:
    if need not in g:
        print("HOST GRADLE MISSING:", need)
        ok = False

if not ok:
    sys.exit(1)
print("preflight clean")
