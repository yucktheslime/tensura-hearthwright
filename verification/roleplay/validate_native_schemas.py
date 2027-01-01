"""Validate every native file for MCA: Quests against the exact publisher's schemas. Argument: the pinned mcaquests-2.0.6.jar, or its source folder.
Shape only: whether the names in the files exist and the stories hang together is checked by tools/stories/check.py.
"""
import json, pathlib, sys, zipfile
import jsonschema
from referencing import Registry, Resource
root=pathlib.Path(__file__).resolve().parents[2]
given=pathlib.Path(sys.argv[1])
def schema(name):
    if given.is_dir(): return json.loads(next(given.rglob('schemas/'+name)).read_text(encoding='utf-8'))
    with zipfile.ZipFile(given) as archive: return json.loads(archive.read('schemas/'+name))
# The quest schema refers to the graph schema by web address; the publisher ships both, so nothing is fetched.
graph=schema('quest_graph.schema.json')
known=Registry().with_resource(graph['$id'],Resource.from_contents(graph))
data=root/'src/main/resources/data/tensura_hearthwright/mcaquests'
count=0
for name,folder in [('quest.schema.json','quests'),('story_archetype.schema.json','story_archetypes'),('circumstance_type.schema.json','circumstances')]:
    rules=jsonschema.validators.validator_for(schema(name))(schema(name),registry=known)
    for file in sorted((data/folder).glob('*.json')):
        problems=[f'{"/".join(map(str,e.absolute_path))}: {e.message}' for e in rules.iter_errors(json.loads(file.read_text(encoding='utf-8')))]
        assert not problems,(file.name,problems[:5])
        count+=1
print(f'{count} native files valid against the publisher schemas')
