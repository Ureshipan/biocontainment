"""Build the pinned MCTest NeoForge sources against an installed test client."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

REVISION = "8f15a59bd236270778938bea3d918f48390f0f15"
NEOFORGE = "21.1.248"

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("source", type=Path, help="checkout of the pinned MC-Test revision")
parser.add_argument("client", type=Path, help="installed NeoForge client")
parser.add_argument("jspecify", type=Path, help="jspecify 1.0.0 compile-only JAR")
parser.add_argument("output", type=Path)
args = parser.parse_args()
revision = subprocess.check_output(["git", "-C", args.source, "rev-parse", "HEAD"], text=True).strip()
if revision != REVISION:
    parser.error(f"expected MCTest revision {REVISION}")

libraries = args.client / "libraries"
patched = libraries / f"net/neoforged/neoforge/{NEOFORGE}/neoforge-{NEOFORGE}-client.jar"
if not patched.is_file() or not args.jspecify.is_file():
    parser.error("the patched NeoForge client and jspecify JAR are required")

source_roots = [args.source / loader / "src/main" for loader in ("common", "neoforge")]
sources = [path for root in source_roots for path in sorted((root / "java").rglob("*.java"))]
properties = dict(line.split("=", 1) for line in (args.source / "gradle.properties").read_text().splitlines()
                  if "=" in line and not line.startswith("#"))
classpath = os.pathsep.join(map(str, [patched, *sorted(libraries.rglob("*.jar")), args.jspecify]))

with tempfile.TemporaryDirectory() as work:
    classes = Path(work)
    subprocess.run(["javac", "--release", "21", "-proc:none", "-cp", classpath,
                    "-d", classes, *sources], check=True)
    with zipfile.ZipFile(args.output, "x", zipfile.ZIP_DEFLATED) as jar:
        for path in sorted(classes.rglob("*.class")):
            jar.write(path, path.relative_to(classes).as_posix())
        for root in source_roots:
            resources = root / "resources"
            for path in sorted(resources.rglob("*")):
                if path.is_file():
                    value = re.sub(r"\$\{(\w+)\}", lambda match: properties[match[1]], path.read_text())
                    jar.writestr(path.relative_to(resources).as_posix(), value)
        jar.write(args.source / "LICENSE", "LICENSE")
