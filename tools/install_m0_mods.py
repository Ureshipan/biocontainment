#!/usr/bin/env python3
"""Install the locked server mods in a new directory (Python 3.11+)."""
import argparse
import hashlib
import shutil
import tempfile
import tomllib
import urllib.request
from pathlib import Path


def read_verified(path, digest):
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(f"SHA256 mismatch: {path.name}")
    return tomllib.loads(data.decode())


def install(pack, destination):
    if destination.exists():
        raise FileExistsError(f"Choose a new mods directory: {destination}")
    manifest = tomllib.loads((pack / "pack.toml").read_text())
    index = manifest["index"]
    if index["hash-format"] != "sha256":
        raise ValueError("Expected SHA256 for index")
    files = read_verified(pack / index["file"], index["hash"])
    if files["hash-format"] != "sha256":
        raise ValueError("Expected SHA256 for metadata")
    with tempfile.TemporaryDirectory(dir=destination.parent) as scratch:
        staged = Path(scratch) / "mods"
        staged.mkdir()
        for entry in files["files"]:
            if not entry.get("metafile"):
                raise ValueError(f"Unexpected non-mod entry: {entry['file']}")
            meta = read_verified(pack / entry["file"], entry["hash"])
            if meta["side"] == "client":
                continue
            download = meta["download"]
            name = meta["filename"]
            if Path(name).name != name or download["hash-format"] != "sha256":
                raise ValueError(f"Invalid download metadata: {name}")
            path = staged / name
            with urllib.request.urlopen(download["url"], timeout=120) as response, path.open("xb") as output:
                shutil.copyfileobj(response, output)
            with path.open("rb") as stream:
                if hashlib.file_digest(stream, "sha256").hexdigest() != download["hash"]:
                    raise ValueError(f"SHA256 mismatch: {name}")
            print(f"OK {name}", flush=True)
        staged.rename(destination)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path, help="new mods directory inside an existing disposable instance")
    args = parser.parse_args()
    install(Path(__file__).resolve().parents[1] / "modpack", args.destination)
