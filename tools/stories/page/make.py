"""Puts the stories of ../stories into page.html: one page to play them in a browser, without the game.

    python3 -I make.py <file to write>
"""
import json
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
ORDER = ['goblin_names', 'gilded_scale', 'border_ransom', 'midnight_wake']  # new stories follow by name

stories = {p.stem: json.loads(p.read_text(encoding='utf-8')) for p in sorted((HERE.parent / 'stories').glob('*.json'))}
names = [i for i in ORDER if i in stories] + [i for i in stories if i not in ORDER]
for story in stories.values():
    for field in ('event', 'prose', 'notice', 'category', 'difficulty', 'when', 'site', 'days_to_finish'):
        story.pop(field)
data = json.dumps({i: stories[i] for i in names}, ensure_ascii=False, separators=(',', ':')).replace('</', '<\\/')
page = (HERE / 'page.html').read_text(encoding='utf-8').replace('/*DATA*/', data)
pathlib.Path(sys.argv[1]).write_text(page, encoding='utf-8')
print(f'{len(names)} stories, {len(page) // 1024} KB')
