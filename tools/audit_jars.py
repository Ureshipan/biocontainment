#!/usr/bin/env python3
"""Read-only inventory of local mod JARs. No code execution or extraction."""
import argparse
import hashlib
import json
from pathlib import Path
import zipfile


def audit(path):
    record = {"file": path.name, "bytes": path.stat().st_size}
    with path.open('rb') as stream:
        record['sha256'] = hashlib.file_digest(stream, 'sha256').hexdigest()
    try:
        with zipfile.ZipFile(path) as jar:
            names = sorted(jar.namelist())
            record['metadata'] = {}
            for name in ('META-INF/neoforge.mods.toml', 'META-INF/mods.toml', 'fabric.mod.json', 'META-INF/jarjar/metadata.json'):
                if name in names:
                    info = jar.getinfo(name)
                    record['metadata'][name] = jar.read(name).decode('utf-8', errors='replace') if info.file_size < 2_000_000 else 'SKIPPED: oversize'
            record['recipes'] = [n for n in names if n.startswith('data/') and ('/recipe/' in n or '/recipes/' in n) and n.endswith('.json')]
            record['worldgen'] = [n for n in names if n.startswith('data/') and any(s in n for s in ('/worldgen/', '/dimension/', '/dimension_type/', '/biome_modifier/', '/sgjourney/')) and n.endswith('.json')]
            record['interesting_recipes'] = {}
            for name in record['recipes']:
                if jar.getinfo(name).file_size > 1_000_000:
                    continue
                raw = jar.read(name).decode('utf-8', errors='replace')
                if any(term in (name + raw).lower() for term in ('polonium', 'plutonium', 'antimatter', 'entangloporter', 'mekasuit', 'modification_station', 'teleportation_core')):
                    record['interesting_recipes'][name] = raw
    except (zipfile.BadZipFile, OSError, RuntimeError) as exc:
        record['error'] = str(exc)
    return record


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mods', type=Path)
    args = parser.parse_args()
    if not args.mods.is_dir():
        parser.error('mods must be a directory')
    jars = sorted(args.mods.glob('*.jar'))
    if not jars:
        parser.error('no JARs found')
    print(json.dumps([audit(p) for p in jars], ensure_ascii=False, indent=2))

if __name__ == '__main__':
    main()
