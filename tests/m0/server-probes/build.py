#!/usr/bin/env python3
"""Build the M0 server probes from an installed disposable NeoForge server."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import zipfile


def build(server: Path, destination: Path, include_m1: bool = False) -> None:
    patched = server / "libraries/net/neoforged/neoforge/21.1.248/neoforge-21.1.248-server.jar"
    if not patched.is_file():
        raise FileNotFoundError(f"Install the M0 NeoForge server first: {patched}")

    destination.mkdir(parents=True, exist_ok=False)
    libraries = sorted(server.glob("libraries/**/*.jar"))
    mods = sorted(server.glob("mods/*.jar"))
    classpath = os.pathsep.join(map(str, (patched, *libraries, *mods)))
    source_root = Path(__file__).resolve().parent
    probes = [(f"m0-{name}", source_root / name) for name in ("reactor", "capability", "bed", "weapon", "spore")]
    if include_m1:
        probes.extend((f"m1-{name}", source_root.parents[1] / "m1" / name) for name in ("worldgen", "frequency", "rings"))
    for name, source in probes:
        with TemporaryDirectory() as scratch:
            classes = Path(scratch)
            subprocess.run(
                ["javac", "--release", "21", "-proc:none", "-cp", classpath,
                 "-d", str(classes), str(next(source.glob("*.java")))],
                check=True,
            )
            jar = destination / f"{name}-probe.jar"
            with zipfile.ZipFile(jar, "x", zipfile.ZIP_DEFLATED) as archive:
                archive.write(source / "neoforge.mods.toml", "META-INF/neoforge.mods.toml")
                for compiled in sorted(classes.rglob("*.class")):
                    archive.write(compiled, compiled.relative_to(classes))
            print(jar)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server", type=Path, help="installed M0 server directory")
    parser.add_argument("destination", type=Path, help="new directory outside mods")
    parser.add_argument("--include-m1", action="store_true", help="also compile the M1 integration probes")
    args = parser.parse_args()
    build(args.server.resolve(), args.destination.resolve(), args.include_m1)
