"""Validate original Hearthwright native-format pilot against the exact publisher JAR schemas."""
import json, pathlib, sys, zipfile
import jsonschema
root=pathlib.Path(__file__).resolve().parents[2]
with zipfile.ZipFile(sys.argv[1]) as archive:
    for schema,file in [('quest.schema.json','quests/watch_patrol.json'),
                        ('story_archetype.schema.json','story_archetypes/watch_patrol.json')]:
        definition=json.loads((root/'src/main/resources/data/tensura_hearthwright/mcaquests'/file).read_text())
        jsonschema.validate(definition,json.loads(archive.read('schemas/'+schema)))
        print(f'{schema}: VALID')
