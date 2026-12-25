#!/usr/bin/env python3
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ERRORS = []
CHECKS = 0

def expect(cond, msg):
    global CHECKS
    CHECKS += 1
    if not cond:
        ERRORS.append(msg)

# Check JSON files against verified native MCA: Quests 2.0.6 schema (41426839)
circ_path = ROOT / "src/main/resources/data/tensura_hearthwright/mcaquests/circumstances/wandering_trader_supply.json"
quest_path = ROOT / "src/main/resources/data/tensura_hearthwright/mcaquests/quests/wandering_trader_supply.json"
arch_path = ROOT / "src/main/resources/data/tensura_hearthwright/mcaquests/story_archetypes/wandering_trader_supply.json"

for p in (circ_path, quest_path, arch_path):
    expect(p.exists(), f"Missing JSON: {p}")

if circ_path.exists():
    c = json.loads(circ_path.read_text(encoding="utf-8"))
    expect(c.get("format_version") == 2, "circumstance format_version must be 2")
    expect(c.get("id") == "tensura_hearthwright:wandering_trader_supply", "circumstance id mismatch")
    expect(c.get("default_scope") == "settlement", "circumstance default_scope must be settlement")
    expect(isinstance(c.get("default_severity"), (int, float)), "circumstance default_severity must be numeric")
    expect(isinstance(c.get("default_urgency"), (int, float)), "circumstance default_urgency must be numeric")
    expect(isinstance(c.get("default_duration_ticks"), int) and c["default_duration_ticks"] > 0, "circumstance duration must be positive int")
    expect(isinstance(c.get("tags"), list) and len(c["tags"]) > 0, "circumstance tags must be non-empty list")

if quest_path.exists():
    q = json.loads(quest_path.read_text(encoding="utf-8"))
    expect(q.get("format_version") == 1, "quest format_version must be 1")
    expect(q.get("id") == "tensura_hearthwright:wandering_trader_supply", "quest id mismatch")
    expect(isinstance(q.get("giver"), dict) and q["giver"].get("adult_only") is True, "quest giver.adult_only must be true")
    expect(isinstance(q.get("objectives"), list) and len(q["objectives"]) >= 1, "quest objectives must be non-empty array")
    expect(q["objectives"][0].get("type") == "mcaquests:item_delivery", "quest objective type must be registered mcaquests:item_delivery")
    expect(isinstance(q.get("rewards"), list) and len(q["rewards"]) >= 1, "quest rewards must be non-empty array")
    for r in q.get("rewards", []):
        expect(isinstance(r, dict) and str(r.get("type", "")).startswith("mcaquests:"), f"invalid reward entry: {r}")
    expect(isinstance(q.get("narrative"), dict), "quest narrative block missing")
    expect(q["narrative"].get("allow_emergent_opportunity") is True, "quest allow_emergent_opportunity must be true")
    expect(q["narrative"].get("allow_random_direct_offer") is False, "quest allow_random_direct_offer must be false")

if arch_path.exists():
    a = json.loads(arch_path.read_text(encoding="utf-8"))
    expect(a.get("format_version") == 2, "archetype format_version must be 2")
    expect(a.get("id") == "tensura_hearthwright:wandering_trader_supply", "archetype id mismatch")
    expect(a.get("location_mode") == "settlement", "archetype location_mode must be settlement")
    expect(isinstance(a.get("participant_roles"), list) and len(a["participant_roles"]) >= 1, "archetype participant_roles missing")
    expect(a["participant_roles"][0].get("role") == "primary", "archetype primary role missing")
    expect(isinstance(a.get("opportunities"), list) and len(a["opportunities"]) >= 1, "archetype opportunities missing")
    opp = a["opportunities"][0]
    expect(opp.get("quest") == "tensura_hearthwright:wandering_trader_supply", "opportunity quest id mismatch")
    expect(opp.get("giver_role") == "primary", "opportunity giver_role must be primary")
    expect(isinstance(opp.get("duration_ticks"), int) and opp["duration_ticks"] > 0, "opportunity duration must be positive int")

# Check Java sources & safety invariants
java_files = {
    "policy": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/trader/WanderingTraderPolicy.java",
    "data": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/trader/WanderingTraderData.java",
    "compat": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/trader/WanderingTraderCompatProbe.java",
    "bridge": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/trader/WanderingTraderQuestBridge.java",
    "typed_road_evidence": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/road/RoadMerchantEvidence.java",
    "trigger": ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/trader/WanderingTraderTrigger.java",
    "probe": ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/WanderingTraderProbe.java",
    "test": ROOT / "verification/wandering-trader/WanderingTraderPolicyTest.java",
}

for name, p in java_files.items():
    expect(p.exists(), f"Missing Java file: {p}")
    if not p.exists():
        continue
    src = p.read_text(encoding="utf-8")
    expect("net.minecraft.client." not in src, f"Client leak in {name}")
    expect("NarrativeApi" not in src or (name == "probe" and "dev.otectus.mcaquests.api.narrative.NarrativeApi" in src), f"Forbidden guessed NarrativeApi in {name}")
    expect("becomeDefector" not in src, f"Forbidden faction mutation in {name}")
    expect("addFreshEntity" not in src or name == "probe", f"Unexpected spawn in {name}")
    expect("setChunkForced" not in src or name == "probe", f"Forbidden production forced chunk load in {name}")
    expect("RuntimeDistCleaner" not in src, f"RuntimeDistCleaner leak in {name}")

if java_files["bridge"].exists():
    bsrc = java_files["bridge"].read_text(encoding="utf-8")
    expect("QuestsLink.ready()" in bsrc, "Bridge must call QuestsLink.ready()")
    expect("QuestsLink.open(" in bsrc, "Bridge must call QuestsLink.open(...)")
    expect('dev.otectus.mcaquests.quest.situation.QuestDefinitions' in bsrc and 'getMethod("resolve",ResourceLocation.class)' in bsrc, "Bridge must resolve exact native QuestDefinitions")
    expect("modules.roleplay.story.QuestsLink" in bsrc, "Bridge uses existing verified public QuestsLink package")
    expect('ModList.get().isLoaded(MCA_QUESTS_MOD_ID)' in bsrc, "Bridge must guard mcaquests with ModList")

if java_files["data"].exists():
    dsrc = java_files["data"].read_text(encoding="utf-8")
    expect("extends SavedData" in dsrc, "Data must extend SavedData")
    expect("setDirty()" in dsrc, "Data must call setDirty()")
    expect("prune(" in dsrc, "Data must support expiry pruning")
    expect("record Claim(int villageId" in dsrc and "reserve(UUID merchant,int village" in dsrc, "Real MCA village ID and merchant UUID reservation")
    expect("published(UUID merchant" in dsrc and "rejected(UUID merchant" in dsrc, "Fail-closed reserved native publication")

if java_files["trigger"].exists():
    tsrc = java_files["trigger"].read_text(encoding="utf-8")
    expect("ServerTickEvent.Post" in tsrc, "Trigger must subscribe to ServerTickEvent.Post")
    expect("level.isClientSide()" in tsrc, "Trigger must guard server-side only")
    expect("RoadAdventurers.isAdventurer" in tsrc, "Trigger must support native RoadAdventurers")
    expect("instanceof WanderingTrader" in tsrc, "Trigger must support vanilla WanderingTrader")
    expect("RoadMerchantEvidence.confirmedActiveTrip" in tsrc and "getHomeVillage" in tsrc and "safeWitness" in tsrc, "Actual road proof, settlement and witness")
    expect("data.reserve(" in tsrc and "data.published(" in tsrc, "Claim must precede unique native publication")

if java_files["compat"].exists():
    csrc = java_files["compat"].read_text(encoding="utf-8")
    expect("return false;" in csrc, "Compat probe must fail closed")
    expect("Class.forName" not in csrc, "Compat probe must not guess reflection classes")

if ERRORS:
    print(f"FAILED: {len(ERRORS)} error(s) across {CHECKS} checks:")
    for e in ERRORS:
        print("  -", e)
    sys.exit(1)

print(f"OK: {CHECKS}/{CHECKS} checks passed, 3/3 JSON valid, 8/8 Java files checked.")
