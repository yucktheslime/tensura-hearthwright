"""Shows the stopwatch's report, or why the server never got that far."""
import pathlib, re, sys
def note(kind, title, text):
    text = text[:3600 * 8]
    for i in range(0, max(1, len(text)), 3600): print(f'::{kind} title={title}::' + text[i:i + 3600].replace('%', '%25').replace('\r', '').replace('\n', '%0A'))
r = pathlib.Path(sys.argv[2]); done = r.exists() and 'FINISHED' in r.read_text()
if r.exists(): note('notice', 'Full pack', r.read_text())
if not done:
    log = [re.sub(r'\x1b\[[0-9;]*m', '', l).rstrip()[:400] for l in pathlib.Path(sys.argv[1]).read_text(errors='replace').splitlines()]
    hot = [i for i, l in enumerate(log) if re.search(r'error:|went wrong|Missing or unsupported|requires|ModLoadingException|Failed to|Exception|Caused by|Crash|OutOfMemory|Mod ID|invalid dist', l)]
    show = sorted({j for i in hot[:60] + hot[-60:] for j in range(i, min(len(log), i + 3))})
    for i in [i for i, l in enumerate(log) if 'Minecraft Crash Report' in l][-1:]: note('error', 'Crash', '\n'.join(l[:230] for l in log[i:i + 75])[:10500])
    log = [l for l in log if 'RecipeManager' not in l and 'Error loading class' not in l and '@Mixin target' not in l and 'NOSIGNATURE' not in l]
    hot = [i for i, l in enumerate(log) if re.search(r'went wrong|Missing or unsupported|ModLoadingException|Failed to start|Caused by|Crash|OutOfMemory|FullPack', l)]
    show = sorted({j for i in hot[-60:] for j in range(i, min(len(log), i + 3))})
    note('error', 'Why it stopped', '\n'.join(log[i] for i in show)[:9000] + '\n=== END\n' + '\n'.join(log[-40:]))
    sys.exit(1)
