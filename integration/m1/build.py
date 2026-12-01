"""Build the independent M1 adapter against the locked, installed server."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("server", type=Path)
parser.add_argument("output", type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parent
patched = args.server / "libraries/net/neoforged/neoforge/21.1.248/neoforge-21.1.248-server.jar"
classpath = [patched, *sorted(args.server.glob("libraries/**/*.jar")), *sorted(args.server.glob("mods/*.jar"))]
with tempfile.TemporaryDirectory() as work:
    subprocess.run(["javac", "--release", "21", "-proc:none", "-cp", os.pathsep.join(map(str, classpath)),
                    "-d", work, *map(str, sorted(root.rglob("*.java")))], check=True)
    entries = {"META-INF/neoforge.mods.toml": root / "neoforge.mods.toml",
               "biocontainment.mixins.json": root / "biocontainment.mixins.json"}
    for base, pattern in [(Path(work), "*.class"), (root, "data/**/*.json"), (root, "assets/**/*.json")]:
        for path in base.rglob(pattern):
            entries[path.relative_to(base).as_posix()] = path
    with zipfile.ZipFile(args.output, "x") as jar:
        for name, path in sorted(entries.items()):
            # Fixed ZIP metadata keeps the Packwiz index identical across clean builds.
            info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            info.external_attr = 0o100644 << 16
            jar.writestr(info, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
