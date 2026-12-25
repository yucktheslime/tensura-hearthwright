#!/usr/bin/env python3
"""Static contract checks for GoblinEscapePreservationProbe."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
PROBE = ROOT / "verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/GoblinEscapePreservationProbe.java"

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
        "usableEscapeSnapshot",
        "preserveOrReleaseInvalidEscape",
        "hasCaptive",
        "snapshotVillager",
        "restrainCaptive",
        "isRestrainedCaptive",
        "StoryDirector.ABDUCTION",
        "StorySavedData",
        "GoblinSocietySavedData",
        "getMissingPerson",
        "mca:male_villager",
        "captive.isAlive() && !captive.isRemoved()",
        "captiveUuid.equals(captive.getUUID())",
        "leader.isAlive() && !leader.isRemoved()",
        "captive.discard()",
        "otherResident.discard()",
        "leader.discard()",
    ]:
        check(f"contains {token}", token in src)

    check("no setChunkForced", "setChunkForced" not in src)
    check("no Redemption.redeem", "Redemption.redeem" not in src)
    check("no becomeDefector", "becomeDefector" not in src)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
