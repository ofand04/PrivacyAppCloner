"""Checks the manifest Android actually merged for the full build: the engine must not widen the app's access."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID = "{http://schemas.android.com/apk/res/android}"
root = Path(sys.argv[1] if len(sys.argv) > 1 else "app/build/intermediates")
candidates = sorted(p for p in root.rglob("AndroidManifest.xml") if "merged_manifest" in p.as_posix() and "full" in p.as_posix().lower())
if not candidates:
    print("No merged manifest for the full build was found under", root)
    sys.exit(1)

errors = []
manifest = ET.parse(candidates[-1]).getroot()
permissions = sorted(n.attrib.get(ANDROID + "name", "") for n in manifest if n.tag == "uses-permission")
dynamic = [p for p in permissions if p.endswith("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")]  # added by AndroidX for receivers
extra = [p for p in permissions if p != "android.permission.INTERNET" and p not in dynamic]
if extra:
    errors.append(f"unexpected permissions in the merged manifest: {extra}")
if any(n.tag == "uses-feature" and n.attrib.get(ANDROID + "required", "true") == "true" for n in manifest):
    errors.append("a required hardware feature leaked into the merged manifest")

application = manifest.find("application")
exported = []
for comp in application:
    if comp.tag in ("activity", "service", "receiver", "provider", "activity-alias"):
        name = comp.attrib.get(ANDROID + "name", "")
        if comp.attrib.get(ANDROID + "exported") == "true" and not name.endswith(".MainActivity"):
            trusted_profile_receiver = (
                comp.tag == "receiver"
                and name == "androidx.profileinstaller.ProfileInstallReceiver"
                and comp.attrib.get(ANDROID + "permission") == "android.permission.DUMP"
            )
            if not trusted_profile_receiver:
                exported.append(name)
if exported:
    errors.append(f"exported components other than the launcher: {exported[:10]}")
if application.attrib.get(ANDROID + "usesCleartextTraffic") != "false":
    errors.append("cleartext traffic must stay disabled in the merged manifest")
if application.attrib.get(ANDROID + "allowBackup") != "false":
    errors.append("allowBackup must stay false in the merged manifest")

if errors:
    print("Merged manifest checks FAILED:")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print(f"Merged manifest checks passed ({candidates[-1]}): permissions={permissions}")
