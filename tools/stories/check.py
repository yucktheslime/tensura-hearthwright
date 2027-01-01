"""Checks the quest files that MCA: Quests will read, by the rules its 2.0.6 code really applies (native_facts.json), and walks every
path of every story. Needs nothing but Python. Exit code 1 and a list of problems when something is wrong.

    python3 -I check.py [resources folder]
"""
import json
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
FACTS = json.loads((HERE / 'native_facts.json').read_text())
MOD = 'tensura_hearthwright'
GOAL, IS, TALK = f'{MOD}:story_goal', f'{MOD}:story_is', f'{MOD}:story_talk'  # registered by our mod, see StoryQuestTypes.java
OWN_OBJECTIVES = {GOAL: {'story': True, 'goal': True, 'text': True}, f'{MOD}:expedition_boss': {'text': True}, f'{MOD}:approach_arrival': {'text': True}, f'{MOD}:ruin_recon_arrival': {'text': True}}
OWN_CONDITIONS = {IS: {'story': True, 'is': True}, TALK: {'story': True, 'choice': True}, f'{MOD}:story_open': {'story': True}}
STATES = {'offer', 'accept', 'decline', 'in_progress', 'ready', 'complete', 'failed', 'cooldown', 'locked'}
POSITIVE = {'success', 'partial_success', 'negotiated'}
QUEST_FIELDS = set(FACTS['quest']) | {'format_version', 'schema_version'}


class Checker:
    def __init__(self, root):
        self.root = pathlib.Path(root)
        self.problems = []
        self.paths = 0
        self.lang = json.loads((self.root / f'assets/{MOD}/lang/en_us.json').read_text(encoding='utf-8'))
        data = self.root / f'data/{MOD}'
        self.quests = self.read(data / 'mcaquests/quests')
        self.archetypes = self.read(data / 'mcaquests/story_archetypes')
        self.circumstances = self.read(data / 'mcaquests/circumstances')
        self.titles = self.read(data / 'mcaquests/titles')
        self.stories = self.read(data / 'hearthwright_stories')

    def read(self, folder):
        out = {}
        for path in sorted(folder.rglob('*.json')) if folder.exists() else []:
            try:
                out[path.relative_to(folder).with_suffix('').as_posix()] = json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=self.no_twins(path))
            except ValueError as error:
                self.bad(path.name, f'is not valid JSON: {error}')
        return out

    @staticmethod
    def no_twins(path):
        def hook(pairs):
            keys = [k for k, _ in pairs]
            if len(keys) != len(set(keys)):
                raise ValueError(f'the same field twice in {path.name}')
            return dict(pairs)
        return hook

    def bad(self, where, what):
        self.problems.append(f'{where}: {what}')

    def fields(self, where, value, known, *extra):
        for key in value:
            if key not in known and key not in extra:
                self.bad(where, f"MCA: Quests has no field '{key}' here")
        for key, needed in known.items():
            if needed and key not in value:
                self.bad(where, f"'{key}' is missing")

    def text(self, where, key, names=False):
        """names: somebody fills in the names (our voice). Otherwise the game shows the text as it is."""
        value = self.lang.get(key)
        if value is None:
            self.bad(where, f"no English text for '{key}'")
        elif not value.strip():
            self.bad(where, f"empty text for '{key}'")
        elif re.search(r'\{\w+\}', value):
            self.bad(where, f"'{key}' still has a {{name}} the game can't fill in")
        elif not names and re.search(r'%(\d\$)?s', value):
            self.bad(where, f"'{key}' has a name in it, but it is shown without names here")

    def quest_text(self, where, value, names):
        if 'translate' in value:
            self.text(where, value['translate'], names or bool(value.get('with')))
        elif not value.get('text'):
            self.bad(where, 'has no text')

    def kind(self, where, value, native, own):
        kind = value.get('type', '')
        if kind not in native and kind not in own:
            self.bad(where, f"'{kind}' does not exist in MCA: Quests, so the whole quest file would be refused")
            return
        self.fields(f'{where} {kind}', value, own.get(kind) or native[kind], 'type', 'source')

    def reward(self, where, value, on_node):
        self.kind(where, value, FACTS['rewards'], {})
        kind = value.get('type')
        if kind == 'mcaquests:audience_standing' and value.get('audience') not in FACTS['audiences']:
            self.bad(where, f"audience '{value.get('audience')}' does not exist (real ones: {', '.join(FACTS['audiences'])}), the whole quest file would be refused")
        if kind == 'mcaquests:village_reputation' and on_node:
            self.bad(where, 'village_reputation pays nothing on a branch. Use reputation_delta in its consequences')
        if kind == 'mcaquests:hearts' and value.get('amount', 1) <= 0:
            self.bad(where, 'hearts below 1 are raised to 0 by the default config')
        if kind == 'mcaquests:grant_title':
            space, _, path = value.get('title', '').partition(':')
            if space == MOD and path not in self.titles:
                self.bad(where, f"title '{path}' has no file")
        if kind == 'mcaquests:item_pool':
            for i, entry in enumerate(value.get('entries', [])):
                self.fields(f'{where} item {i}', entry, FACTS['pool_entry'])
            if not any(e.get('item', '').startswith('minecraft:') for e in value.get('entries', [])):
                self.bad(where, 'has no plain Minecraft item, so without the other mod it would pay nothing')
        if kind == 'mcaquests:item' and not value.get('item', '').startswith('minecraft:'):
            self.bad(where, 'an item of another mod breaks the quest when that mod is missing. Use item_pool')

    def condition(self, where, value):
        if 'type' in value:
            self.kind(where, value, FACTS['conditions'], OWN_CONDITIONS)
        for key in ('all_of', 'any_of'):
            for i, child in enumerate(value.get(key, [])):
                self.condition(f'{where}.{key}[{i}]', child)
        if 'not' in value:
            self.condition(f'{where}.not', value['not'])

    def consequences(self, where, values):
        for i, value in enumerate(values):
            here = f'{where}.consequences[{i}]'
            self.fields(here, value, FACTS['consequence'])
            for dead in FACTS['dead_fields']['consequence']:
                if dead in value:
                    self.bad(here, f"'{dead}' is read but never used, it does nothing")
            if value.get('message_key'):
                self.text(here, value['message_key'])

    # ---- the quest file ----
    def quest(self, path, quest):
        where = f'quest {path}'
        self.fields(where, quest, FACTS['quest'], *QUEST_FIELDS)
        if quest.get('id') != f'{MOD}:{path}':
            self.bad(where, 'the id and the file name differ')
        for state, text in quest.get('dialogue', {}).items():
            self.quest_text(f'{where} {state}', text, names=True)
        for state in ('offer', 'accept', 'in_progress', 'ready', 'complete'):
            if state not in quest.get('dialogue', {}):
                self.bad(where, f"no '{state}' line")
        if 'title' in quest:
            self.quest_text(f'{where} title', quest['title'], names=False)
        objectives = quest.get('objectives', [])
        if not objectives:
            self.bad(where, 'has nothing to do')
        for i, objective in enumerate(objectives):
            self.kind(f'{where} objective {i}', objective, FACTS['objectives'], OWN_OBJECTIVES)
            if objective.get('type') == GOAL:
                self.text(f'{where} objective {i}', objective['text'])
        for i, reward in enumerate(quest.get('rewards', [])):
            self.reward(f'{where} reward {i}', reward, on_node=False)
        if 'conditions' in quest:
            self.condition(f'{where} conditions', quest['conditions'])
        failure = quest.get('failure')
        if failure is not None:
            self.fields(f'{where} failure', failure, FACTS['failure'])
            if not any(failure.get(k) for k in ('deadline_ticks', 'deadline_time', 'require_weather', 'fail_on_giver_death', 'fail_on_target_lost')):
                self.bad(where, 'the failure block can never fire')
            if 'failed' not in quest.get('dialogue', {}):
                self.bad(where, "can fail but has no 'failed' line")
        story = quest.get('narrative', {})
        self.fields(f'{where} narrative', story, FACTS['narrative'])
        if story.get('circumstance_category') and story['circumstance_category'] not in FACTS['categories']:
            self.bad(where, f"category '{story['circumstance_category']}' does not exist")
        if story.get('discovery_channel', 'direct_offer') not in FACTS['channels']:
            self.bad(where, 'unknown discovery_channel')
        if story.get('ownership', 'personal') not in FACTS['ownership']:
            self.bad(where, 'unknown ownership')
        if story.get('allow_random_direct_offer', True) is False:
            offers = [a for a in self.archetypes.values() if any(o.get('quest') == quest.get('id') for o in a.get('opportunities', []))]
            if not offers:
                self.bad(where, 'nobody offers it: no random offers and no story template names it')
        if 'graph' in story:
            self.graph(where, quest, story['graph'])

    def graph(self, where, quest, graph):
        """The same rules as QuestGraphDefinition.validateDetailed, then every way through the story."""
        nodes = {}
        count = len(quest.get('objectives', []))
        for node in graph.get('nodes', []):
            here = f"{where} step '{node.get('id')}'"
            self.fields(here, node, FACTS['node'])
            if node.get('id') in nodes:
                self.bad(here, 'exists twice')
            nodes[node.get('id')] = node
            if node.get('terminal_outcome', 'none') not in FACTS['outcomes']:
                self.bad(here, 'unknown terminal_outcome')
            for i in node.get('objective_indices', []):
                if not 0 <= i < count:
                    self.bad(here, f'goal {i} does not exist')
            self.consequences(here, node.get('consequences', []))
            for i, reward in enumerate(node.get('outcome_rewards', [])):
                self.reward(f'{here} reward {i}', reward, on_node=True)
            key = node.get('complete_dialogue_key')
            if key and key not in quest.get('dialogue', {}):
                self.bad(here, f"the closing line '{key}' is not in the dialogue")
            seen = set()
            if len(node.get('choices', [])) > 6:
                self.bad(here, 'more than six choices')
            for choice in node.get('choices', []):
                spot = f"{here} choice '{choice.get('id')}'"
                self.fields(spot, choice, FACTS['choice'])
                if choice.get('id') in seen:
                    self.bad(spot, 'exists twice')
                seen.add(choice.get('id'))
                self.text(spot, choice.get('label_key', ''))
                if len(self.lang.get(choice.get('label_key', ''), '')) > 42:
                    self.bad(spot, 'the label is longer than 42 letters and would be cut off on the button')
                if choice.get('tooltip_key'):
                    self.text(spot, choice['tooltip_key'])
                if 'condition' in choice:
                    self.condition(spot, choice['condition'])
                self.consequences(spot, choice.get('consequences', []))
                if choice.get('next_node') and choice['next_node'] not in {n.get('id') for n in graph['nodes']}:
                    self.bad(spot, f"leads to the missing step '{choice['next_node']}'")
                if not choice.get('next_node') and choice.get('outcome', 'none') == 'none':
                    self.bad(spot, 'leads nowhere')
            for i, turn in enumerate(node.get('transitions', [])):
                spot = f'{here} turn {i}'
                self.fields(spot, turn, FACTS['transition'])
                if turn.get('trigger', 'all_required_complete') not in FACTS['triggers']:
                    self.bad(spot, 'unknown trigger')
                if turn.get('trigger') == 'condition_met' and 'condition' not in turn:
                    self.bad(spot, 'condition_met without a condition never fires')
                if 'condition' in turn:
                    self.condition(spot, turn['condition'])
                self.consequences(spot, turn.get('consequences', []))
                if turn.get('target') not in {n.get('id') for n in graph['nodes']}:
                    self.bad(spot, f"leads to the missing step '{turn.get('target')}'")
        start = graph.get('entry')
        if start not in nodes:
            self.bad(where, f"starts at the missing step '{start}'")
            return

        def ways(node):
            for choice in node.get('choices', []):
                if choice.get('next_node'):
                    yield choice['id'], choice['next_node']
            for i, turn in enumerate(node.get('transitions', [])):
                yield turn.get('condition', {}).get('is', turn.get('trigger', '?')), turn.get('target')

        reached, endings = set(), set()

        def walk(name, trail):
            if name in trail:
                self.bad(where, f"goes round in a circle: {' > '.join([*trail, name])}")
                return
            node = nodes.get(name)
            if node is None:
                return
            reached.add(name)
            outcome = node.get('terminal_outcome', 'none')
            onward = list(ways(node))
            if outcome != 'none':
                self.paths += 1
                endings.add(name)
                if onward:
                    self.bad(f"{where} step '{name}'", 'is an ending but leads on')
                return
            if not onward:
                self.bad(f"{where} step '{name}'", 'is a dead end')
            for _, target in onward:
                walk(target, [*trail, name])

        walk(start, [])
        for name in nodes.keys() - reached:
            self.bad(f"{where} step '{name}'", 'can never be reached')
        if not endings:
            self.bad(where, 'has no ending')
        if quest.get('reputation', {}).get('complete', {}).get('delta') != 0:
            self.bad(where, 'every ending, the cruel ones too, would earn the standing MCA: Quests gives by difficulty. Set reputation.complete.delta to 0')
        for name in endings:
            node = nodes[name]
            here = f"{where} ending '{name}'"
            if node.get('objective_indices'):
                self.bad(here, 'still asks for something')
            if node['terminal_outcome'] in POSITIVE:
                if not node.get('complete_dialogue_key'):
                    self.bad(here, 'has no closing line')
                if f'step.{name}' not in quest.get('dialogue', {}):
                    self.bad(here, 'the villager has nothing to say when you come back')

    # ---- what starts it ----
    def archetype(self, path, value):
        where = f'story template {path}'
        self.fields(where, value, FACTS['archetype'], 'format_version')
        for dead in FACTS['dead_fields']['story_archetype']:
            if value.get(dead):
                self.bad(where, f"'{dead}' is read by MCA: Quests but never used, so it starts nothing")
        starts = value.get('trigger_circumstances', [])
        if not starts:
            self.bad(where, 'has no trigger_circumstances, so it joins in on every event in the world (weddings, illness, ...)')
        for start in starts:
            space, _, name = start.partition(':')
            if space == MOD and name not in self.circumstances:
                self.bad(where, f"waits for '{start}', which has no file")
        for i, offer in enumerate(value.get('opportunities', [])):
            self.fields(f'{where} opportunity {i}', offer, FACTS['opportunity'])
            space, _, name = offer.get('quest', '').partition(':')
            if space == MOD and name not in self.quests:
                self.bad(where, f"offers the missing quest '{name}'")
            if offer.get('discovery_channel', 'direct_offer') not in FACTS['channels']:
                self.bad(where, 'unknown discovery_channel')
            if offer.get('ownership', 'personal') not in FACTS['ownership']:
                self.bad(where, 'unknown ownership')

    def circumstance(self, path, value):
        where = f'event {path}'
        self.fields(where, value, FACTS['circumstance'], 'format_version')
        if value.get('category') not in FACTS['categories']:
            self.bad(where, f"category '{value.get('category')}' does not exist")
        if value.get('default_scope', 'settlement') not in FACTS['scopes']:
            self.bad(where, 'unknown default_scope')
        for key in ('title_key', 'description_key'):
            if key not in value:
                self.bad(where, f'no {key}, the board would show a raw key')
            else:
                self.text(where, value[key])
        if not any(f'{MOD}:{path}' in a.get('trigger_circumstances', []) for a in self.archetypes.values()):
            self.bad(where, 'starts no story')

    # ---- our side of it ----
    def story(self, path, value):
        where = f'story {path}'
        quest = self.quests.get(value.get('quest', '').partition(':')[2])
        if quest is None:
            self.bad(where, 'has no quest file')
            return
        if value.get('circumstance', '').partition(':')[2] not in self.circumstances:
            self.bad(where, 'has no event file')
        nodes = {n['id']: n for n in quest['narrative']['graph']['nodes']}
        for name, step in value.get('steps', {}).items():
            if name not in nodes:
                self.bad(where, f"step '{name}' is not in the quest")
                continue
            if step.get('line'):
                self.text(f"{where} step '{name}'", step['line'], names=True)
            ours = {c['id']: c for c in step.get('choices', [])}
            theirs = {c['id']: c for c in nodes[name].get('choices', [])}
            if ours.keys() != theirs.keys():
                self.bad(f"{where} step '{name}'", f'the choices differ from the quest: {sorted(ours.keys() ^ theirs.keys())}')
            for key in ours.keys() & theirs.keys():
                if ours[key]['label'] != theirs[key]['label_key']:
                    self.bad(f"{where} step '{name}'", f"choice '{key}' says something else in the quest")
                if theirs[key].get('condition', {}).get('type') != TALK:
                    self.bad(f"{where} step '{name}'", f"choice '{key}' could be picked in the quest log from anywhere, even without paying")
        for name in nodes.keys() - value.get('steps', {}).keys():
            self.bad(where, f"step '{name}' of the quest is unknown to our side")
        for name, node in nodes.items():  # the player can strike at any time while there is still talk
            step = value.get('steps', {}).get(name, {})
            strikes = any(t.get('condition', {}).get('is') == 'hostile' for t in node.get('transitions', []))
            if not step.get('ending') and step.get('party') not in ('fight', 'duel') and not strikes:
                self.bad(f"{where} step '{name}'", "has no way on when the player attacks (then: if hostile)")
            named, names = value['party']['leader'].get('named'), [t.get('target') for t in node.get('transitions', []) if t.get('condition', {}).get('is') == 'named']
            if not step.get('ending') and names != ([named] if named else []):
                self.bad(f"{where} step '{name}'", f"a true name for the chief should lead to '{named}', here it leads to {names or 'nothing'}")
            if 'captive' in value and not step.get('ending') and not any(t.get('condition', {}).get('is') == 'captive_dead' for t in node.get('transitions', [])):
                self.bad(f"{where} step '{name}'", 'has no way on when the prisoner dies (then: if captive_dead)')
        if quest.get('repeat') != {'type': 'repeatable'} or 'retry_after' in quest.get('failure', {}):
            self.bad(where, 'the quest has a waiting time of its own; a villager would call out with a story nobody can take. rest_days does that job')
        for key, line in value.get('lines', {}).items():
            self.text(f'{where} {key}', line, names=True)

    def run(self):
        for path, value in self.quests.items():
            self.quest(path, value)
        for path, value in self.archetypes.items():
            self.archetype(path, value)
        for path, value in self.circumstances.items():
            self.circumstance(path, value)
        for path, value in self.titles.items():
            self.fields(f'title {path}', value, FACTS['title'], 'format_version')
        for path, value in self.stories.items():
            self.story(path, value)
        return self.problems


if __name__ == '__main__':
    checker = Checker(sys.argv[1] if len(sys.argv) > 1 else HERE.parents[1] / 'src/main/resources')
    problems = checker.run()
    for problem in problems:
        print('PROBLEM', problem)
    print(f'{len(checker.quests)} quests, {len(checker.archetypes)} story templates, {len(checker.circumstances)} events, {len(checker.stories)} stories, '
          f'{checker.paths} ways through them, {len(problems)} problems')
    sys.exit(1 if problems else 0)
