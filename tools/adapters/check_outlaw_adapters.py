#!/usr/bin/env python3
"""Static contract checker for Outlaws, Bandits & Grim Kingdoms adapters (schema v3)."""

from __future__ import annotations

import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUTLAWS_DIR = ROOT / "src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws"
MCAQUESTS_DIR = ROOT / "src/main/resources/data/tensura_hearthwright/mcaquests"
MANIFEST = ROOT / "tools/stories/adapters/outlaws_bandits_grim.json"
DOC = ROOT / "docs/roleplay/OUTLAWS_BANDITS_GRIM_ADAPTERS.md"
POLICY_TEST = ROOT / "verification/outlaw-adapters/OutlawBanditGrimPolicyTest.java"
GAME_TEST = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/OutlawNativeProbe.java"

JAVA_FILES = [
    "BanditsNotorietyNativeBridge.java",
    "McaOutlawsNativeBridge.java",
    "OutlawBanditGrimCatalog.java",
    "OutlawBanditGrimEncounterAdapter.java",
    "OutlawBanditGrimPolicy.java",
    "OutlawMcaQuestBridge.java",
    "OutlawParleyData.java",
    "OutlawParleyTrigger.java",
]

MCAQUEST_JSONS = [
    MCAQUESTS_DIR / "circumstances/outlaw_parley_report.json",
    MCAQUESTS_DIR / "quests/outlaw_parley_report.json",
    MCAQUESTS_DIR / "story_archetypes/outlaw_parley_report.json",
]

FORBIDDEN_CODE_PATTERNS = [
    (re.compile(r"\bRedemption\s*\.\s*redeem\s*\("), "Redemption.redeem invocation"),
    (re.compile(r"\bbecomeDefector\s*\("), "becomeDefector() invocation"),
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
    # 1. Verify required Java files exist and obey forbidden-pattern invariants
    for name in JAVA_FILES:
        path = OUTLAWS_DIR / name
        check(path.is_file(), f"Missing Java file: {name}")
        if not path.is_file():
            continue
        raw = path.read_text(encoding="utf-8")
        code = strip_comments(raw)
        for pat, label in FORBIDDEN_CODE_PATTERNS:
            check(pat.search(code) is None, f"Forbidden {label} in {name}")

    # 2. Verify OutlawMcaQuestBridge reuses QuestsLink.ready() and QuestsLink.open(...)
    bridge = (OUTLAWS_DIR / "OutlawMcaQuestBridge.java").read_text(encoding="utf-8")
    check("import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;" in bridge, "OutlawMcaQuestBridge imports QuestsLink")
    check("QuestsLink.ready()" in bridge, "OutlawMcaQuestBridge calls QuestsLink.ready()")
    check("QuestsLink.open(" in bridge, "OutlawMcaQuestBridge calls QuestsLink.open(")
    check("dev.otectus.mcaquests.quest.situation.QuestDefinitions" in bridge, "OutlawMcaQuestBridge verifies QuestDefinitions")

    # 3. Verify OutlawParleyData persistence & invariants
    data_src = (OUTLAWS_DIR / "OutlawParleyData.java").read_text(encoding="utf-8")
    check("extends SavedData" in data_src, "OutlawParleyData extends SavedData")
    check("tensura_hearthwright_outlaw_parley" in data_src, "OutlawParleyData name")
    check("public boolean reserve(" in data_src, "OutlawParleyData has reserve")
    check("public void rejected(" in data_src, "OutlawParleyData has rejected")
    check("public void published(" in data_src, "OutlawParleyData has published")

    # 4. Verify OutlawParleyTrigger server trigger invariants
    trig_src = (OUTLAWS_DIR / "OutlawParleyTrigger.java").read_text(encoding="utf-8")
    check("@EventBusSubscriber" in trig_src, "OutlawParleyTrigger subscribes to event bus")
    check("ServerTickEvent.Post" in trig_src, "OutlawParleyTrigger listens to ServerTickEvent.Post")
    check("public static UUID offerFor(" in trig_src, "OutlawParleyTrigger exposes offerFor")
    check("McaOutlawsNativeBridge.read(" in trig_src, "OutlawParleyTrigger reads native outlaw state")
    check("ledger.rejected(" in trig_src, "OutlawParleyTrigger releases reservation on explicit null")
    check("ledger.published(" in trig_src, "OutlawParleyTrigger records published circumstance")

    # 5. Verify BanditsNotorietyNativeBridge read-only methods
    bandits_src = (OUTLAWS_DIR / "BanditsNotorietyNativeBridge.java").read_text(encoding="utf-8")
    check('"com.bandit.BanditEntity"' in bandits_src, "Bandits bridge targets com.bandit.BanditEntity")
    check('"isDefector"' in bandits_src, "Bandits bridge reads isDefector")
    check('"isLeader"' in bandits_src, "Bandits bridge reads isLeader")

    # 6. Verify OutlawBanditGrimPolicy verified Bandits constants
    policy_src = (OUTLAWS_DIR / "OutlawBanditGrimPolicy.java").read_text(encoding="utf-8")
    for entity_id in [
        "banditsnotoriety:bandit",
        "banditsnotoriety:bandit_leader",
        "banditsnotoriety:bandit_destroyer",
        "banditsnotoriety:bandit_elite",
    ]:
        check(f'"{entity_id}"' in policy_src, f"Policy includes {entity_id}")
    check("9219835L" in policy_src, "Policy includes Bandits CF file ID 9219835L")
    check("c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810" in policy_src, "Policy includes Bandits SHA-256")
    check("classifyNativeBanditDefector(" in policy_src, "Policy has classifyNativeBanditDefector")

    # 7. Verify manifest JSON & native MCA: Quests 2.0.6 JSON definitions
    check(MANIFEST.is_file(), "Manifest exists")
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    check(manifest.get("schema_version") == 3, "Manifest schema_version == 3")
    check(manifest.get("invariants", {}).get("reuses_public_quests_link") is True, "Manifest reuses_public_quests_link")
    check(manifest.get("invariants", {}).get("no_become_defector") is True, "Manifest no_become_defector")
    bandits_entry = next((m for m in manifest.get("mods", []) if m.get("id") == "banditsnotoriety"), None)
    check(bandits_entry is not None and bandits_entry.get("curseforge_file_id") == 9219835, "Manifest Bandits CF ID 9219835")
    check(bandits_entry is not None and len(bandits_entry.get("entity_ids", [])) == 4, "Manifest has 4 Bandits entity IDs")

    for jpath in MCAQUEST_JSONS:
        check(jpath.is_file(), f"Native JSON exists: {jpath.name}")
        if not jpath.is_file():
            continue
        data = json.loads(jpath.read_text(encoding="utf-8"))
        check(data.get("id") == "tensura_hearthwright:outlaw_parley_report", f"{jpath.parent.name}/{jpath.name} id matches")
        check(data.get("enabled") is True, f"{jpath.parent.name}/{jpath.name} enabled")
        check(data.get("category") == ("delivery" if jpath.parent.name == "quests" else "safety"), f"{jpath.parent.name}/{jpath.name} native category")

    circ = json.loads(MCAQUEST_JSONS[0].read_text(encoding="utf-8"))
    check(circ.get("format_version") == 2, "circumstance format_version == 2")
    check(circ.get("default_scope") == "settlement", "native circumstance settlement scope")
    check(isinstance(circ.get("default_severity"), int) and isinstance(circ.get("default_urgency"), int), "native numeric severity and urgency")
    check(circ.get("title_key") == "hearthwright.roleplay.outlaw_parley_report.title", "circumstance title_key")

    quest = json.loads(MCAQUEST_JSONS[1].read_text(encoding="utf-8"))
    check(quest.get("format_version") == 1, "quest format_version == 1")
    check(quest.get("objectives") == [{"type": "mcaquests:item_delivery", "item": "minecraft:paper", "count": 1, "consume": True}], "real paper delivery objective")
    check(isinstance(quest.get("rewards"), list) and all(reward.get("type", "").startswith("mcaquests:") for reward in quest["rewards"]), "native typed reward list")
    check(quest.get("narrative", {}).get("allow_random_direct_offer") is False, "quest disallows random direct offer")
    check(quest.get("narrative", {}).get("allow_emergent_opportunity") is True, "quest allows emergent opportunity")

    arch = json.loads(MCAQUEST_JSONS[2].read_text(encoding="utf-8"))
    check(arch.get("format_version") == 2, "archetype format_version == 2")
    check(arch.get("location_mode") == "settlement", "native archetype settlement location")
    check(arch.get("participant_roles") == [{"role": "primary", "require_adult": True, "allow_any_resident": True}], "native structured primary role")
    check(all(isinstance(o, dict) and o.get("quest")==quest["id"] and o.get("giver_role")=="primary" for o in arch["opportunities"]), "native structured quest opportunity")
    check("tensura_hearthwright:outlaw_parley_report" in arch.get("trigger_circumstances", []), "archetype trigger_circumstances")

    # 8. Verify docs & tests exist and contain no forbidden patterns
    for extra in [DOC, POLICY_TEST, GAME_TEST]:
        check(extra.is_file(), f"Required file exists: {extra.name}")
    gt_code = strip_comments(GAME_TEST.read_text(encoding="utf-8"))
    check("@GameTestHolder" in gt_code, "OutlawNativeProbe has @GameTestHolder")
    check("@GameTest" in gt_code, "OutlawNativeProbe has @GameTest")
    for pat, label in FORBIDDEN_CODE_PATTERNS:
        check(pat.search(gt_code) is None, f"Forbidden {label} in OutlawNativeProbe.java")

    if failures:
        print(f"FAIL ({len(failures)} failures, {checks_passed} passed):")
        for f in failures:
            print("  -", f)
        return 1
    print(f"PASS: {checks_passed}/{checks_passed} static checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
