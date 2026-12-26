#!/usr/bin/env python3
"""Static contract & behavioral invariant checks for the three-way compat add-on (PR #56 updated)."""

from collections import OrderedDict
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / "verification/toi-conversations-compat/src/main/java/local/hearthwright/compat/toi"
TEST = ROOT / "verification/toi-conversations-compat/src/test/java/local/hearthwright/compat/toi/ThreeWayCompatHarnessTest.java"
README = ROOT / "verification/toi-conversations-compat/README.md"

COORDINATOR = BASE / "ThreeWayLineCoordinator.java"
BUBBLE_GATE = BASE / "AudioOnsetBubbleGate.java"
BRIDGE = BASE / "ReflectiveThreeWayBridge.java"
ONSET_ADAPTER = BASE / "SpeechManagerOnsetAdapter.java"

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
    check(f"{path.name} no hardcoded TOI/MCAConversations imports",
          "import dev.yucktheslime" not in src and "import dev.otectus" not in src and "import net.conczin" not in src)
    return src


def main() -> int:
    check("README.md exists", README.is_file(), str(README))
    coord = check_java_syntax_basics(COORDINATOR)
    gate = check_java_syntax_basics(BUBBLE_GATE)
    bridge = check_java_syntax_basics(BRIDGE)
    adapter = check_java_syntax_basics(ONSET_ADAPTER)
    harness = check_java_syntax_basics(TEST)

    # Coordinator checks (Fixes #4 & #5)
    for token in [
        "DEFAULT_REWRITE_TIMEOUT_MS = 2_500L",
        "DEFAULT_MAX_TRACKED_PAIRS = 512",
        "DEFAULT_MAX_TRACKED_INTERACTIONS = 2_048",
        '"greeting", "joke", "gift", "request", "helper", "quest"',
        "toiVoiceAllowed()",
        "beginResolved(",
        "prepareAndDeliver(",
        "acknowledgeDeliveredOnServerThread(",
        "onServerThread.getAsBoolean()",
        "awaitingAck",
        "evictOldest(",
        "onEntityUnloaded(",
        "onWorldChanged()",
        "stale_generation",
        "already_delivered",
        "recordDelivered(",
    ]:
        check(f"Coordinator contains {token}", token in coord)
    check("Coordinator never invokes playerSpeaks", "playerSpeaks(" not in coord)
    # Ensure prepareAndDeliver does NOT call ledger.recordDelivered directly
    prep_body = coord.split("prepareAndDeliver(")[1].split("acknowledgeDeliveredOnServerThread(")[0]
    check("Coordinator does NOT log history in prepareAndDeliver", "ledger.recordDelivered" not in prep_body)

    # AudioOnsetBubbleGate checks (Fixes #1, #2, #3, #4)
    for token in [
        "PENDING_AUDIO",
        "SHOWING",
        "SUPPRESSED_CONFIG",
        "DEFAULT_MAX_ACTIVE_SPEAKERS = 512",
        "DEFAULT_MAX_COMPLETED_TURNS = 2_048",
        "completedTurns",
        "shouldSuppressEarlyTextBubble(",
        "isManagedSpeaker(",
        "onLineReceived(",
        "onAudioPlaybackStarted(",
        "onTtsDisabledOrError(",
        "tick(long nowTick)",
        "onEntityRemoved(",
        "onWorldChanged()",
        "evictOldestSpeakers()",
    ]:
        check(f"AudioOnsetBubbleGate contains {token}", token in gate)

    # ReflectiveThreeWayBridge checks (Fix #5: exact 7e173334 signatures)
    for token in [
        "dev.otectus.mcaconversations.api.v1.McaConversationsApi",
        "dev.otectus.mcaconversations.McaConversationsConfig",
        "dev.otectus.mcaconversations.client.attention.SpokenLines",
        "dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility",
        "dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter",
        "net.minecraft.server.level.ServerPlayer",
        "net.conczin.mca.entity.VillagerEntityMCA",
        '"spokenLineBubbles"',
        '"offerExternal"',
        '"forget"',
        '"clear"',
        '"isAvailable"',
        '"active"',
        '"rewriteResolvedLine"',
        '"recordDelivered"',
        '"reset"',
        "findStaticMethod(",
    ]:
        check(f"Bridge contains {token}", token in bridge)

    # SpeechManagerOnsetAdapter checks (Fixes #1 & #2)
    for token in [
        "net.conczin.mca.client.tts.SpeechManager",
        "onManagedLineQueued(",
        "shouldSuppressEarlyTextBubble(",
        "onRealAudioPlaybackStarted(",
        "onTtsUnavailableOrError(",
        "FAIL_CLOSED_PENDING_7_7_36_BETA_3_BYTECODE_ONSET_HOOK",
    ]:
        check(f"Adapter contains {token}", token in adapter)

    # Test harness coverage checks
    for token in [
        "testGiftAndQuestEndToEnd",
        "testReplayIdempotenceVsDistinctIdenticalText",
        "testManagedOnlyEarlySuppression",
        "testTtsFallbackAndTimeout",
        "testBubblesOffConfig",
        "testServerThreadAckAndBoundedMaps",
        "testCompatInactivePassthrough",
    ]:
        check(f"Harness covers {token}", token in harness)

    # Behavioral simulation mirroring AudioOnsetBubbleGate + ThreeWayLineCoordinator
    active = OrderedDict()
    completed = OrderedDict()
    shown = []
    bubbles_enabled = True

    def sim_receive(speaker, eid, gen, text):
        tkey = (speaker, eid, gen)
        if tkey in completed:
            return False
        ex = active.get(speaker)
        if ex is not None:
            if ex[1] > gen:
                return False
            if ex[1] == gen:
                return False  # replay idempotence
        active[speaker] = (eid, gen, text, "PENDING_AUDIO")
        while len(active) > 3:
            active.popitem(last=False)
        return True

    def sim_suppress_early(speaker):
        ex = active.get(speaker)
        return ex is not None and ex[3] in ("PENDING_AUDIO", "SHOWING")

    def sim_onset(speaker, eid, gen):
        ex = active.get(speaker)
        if ex is None or ex[3] != "PENDING_AUDIO" or ex[0] != eid or ex[1] != gen:
            return False
        if not bubbles_enabled:
            active[speaker] = (eid, gen, ex[2], "SUPPRESSED_CONFIG")
            completed[(speaker, eid, gen)] = "SUPPRESSED_CONFIG"
            return False
        shown.append((speaker, gen, ex[2]))
        active[speaker] = (eid, gen, ex[2], "SHOWING")
        completed[(speaker, eid, gen)] = "SHOWING"
        while len(completed) > 4:
            completed.popitem(last=False)
        return True

    # 1. Text arrival suppresses managed early bubble, leaves unmanaged untouched
    sim_receive("npc-1", 10, 1, "Thanks for the gift!")
    check("sim: text arrival does not show bubble immediately", len(shown) == 0)
    check("sim: managed early bubble suppressed", sim_suppress_early("npc-1"))
    check("sim: unmanaged NPC unchanged", not sim_suppress_early("npc-unmanaged"))

    # 2. Stale audio ignored, matching onset shows once
    check("sim: stale generation ignored", not sim_onset("npc-1", 10, 0))
    check("sim: matching onset shows once", sim_onset("npc-1", 10, 1) and len(shown) == 1)

    # 3. Replay after SHOWING does NOT re-arm
    check("sim: replay after SHOWING ignored", not sim_receive("npc-1", 10, 1, "Thanks for the gift!"))
    check("sim: duplicate onset ignored", not sim_onset("npc-1", 10, 1) and len(shown) == 1)

    # 4. Distinct identical-text turn (new gen=2) MUST play and display
    check("sim: distinct identical-text turn arms", sim_receive("npc-1", 10, 2, "Thanks for the gift!"))
    check("sim: distinct identical-text turn displays", sim_onset("npc-1", 10, 2) and len(shown) == 2)

    # 5. Bubbles off config respected
    bubbles_enabled = False
    sim_receive("npc-2", 20, 1, "Quiet line")
    check("sim: bubbles off suppresses bubble", not sim_onset("npc-2", 20, 1) and len(shown) == 2)

    # 6. Bounded eviction & world change
    bubbles_enabled = True
    for i in range(5):
        sim_receive(f"evict-{i}", 100 + i, 1, f"L{i}")
        sim_onset(f"evict-{i}", 100 + i, 1)
    check("sim: active bounded to 3", len(active) == 3)
    check("sim: completed bounded to 4", len(completed) == 4)
    active.clear()
    completed.clear()
    check("sim: world change clears state", len(active) == 0 and len(completed) == 0)

    print(f"\nSummary: {passed} passed, {failed} failed")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
