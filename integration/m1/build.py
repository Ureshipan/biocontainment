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
    with zipfile.ZipFile(args.output, "x", zipfile.ZIP_DEFLATED) as jar:
        jar.write(root / "neoforge.mods.toml", "META-INF/neoforge.mods.toml")
        jar.write(root / "biocontainment.mixins.json", "biocontainment.mixins.json")
        for base, pattern in [(Path(work), "*.class"), (root, "data/**/*.json")]:
            for path in sorted(base.rglob(pattern)):
                jar.write(path, path.relative_to(base))
