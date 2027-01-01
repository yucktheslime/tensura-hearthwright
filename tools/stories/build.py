"""Turns the story scripts in stories/*.json into everything the game reads: the branching quest, its event and story template for
MCA: Quests, the titles, our own staging file and the English text. Never edit those files by hand, edit the script and run this.

    python3 -I build.py            write the files
    python3 -I build.py --check    only say whether they are up to date
"""
import json
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
RES = HERE.parents[1] / 'src/main/resources'
sys.path.insert(0, str(HERE))
import ftb  # noqa: E402
MOD = 'tensura_hearthwright'
KEY = f'story.{MOD}.'
DAY = 24000
# The names a line can use, in the order the game fills them in (StoryText.java), and what is said when nobody fills them in.
NAMES = {'player_name': '{player}', 'leader_name': 'the stranger', 'settlement_name': 'the village', 'captive_name': 'the prisoner',
         'price': 'the price', 'direction': 'that way', 'giver_name': 'me'}
TIMES, KINDS = ('day', 'night', 'any'), ('goblin', 'hobgoblin', 'trickster', 'outlaw', 'herald', 'mourner')
STAGES, FATES = ('wait', 'fight', 'duel', 'leave', 'ally'), ('free', 'lost')
FACTS_ABOUT = ('found', 'hostile', 'leader_down', 'captive_dead', 'dawn', 'star_king_down')
NEEDS = ('stronger', 'stronger_or_known')
SHAPE = {
    '': ({'id', 'event', 'prose', 'title', 'notice', 'category', 'difficulty', 'when', 'site', 'party', 'days_to_finish', 'giver', 'leader', 'start',
          'steps', 'endings'}, {'captive', 'price'}),
    'when': ({'time', 'weight', 'rest_days'}, {'likelier_after', 'new_moon'}),
    'site': ({'near', 'far'}, {'fire'}),
    'party': ({'leader', 'others'}, set()),
    'chief': ({'kind', 'holds', 'health', 'names'}, {'named'}),
    'crew': ({'kind', 'holds', 'count'}, set()),
    'captive': ({'names', 'held', 'freed'}, set()),
    'cost': ({'item', 'count'}, set()),
    'giver': ({'hook', 'offer', 'accept', 'decline', 'failed'}, set()),
    'leader': ({'hostile', 'busy', 'poor'}, {'threat'}),
    'step': (set(), {'giver', 'leader', 'goal', 'party', 'choices', 'then', 'journey'}),
    'choice': ({'id', 'say', 'hint', 'go'}, {'price', 'needs'}),
    'ending': ({'outcome'}, {'party', 'captive', 'leader', 'giver', 'close', 'standing', 'hearts', 'giver_hearts', 'village_hearts', 'xp', 'money',
                             'audiences', 'title', 'truce_days', 'one_of', 'spoils'}),
}


def stop(where, what):
    raise SystemExit(f'{where}: {what}')


def shape(where, value, kind):
    needed, extra = SHAPE[kind]
    if needed - value.keys():
        stop(where, f'missing {sorted(needed - value.keys())}')
    if value.keys() - needed - extra:
        stop(where, f'unknown {sorted(value.keys() - needed - extra)}')


def one_of(where, value, allowed):
    if value not in allowed:
        stop(where, f"'{value}' is not one of {', '.join(allowed)}")


class Story:
    def __init__(self, path):
        self.s = s = json.loads(path.read_text(encoding='utf-8'))
        self.id = s.get('id')
        if self.id != path.stem or not re.fullmatch(r'[a-z][a-z0-9_]{1,40}', self.id):
            stop(path.name, 'the id must be the file name, in small letters')
        shape(self.id, s, '')
        for part in ('when', 'site', 'party', 'giver', 'leader'):
            shape(f'{self.id} {part}', s[part], part)
        one_of(f'{self.id} when', s['when']['time'], TIMES)
        shape(f'{self.id} party leader', s['party']['leader'], 'chief')
        for who in s['party']['others']:
            shape(f'{self.id} party', who, 'crew')
        for who in [s['party']['leader'], *s['party']['others']]:
            one_of(f'{self.id} party', who['kind'], KINDS)
            self.item('party', who['holds'])
        if 'captive' in s:
            shape(f'{self.id} captive', s['captive'], 'captive')
        self.named = s['party']['leader'].get('named')
        if self.named and (self.named not in s['endings'] or s['party']['leader']['kind'] not in ('goblin', 'hobgoblin')):
            stop(f'{self.id} party leader', 'named: Tensura gives true names to goblins only, and there has to be an ending of that name')
        self.text = {}
        self.files = {}

    def item(self, part, name):
        if not re.fullmatch(r'[a-z0-9_]+:[a-z0-9_/]+', name):
            stop(f'{self.id} {part}', f"'{name}' is no item name")

    def cost(self, part, value):
        shape(f'{self.id} {part}', value, 'cost')
        self.item(part, value['item'])
        if not 1 <= value['count'] <= 64:
            stop(f'{self.id} {part}', 'a price or gift is 1 to 64 of something')
        return value

    def say(self, part, text):
        names = {}
        for name in re.findall(r'\{(\w+)\}', text):
            if name not in NAMES:
                stop(f'{self.id} {part}', f'nobody knows the name {{{name}}}')
        out = re.sub(r'\{(\w+)\}', lambda m: f'%{list(NAMES).index(m.group(1)) + 1}$s', text.replace('%', '%%'))
        self.text[KEY + self.id + '.' + part] = out
        return KEY + self.id + '.' + part

    def spoken(self, key):
        """A line for the quest file. Without our voice it still reads as a sentence."""
        return {'translate': key, 'with': list(NAMES.values())} if '$s' in self.text[key] else {'translate': key}

    def build(self):
        s, me = self.s, f'{MOD}:{self.id}'
        title, notice = self.say('title', s['title']), self.say('notice', s['notice'])
        lines = {name: self.say(name, s['giver'][name]) for name in ('hook', 'offer', 'accept', 'decline', 'failed')}
        lines.update({name: self.say(name, text) for name, text in s['leader'].items()})
        dialogue = {name: self.spoken(lines[name]) for name in ('offer', 'accept', 'decline', 'failed')}
        goals, nodes, staged = [], [], {}
        giver_line = {}

        def follow(name, inherited):  # a step without a line for the villager keeps the one before it
            step = s['steps'].get(name)
            if step is None or name in giver_line:
                return
            if step.get('giver'):
                inherited = self.say(f'step.{name}.giver', step['giver'])
            giver_line[name] = inherited
            for choice in step.get('choices', []):
                follow(choice['go'], inherited)
            for turn in step.get('then', []):
                follow(turn['go'], inherited)

        follow(s['start'], None)
        for name, step in s['steps'].items():
            where = f'{self.id} step {name}'
            shape(where, step, 'step')
            node, stage = {'id': name}, {}
            if giver_line.get(name) is None:
                stop(where, 'the villager has nothing to say here, or the step can never be reached')
            dialogue[f'step.{name}'] = self.spoken(giver_line[name])
            stage['giver'] = giver_line[name]
            if step.get('goal'):
                one_of(where, step['goal']['is'], FACTS_ABOUT)
                node['objective_indices'] = [len(goals)]
                goals.append({'type': f'{MOD}:story_goal', 'story': self.id, 'goal': step['goal']['is'], 'text': self.say(f'step.{name}.goal', step['goal']['text'])})
                stage['goal'] = step['goal']['is']
            if step.get('party'):
                one_of(where, step['party'], STAGES)
                stage['party'] = step['party']
            if step.get('journey'):
                one_of(where, step['journey'], ('star_king',))
                stage['journey'] = step['journey']
            if step.get('leader'):
                stage['line'] = self.say(f'step.{name}.leader', step['leader'])
            if step.get('choices'):
                if not step.get('leader'):
                    stop(where, 'has choices but the leader says nothing')
                node['choices'], stage['choices'] = [], []
                for choice in step['choices']:
                    shape(f'{where} choice {choice.get("id")}', choice, 'choice')
                    label = self.say(f'step.{name}.{choice["id"]}', choice['say'])
                    hint = self.say(f'step.{name}.{choice["id"]}.hint', choice['hint'])
                    node['choices'].append({'id': choice['id'], 'label_key': label, 'tooltip_key': hint,
                                            'condition': {'type': f'{MOD}:story_talk', 'story': self.id, 'choice': choice['id']}, 'next_node': choice['go']})
                    ours = {'id': choice['id'], 'label': label, 'hint': hint}
                    if 'needs' in choice:
                        one_of(where, choice['needs'], NEEDS)
                        ours['needs'] = choice['needs']
                    if 'price' in choice:
                        ours['price'] = self.cost(f'{name} {choice["id"]}', choice['price'])
                    stage['choices'].append(ours)
            if self.named:  # a true name settles everything, at any step
                node['transitions'] = [{'target': self.named, 'trigger': 'condition_met', 'priority': 110,
                                        'condition': {'type': f'{MOD}:story_is', 'story': self.id, 'is': 'named'}}]
            for i, turn in enumerate(step.get('then', [])):
                one_of(where, turn['if'], FACTS_ABOUT)
                node.setdefault('transitions', []).append({'target': turn['go'], 'trigger': 'condition_met', 'priority': 100 - 10 * i,
                                                           'condition': {'type': f'{MOD}:story_is', 'story': self.id, 'is': turn['if']}})
            nodes.append(node)
            staged[name] = stage
        for name, end in s['endings'].items():
            where = f'{self.id} ending {name}'
            shape(where, end, 'ending')
            node, stage = {'id': name, 'terminal_outcome': end['outcome']}, {'ending': True}
            if end['outcome'] != 'failure':
                for part in ('giver', 'close'):
                    if part not in end:
                        stop(where, f"needs a '{part}' line")
                stage['giver'], stage['close'] = (self.say(f'end.{name}.{part}', end[part]) for part in ('giver', 'close'))
                dialogue[f'step.{name}'], dialogue[f'close.{name}'] = self.spoken(stage['giver']), self.spoken(stage['close'])
                node['complete_dialogue_key'] = f'close.{name}'
            if end.get('standing'):
                node['consequences'] = [{'reputation_delta': end['standing'], 'outcome_tag': name}]
            pay = []
            if end.get('xp'):
                pay.append({'type': 'mcaquests:xp', 'amount': end['xp']})
            if end.get('hearts'):
                pay.append({'type': 'mcaquests:hearts', 'amount': end['hearts']})
            if end.get('money'):
                pay.append({'type': 'mcaquests:currency', 'difficulty': end['money']})
            if end.get('one_of'):
                pay.append({'type': 'mcaquests:item_pool', 'entries': end['one_of']})
            for audience, delta in end.get('audiences', {}).items():
                pay.append({'type': 'mcaquests:audience_standing', 'audience': audience, 'delta': delta})
            if end.get('title'):
                pay.append({'type': 'mcaquests:grant_title', 'title': f'{MOD}:{end["title"]["id"]}', 'scope': 'village'})
                self.files[f'data/{MOD}/mcaquests/titles/{end["title"]["id"]}.json'] = {'name': end['title']['name'], 'scope': 'village'}
            if pay:
                node['outcome_rewards'] = pay
            if end.get('party'):
                one_of(where, end['party'], STAGES)
                stage['party'] = end['party']
            if end.get('captive'):
                one_of(where, end['captive'], FATES)
                stage['captive'] = end['captive']
            if end.get('leader'):
                stage['line'] = self.say(f'end.{name}.leader', end['leader'])
            if end.get('spoils'):
                stage['spoils'] = [self.cost(f'{name} spoils', gift) for gift in end['spoils']]
            for part in ('truce_days', 'giver_hearts', 'village_hearts'):
                if end.get(part):
                    stage[part] = end[part]
            nodes.append(node)
            staged[name] = stage
        first = next(n for n, e in s['endings'].items() if e['outcome'] != 'failure')
        dialogue['in_progress'] = dialogue[f'step.{s["start"]}']
        dialogue['ready'], dialogue['complete'] = dialogue[f'step.{first}'], dialogue[f'close.{first}']
        self.files[f'data/{MOD}/mcaquests/quests/{self.id}.json'] = {
            'format_version': 2, 'id': me, 'enabled': True, 'weight': 1, 'category': 'story', 'difficulty': s['difficulty'],
            'title': {'translate': title}, 'repeat': {'type': 'repeatable'}, 'giver': {'adult_only': True, 'min_hearts': -20},
            'dialogue': dialogue, 'objectives': goals, 'rewards': [{'type': 'mcaquests:xp', 'amount': 15}], 'reputation': {'complete': {'delta': 0}},
            'turn_in': {'mode': 'original_giver'}, 'conditions': {'type': f'{MOD}:story_open', 'story': self.id},
            'failure': {'deadline_ticks': int(s['days_to_finish'] * DAY), 'fail_on_giver_death': True, 'failure_hearts': -3},
            'narrative': {'archetype': me, 'circumstance_category': s['category'], 'lifestyle_tags': ['story'], 'allow_random_direct_offer': False,
                          'allow_emergent_opportunity': True, 'ownership': 'personal', 'discovery_channel': 'conversation',
                          'graph': {'entry': s['start'], 'allow_dynamic_substitution': False, 'nodes': nodes}}}
        self.files[f'data/{MOD}/mcaquests/circumstances/{self.id}.json'] = {
            'format_version': 2, 'id': me, 'enabled': True, 'category': s['category'], 'default_scope': 'settlement', 'default_severity': 50,
            'default_urgency': 60, 'default_duration_ticks': int((s['days_to_finish'] + 2) * DAY), 'cooldown_ticks': 0, 'max_stage': 1,
            'tags': ['hearthwright', 'story'], 'title_key': title, 'description_key': notice}
        self.files[f'data/{MOD}/mcaquests/story_archetypes/{self.id}.json'] = {
            'format_version': 2, 'id': me, 'enabled': True, 'category': s['category'], 'lifestyle_tags': ['story'], 'trigger_circumstances': [me],
            'participant_roles': [{'role': 'primary', 'require_adult': True, 'allow_any_resident': True}], 'location_mode': 'settlement', 'base_weight': 20,
            'opportunities': [{'approach': self.id, 'quest': me, 'ownership': 'personal', 'discovery_channel': 'conversation', 'giver_role': 'primary',
                               'priority': 6, 'duration_ticks': DAY}],
            'cooldown_ticks': 10 * DAY, 'narrative_complexity_min': 1}
        play = {'schema': 1, 'id': self.id, 'quest': me, 'circumstance': me, 'category': s['category'], 'title': title, 'when': s['when'], 'site': s['site'],
                'party': s['party'], 'days_to_finish': s['days_to_finish'], 'lines': lines,
                'start': s['start'], 'steps': staged}
        if 'captive' in s:
            play['captive'] = {'names': s['captive']['names'], **{part: self.say(f'captive.{part}', s['captive'][part]) for part in ('held', 'freed')}}
        if 'price' in s:
            play['price'] = self.say('price', s['price'])
        self.files[f'data/{MOD}/hearthwright_stories/{self.id}.json'] = play
        return self


def web(stories):
    """The web of quests, web.json: what opens and closes each story. WEB.md explains it."""
    links, text = json.loads((HERE / 'web.json').read_text(encoding='utf-8')), {}
    if stories.keys() != links['stories'].keys():
        stop('web.json', f'does not match the stories: {sorted(stories.keys() ^ links["stories"].keys())}')
    deeds = re.compile(r'evolved|named|died|demon_lord|hero|(killed|advancement):[a-z0-9_]+:[a-z0-9_/.]+|relic:[a-z0-9_]+')

    def walk(where, needs):
        for need in needs:
            if 'any' in need:
                walk(where, need['any'])
            elif 'story' in need:
                if need['story'] not in stories or need['story'] == where:
                    stop(f'web.json {where}', f"no story '{need['story']}'")
                for end in need.get('ended', []):
                    if end != 'failed' and stories[need['story']]['endings'].get(end, {'outcome': 'failure'})['outcome'] == 'failure':
                        stop(f'web.json {where}', f"'{need['story']}' can't end with '{end}'; a lost story is 'failed'")
            elif 'deed' in need:
                for name in need['deed']:
                    if not deeds.fullmatch(name) or name.startswith('relic:') and 'relic' not in links['stories'].get(name[6:], {}):
                        stop(f'web.json {where}', f"nobody watches for '{name}'")
            elif 'world' in need:
                for name in need['world']:
                    if not re.fullmatch(r'demon_lord|hero|dragon:(storm|frost|scorch|chaos|elemental_(earth|wind|sky|water))', name):
                        stop(f'web.json {where}', f"nobody watches the world for '{name}'")
            elif not need.keys() & {'magicules', 'race', 'mod', 'world'}:
                stop(f'web.json {where}', f'unknown condition {need}')
    # Every story has to be reachable: one that waits for another in a circle would never come.
    open_now, before = set(), None

    def can(need):
        return any(map(can, need['any'])) if 'any' in need else need.get('story') in open_now if 'story' in need else True
    for name, link in links['stories'].items():
        walk(name, link.get('opens', []))
        walk(name, link.get('closed_by', []))
        if bool(link.get('opens')) != ('omen' in link) or (link['scope'] == 'world') != ('news' in link):
            stop(f'web.json {name}', 'an opened story needs an omen, a world story needs news, and no other has them')
        for end in link.get('dark', []):
            if end not in stories[name]['endings']:
                stop(f'web.json {name}', f"no ending '{end}'")
    while before != open_now:
        before = set(open_now)
        open_now |= {n for n, link in links['stories'].items() if all(map(can, link.get('opens', [])))}
    if open_now != set(links['stories']):
        stop('web.json', f'can never open: {sorted(set(links["stories"]) - open_now)}')
    for name, link in links['stories'].items():
        for part in ('omen', 'news'):
            if part in link:
                text[f'{KEY}{name}.web.{part}'] = link[part].replace('%', '%%')
                link[part] = f'{KEY}{name}.web.{part}'
        for part in ('name', 'lore'):
            if 'relic' in link:
                text[f'{KEY}{name}.web.{part}'] = link['relic'][part].replace('%', '%%')
                link['relic'][part] = f'{KEY}{name}.web.{part}'
    return links, text


def outputs():
    files, text, scripts = {}, {}, {}
    for path in sorted((HERE / 'stories').glob('*.json')):
        story = Story(path).build()
        for name in story.files.keys() & files.keys():
            stop(path.name, f'{name} is also made by another story')
        files.update(story.files)
        text.update(story.text)
        scripts[story.id] = story.s
    plain = json.loads((HERE / 'web.json').read_text(encoding='utf-8'))['stories']
    links, words = web(scripts)
    book, marks = ftb.book(scripts, plain), {}
    for name in scripts:
        marks[f'data/{MOD}/advancement/story/{name}.json'] = json.dumps({'criteria': {'over': {'trigger': 'minecraft:impossible'}}}, indent=1) + '\n'
    files[f'data/{MOD}/hearthwright_web/web.json'] = links
    text.update(words)
    out = {RES / name: json.dumps(value, indent=1, ensure_ascii=False) + '\n' for name, value in files.items()}
    out.update({RES / 'quest_book' / name: value for name, value in book.items()})
    out.update({RES / name: value for name, value in marks.items()})
    lang = RES / f'assets/{MOD}/lang/en_us.json'
    words = {k: v for k, v in json.loads(lang.read_text(encoding='utf-8')).items() if not k.startswith(KEY)}
    out[lang] = json.dumps({**words, **text}, indent=2, ensure_ascii=False) + '\n'
    return out


if __name__ == '__main__':
    wanted = outputs()
    stale = [p for p, text in wanted.items() if not p.exists() or p.read_text(encoding='utf-8') != text]
    if '--check' in sys.argv:
        for path in stale:
            print('OUT OF DATE', path.relative_to(RES))
        print(f'{len(wanted)} files, {len(stale)} out of date')
        sys.exit(1 if stale else 0)
    for path in stale:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(wanted[path], encoding='utf-8')
    print(f'{len(wanted)} files, {len(stale)} written')
