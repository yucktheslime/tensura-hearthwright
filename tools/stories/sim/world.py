"""Writes the stand-in classes of world.txt as source files: world.py <folder>"""
import pathlib
import sys

for line in pathlib.Path(__file__).with_name('world.txt').read_text(encoding='utf-8').splitlines():
    if line and not line.startswith('#'):
        name, body = line.split(' | ', 1)
        path = pathlib.Path(sys.argv[1], *name.split('.')).with_suffix('.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f'package {name.rpartition(".")[0]};\npublic {body}\n', encoding='utf-8')
