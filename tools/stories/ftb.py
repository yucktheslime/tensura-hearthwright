#!/usr/bin/env python3
"""The quest book: writes the world quests and side quests as two chapters for FTB Quests, from the same files as the stories.
Every quest there waits for the advancement tensura_hearthwright:story/<id>, which StoryMarks.java (roleplay/web) gives when the story is over.
build.py calls this; QuestBook.java puts the files into config/ftbquests/quests."""
import hashlib
import json

MOD = 'tensura_hearthwright'
CHAPTERS = {'world': ('World Quests', 'They happen once for the whole server, and everybody feels how they end.', 'minecraft:nether_star'),
            'side': ('Side Quests', 'Your own stories. How they end opens some and closes others.', 'minecraft:writable_book')}


def number(what):
    """Always the same 16 digits for the same thing; ours all begin with 4857."""
    return '4857' + hashlib.sha256(what.encode()).hexdigest()[:12].upper()


def words(name):
    return name.split(':')[-1].replace('_', ' ')


def opens(need, stories):
    """What has to happen, in plain words."""
    if 'any' in need:
        return ', or '.join(opens(n, stories) for n in need['any'])
    if 'story' in need:
        return f"finish \"{stories[need['story']]['title']}\"" + (' in the right way' if need.get('ended') else '')
    if 'magicules' in need:
        return f"grow to {need['magicules']:,} magicules"
    if 'mod' in need:
        return ''
    if 'world' in need:
        dragons = [n for n in need['world'] if n.startswith('dragon:')]
        return f'every kind of True Dragon has been killed or tamed, {len(dragons)} in all' if dragons else 'the server has had both a demon lord and a hero'
    if 'race' in need:
        return 'be the right race'
    deeds, times = need['deed'], need.get('times', 1)
    killed = [words(d) for d in deeds if d.startswith('killed:')]
    out = []
    if killed:
        out.append('defeat ' + ('one of these: ' if len(killed) > 1 else '') + ', '.join(killed))
    for d in deeds:
        if d.startswith('relic:'):
            out.append('find its trace in a chest')
        elif d == 'evolved':
            out.append('evolve' + (f' {times} times' if times > 1 else ''))
        elif d == 'named':
            out.append('give somebody a true name')
        elif d == 'died':
            out.append(f'die {times} times')
        elif d in ('demon_lord', 'hero'):
            out.append('be a true ' + d.replace('_', ' '))
        elif d.startswith('advancement:'):
            out.append('reach ' + words(d))
    return ', or '.join(out)


def mentions(needs):
    for n in needs:
        if 'any' in n:
            yield from mentions(n['any'])
        elif 'story' in n:
            yield n['story']


def snbt(value, deep=0):
    tab, end = '\t' * (deep + 1), '\t' * deep
    if isinstance(value, dict):
        return '{\n' + ''.join(f'{tab}{k}: {snbt(v, deep + 1)}\n' for k, v in sorted(value.items())) + end + '}'
    if isinstance(value, list):
        return '[ ]' if not value else '[\n' + ''.join(f'{tab}{snbt(v, deep + 1)}\n' for v in value) + end + ']'
    if isinstance(value, bool):
        return str(value).lower()
    if isinstance(value, float):
        return f'{value}d'
    return str(value) if isinstance(value, int) else json.dumps(value, ensure_ascii=False)


def book(stories, web):
    """name -> text. stories: the story files; web: the links as they stand in web.json."""
    files, lang = {}, []
    depth = {}

    def deep(s, seen=()):
        if s not in depth:
            before = [m for m in mentions(web[s].get('opens', [])) if m not in seen and web[m]['scope'] == web[s]['scope']]
            depth[s] = 1 + max((deep(m, (*seen, s)) for m in before), default=-1)
        return depth[s]
    for scope, (title, subtitle, icon) in CHAPTERS.items():
        mine = [s for s in web if web[s]['scope'] == scope]
        columns = {}
        for s in mine:
            columns.setdefault(deep(s) if s != 'star_king_returns' else 9, []).append(s)
        quests = []
        for x, column in enumerate(columns[k] for k in sorted(columns)):
            for y, s in enumerate(column):
                story, needs = stories[s], web[s].get('opens', [])
                quest = {'id': number('quest ' + s), 'x': x * 3.0, 'y': (y - (len(column) - 1) / 2) * 1.5, 'icon': {'id': story['party']['leader']['holds']},
                         'tasks': [{'id': number('task ' + s), 'type': 'advancement', 'advancement': f'{MOD}:story/{s}', 'criterion': '', 'icon': {'id': story['party']['leader']['holds']}}]}
                if scope == 'world':
                    quest.update(shape='hexagon', size=1.5)
                if s == 'star_king_returns':
                    quest.update(size=2.5, icon={'id': 'minecraft:nether_star'})
                # A line only where there is no other way in; the book would hold back what was opened differently.
                sure = [n['story'] for n in needs if 'story' in n]
                if sure:
                    quest['dependencies'] = [number('quest ' + d) for d in sure]
                quests.append(quest)
                ways = [w for w in (opens(n, stories) for n in needs) if w]
                text = [story['notice'], '']
                if ways:
                    text += ['&6What opens it:&r ' + '; and '.join(ways) + '.', '']
                text.append(f'&7Ask any villager: Quests, then {title}. It is ticked off here when the story is over, however it ends. A story you fail stays open here.&r')
                lang.append((f"quest.{quest['id']}.title", story['title']))
                lang.append((f"quest.{quest['id']}.quest_desc", text))
                lang.append((f"task.{quest['tasks'][0]['id']}.title", 'Bring it to an end'))
        chapter = number('chapter ' + scope)
        name = f'hearthwright_{scope}_quests'
        files[f'chapters/{name}.snbt'] = snbt({'id': chapter, 'filename': name, 'group': '', 'order_index': 0 if scope == 'world' else 1, 'icon': {'id': icon}, 'default_quest_shape': '',
                                               'default_hide_dependency_lines': False, 'progression_mode': 'flexible', 'quest_links': [], 'quests': quests}) + '\n'
        lang += [(f'chapter.{chapter}.title', title), (f'chapter.{chapter}.chapter_subtitle', [subtitle])]
    files['lang/en_us.snbt'] = '{\n' + ''.join(f'\t{k}: {json.dumps(v, ensure_ascii=False)}\n' for k, v in sorted(lang)) + '}\n'
    return files
