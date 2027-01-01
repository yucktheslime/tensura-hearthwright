"""Validate Gemini milestone 1 source pack, localization, and no hostile-menu regression.
This is content validation, not native Quest schema compilation or gameplay verification.
"""
import json,pathlib,re
root=pathlib.Path(__file__).resolve().parents[2]
docs=root/'review/roleplay/authoring'
lang=json.loads((root/'src/main/resources/assets/tensura_hearthwright/lang/en_us.json').read_text())
expected={1,13,19,35}
known_placeholders={'npc_name','leader_name','settlement_name','captive_name','player_name','ransom_amount'}
known_conditions={'always','player_ep_exceeds_target','player_has_reputation_or_ep','has_ransom_currency','has_toll_offering','captive_alive','captive_dead','branch_heroic_ready','branch_political_ready','branch_pragmatic_ready','branch_villainous_ready','branch_combat_cleared','branch_heroic_or_combat_ready'}
counts={'nodes':0,'choices':0,'outcomes':0,'barks':0}
seen=set()
for path in sorted(docs.glob('hw_evt_*.json')):
    tree=json.loads(path.read_text())
    number=tree['event_number']; assert number in expected and number not in seen;seen.add(number)
    assert path.stem==tree['event_id'] and tree['status']=='AUTHORING_ONLY_REQUIRES_NATIVE_GRAPH_ADAPTERS'
    assert not tree['unresolved_references']
    nodes={n['node_id']:n for n in tree['nodes']};outcomes=tree['outcomes']
    assert len(nodes)==len(tree['nodes'])
    assert all(x in nodes for x in tree['entry_nodes'].values())
    assert all(out['implemented'] is False for out in outcomes.values())
    counts['outcomes']+=len(outcomes)
    for n in nodes.values():
        counts['nodes']+=1
        assert lang[n['line_key']]==n['npc_fallback_line']
        assert n['hostility_gate'] in {'standard_friendly','parley_gated','hostile_override'}
        assert set(re.findall(r'\{([^}]+)\}',n['npc_fallback_line']))<=known_placeholders
        if n['hostility_gate']=='hostile_override':
            assert n['presentation']=='BARK_ONLY' and n['choices']==[]
            assert n['automatic_outcome'] in outcomes
            assert n['node_id']==tree['entry_nodes']['hostile_override']
            counts['barks']+=1
        else: assert 1<=len(n['choices'])<=5
        assert len({c['choice_id'] for c in n['choices']})==len(n['choices'])
        for c in n['choices']:
            counts['choices']+=1
            assert c['condition'] in known_conditions
            assert lang[c['label_key']]==c['label']
            assert set(re.findall(r'\{([^}]+)\}',c['label']))<=known_placeholders
            dest=c['destination']
            assert dest['kind'] in {'node','outcome'}
            assert dest['id'] in (nodes if dest['kind']=='node' else outcomes)
assert seen==expected
assert counts=={'nodes':41,'choices':80,'outcomes':50,'barks':4},counts
print('Milestone authoring validated:',counts,'; 121 localized strings; zero unresolved references')
