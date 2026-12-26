"""Puts the pack's mods, each checked by its fingerprint, into a mods folder on the test machine. They never go into our files.

    python3 fetch.py <store> <mods folder> [file name to also leave out]...
"""
import concurrent.futures, hashlib, json, pathlib, shutil, sys, time, urllib.parse, urllib.request
here = pathlib.Path(__file__).parent
store, mods, skip = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), set(sys.argv[3:])
store.mkdir(parents=True, exist_ok=True); mods.mkdir(parents=True, exist_ok=True)
keep = set((here / 'screen_mods_needed.txt').read_text().split('\n'))
wanted = [m for m in json.loads((here / 'pack.json').read_text())['mods'] if m['name'] not in skip and (not m['screenOnly'] or m['name'] in keep)]
def get(m):
    t = store / m['sha1']
    good = lambda: t.exists() and hashlib.sha1(t.read_bytes()).hexdigest() == m['sha1']
    for i in range(4):
        if good(): break
        try: t.write_bytes(urllib.request.urlopen(urllib.request.Request(urllib.parse.quote(m['url'], safe=':/%'), headers={'User-Agent': 'hearthwright-build'}), timeout=120).read())
        except OSError as e: print(m['name'], e); time.sleep(4 * (i + 1))
    if not good(): return m['name']
    shutil.copy(t, mods / m['name'])
with concurrent.futures.ThreadPoolExecutor(8) as p: bad = [b for b in p.map(get, wanted) if b]
print(len(wanted) - len(bad), 'mods ready')
if bad: raise SystemExit('Could not get: ' + ', '.join(bad))
