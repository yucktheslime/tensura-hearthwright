"""Fetches the exact mods a build or a test needs from their official CurseForge files and checks each one's fingerprint.
They are only used on the build machine and never put into our own files.

    python3 fetch_mods.py <folder> all | <start of a file name>...
"""
import hashlib
import json
import os
import pathlib
import sys
import time
import urllib.parse
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
folder, wanted = pathlib.Path(sys.argv[1]), sys.argv[2:]
folder.mkdir(parents=True, exist_ok=True)
manifest = ROOT / os.environ.get('HEARTHWRIGHT_STAGED_MODS', 'verification/provenance-runtime/staged_mods.json')
mods = json.loads(manifest.read_text())['mods']
selected = [mod for mod in mods if wanted == ['all'] or any(mod['fileName'].lower().startswith(w.lower()) for w in wanted)]
if not selected:
    raise SystemExit('No matching pinned mods in manifest')
for mod in selected:
    name, number = mod['fileName'], mod['fileId']
    target = folder / name
    if not target.exists() or hashlib.sha256(target.read_bytes()).hexdigest() != mod['sha256']:
        url = f'https://edge.forgecdn.net/files/{number // 1000}/{number % 1000}/{urllib.parse.quote(name)}'
        for attempt in range(4):
            try:
                request = urllib.request.Request(url, headers={'User-Agent': 'hearthwright-build'})
                target.write_bytes(urllib.request.urlopen(request, timeout=120).read())
                break
            except OSError as error:
                print(f'{name}: {error}', flush=True)
                time.sleep(5 * (attempt + 1))
    if not target.exists() or hashlib.sha256(target.read_bytes()).hexdigest() != mod['sha256']:
        raise SystemExit(f'{name} could not be fetched, or it is not the file we know')
    print('ok', name, flush=True)
