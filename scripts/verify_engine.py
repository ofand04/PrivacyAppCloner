"""Structural checks for the engine modules (run without Android tooling; not a substitute for compiling)."""
import re
import sys
import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
errors = []


def check(ok, msg):
    if not ok:
        errors.append(msg)


JAVA_ROOTS = [ROOT / "engine/src/main/java", ROOT / "engine/src/main/aidl",
              ROOT / "reflection/src/main/java", ROOT / "reflection-compiler/src/main/java"]
files = [p for r in JAVA_ROOTS for p in r.rglob("*") if p.suffix in (".java", ".aidl")]
check(len(files) > 400, f"engine sources look incomplete ({len(files)} files)")

# --- 1. package declaration matches the directory --------------------------------------------------------------------
known_classes = set()
for p in files:
    root = next(r for r in JAVA_ROOTS if r in p.parents)
    rel = p.relative_to(root).parent.as_posix().replace("/", ".")
    text = p.read_text(encoding="utf-8", errors="replace")
    m = re.search(r"^\s*package\s+([\w.]+)\s*;", text, re.M)
    if m:
        check(m.group(1) == rel, f"package mismatch in {p.relative_to(ROOT)}: {m.group(1)} vs {rel}")
        known_classes.add(f"{m.group(1)}.{p.stem}")

# --- 2. project-internal imports resolve --------------------------------------------------------------------------------
INTERNAL = ("com.ofand04.virtualandroid.engine", "com.ofand04.virtualandroid.reflection", "com.ofand04.virtualandroid.jnihook")
generated_ok = re.compile(r"\.BR[A-Z]\w*$")  # classes produced by the annotation processor
for p in files:
    text = p.read_text(encoding="utf-8", errors="replace")
    for imp in re.findall(r"^\s*import\s+(?:static\s+)?([\w.]+?)(?:\.\*)?\s*;", text, re.M):
        if not imp.startswith(INTERNAL) or imp.endswith(".R") or imp.endswith(".BuildConfig"):
            continue
        parts = imp.split(".")
        resolved = any(".".join(parts[:i]) in known_classes for i in range(len(parts), 3, -1))
        if not resolved and not generated_ok.search(imp):
            # package wildcard imports resolve to a directory
            check(any(c.startswith(imp + ".") for c in known_classes), f"unresolved import {imp} in {p.relative_to(ROOT)}")

# --- 3. manifest classes exist -----------------------------------------------------------------------------------------------
manifest = (ROOT / "engine/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
check("uses-permission" not in manifest, "engine manifest must not request permissions")
check('exported="true"' not in manifest, "engine manifest must not export components")
check("VpnService" not in manifest, "engine manifest must not declare a VPN service")
ns = "com.ofand04.virtualandroid.engine"
for name in set(re.findall(r'android:name="(\.[\w.$]+)"', manifest)):
    outer = name.lstrip(".").split("$")[0]
    cls = f"{ns}.{outer}"
    check(cls in known_classes, f"manifest class missing: {name}")
    if "$" in name:
        inner = name.split("$", 1)[1]
        src = (ROOT / "engine/src/main/java" / (cls.replace(".", "/") + ".java"))
        check(src.exists() and re.search(rf"\bclass\s+{re.escape(inner)}\b", src.read_text(encoding="utf-8")), f"nested class missing: {name}")

# --- 4. JNI: every native method has a C++ counterpart; library name matches the native build ---------------------------
cpp_text = "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in (ROOT / "engine/src/main/cpp").rglob("*")
                     if p.suffix in (".cpp", ".c", ".h"))
native_methods = []
for p in files:
    if p.suffix != ".java":
        continue
    text = p.read_text(encoding="utf-8", errors="replace")
    pkg = re.search(r"^\s*package\s+([\w.]+)\s*;", text, re.M)
    if not pkg:
        continue
    for m in re.finditer(r"\bnative\s+[\w<>\[\].]+\s+(\w+)\s*\(", text):
        native_methods.append((f"{pkg.group(1)}.{p.stem}", m.group(1)))
registered = set(re.findall(r'\{\s*"(\w+)"\s*,\s*"\([^"]*\)[^"]*"', cpp_text))
for cls, method in native_methods:
    mangled = "Java_" + cls.replace(".", "_") + "_" + method
    check(mangled in cpp_text or method in registered, f"native method without C++ counterpart: {cls}.{method}")
for cls_path in set(re.findall(r'"(com/ofand04/virtualandroid/[\w/$]+)"', cpp_text)):
    cls = cls_path.replace("/", ".").split("$")[0]
    check(cls in known_classes, f"native code refers to a missing class: {cls_path}")
mk = (ROOT / "engine/src/main/cpp/Android.mk").read_text()
modules = set(re.findall(r"LOCAL_MODULE\s*:=\s*(\w+)", mk))
loaded = set(re.findall(r'System\.loadLibrary\("(\w+)"\)', "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in files)))
check(loaded <= modules, f"loadLibrary {loaded} does not match native modules {modules}")
for src in re.findall(r"([\w/]+\.(?:cpp|c))\s*\\?", mk):
    check((ROOT / "engine/src/main/cpp" / src).exists(), f"Android.mk lists a missing source: {src}")

# --- 5. no leftover identity and no unexpected binaries ---------------------------------------------------------------------
for p in ROOT.rglob("*"):
    if not p.is_file() or ".git" in p.parts or p.suffix in (".png", ".a", ".jar", ".zip") or p.name in ("LICENSE",):
        continue
    if "build" in p.parts or p.name.startswith("verify_"):
        continue
    try:
        t = p.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        continue
    check(not re.search(r"niunaijun|black_?box", t, re.I), f"leftover upstream name in {p.relative_to(ROOT)}")
allowed_bin = {"engine/src/main/cpp/Dobby/arm64-v8a/libdobby.a", "engine/src/main/cpp/Dobby/armeabi-v7a/libdobby.a"}
bins = {p.relative_to(ROOT).as_posix() for p in ROOT.rglob("*") if p.is_file() and ".git" not in p.parts and "build" not in p.parts
        and p.suffix in (".a", ".so", ".jar", ".aar", ".apk", ".dex", ".bin")}
check(bins <= allowed_bin, f"unexpected binary files: {sorted(bins - allowed_bin)}")

# --- 6. the one prebuilt native library is pinned by hash ------------------------------------------------------------------
pins = ROOT / "engine/src/main/cpp/Dobby/SHA256SUMS"
check(pins.is_file(), "SHA256SUMS for the prebuilt native library is missing")
if pins.is_file():
    for line in pins.read_text().splitlines():
        digest, name = line.split()
        f = ROOT / "engine/src/main/cpp/Dobby" / name
        check(f.is_file() and hashlib.sha256(f.read_bytes()).hexdigest() == digest, f"hash mismatch for {name}")

if errors:
    print("Engine structure checks FAILED:")
    for e in errors[:60]:
        print(" -", e)
    print(f"({len(errors)} problems)")
    sys.exit(1)
print(f"Engine structure checks passed ({len(files)} source files, {len(native_methods)} native methods).")
