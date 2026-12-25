#!/usr/bin/env python3
"""Static contract checks for TensuraBossRoutingProbe (families 30 and 32)."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
PROBE = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/TensuraBossRoutingProbe.java"
DOC = ROOT / "docs/roleplay/TENSURA_CHARYBDIS_ORC_ROUTING_TESTS.md"

passed = 0
failed = 0


def check(name: str, condition: bool, detail: str = "") -> None:
    global passed, failed
    if condition:
        passed += 1
        print(f"PASS: {name}")
    else:
        failed += 1
        msg = f"FAIL: {name}"
        if detail:
            msg += f" ({detail})"
        print(msg)


def main() -> int:
    check("probe file exists", PROBE.is_file(), str(PROBE))
    check("doc file exists", DOC.is_file(), str(DOC))
    if not PROBE.is_file() or not DOC.is_file():
        print(f"\nSummary: {passed} passed, {failed} failed")
        return 1

    src = PROBE.read_text(encoding="utf-8")
    doc = DOC.read_text(encoding="utf-8")

    # Brace balance
    check("balanced braces", src.count("{") == src.count("}"))
    check("balanced parens", src.count("(") == src.count(")"))

    # Package & GameTestHolder
    check("package declaration", "package local.hearthwright.probe;" in src)
    check("GameTestHolder annotation", '@GameTestHolder("hearthwright_runtime_probe")' in src)
    check("PrefixGameTestTemplate false", "@PrefixGameTestTemplate(false)" in src)
    check("distinct class name", "public final class TensuraBossRoutingProbe" in src)

    # Zero client imports (server-safe)
    client_leak = re.search(r"import\s+net\.minecraft\.client\.|import\s+net\.neoforged\.neoforge\.client\.", src)
    check("no client imports", client_leak is None)

    # Exact Tensura 2.0.1.5 entity IDs and authored story/quest IDs
    for token in [
        "tensura:charybdis",
        "tensura:orc_lord",
        "tensura:orc_disaster",
        "megalodon_charybdis",
        "orc_lord_famine_march",
        "tensura_hearthwright:megalodon_charybdis",
        "tensura_hearthwright:orc_lord_famine_march",
    ]:
        check(f"probe contains {token}", token in src)

    # GameTest methods present
    for method in [
        "tensuraRouteContractAndFailClosed",
        "charybdisDeathOffersAuthoredStory",
        "orcLordDeathOffersAuthoredStory",
        "orcDisasterDeathOffersAuthoredStory",
    ]:
        check(f"GameTest method {method}", f"public static void {method}(GameTestHelper h)" in src)

    # Timing & site radius match authored JSON
    check("daytime tick gate 6000L", "DAYTIME_TICK = 6000L" in src)
    check("delay after MIN_AGE 220", "DELAY_AFTER_MIN_AGE = 220" in src)
    check("charybdis site ring 72 (inside 48..96)", "runBossDeathOfferTest(h, CHARYBDIS_ID, QUEST_CHARYBDIS, 30, 2048, 2048, 72)" in src)
    check("orc_lord site ring 86 (inside 64..108)", "runBossDeathOfferTest(h, ORC_LORD_ID, QUEST_ORC_MARCH, 32, 3072, 2048, 86)" in src)
    check("orc_disaster site ring 86 (inside 64..108)", "runBossDeathOfferTest(h, ORC_DISASTER_ID, QUEST_ORC_MARCH, 32, 4096, 2048, 86)" in src)

    # Fail-closed & lifecycle safety checks
    check("entity registry containsKey guard", "BuiltInRegistries.ENTITY_TYPE.containsKey(bossKey)" in src)
    check("self-removal lifecycle guard", "!boss.isRemoved() && boss.isAlive()" in src)
    check("real playerAttack damage source", "level.damageSources().playerAttack(witness)" in src)
    check("MIN_AGE immediate NOT_ROUTED check", "StoryDirector.NativeOffer.NOT_ROUTED" in src)
    check("ready=false WAIT check", "StoryDirector.NativeOffer.WAIT" in src)
    check("generic duplicate refused", "!ledger.reserve(death, 99, now, 2)" in src)
    check("NarrativeApi.availableOpportunities check", "dev.otectus.mcaquests.api.narrative.NarrativeApi" in src)
    check("gives exact giverNpcUuid check", "giverNpcUuid" in src)
    check("cross-family negative check present", "wrongly routed to family 32" in src and "wrongly routed to family 30" in src)
    check("cleanup restores day time and releases chunks", "level.setDayTime(priorDay)" in src and "release.run()" in src)

    # Doc completeness
    for token in ["megalodon_charybdis", "orc_lord_famine_march", "tensura:charybdis", "tensura:orc_lord", "tensura:orc_disaster", "OpenJDK 17"]:
        check(f"doc mentions {token}", token in doc)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
