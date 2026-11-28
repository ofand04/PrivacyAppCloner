"""Static repository checks that run without Android tooling (also run first in CI)."""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
SRC = ROOT / "app/src/main"
errors = []


def check(condition, message):
    if not condition:
        errors.append(message)


manifest_path = SRC / "AndroidManifest.xml"
manifest = ET.parse(manifest_path).getroot()

# --- permissions: INTERNET is the only one allowed -----------------------------------------------
permissions = sorted(n.attrib.get(ANDROID + "name", "") for n in manifest if n.tag == "uses-permission")
check(permissions == ["android.permission.INTERNET"], f"Unexpected permissions: {permissions}")

application = manifest.find("application")
check(application is not None, "manifest has no <application>")
if application is not None:
    check(application.attrib.get(ANDROID + "allowBackup") == "false", "allowBackup must be false")
    check(application.attrib.get(ANDROID + "usesCleartextTraffic") == "false", "cleartext must be disabled")

# --- exported components: only MainActivity -----------------------------------------------------------
activities = {a.attrib.get(ANDROID + "name"): a for a in application.findall("activity")} if application is not None else {}
for name, node in activities.items():
    exported = node.attrib.get(ANDROID + "exported")
    if name == ".MainActivity":
        check(exported == "true", "MainActivity must be exported (launcher)")
    else:
        check(exported == "false", f"{name} must not be exported")
        check(node.attrib.get(ANDROID + "process", "").startswith(":guest"), f"{name} must run in a :guestN process")
check(len([n for n in activities if n.startswith(".guest.GuestActivity")]) == 4, "expected four guest slot activities")
check(not any(c.tag in ("service", "receiver", "provider") for c in (application if application is not None else [])),
      "no services, receivers or providers are expected in the app manifest")
queries = manifest.find("queries")
check(queries is not None and not list(queries.iter("package")), "queries must list intents only, never packages")
check("QUERY_ALL_PACKAGES" not in manifest_path.read_text(), "QUERY_ALL_PACKAGES must not be requested")

app_name = application.attrib.get(ANDROID + "name") if application is not None else None
check(app_name == ".VirtualApplication", "the application class must be .VirtualApplication")
for flavor in ("lite", "full"):
    check((ROOT / f"app/src/{flavor}/java/com/ofand04/virtualandroid/VirtualApplication.kt").is_file(), f"{flavor} flavor lacks VirtualApplication")
    check((ROOT / f"app/src/{flavor}/java/com/ofand04/virtualandroid/apps/AppsBackendFactory.kt").is_file(), f"{flavor} flavor lacks AppsBackendFactory")

# --- every manifest activity class exists --------------------------------------------------------------
kotlin_files = [f for flavor in ("main", "lite", "full") for f in (ROOT / "app/src" / flavor / "java").rglob("*.kt")]
all_kotlin = "\n".join(p.read_text() for p in kotlin_files)
for name in activities:
    simple = name.rsplit(".", 1)[-1]
    check(re.search(rf"class {simple}\b", all_kotlin) is not None, f"activity class {name} not found in sources")

# --- resource references used in manifest/res exist ---------------------------------------------------
res_text = "\n".join(p.read_text() for p in list(SRC.glob("AndroidManifest.xml")) + list((SRC / "res").rglob("*.xml")))
defined = {"string": set(), "color": set(), "style": set()}
for p in (SRC / "res").rglob("values*/*.xml"):
    for node in ET.parse(p).getroot():
        if node.tag in defined:
            defined[node.tag].add(node.attrib["name"].replace(".", "_") if node.tag == "style" else node.attrib["name"])
for ref in set(re.findall(r"@(string|color|style)/([\w.]+)", res_text)):
    kind, name = ref
    check(name.replace(".", "_") in defined[kind] or name in defined[kind], f"missing resource @{kind}/{name}")
for ref in set(re.findall(r"@(xml|drawable|mipmap)/([\w]+)", res_text)):
    kind, name = ref
    found = list((SRC / "res").glob(f"{kind}*/{name}.*"))
    check(bool(found), f"missing resource @{kind}/{name}")

# --- network security + storage ------------------------------------------------------------------------
network = ET.parse(SRC / "res/xml/network_security_config.xml").getroot()
base = network.find("base-config")
check(base is not None and base.attrib.get("cleartextTrafficPermitted") == "false", "cleartext must be forbidden")

store = (SRC / "java/com/ofand04/virtualandroid/data/EncryptedProfileStore.kt").read_text()
check('"AndroidKeyStore"' in store and '"AES/GCM/NoPadding"' in store and "GCMParameterSpec(128, iv)" in store,
      "vault must use Keystore AES-GCM")

# --- source hygiene --------------------------------------------------------------------------------------------
no_log_text = "\n".join(p.read_text() for p in kotlin_files if p.name != "EngineHost.kt")
check("android.util.Log" not in no_log_text and "println(" not in no_log_text, "no logcat/stdout logging allowed")
check("addJavascriptInterface" not in all_kotlin, "no JavaScript bridges allowed")
check("Runtime.getRuntime" not in all_kotlin and "ProcessBuilder" not in all_kotlin, "no shell execution allowed")
check("allowFileAccess = false" in all_kotlin and "MIXED_CONTENT_NEVER_ALLOW" in all_kotlin, "WebView hardening missing")
check(not re.search(r"(api[_-]?key|secret|token)\s*=\s*\"[A-Za-z0-9]{12,}\"", all_kotlin, re.I), "hardcoded secret suspected")

# --- no hard-coded remote hosts anywhere in app sources ---------------------------------------------------------
hosts = re.findall(r"https?://[A-Za-z0-9][A-Za-z0-9._-]*\.[A-Za-z]{2,}", all_kotlin + "\n" + (SRC / "assets/guest/timezone.js").read_text())
check(not hosts, f"hard-coded remote hosts found: {sorted(set(hosts))}")
check("android.permission.INTERNET" in permissions[0] and len(permissions) == 1, "only INTERNET may be requested")

# --- guest assets and their test -----------------------------------------------------------------------------------
check((SRC / "assets/guest/timezone.js").is_file(), "guest time zone script missing")
check((ROOT / "scripts/test_guest_scripts.js").is_file(), "guest script tests missing")
tz_js = (SRC / "assets/guest/timezone.js").read_text()
check(tz_js.count("'__TZ__'") == 1, "timezone.js must contain the zone token exactly once")
check(not re.search(r"\b(fetch|XMLHttpRequest|WebSocket|sendBeacon|eval|importScripts)\b|new Function", tz_js), "guest script must not use network or eval")

# --- Gradle + workflows -----------------------------------------------------------------------------------------
for required in ["settings.gradle.kts", "build.gradle.kts", "gradle.properties", "app/build.gradle.kts", "README.md", "LICENSE", ".gitignore"]:
    check((ROOT / required).is_file(), f"missing {required}")
workflows = list((ROOT / ".github/workflows").glob("*.y*ml"))
check(len(workflows) >= 1, "no workflow found")
for wf in workflows:
    text = wf.read_text()
    for path in re.findall(r"(?:python3|bash|sh)\s+(scripts/[\w./-]+)", text):
        check((ROOT / path).is_file(), f"{wf.name} references missing {path}")
    for path in re.findall(r"app/[\w./*-]+", text):
        if "build/" not in path:
            check(bool(list(ROOT.glob(path))), f"{wf.name} references missing {path}")
    for task in re.findall(r"gradle --no-daemon (:[\w:]+)", text):
        check(task.startswith(":app:"), f"{wf.name} runs unknown module task {task}")
check((ROOT / "app/src/main/java/com/ofand04/virtualandroid/MainActivity.kt").is_file(), "MainActivity.kt missing")
check("applicationId = \"com.ofand04.virtualandroid\"" in (ROOT / "app/build.gradle.kts").read_text(), "package id changed")

# --- cheap Kotlin sanity: balanced braces/parens per file -----------------------------------------------------
for p in kotlin_files + list((ROOT / "app/src/test").rglob("*.kt")):
    body = re.sub(r'"""[\s\S]*?"""', '""', p.read_text())
    body = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', body)
    body = re.sub(r"'(?:\\.|[^'\\])'", "''", body)
    body = re.sub(r"//.*", "", body)
    body = re.sub(r"/\*[\s\S]*?\*/", "", body)
    for o, c in ("{}", "()", "[]"):
        check(body.count(o) == body.count(c), f"unbalanced {o}{c} in {p.relative_to(ROOT)}")

if errors:
    print("Baseline checks FAILED:")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("Repository and security baseline checks passed.")
