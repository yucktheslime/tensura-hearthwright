#!/usr/bin/env python3
"""Static contract checks for TwoHousesConsentStoryProbe."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
PROBE = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/TwoHousesConsentStoryProbe.java"

passed = 0
failed = 0


def check(name: str, condition: bool, detail: str = "") -> None:
    global passed, failed
    if condition:
        passed += 1
        print(f"PASS: {name}")
    else:
        failed += 1
        print(f"FAIL: {name}" + (f" ({detail})" if detail else ""))


def main() -> int:
    check("probe file exists", PROBE.is_file(), str(PROBE))
    if not PROBE.is_file():
        print(f"\nSummary: {passed} passed, {failed} failed")
        return 1

    src = PROBE.read_text(encoding="utf-8")
    check("balanced braces", src.count("{") == src.count("}"))
    check("balanced parens", src.count("(") == src.count(")"))
    check("package declaration", "package local.hearthwright.probe;" in src)
    check("GameTestHolder annotation", '@GameTestHolder("hearthwright_runtime_probe")' in src)
    check("PrefixGameTestTemplate false", "@PrefixGameTestTemplate(false)" in src)
    check("no client imports", re.search(r"import\s+net\.minecraft\.client\.|import\s+net\.neoforged\.neoforge\.client\.", src) is None)

    for token in [
        "local.hearthwright.probe.AuthoredStoryE2EProbe$Run",
        "two_houses_one_letter",
        "DAYTIME_TICK = 6000L",
        "CAMP_DELAY_TICKS = 220",
        "BASE_XP = 15",
        "OUTCOME_XP = 85",
        'getDeclaredField("player")',
        'getDeclaredField("npc")',
        'getDeclaredField("level")',
        'getDeclaredField("record")',
        'getDeclaredMethod("enterCamp")',
        'getDeclaredMethod("answer", String.class, String.class, String.class)',
        'getDeclaredMethod("turnIn", String.class, int.class, int.class)',
        'getDeclaredMethod("cleanup")',
        '"parley", "witness", "witness_terms"',
        '"witness_terms", "promise", "consent"',
        '"consent", xpBefore, TOTAL_EXPECTED_XP',
    ]:
        check(f"contains {token}", token in src)

    # Safety: no forced relationship changes, no unverified ReputationService invocation, no chunk forcing
    check("no setChunkForced", "setChunkForced" not in src)
    check("no unverified ReputationService call", "Class.forName(\"dev.otectus.mcaquests.api.reputation.ReputationService\")" not in src)
    check("no forced hearts mutation", "setHearts" not in src and "addHearts" not in src)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
