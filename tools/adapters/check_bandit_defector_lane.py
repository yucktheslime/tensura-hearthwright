#!/usr/bin/env python3
"""Static contract & JSON schema checker for the isolated Bandits: Notoriety defector quest lane."""

from __future__ import annotations

import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
BANDITS_DIR = ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/bandits"
MCAQUESTS_DIR = ROOT / "src/main/resources/data/tensura_hearthwright/mcaquests"
DOC = ROOT / "docs/roleplay/BANDITS_DEFECTOR_QUEST_LANE.md"
POLICY_TEST = ROOT / "verification/bandits-defector/BanditDefectorPolicyTest.java"
GAME_TEST = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/BanditNativeProbe.java"
NATIVE_BRIDGE = BANDITS_DIR.parent / "outlaws/BanditsNotorietyNativeBridge.java"

JAVA_FILES = [
    "BanditDefectorPolicy.java",
    "BanditDefectorData.java",
    "BanditDefectorQuestBridge.java",
    "BanditDefectorTrigger.java",
]

MCAQUEST_JSONS = [
    MCAQUESTS_DIR / "circumstances/bandit_defector_report.json",
    MCAQUESTS_DIR / "quests/bandit_defector_report.json",
    MCAQUESTS_DIR / "story_archetypes/bandit_defector_report.json",
]

FORBIDDEN_CODE_PATTERNS = [
    (re.compile(r"\bbecomeDefector\s*\("), "becomeDefector() invocation"),
    (re.compile(r"\bRedemption\s*\.\s*redeem\s*\("), "Redemption.redeem invocation"),
    (re.compile(r"com\.mcaquests\.api\.NarrativeApi"), "guessed com.mcaquests.api.NarrativeApi package"),
    (re.compile(r"\"mcaquests\.api\.NarrativeApi\""), "guessed mcaquests.api.NarrativeApi string"),
    (re.compile(r"\bRuntimeDistCleaner\b"), "RuntimeDistCleaner reference"),
    (re.compile(r"\bnet\.minecraft\.client\b"), "client-only import"),
]

checks_passed = 0
failures: list[str] = []


def check(cond: bool, msg: str) -> None:
    global checks_passed
    if cond:
        checks_passed += 1
    else:
        failures.append(msg)


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//.*?$", "", text, flags=re.M)
    return text


def main() -> int:
    # 1. Verify required Java files and forbidden patterns
    for name in JAVA_FILES:
        path = BANDITS_DIR / name
        check(path.is_file(), f"Missing Java file: {name}")
        if not path.is_file():
            continue
        code = strip_comments(path.read_text(encoding="utf-8"))
        for pat, label in FORBIDDEN_CODE_PATTERNS:
            check(pat.search(code) is None, f"Forbidden {label} in {name}")

    native_code = strip_comments(NATIVE_BRIDGE.read_text(encoding="utf-8"))
    check('"isDefector"' in native_code and '"isLeader"' in native_code, "Both native flag handles")
    for source in [native_code] + [strip_comments((BANDITS_DIR / name).read_text(encoding="utf-8")) for name in JAVA_FILES]:
        check('"becomeDefector"' not in source, "Native mutation method not resolved in production")
    for pat, label in FORBIDDEN_CODE_PATTERNS:
        check(pat.search(native_code) is None, f"Forbidden {label} in native bridge")

    # 2. Verify BanditDefectorPolicy verified metadata & IDs
    policy = (BANDITS_DIR / "BanditDefectorPolicy.java").read_text(encoding="utf-8")
    for eid in [
        "banditsnotoriety:bandit",
        "banditsnotoriety:bandit_leader",
        "banditsnotoriety:bandit_destroyer",
        "banditsnotoriety:bandit_elite",
    ]:
        check(f'"{eid}"' in policy, f"Policy includes {eid}")
    check("9219835L" in policy, "Policy includes CF file ID 9219835L")
    check("c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810" in policy, "Policy includes SHA-256")
    check("tensura_hearthwright:bandit_defector_report" in policy, "Policy circumstance ID")

    # 3. Verify BanditDefectorData SavedData invariants
    data_src = (BANDITS_DIR / "BanditDefectorData.java").read_text(encoding="utf-8")
    check("extends SavedData" in data_src, "Data extends SavedData")
    check("tensura_hearthwright_bandit_defector" in data_src, "Data name distinct from outlaw ledger")
    check("public boolean reserve(" in data_src, "Data has reserve")
    check("public void rejected(" in data_src, "Data has rejected")
    check("public void published(" in data_src, "Data has published")
    check("setDirty();" in data_src, "Data calls setDirty()")

    # 4. Verify BanditDefectorQuestBridge reuses QuestsLink
    bridge = (BANDITS_DIR / "BanditDefectorQuestBridge.java").read_text(encoding="utf-8")
    check("import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;" in bridge, "Bridge imports QuestsLink")
    check("QuestsLink.ready()" in bridge, "Bridge calls QuestsLink.ready()")
    check("QuestsLink.open(" in bridge, "Bridge calls QuestsLink.open(")
    check("dev.otectus.mcaquests.quest.situation.QuestDefinitions" in bridge, "Bridge checks QuestDefinitions")

    # 5. Verify BanditDefectorTrigger reuses BanditsNotorietyNativeBridge
    trig = (BANDITS_DIR / "BanditDefectorTrigger.java").read_text(encoding="utf-8")
    check("@EventBusSubscriber" in trig, "Trigger subscribes to event bus")
    check("ServerTickEvent.Post" in trig, "Trigger listens to ServerTickEvent.Post")
    check("BanditsNotorietyNativeBridge.isModLoaded()" in trig, "Trigger guards on BanditsNotorietyNativeBridge.isModLoaded()")
    check("BanditsNotorietyNativeBridge.read(" in trig, "Trigger reads BanditsNotorietyNativeBridge.read(")
    check("public static UUID offerFor(" in trig, "Trigger exposes offerFor")
    check("ledger.rejected(" in trig, "Trigger releases on explicit null")
    check("ledger.published(" in trig, "Trigger records published circumstance")

    # 6. Verify 3 native MCA: Quests 2.0.6 JSON definitions
    for jpath in MCAQUEST_JSONS:
        check(jpath.is_file(), f"Native JSON exists: {jpath.name}")
        if not jpath.is_file():
            continue
        data = json.loads(jpath.read_text(encoding="utf-8"))
        check(data.get("id") == "tensura_hearthwright:bandit_defector_report", f"{jpath.parent.name}/{jpath.name} id")
        check(data.get("enabled") is True, f"{jpath.parent.name}/{jpath.name} enabled")
        check(data.get("category") == ("delivery" if jpath.parent.name == "quests" else "safety"), f"{jpath.parent.name}/{jpath.name} native category")

    circ = json.loads(MCAQUEST_JSONS[0].read_text(encoding="utf-8"))
    check(circ.get("format_version") == 2, "circumstance format_version == 2")
    check(circ.get("default_scope") == "settlement", "native circumstance settlement scope")
    check(isinstance(circ.get("default_severity"), int) and isinstance(circ.get("default_urgency"), int), "native numeric severity and urgency")
    check(circ.get("title_key") == "hearthwright.roleplay.bandit_defector_report.title", "circumstance title_key")

    quest = json.loads(MCAQUEST_JSONS[1].read_text(encoding="utf-8"))
    check(quest.get("format_version") == 1, "quest format_version == 1")
    check(quest.get("objectives") == [{"type": "mcaquests:item_delivery", "item": "minecraft:book", "count": 1, "consume": True}], "native book delivery objective")
    check(isinstance(quest.get("rewards"), list) and all(reward.get("type", "").startswith("mcaquests:") for reward in quest["rewards"]), "native typed reward list")
    check(quest.get("narrative", {}).get("allow_random_direct_offer") is False, "quest disallows random direct offer")
    check(quest.get("narrative", {}).get("allow_emergent_opportunity") is True, "quest allows emergent opportunity")

    arch = json.loads(MCAQUEST_JSONS[2].read_text(encoding="utf-8"))
    check(arch.get("format_version") == 2, "archetype format_version == 2")
    check(arch.get("location_mode") == "settlement", "native archetype settlement location")
    check(arch.get("participant_roles") == [{"role": "primary", "require_adult": True, "allow_any_resident": True}], "native structured primary role")
    check(all(isinstance(o, dict) and o.get("quest")==quest["id"] and o.get("giver_role")=="primary" for o in arch["opportunities"]), "native structured quest opportunity")
    check("tensura_hearthwright:bandit_defector_report" in arch.get("trigger_circumstances", []), "archetype trigger_circumstances")

    # 7. Verify docs & tests exist and obey forbidden patterns
    for extra in [DOC, POLICY_TEST, GAME_TEST]:
        check(extra.is_file(), f"Required file exists: {extra.name}")
    gt_code = strip_comments(GAME_TEST.read_text(encoding="utf-8"))
    check("@GameTestHolder" in gt_code, "GameTest has @GameTestHolder")
    check("@GameTest" in gt_code, "GameTest has @GameTest")
    check(gt_code.count('getMethod("becomeDefector")') == 1, "test-only fixture transition uses verified public native API exactly once")
    for pat, label in FORBIDDEN_CODE_PATTERNS:
        check(pat.search(gt_code) is None, f"Forbidden {label} in BanditNativeProbe.java")

    if failures:
        print(f"FAIL ({len(failures)} failures, {checks_passed} passed):")
        for f in failures:
            print("  -", f)
        return 1
    print(f"PASS: {checks_passed}/{checks_passed} static checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
