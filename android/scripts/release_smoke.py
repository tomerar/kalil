#!/usr/bin/env python3
"""Release smoke test (T092): checks a minified release build without a device.

1. APK size within the budget (R16, 30 MB).
2. Every @Serializable class/data class has its generated `$$serializer` under its exact, fully
   qualified name (backup and data-repo files are decoded with them — a stripped one = failed
   restore). Objects, enums and interfaces must keep their class name.
3. Every component in the merged manifest, and every WorkManager worker, keeps its name
   (Android and WorkManager look them up by name, including after an update).

Usage (from android/): python3 scripts/release_smoke.py   (after :app:assembleRelease)
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
MAPPING = ROOT / "app/build/outputs/mapping/release/mapping.txt"
MANIFEST = ROOT / "app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml"
BUDGET = 30 * 1024 * 1024
SOURCES = list((ROOT / "app/src/main").rglob("*.kt")) + list((ROOT / "core/src/main").rglob("*.kt"))

errors = []
for f in (APK, MAPPING, MANIFEST):
    if not f.exists():
        sys.exit(f"FAIL missing build output: {f} (run :app:assembleRelease first; paths may have moved)")
if MAPPING.stat().st_mtime + 600 < APK.stat().st_mtime:
    errors.append("mapping.txt is older than the APK — stale build outputs")

size = APK.stat().st_size
print(f"APK {size / 1024 / 1024:.1f} MB (budget 30 MB)")
if size > BUDGET:
    errors.append(f"APK too large: {size} bytes")

kept = set()
for line in MAPPING.read_text(encoding="utf-8").splitlines():
    if line and not line.startswith(" ") and " -> " in line:
        original, renamed = line.rstrip(":").split(" -> ")
        if original == renamed:
            kept.add(original)

decl = re.compile(
    # Other annotations (also multi-line ones like @Entity(...)) may sit between it and the declaration.
    r"@(?:kotlinx\.serialization\.)?Serializable\b(?:\([^)]*\))?[\s\S]{0,400}?"
    r"((?:(?:data|sealed|enum|value|abstract|open|internal|private|public)\s+)*)(class|object|interface)\s+(\w+)"
)
expected = 0
for src in SOURCES:
    text = src.read_text(encoding="utf-8")
    pkg = re.search(r"^package\s+([\w.]+)", text, re.M).group(1)
    expected += len(re.findall(r"^\s*@(?:kotlinx\.serialization\.)?Serializable\b", text, re.M))  # not in comments
    for m in decl.finditer(text):
        mods, kind, name = m.group(1), m.group(2), m.group(3)
        # Nested declarations resolve as Outer$Name; accept either form, but only in our package.
        candidates = [c for c in kept if c.startswith(pkg + ".") and (c == f"{pkg}.{name}" or c.endswith("$" + name))]
        needs_serializer = kind == "class" and not any(w in mods for w in ("enum", "sealed", "abstract"))
        if needs_serializer:
            if not any(f"{c}$$serializer" in kept for c in candidates) and f"{pkg}.{name}$$serializer" not in kept:
                errors.append(f"serializer missing or renamed: {pkg}.{name}")
        elif not candidates:
            errors.append(f"serializable type missing or renamed: {pkg}.{name}")
found = len(decl.findall("\n".join(s.read_text(encoding="utf-8") for s in SOURCES)))
print(f"@Serializable declarations: {found} (annotations in source: {expected})")
if found < expected:
    errors.append(f"only {found} of {expected} @Serializable declarations understood — update the pattern")

package = "app.kalil"
manifest = MANIFEST.read_text(encoding="utf-8")
components = re.findall(r'<(?:activity|service|receiver|provider)\s[^>]*android:name="([^"]+)"', manifest)
ours = [package + c if c.startswith(".") else c for c in components]
ours = [c for c in ours if c.startswith(package + ".")]
if not ours:
    errors.append("no app components found in the merged manifest")
workers = []
for src in SOURCES:
    text = src.read_text(encoding="utf-8")
    pkg = re.search(r"^package\s+([\w.]+)", text, re.M).group(1)
    workers += [f"{pkg}.{n}" for n in re.findall(r"class\s+(\w+)\b[^{]*\)\s*:\s*CoroutineWorker\(", text, re.S)]
gone = [c for c in ours + workers if c not in kept]
print(f"manifest components: {len(ours)}, workers: {len(workers)}, missing: {len(gone)}")
errors += [f"component or worker renamed/missing: {c}" for c in gone]

# T492 (D-65): the daily app (beta / release) is plain "Kalil"/"קליל" on the home screen, never the alpha's name.
app_tag = re.search(r"<application\b[^>]*>", manifest, re.S)
label = re.search(r'android:label="([^"]+)"', app_tag.group(0)) if app_tag else None
print(f"application label: {label.group(1) if label else None}")
if not label or label.group(1) != "@string/app_name":
    errors.append(f"application label must be @string/app_name, was {label.group(1) if label else None}")

if errors:
    print("\n".join("FAIL " + e for e in errors))
    sys.exit(1)
print("release smoke: OK")
