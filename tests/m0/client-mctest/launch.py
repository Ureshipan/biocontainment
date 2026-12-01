"""Launch the verified M0 stack with an isolated, local-only test player."""
import argparse
import hashlib
import json
import os
import re
import tomllib
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('game_dir', type=Path)
parser.add_argument('manifest_root', type=Path)
parser.add_argument('assets', type=Path)
parser.add_argument('mctest', help="path to the MCTest JAR, or '-' for a client without MCTest")
parser.add_argument('java', type=Path)
parser.add_argument('--m1-adapter', type=Path, help='local build of the independent M1 adapter for integration tests')
parser.add_argument('--pack', type=Path, help='assembled Packwiz profile to launch')
parser.add_argument('--port', type=int, default=25599)
parser.add_argument('--local-server-port', type=int, metavar='PORT',
                    help='connect directly to a test server at 127.0.0.1')
options = parser.parse_args()
if options.local_server_port is not None and not 1 <= options.local_server_port <= 65535:
    parser.error('--local-server-port must be between 1 and 65535')
area = options.game_dir.resolve()
reference = options.manifest_root.resolve()
neo_version = 'neoforge-21.1.248'
mc_version = '1.21.1'
port = options.port
pack = options.pack.resolve() if options.pack else Path(__file__).resolve().parents[3] / "modpack"


def definition(version):
    return json.loads((reference/'versions'/version/(version+'.json')).read_text())


def enabled(rules):
    if not rules:
        return True
    match = False
    for rule in rules:
        if rule.get('features'):
            continue
        system = rule.get('os', {})
        if system.get('name', 'linux') != 'linux' or system.get('arch', 'x86_64') not in ('x86_64','amd64'):
            continue
        if 'version' in system:
            continue
        match = rule['action'] == 'allow'
    return match


def arguments(definitions, category):
    out = []
    for spec in definitions:
        for entry in spec['arguments'][category]:
            if isinstance(entry, str):
                out.append(entry)
            elif enabled(entry['rules']):
                value = entry['value']
                out.extend([value] if isinstance(value, str) else value)
    return out


vanilla, neo = definitions = definition(mc_version), definition(neo_version)
def link(source, target):
    source = source.resolve(strict=True)
    if target.is_symlink() and target.resolve() == source:
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    target.symlink_to(source)


marker = area / '.biocontainment-mctest'
if not area.exists():
    area.mkdir()
    marker.touch()
    (area/'options.txt').write_text('onboardAccessibility:false\nrenderDistance:6\nsimulationDistance:5\nmaxFps:30\n')
elif not marker.is_file():
    raise SystemExit('Choose a new game directory or reuse a directory created by this launcher')
assets = options.assets.resolve()
library_dir = area/'libraries'
for group in ('net/minecraft/client', 'net/neoforged/neoforge'):
    for artifact in (reference/'libraries'/group).rglob('*.jar'):
        target = library_dir/artifact.relative_to(reference/'libraries')
        link(artifact, target)
libs = []
seen = set()
for spec in (neo, vanilla):
    for lib in spec['libraries']:
        if not enabled(lib.get('rules')) or 'artifact' not in lib.get('downloads', {}):
            continue
        key = lib['name'].split(':')
        identity = (key[0], key[1], *key[3:])
        if identity in seen:
            continue
        seen.add(identity)
        artifact = lib['downloads']['artifact']
        relative_path = Path(artifact['path'])
        source = reference/'libraries'/relative_path
        if not source.is_file():
            source = assets.parent/'libraries'/relative_path
        if not source.is_file():
            raise FileNotFoundError(source)
        if artifact.get('sha1') and hashlib.sha1(source.read_bytes()).hexdigest() != artifact['sha1']:
            raise SystemExit(f'Library hash mismatch: {source}')
        path = library_dir/relative_path
        link(source, path)
        libs.append(path)

asset_id = vanilla['assetIndex']['id']
asset_index = assets/'indexes'/(asset_id+'.json')
if hashlib.sha1(asset_index.read_bytes()).hexdigest() != vanilla['assetIndex']['sha1']:
    raise SystemExit('Asset index SHA-1 does not match the official version manifest')
(area/'natives').mkdir(exist_ok=True)
mods = area/'mods'
mods.mkdir(exist_ok=True)
manifest = tomllib.loads((pack/'pack.toml').read_text())
index = manifest['index']
index_content = (pack/index['file']).read_bytes()
if hashlib.sha256(index_content).hexdigest() != index['hash']:
    raise SystemExit('Packwiz index SHA256 mismatch')
allowed_mods = set()
if options.mctest != '-':
    allowed_mods.add('mctest-client.jar')
    link(Path(options.mctest), mods/'mctest-client.jar')
for entry in tomllib.loads(index_content.decode())['files']:
    metadata = (pack/entry['file']).read_bytes()
    if hashlib.sha256(metadata).hexdigest() != entry['hash']:
        raise SystemExit(f'Mod metadata SHA256 mismatch: {entry["file"]}')
    if not entry.get('metafile'):
        if entry['file'].startswith('config/'):
            destination = area / entry['file']
            if not destination.exists():
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_bytes(metadata)
        elif entry['file'] == 'mods/biocontainment.jar' and not options.m1_adapter:
            allowed_mods.add('biocontainment.jar')
            link(pack / entry['file'], mods / 'biocontainment.jar')
        continue
    mf = tomllib.loads(metadata.decode())
    if mf['side'] == 'server':
        continue
    filename = mf['filename']
    allowed_mods.add(filename)
    artifact = (reference/'mods'/filename).resolve()
    with artifact.open('rb') as stream:
        if hashlib.file_digest(stream, 'sha256').hexdigest() != mf['download']['hash']:
            raise SystemExit(f'SHA256 mismatch: {filename}')
    target = mods/filename
    link(artifact, target)
if options.m1_adapter:
    allowed_mods.add('biocontainment.jar')
    link(options.m1_adapter.resolve(strict=True), mods/'biocontainment.jar')
if {path.name for path in mods.iterdir()} - allowed_mods:
    raise SystemExit('Unexpected entries in the test profile mods directory')

values = {
    'natives_directory': str(area/'natives'), 'launcher_name': 'Biocontainment test', 'launcher_version': '0.1',
    'library_directory': str(library_dir), 'classpath_separator': os.pathsep,
    'classpath': os.pathsep.join(map(str, libs)), 'auth_player_name': 'M0TestClient', 'version_name': neo_version,
    'game_directory': str(area), 'assets_root': str(assets), 'assets_index_name': asset_id,
    'auth_access_token': '0', 'clientid': '', 'auth_xuid': '', 'user_type': 'legacy', 'version_type': 'release',
    'auth_uuid': '68d8fdb1-7163-4f4b-9681-38e7773bf44c',
}
args = ['-Xms1G','-Xmx4G', f'-Dmctest.port={port}', *arguments(definitions, 'jvm'), neo['mainClass'],
        *arguments(definitions,'game'), '--width','960','--height','540']
if options.local_server_port:
    args.extend(['--quickPlayMultiplayer', f'127.0.0.1:{options.local_server_port}'])
resolved = [re.sub(r'\$\{([a-zA-Z0-9_]+)\}', lambda match: values[match.group(1)], part) for part in args]
os.chdir(area)
print(f'Starting Minecraft {mc_version} / {neo_version} in {area}', flush=True)
java = str(options.java.resolve(strict=True))
os.execv(java, [java, *resolved])
