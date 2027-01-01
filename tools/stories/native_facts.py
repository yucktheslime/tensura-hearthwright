"""Reads the MCA: Quests source and writes native_facts.json: which goal, reward and condition types exist, which fields each one
reads, and the allowed words of the enums a story uses. Only names are kept, none of the add-on's code.

    python3 -I native_facts.py <folder of the MCA: Quests source, branch 1.21.1, version 2.0.6>
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(sys.argv[1]) / 'src/main/java/dev/otectus/mcaquests'
FILES = {p.stem: p.read_text(encoding='utf-8') for p in ROOT.rglob('*.java')}


def strip(code):
    return re.sub(r'/\*.*?\*/|//[^\n]*', '', code, flags=re.S)


def codec_body(code, name=None):
    """The part of the file where the codecs are built. With a name only that type's own codec, not those of the records inside it."""
    found = name and re.search(rf'(?:Map)?Codec<\s*{name}\s*>\s+(?:MAP_)?CODEC\s*=', code)
    if found:
        return code[found.start():end_of(code, found.start())]
    found = re.search(r'(?:Map)?Codec<[^=;]*>\s+(?:MAP_)?CODEC\s*=', code)
    return code[found.start():] if found else ''


def end_of(code, at):
    """The semicolon that ends the statement starting at `at`."""
    depth = 0
    for i in range(at, len(code)):
        depth += code[i] in '({'
        depth -= code[i] in ')}'
        if code[i] == ';' and depth == 0:
            return i
    raise SystemExit(f'no end: {code[at:at + 60]}')


def fields(name, seen=(), own=False):
    """field name -> True when the file must have it. Follows the codecs that are read from the same object."""
    if name in seen or name not in FILES:
        return {}
    code = codec_body(strip(FILES[name]), name if own else None)
    out = {}
    for m in re.finditer(r'\.\s*fieldOf\(\s*"([a-z_]+)"', code):
        out[m.group(1)] = True
    for m in re.finditer(r'(?:optionalFieldOf|lenientField)\(\s*"([a-z_]+)"', code):
        out[m.group(1)] = False
    for m in re.finditer(r'strictOptional\((?:[^"()]|\([^()]*(?:\([^()]*\)[^()]*)*\))*,\s*"([a-z_]+)"', code):
        out[m.group(1)] = False
    for m in re.finditer(r'\b([A-Z]\w+)\.MAP_CODEC', code):
        for k, v in fields(m.group(1), (*seen, name), own).items():
            out.setdefault(k, v)
    return out


def named(text):
    """field name -> needed, for one codec statement, whatever is nested in it."""
    out = {m.group(1): True for m in re.finditer(r'\.fieldOf\(\s*"([a-z_]+)"', text)}
    for m in re.finditer(r'"([a-z_]+)"(?=\s*[,)])', text):
        before = text[:m.start()].rstrip()
        if before.endswith(',') and not re.search(r'"\s*,$', before):  # the name, not the default value behind it
            out.setdefault(m.group(1), False)
    return out


def statement(name, start):
    """One `static final ... = ...;` of a file, from the given words on."""
    code = strip(FILES[name])
    at = code.index(start)
    return code[at:end_of(code, at)]


def types(registry):
    code = strip(FILES[registry])
    out = {}
    pattern = (r'register\(\s*(?:(?:net\.minecraft\.resources\.)?ResourceLocation\.fromNamespaceAndPath\(\s*("[a-z_]+"|McaQuests\.MOD_ID)\s*,\s*'
               r'"([a-z_]+)"\s*\)|"([a-z_]+)")\s*,\s*([\w.]+)\.(?:MAP_)?CODEC')
    for m in re.finditer(pattern, code):
        space = m.group(1).strip('"') if m.group(1) and m.group(1).startswith('"') else 'mcaquests'
        out[f'{space}:{m.group(2) or m.group(3)}'] = dict(sorted(fields(m.group(4).split('.')[-1], own=True).items()))
    return dict(sorted(out.items()))


def words(name):
    code = strip(FILES[name])
    return re.findall(r'^\s+[A-Z_]+\("([a-z_]+)"', code, flags=re.M)


facts = {
    'mod': 'mcaquests 2.0.6 for Minecraft 1.21.1',
    'objectives': types('ObjectiveTypes'),
    'rewards': types('RewardTypes'),
    'conditions': types('ConditionTypes'),
    'audiences': words('StandingAudience'),
    'categories': words('CircumstanceCategory'),
    'outcomes': words('OutcomeKind'),
    'triggers': words('TransitionTrigger'),
    'channels': words('DiscoveryChannel'),
    'ownership': words('OpportunityOwnership'),
    'scopes': words('CircumstanceScope'),
    'provenance': words('CircumstanceProvenance'),
    'quest': dict(sorted(fields('QuestDefinition').items())),
    'narrative': dict(sorted({**named(statement('QuestNarrativeMeta', 'Codec<QuestNarrativeMeta> CODEC')),
                              **named(statement('QuestNarrativeMeta', 'MapCodec<RunecraftV2Meta> MAP_CODEC'))}.items())),
    'node': dict(sorted(fields('QuestGraphNode').items())),
    'choice': dict(sorted(fields('NarrativeChoice').items())),
    'transition': dict(sorted(fields('BranchTransition').items())),
    'consequence': dict(sorted(fields('NarrativeConsequenceSpec').items())),
    'failure': dict(sorted(fields('FailureSpec').items())),
    'circumstance': dict(sorted(fields('CircumstanceTypeDefinition').items())),
    'title': dict(sorted(fields('TitleDefinition').items())),
    'pool_entry': dict(sorted(named(statement('ItemPoolReward', 'Codec<Entry> CODEC')).items())),
    # Read by the add-on, but nothing ever looks at the value. A story must not lean on these.
    'dead_fields': {'story_archetype': [], 'consequence': []},
}
facts['archetype'] = dict(sorted({**named(statement('StoryArchetypeDefinition', 'Codec<StoryArchetypeDefinition> CODEC')),
                                  **named(statement('StoryArchetypeDefinition', 'MapCodec<TailBlock> MAP_CODEC'))}.items()))
facts['opportunity'] = dict(sorted(named(statement('StoryArchetypeDefinition', 'Codec<OpportunityBlueprint> CODEC')).items()))
everything = '\n'.join(strip(c) for n, c in FILES.items() if n not in ('StoryArchetypeDefinition', 'NarrativeConsequenceSpec'))
if not re.search(r'triggerEventTypes\(\)', everything):
    facts['dead_fields']['story_archetype'].append('trigger_events')
engine = strip(FILES['QuestGraphEngine'])
if 'historyCategory()' not in engine:
    facts['dead_fields']['consequence'].append('history_category')
manager = strip(FILES['QuestManager'])
facts['node_reputation_reward_pays'] = 'outcomeRewards' in re.search(r'completionReputationAmount\(QuestDefinition def\) \{.*?\n    \}', manager, re.S).group(0)
out = pathlib.Path(__file__).with_name('native_facts.json')
out.write_text(json.dumps(facts, indent=1) + '\n', encoding='utf-8')
print(out, {k: len(v) for k, v in facts.items() if isinstance(v, (dict, list))})
