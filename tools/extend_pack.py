#!/usr/bin/env python3
"""Add CurseForge or Modrinth mods and assemble a new local profile."""

import argparse
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
from urllib.parse import urlsplit
from zipfile import ZIP_DEFLATED, ZipFile


ROOT = Path(__file__).resolve().parents[1]


def provider(value):
    url = urlsplit(value)
    if url.scheme == "https":
        host = url.hostname
        if host in {"curseforge.com", "www.curseforge.com"} and url.path.startswith("/minecraft/mc-mods/"):
            return "curseforge", value
        if host in {"modrinth.com", "www.modrinth.com"} and url.path.startswith("/mod/"):
            return "modrinth", value
    name, separator, project = value.partition(":")
    if separator and name in {"curseforge", "modrinth"} and project and not any(
        character.isspace() for character in project
    ) and not project.startswith("-"):
        return name, project
    raise argparse.ArgumentTypeError(f"Expected a mod URL or provider:slug, got {value!r}")


def mod_metadata(profile):
    return {path.relative_to(profile): path.read_bytes() for path in profile.glob("mods/*.pw.toml")}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server", type=Path, help="installed NeoForge server with the baseline mods")
    parser.add_argument("output", type=Path, help="new directory for the profile and archives")
    parser.add_argument("mods", nargs="*", type=provider, help="mod URLs or provider:slug")
    parser.add_argument("--packwiz", default="packwiz", help="Packwiz binary")
    parser.add_argument("--overlay", type=Path, action="append", default=[], help="directory with additional mods and configs")
    parser.add_argument("--base", type=Path, help="previous script output's profile directory")
    args = parser.parse_intermixed_args()
    output = args.output.resolve()
    if output.exists():
        parser.error(f"Choose a new output directory: {output}")
    output.parent.mkdir(parents=True, exist_ok=True)
    packwiz = str(Path(args.packwiz).resolve()) if "/" in args.packwiz else args.packwiz

    with tempfile.TemporaryDirectory(dir=output.parent) as temp:
        staged = Path(temp) / "result"
        staged.mkdir()
        profile = staged / "profile"
        build = [sys.executable, ROOT / "tools/build_m1_pack.py", args.server.resolve(), profile,
                 "--packwiz", packwiz, "--release"]
        for overlay in args.overlay:
            build.extend(["--overlay", overlay.resolve()])
        subprocess.run(build, check=True)
        locked = mod_metadata(profile)
        if args.base:
            previous = mod_metadata(args.base.resolve())
            if not previous or not (args.base / "pack.toml").is_file():
                parser.error("--base must point to a previous Packwiz profile")
            for path, data in previous.items():
                if path in locked and data != locked[path]:
                    parser.error(f"Previous profile conflicts with the repository lock: {path}")
                if path not in locked:
                    (profile / path).write_bytes(data)
            subprocess.run([packwiz, "refresh"], cwd=profile, check=True)

        before = mod_metadata(profile)
        for platform, mod in args.mods:
            subprocess.run([packwiz, platform, "add", mod, "--yes"], cwd=profile, check=True)
        after = mod_metadata(profile)
        for path, data in before.items():
            if after.get(path) != data:
                parser.error(f"Addition would change an existing mod: {path}")

        manifest = tomllib.loads((profile / "pack.toml").read_text())
        index_path = manifest["index"]["file"]
        index = tomllib.loads((profile / index_path).read_text())
        indexed = index["files"]
        native_curseforge = all(
            "curseforge" in tomllib.loads((profile / entry["file"]).read_text()).get("update", {})
            for entry in indexed if entry.get("metafile")
        )
        if native_curseforge:
            subprocess.run(
                [packwiz, "curseforge", "export", "-o", staged / "Biocontainment-CurseForge.zip"],
                cwd=profile,
                check=True,
            )

        with ZipFile(staged / "Biocontainment-Packwiz.zip", "x", ZIP_DEFLATED) as archive:
            for name in ("pack.toml", index_path, ".packwizignore"):
                archive.write(profile / name, name)
            for entry in indexed:
                name = entry["file"]
                archive.write(profile / name, name)
        staged.rename(output)

    print(output)
    if not native_curseforge:
        print("Mixed providers: use the Packwiz profile. CurseForge export would package external files.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
