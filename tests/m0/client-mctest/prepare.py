"""Populate an isolated Minecraft client root from hash-verified Mojang files."""
import argparse
import concurrent.futures as cf
import hashlib
import json
from pathlib import Path
import urllib.request

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("root", type=Path, help="directory reserved for the test client")
args = parser.parse_args()
root = args.root


def request(url):
    with urllib.request.urlopen(url, timeout=30) as response:
        return response.read()


def fetch(url, target, sha1):
    for attempt in range(3):
        try:
            if target.is_file() and hashlib.sha1(target.read_bytes()).hexdigest() == sha1:
                return
            data = request(url)
            if hashlib.sha1(data).hexdigest() != sha1:
                raise ValueError(f'SHA1 mismatch: {url}')
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            return
        except (OSError, ValueError):
            if attempt == 2:
                raise


manifest = json.loads(request('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
entry = next(v for v in manifest['versions'] if v['id'] == '1.21.1')
version = root/'versions/1.21.1/1.21.1.json'
fetch(entry['url'], version, entry['sha1'])
meta = json.loads(version.read_bytes())
vanilla = meta['downloads']['client']
fetch(vanilla['url'], version.with_suffix('.jar'), vanilla['sha1'])
index = meta['assetIndex']
asset_index = root/'assets/indexes'/f"{index['id']}.json"
fetch(index['url'], asset_index, index['sha1'])


def library(artifact):
    fetch(artifact['url'], root/'libraries'/artifact['path'], artifact['sha1'])

libraries = [
    lib['downloads']['artifact'] for lib in meta['libraries']
    if 'artifact' in lib.get('downloads', {})
    and ('natives-' not in lib['name'] or lib['name'].endswith(':natives-linux'))
    and not any(rule.get('os', {}).get('name') in {'windows', 'osx'}
                for rule in lib.get('rules', []) if rule['action'] == 'allow')
]
with cf.ThreadPoolExecutor(12) as workers:
    list(workers.map(library, libraries))

hashes = {obj['hash'] for obj in json.loads(asset_index.read_bytes())['objects'].values()}


def asset(sha):
    path = f'{sha[:2]}/{sha}'
    fetch(f'https://resources.download.minecraft.net/{path}', root/'assets/objects'/path, sha)


with cf.ThreadPoolExecutor(24) as workers:
    for count, _ in enumerate(workers.map(asset, sorted(hashes)), 1):
        if count % 250 == 0 or count == len(hashes):
            print(count, '/', len(hashes), flush=True)
