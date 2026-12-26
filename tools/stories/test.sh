#!/bin/sh
# Everything about the stories that can be checked without Minecraft, in under a minute. Needs Java 21, Python 3 and a gson jar:
#   GSON=/path/to/gson.jar tools/stories/test.sh [rounds of play, default 3] [file for the texts as a player sees them]
set -e
cd "$(dirname "$0")/../.."
GSON=${GSON:-/opt/gradle-8.14.3/lib/gson-2.10.jar}
JAVA=src/main/java/dev/yucktheslime/tensurahearthwright
ROLEPLAY=$JAVA/modules/roleplay
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT

echo "== files"
python3 -I tools/stories/build.py --check
python3 -I tools/stories/check.py

python3 -I tools/adapters/check_outlaw_adapters.py
python3 -I tools/adapters/check_bandit_defector_lane.py
python3 -I tools/adapters/check_wandering_trader_lane.py
python3 -I tools/adapters/check_goblin_raid_evidence_probe.py
python3 -I tools/adapters/check_goblin_escape_preservation_probe.py

echo "== rules"
mkdir "$OUT/rules"
javac -d "$OUT/rules" -cp "$GSON" $ROLEPLAY/story/StoryScript.java $ROLEPLAY/story/StoryRules.java $ROLEPLAY/story/StoryWebRules.java $ROLEPLAY/NativePatrolPublication.java \
    $ROLEPLAY/Dialogue*.java $ROLEPLAY/QuestProgress.java $ROLEPLAY/routing/WorldEventRouting.java $ROLEPLAY/routing/NativeStoryRoutes.java $ROLEPLAY/road/RoadRoutePlanner.java $ROLEPLAY/outlaws/OutlawBanditGrimCatalog.java $ROLEPLAY/outlaws/OutlawBanditGrimPolicy.java verification/outlaw-adapters/OutlawBanditGrimPolicyTest.java $ROLEPLAY/bandits/BanditDefectorPolicy.java verification/bandits-defector/BanditDefectorPolicyTest.java $ROLEPLAY/trader/WanderingTraderPolicy.java verification/wandering-trader/WanderingTraderPolicyTest.java verification/roleplay/*.java
java -cp "$OUT/rules:$GSON" StoryScriptTest src/main/resources
java -cp "$OUT/rules:$GSON" StoryRulesTest
java -cp "$OUT/rules:$GSON" StoryWebRulesTest src/main/resources
java -cp "$OUT/rules:$GSON" RoadRoutePlannerTest
java -cp "$OUT/rules:$GSON" OutlawBanditGrimPolicyTest
java -cp "$OUT/rules:$GSON" BanditDefectorPolicyTest
java -cp "$OUT/rules:$GSON" WanderingTraderPolicyTest
java -cp "$OUT/rules:$GSON" NativePatrolPublicationTest
java -cp "$OUT/rules:src/main/resources" WorldEventRoutingTest
java -cp "$OUT/rules:src/main/resources" dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.NativeStoryRoutesTest
java -cp "$OUT/rules:$GSON" DialogueContractTest src/main/resources/data/tensura_hearthwright/hearthwright_dialogues/watch_patrol.json

echo "== playing every way through every story"
python3 -I tools/stories/sim/world.py "$OUT/world"
mkdir "$OUT/sim"
javac -proc:none -nowarn -d "$OUT/sim" -cp "$GSON" -sourcepath "$OUT/world" $ROLEPLAY/story/*.java $JAVA/network/Story*.java tools/stories/sim/client/*.java tools/stories/sim/veldanava/*.java \
    tools/stories/sim/*.java $(find "$OUT/world/dev/otectus" -name '*.java')
java -cp "$OUT/sim:$GSON" dev.sim.Sim src/main/resources "${1:-3}" $2
