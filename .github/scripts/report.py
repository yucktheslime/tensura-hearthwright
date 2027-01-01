"""Shows what matters in a build log on the commit itself, so nobody has to open the long log.

    python3 report.py <log> [title]
"""
import pathlib
import re
import sys

text = pathlib.Path(sys.argv[1]).read_text(encoding='utf-8', errors='replace')
title = sys.argv[2] if len(sys.argv) > 2 else 'Build'
lines = [re.sub(r'\x1b\[[0-9;]*m', '', line).rstrip() for line in text.splitlines()]
root = str(pathlib.Path.cwd()) + '/'
picked, inside = [], False
for line in lines:
    if re.search(r'\.java:\d+: (error|warning):', line):
        inside = ': error:' in line
    elif re.match(r'(\d+ (errors?|warnings?)|> Task|Note:|FAILURE)', line):
        inside = False
    if inside:
        picked.append(line.replace(root, '').replace('src/main/java/dev/yucktheslime/tensurahearthwright/', ''))
if not picked:  # no compile errors: the end of the log tells the most
    start = next((i for i, line in enumerate(lines) if 'What went wrong' in line), max(0, len(lines) - 120))
    picked = lines[start:start + 160]
chunks, now = [], ''
for line in picked:
    line = line[:600]
    if len(now) + len(line) > 3600:
        chunks.append(now)
        now = ''
    now += line + '\n'
chunks.append(now)
for i, chunk in enumerate(chunks[:30]):  # GitHub keeps ten of each kind for a step
    kind = ('error', 'warning', 'notice')[i // 10]
    print(f'::{kind} title={title} {i + 1:02d} of {len(chunks):02d}::' + chunk.replace('%', '%25').replace('\r', '').replace('\n', '%0A'))
