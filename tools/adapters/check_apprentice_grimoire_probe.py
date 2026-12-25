#!/usr/bin/env python3
"""Static contract checks for ApprenticeGrimoireNightProbe."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
PROBE = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/ApprenticeGrimoireNightProbe.java"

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
        "local.hearthwright.probe.AuthoredStoryConsequencesProbe",
        "dev.otectus.mcaquests.quest.reputation.ReputationService",
        "enterMidnightCamp",
        "apprentice_forbidden_grimoire",
        "NIGHT_TICK = 15000L",
        "CAMP_DELAY_TICKS = 220",
        "BASE_XP = 15",
        "OUTCOME_XP = 55",
        "EXPECTED_STANDING_DELTA = -7",
        '"parley", "copy_pages", "notes_copied"',
        '"notes_copied", xpBefore, TOTAL_EXPECTED_XP',
        "villageReputation",
        "villageId",
        "cleanup",
    ]:
        check(f"contains {token}", token in src)

    check("exact held accessor", 'getDeclaredMethod("held")' in src)
    check("held after camp before choice", src.index("enterMidnightCampMethod.invoke") < src.index("heldMethod.invoke") < src.index("requireVillageId(activeQuest)") < src.index("answerMethod.invoke"))
    check("unwrap actual native ActiveQuest", 'getDeclaredMethod("quest")' in src and "nativeQuestMethod.invoke(held)" in src)
    check("standing baseline required", "standingBefore.isPresent()" in src)
    check("standing after required", "standingAfter.isPresent()" in src)
    check("no silent skip", "standing assertion skipped" not in src and "resolveHeldQuestVillageId" not in src)
    check("exact delta assertion", "actualStandingDelta == EXPECTED_STANDING_DELTA" in src)

    # Safety: never calls Run.enterCamp(), never uses wrong api.reputation package, no forced spells/chunks
    check("does not call Run.enterCamp()", 'getDeclaredMethod("enterCamp")' not in src)
    check("does not use wrong api.reputation package", "mcaquests.api.reputation" not in src)
    check("no setChunkForced", "setChunkForced" not in src)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
