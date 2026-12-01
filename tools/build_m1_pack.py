"""Assemble the Packwiz profile from its verified M0 baseline."""
import argparse
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import tomllib

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("server", type=Path, help="installed M0 server with locked mods and libraries")
parser.add_argument("destination", type=Path, help="new directory for the Packwiz project")
parser.add_argument("--packwiz", default="packwiz")
parser.add_argument("--release", action="store_true", help="use the adapter version without the test suffix")
parser.add_argument("--overlay", type=Path, action="append", default=[], help="directory with additional mods/*.pw.toml and config files")
args = parser.parse_args()
repo = Path(__file__).resolve().parents[1]
output = args.destination.resolve()
if output.exists():
    raise SystemExit(f"Choose a new directory: {output}")

with tempfile.TemporaryDirectory(dir=output.parent) as temp:
    pack = Path(temp) / "pack"
    shutil.copytree(repo / "modpack", pack)
    shutil.copytree(repo / "tests/m1/config", pack / "config")
    for overlay in args.overlay:
        for metafile in (overlay / "mods").glob("*.pw.toml"):
            destination = pack / "mods" / metafile.name
            if destination.exists():
                raise FileExistsError(f"Overlay conflicts with the lock: {metafile.name}")
            shutil.copyfile(metafile, destination)
        config = overlay / "config"
        if config.is_dir():
            shutil.copytree(config, pack / "config", dirs_exist_ok=True)
    manifest = pack / "pack.toml"
    original = manifest.read_text()
    version = tomllib.loads(original)["version"]
    adapter_metadata = repo / "integration/m1/neoforge.mods.toml"
    adapter_version = tomllib.loads(adapter_metadata.read_text())["mods"][0]["version"]
    pack_version = adapter_version if args.release else f"{adapter_version}-test"
    for overlay in args.overlay:
        pack_version += f"-{overlay.resolve().name}"
    manifest.write_text(original.replace(f'version = "{version}"', f'version = "{pack_version}"', 1))
    subprocess.run([sys.executable, repo / "integration/m1/build.py", args.server.resolve(),
                    pack / "mods/biocontainment.jar"], check=True)
    subprocess.run([args.packwiz, "refresh"], cwd=pack, check=True)
    pack.rename(output)
print(output)
