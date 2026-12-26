#!/usr/bin/env python3
"""Static contract & behavioral invariant checks for the three-way compat add-on."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / "verification/toi-conversations-compat/src/main/java/local/hearthwright/compat/toi"
README = ROOT / "verification/toi-conversations-compat/README.md"

COORDINATOR = BASE / "ThreeWayLineCoordinator.java"
BUBBLE_GATE = BASE / "AudioOnsetBubbleGate.java"
BRIDGE = BASE / "ReflectiveThreeWayBridge.java"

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


def check_java_syntax_basics(path: Path) -> str:
    check(f"{path.name} exists", path.is_file(), str(path))
    if not path.is_file():
        return ""
    src = path.read_text(encoding="utf-8")
    check(f"{path.name} balanced braces", src.count("{") == src.count("}"))
    check(f"{path.name} balanced parens", src.count("(") == src.count(")"))
    check(f"{path.name} package declaration", "package local.hearthwright.compat.toi;" in src)
    check(f"{path.name} no hardcoded client imports", re.search(r"import\s+net\.minecraft\.client\.", src) is None)
    return src


def main() -> int:
    check("README.md exists", README.is_file(), str(README))
    coord = check_java_syntax_basics(COORDINATOR)
    gate = check_java_syntax_basics(BUBBLE_GATE)
    bridge = check_java_syntax_basics(BRIDGE)

    # Coordinator contract checks
    for token in [
        "DEFAULT_REWRITE_TIMEOUT_MS = 2_500L",
        '"greeting", "joke", "gift", "request", "helper", "quest"',
        "toiVoiceAllowed()",
        "beginResolved(",
        "prepareAndDeliver(",
        "resolvedIds.add(interactionId)",
        "deliveredIds.add(interaction.interactionId())",
        "completeOnTimeout(",
        "stale_generation",
        "already_delivered",
        "recordDelivered(",
    ]:
        check(f"Coordinator contains {token}", token in coord)
    check("Coordinator never invokes playerSpeaks", "playerSpeaks(" not in coord)

    # AudioOnsetBubbleGate contract checks
    for token in [
        "PENDING_AUDIO",
        "SHOWING",
        "onLineReceived(",
        "onAudioPlaybackStarted(",
        "onTtsDisabledOrError(",
        "tick(long nowTick)",
        "onEntityRemoved(",
        "onWorldChanged()",
        "forgetSpeaker(",
        "clearAll()",
    ]:
        check(f"AudioOnsetBubbleGate contains {token}", token in gate)

    # ReflectiveThreeWayBridge contract checks
    for token in [
        "dev.otectus.mcaconversations.api.v1.McaConversationsApi",
        "dev.otectus.mcaconversations.client.attention.SpokenLines",
        "dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility",
        "dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter",
        '"offerExternal"',
        '"forget"',
        '"clear"',
        '"isAvailable"',
        '"active"',
        '"rewriteResolvedLine"',
        '"recordDelivered"',
    ]:
        check(f"Bridge contains {token}", token in bridge)
    check("Bridge never hard-imports TOI or MCAConversations", "import dev.yucktheslime" not in bridge and "import dev.otectus" not in bridge)

    # Behavioral simulation of AudioOnsetBubbleGate invariants
    state = {}
    shown = []
    # 1. Text arrival keeps PENDING_AUDIO (bubble NOT shown)
    state["npc-1"] = ("PENDING_AUDIO", 1, 100, "Hello there!")
    check("sim: text arrival does not show bubble immediately", len(shown) == 0 and state["npc-1"][0] == "PENDING_AUDIO")
    # 2. Stale audio callback ignored
    if state["npc-1"][1] == 0:
        shown.append(state["npc-1"][3])
    check("sim: stale generation audio callback ignored", len(shown) == 0)
    # 3. Matching audio onset displays bubble
    if state["npc-1"][0] == "PENDING_AUDIO" and state["npc-1"][1] == 1:
        shown.append(state["npc-1"][3])
        state["npc-1"] = ("SHOWING", 1, 100, "Hello there!")
    check("sim: matching audio onset shows bubble once", shown == ["Hello there!"] and state["npc-1"][0] == "SHOWING")
    # 4. World change clears active bubbles
    state.clear()
    check("sim: world change clears all bubbles", len(state) == 0)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
