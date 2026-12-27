"""Says on the commit how the tests on the Minecraft server went: the totals, every failed test, and the errors around it.

    python3 server_report.py <log> <title>
"""
import pathlib
import re
import sys

lines = [re.sub(r'\x1b\[[0-9;]*m', '', line).rstrip() for line in pathlib.Path(sys.argv[1]).read_text(encoding='utf-8', errors='replace').splitlines()]
title = sys.argv[2]


def note(kind, name, text):
    for i in range(0, max(1, len(text)), 3600):
        print(f'::{kind} title={title}{name}::' + text[i:i + 3600].replace('%', '%25').replace('\r', '').replace('\n', '%0A'))


short = lambda line: re.sub(r'^\[[^\]]*\] \[([^\]]*)\] ?(\[[^\]]*\]:?)? ?', '', line)[:500]
totals = [short(line) for line in lines if re.search(r'GAME TESTS|required tests|optional tests|BUILD (SUCCESSFUL|FAILED)|^\s+- |All \d+', line)]
note('notice', '', '\n'.join(totals[-60:]) or 'no totals: the server never got that far')
failed = [i for i, line in enumerate(lines) if re.search(r'failed!|failed at|failed on|Crash report|Failed to start|What went wrong|Exception in|ModLoadingException|Missing or unsupported', line)]
text, last = '', -1
for i in failed[:40]:
    if i <= last:
        continue
    last = i + 14
    text += '\n'.join(short(line) for line in lines[i:last]) + '\n...\n'
if text:
    note('error', ' problems', text[:32000])
ours = [short(line) for line in lines if re.search(r'\[Stories\]|\[DRAGONFIGHT\]|\[SHADOW_SLIME\]|\[Shadow Slime\]|tensura_hearthwright', line) and re.search(r'WARN|ERROR|\[Stories\]|\[DRAGONFIGHT\]|SHADOW_SLIME|Shadow Slime\]', line)]
if ours:
    note('warning', ' our own words', '\n'.join(dict.fromkeys(ours))[:18000])
