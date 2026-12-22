#!/usr/bin/env python3
"""Create a new app module from apps/starter.

    python3 tools/new_app.py "HourTally"            # apps/hourtally
    python3 tools/new_app.py "HourTally" --engine   # also apps/hourtally-engine (plain Kotlin)

The folder, code package (app.klabs.<id>) and Play package id (in.klabs.<id>) all come from the
app name, lower-cased with spaces and punctuation removed. Settings picks the module up by itself.
"""
import argparse
import re
import shutil
import sys
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parent.parent
STARTER = ROOT / "apps" / "starter"
TEXT = {".kt", ".kts", ".xml", ".properties", ".pro", ".md"}
# A Java or Kotlin keyword can't be part of a package name.
KEYWORDS = set(
    "abstract as assert boolean break byte case catch char class const continue default do double else enum "
    "extends false final finally float for fun goto if implements import in instanceof int interface is long "
    "native new null object package private protected public return short static strictfp super switch "
    "synchronized this throw throws transient true try typealias typeof val var void volatile when while".split()
)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("name", help='store name, e.g. "HourTally"')
    ap.add_argument("--engine", action="store_true", help="also create a plain Kotlin module for the app's logic")
    args = ap.parse_args()

    name = args.name.strip()
    app_id = re.sub(r"[^a-z0-9]", "", name.lower())
    if not re.match(r"[a-z]", app_id) or app_id in KEYWORDS:
        return fail(f'"{name}" gives the package part "{app_id}", which is not allowed')
    if len(name) > 30:
        return fail(f"Play titles are at most 30 characters; this one has {len(name)}")
    target = ROOT / "apps" / app_id
    engine = ROOT / "apps" / f"{app_id}-engine"
    for d in [target] + ([engine] if args.engine else []):
        if d.exists():
            return fail(f"{d.relative_to(ROOT)} already exists")

    shutil.copytree(STARTER, target, ignore=shutil.ignore_patterns("build", "screens"))
    for d in sorted(target.glob("src/*/kotlin/app/klabs/starter")):
        d.rename(d.with_name(app_id))
    for f in target.rglob("*"):
        if f.is_file() and f.suffix in TEXT:
            s = f.read_text(encoding="utf-8")
            s = s.replace("app.klabs.starter", f"app.klabs.{app_id}")
            if f.name == "strings.xml":
                label = escape(name).replace("'", r"\'").replace('"', r"\"")
                s = s.replace('name="app_name">Starter<', f'name="app_name">{label}<')
            f.write_text(s, encoding="utf-8")

    if args.engine:
        (engine / f"src/main/kotlin/app/klabs/{app_id}/engine").mkdir(parents=True)
        (engine / f"src/test/kotlin/app/klabs/{app_id}/engine").mkdir(parents=True)
        (engine / "build.gradle.kts").write_text('plugins {\n    id("klabs.jvm")\n}\n', encoding="utf-8")
        gradle = target / "build.gradle.kts"
        dep = f'    implementation(project(":apps:{app_id}-engine"))\n'
        s = gradle.read_text(encoding="utf-8")
        s = s.replace("dependencies {\n", "dependencies {\n" + dep, 1) if "dependencies {\n" in s else s + "\ndependencies {\n" + dep + "}\n"
        gradle.write_text(s, encoding="utf-8")

    print(f"Created apps/{app_id}  (code app.klabs.{app_id}, Play id in.klabs.{app_id})")
    print(f"Build it: ./gradlew :apps:{app_id}:assembleDebug")
    return 0


def fail(msg: str) -> int:
    print(f"error: {msg}", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
