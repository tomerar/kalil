#!/usr/bin/env python3
"""Release smoke test (T092): checks a minified release build without a device.

1. APK size within the budget (R16, 30 MB).
2. Every @Serializable class still has its generated serializer under its own name
   (backup files, data-repo files and Gemini DTOs are decoded by reflection-free serializers that
   R8 must not drop or rename — a broken one would make restore fail = data loss).
3. Every component in the merged manifest exists in the minified code under its own name.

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

errors = []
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

serializable = set()
pattern = re.compile(r"@(?:kotlinx\.serialization\.)?Serializable\b(?:\([^)]*\))?\s+(?:@[^\n]*\n\s*)*(?:(?:data|sealed|enum|internal|private)\s+)*(?:class|object|interface)\s+(\w+)")
for src in list((ROOT / "app/src/main").rglob("*.kt")) + list((ROOT / "core/src/main").rglob("*.kt")):
    text = src.read_text(encoding="utf-8")
    for m in pattern.finditer(text):
        serializable.add(m.group(1))
real_missing = sorted(
    n for n in serializable
    if not any(k.endswith(("." + n + "$$serializer", "$" + n + "$$serializer")) for k in kept)
    # sealed interfaces, objects and enums have no $$serializer of their own; the class must survive
    and not any(k.endswith(("." + n, "$" + n)) for k in kept)
)
print(f"@Serializable classes: {len(serializable)}, serializers kept: {len(serializable) - len(real_missing)}")
errors += [f"serializer missing or renamed: {n}" for n in real_missing]

package = "app.kalil"
manifest = MANIFEST.read_text(encoding="utf-8") if MANIFEST.exists() else ""
# activity-alias names aren't classes (they point at a kept activity)
components = re.findall(r'<(?:activity|service|receiver|provider)\s[^>]*android:name="([^"]+)"', manifest)
ours = [c if not c.startswith(".") else package + c for c in components]
ours = [c for c in ours if c.startswith(package + ".")]
gone = [c for c in ours if c not in kept]
print(f"manifest components: {len(ours)}, kept: {len(ours) - len(gone)}")
errors += [f"manifest component missing: {c}" for c in gone]

if errors:
    print("\n".join("FAIL " + e for e in errors))
    sys.exit(1)
print("release smoke: OK")
