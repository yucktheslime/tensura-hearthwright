package local.hearthwright.compat.toi;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone Java behavioral harness verifying all required PR #56 acceptance criteria.
 * Zero external dependencies — compile & run with Java 21 (or Java 17):
 *   javac -d build/test verification/toi-conversations-compat/src/main/java/local/hearthwright/compat/toi/*.java \
 *     verification/toi-conversations-compat/src/test/java/local/hearthwright/compat/toi/ThreeWayCompatHarnessTest.java
 *   java -cp build/test local.hearthwright.compat.toi.ThreeWayCompatHarnessTest
 */
public final class ThreeWayCompatHarnessTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static final class RecordingSink implements AudioOnsetBubbleGate.BubbleSink {
        final List<String> shown = new ArrayList<>();
        final List<UUID> forgotten = new ArrayList<>();
        int clears = 0;

        @Override
        public boolean showExternalBubble(UUID speakerUuid, int entityId, String text, long nowTick, int durationTicks) {
            shown.add(speakerUuid + "#" + entityId + ":" + text);
            return true;
        }

        @Override
        public void forgetSpeaker(UUID speakerUuid) {
            forgotten.add(speakerUuid);
        }

        @Override
        public void clearAll() {
            clears++;
        }
    }

    public static void main(String[] args) {
        testGiftAndQuestEndToEnd();
        testReplayIdempotenceVsDistinctIdenticalText();
        testManagedOnlyEarlySuppression();
        testTtsFallbackAndTimeout();
        testBubblesOffConfig();
        testServerThreadAckAndBoundedMaps();
        testCompatInactivePassthrough();

        System.out.println("\nSummary: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testGiftAndQuestEndToEnd() {
        UUID player = UUID.randomUUID();
        UUID npc = UUID.randomUUID();
        UUID unmanaged = UUID.randomUUID();
        AtomicBoolean serverThread = new AtomicBoolean(false);
        AtomicInteger historyCount = new AtomicInteger(0);
        RecordingSink sink = new RecordingSink();

        ThreeWayLineCoordinator coord = new ThreeWayLineCoordinator(
            () -> true,
            (p, n, action, line) -> CompletableFuture.completedFuture("[TOI] " + line),
            (p, n, id, action, line) -> {
                historyCount.incrementAndGet();
                return true;
            },
            2_500L,
            serverThread::get
        );
        AudioOnsetBubbleGate gate = new AudioOnsetBubbleGate(sink, 40, 120, () -> true);
        SpeechManagerOnsetAdapter adapter = new SpeechManagerOnsetAdapter(gate, () -> true, null);

        // 1. Ordinary Gift button
        UUID giftId = UUID.randomUUID();
        var gift = coord.beginResolved(giftId, player, npc, 10, "gift", "Thank you for the bread!");
        check("gift: resolved once", gift != null);
        check("gift: duplicate interactionId rejected",
            coord.beginResolved(giftId, player, npc, 10, "gift", "Thank you for the bread!") == null);
        check("gift: single voice authority (TOI voice off)", !coord.toiVoiceAllowed());

        var giftDecision = coord.prepareAndDeliver(gift).join();
        check("gift: rewritten line ready", giftDecision.shouldDeliver() && giftDecision.usedToiRewrite());
        check("gift: history NOT logged before UI display", historyCount.get() == 0 && !giftDecision.recordedDelivered());

        adapter.onManagedLineQueued(npc, 10, gift.generation(), giftDecision.finalLine(), 100L);
        check("gift: bubble NOT shown on text arrival", sink.shown.isEmpty());
        check("gift: early text bubble suppressed for managed NPC", adapter.shouldSuppressEarlyTextBubble(npc));
        check("gift: unmanaged NPC untouched", !adapter.shouldSuppressEarlyTextBubble(unmanaged));

        check("gift: bubble shown at actual playback onset", adapter.onRealAudioPlaybackStarted(npc, 10, gift.generation(), 105L));
        check("gift: exactly one bubble", sink.shown.size() == 1);

        // Off-thread ack must fail
        check("gift: off-thread ack rejected",
            !coord.acknowledgeDeliveredOnServerThread(giftId, player, npc, gift.generation(), "gift", giftDecision.finalLine()));
        check("gift: history still 0 after off-thread ack", historyCount.get() == 0);

        // Server-thread ack succeeds once
        serverThread.set(true);
        check("gift: server-thread ack succeeds",
            coord.acknowledgeDeliveredOnServerThread(giftId, player, npc, gift.generation(), "gift", giftDecision.finalLine()));
        check("gift: duplicate server-thread ack rejected",
            !coord.acknowledgeDeliveredOnServerThread(giftId, player, npc, gift.generation(), "gift", giftDecision.finalLine()));
        check("gift: exactly one history entry", historyCount.get() == 1);

        // 2. Tagged quest chat
        UUID questId = UUID.randomUUID();
        var quest = coord.beginResolved(questId, player, npc, 10, "quest", "Meet me by the watchtower.");
        var questDecision = coord.prepareAndDeliver(quest).join();
        check("quest: rewritten line ready", questDecision.shouldDeliver());
        adapter.onManagedLineQueued(npc, 10, quest.generation(), questDecision.finalLine(), 200L);
        check("quest: bubble waits for audio onset", sink.shown.size() == 1);
        check("quest: bubble shown on audio onset", adapter.onRealAudioPlaybackStarted(npc, 10, quest.generation(), 204L));
        check("quest: exactly one new bubble", sink.shown.size() == 2);
        check("quest: server-thread ack succeeds once",
            coord.acknowledgeDeliveredOnServerThread(questId, player, npc, quest.generation(), "quest", questDecision.finalLine()));
        check("quest: total history entries == 2", historyCount.get() == 2);
    }

    private static void testReplayIdempotenceVsDistinctIdenticalText() {
        UUID npc = UUID.randomUUID();
        RecordingSink sink = new RecordingSink();
        AudioOnsetBubbleGate gate = new AudioOnsetBubbleGate(sink, 40, 120);

        gate.onLineReceived(npc, 7, 1L, "Stay safe out there.", 10L);
        check("replay: first onset shows bubble", gate.onAudioPlaybackStarted(npc, 7, 1L, 12L));
        check("replay: state is SHOWING", gate.stateOf(npc) == AudioOnsetBubbleGate.State.SHOWING);

        // Duplicate onLineReceived after SHOWING with exact same (speakerUuid, entityId, generation)
        gate.onLineReceived(npc, 7, 1L, "Stay safe out there.", 15L);
        check("replay: duplicate onLineReceived does NOT re-arm to PENDING_AUDIO",
            gate.stateOf(npc) == AudioOnsetBubbleGate.State.SHOWING);
        check("replay: duplicate audio onset ignored", !gate.onAudioPlaybackStarted(npc, 7, 1L, 16L));
        check("replay: still exactly 1 bubble", sink.shown.size() == 1);

        // Distinct turn (new generation = 2L) with IDENTICAL text MUST play and display
        gate.onLineReceived(npc, 7, 2L, "Stay safe out there.", 50L);
        check("distinct turn: arms PENDING_AUDIO", gate.stateOf(npc) == AudioOnsetBubbleGate.State.PENDING_AUDIO);
        check("distinct turn: audio onset shows second bubble", gate.onAudioPlaybackStarted(npc, 7, 2L, 52L));
        check("distinct turn: total bubbles == 2", sink.shown.size() == 2);
    }

    private static void testManagedOnlyEarlySuppression() {
        UUID managed = UUID.randomUUID();
        UUID unmanaged = UUID.randomUUID();
        RecordingSink sink = new RecordingSink();
        SpeechManagerOnsetAdapter adapter = new SpeechManagerOnsetAdapter(
            new AudioOnsetBubbleGate(sink, 40, 120), () -> true, null
        );
        adapter.onManagedLineQueued(managed, 1, 1L, "Managed line", 0L);
        check("suppression: managed NPC suppressed", adapter.shouldSuppressEarlyTextBubble(managed));
        check("suppression: unmanaged NPC NOT suppressed", !adapter.shouldSuppressEarlyTextBubble(unmanaged));
        adapter.onEntityRemoved(managed);
        check("suppression: cleared after entity removal", !adapter.shouldSuppressEarlyTextBubble(managed));
    }

    private static void testTtsFallbackAndTimeout() {
        UUID npc1 = UUID.randomUUID();
        UUID npc2 = UUID.randomUUID();
        RecordingSink sink = new RecordingSink();
        AudioOnsetBubbleGate gate = new AudioOnsetBubbleGate(sink, 20, 100);

        gate.onLineReceived(npc1, 1, 1L, "TTS disabled line", 0L);
        check("fallback: explicit TTS error shows bubble once", gate.onTtsDisabledOrError(npc1, 1L, 2L));
        check("fallback: duplicate TTS error rejected", !gate.onTtsDisabledOrError(npc1, 1L, 3L));

        gate.onLineReceived(npc2, 2, 1L, "Timeout line", 10L);
        check("timeout: not triggered before deadline", gate.tick(29L) == 0);
        check("timeout: triggers at deadline", gate.tick(30L) == 1);
        check("timeout: does not re-trigger", gate.tick(31L) == 0);
    }

    private static void testBubblesOffConfig() {
        UUID npc = UUID.randomUUID();
        RecordingSink sink = new RecordingSink();
        AudioOnsetBubbleGate gate = new AudioOnsetBubbleGate(sink, 20, 100, () -> false);

        gate.onLineReceived(npc, 5, 1L, "Hidden bubble line", 0L);
        check("bubbles off: onset returns false", !gate.onAudioPlaybackStarted(npc, 5, 1L, 5L));
        check("bubbles off: zero bubbles shown", sink.shown.isEmpty());
        check("bubbles off: state is SUPPRESSED_CONFIG", gate.stateOf(npc) == AudioOnsetBubbleGate.State.SUPPRESSED_CONFIG);
        gate.onLineReceived(npc, 5, 1L, "Hidden bubble line", 6L);
        check("bubbles off: replay still suppressed", gate.stateOf(npc) == AudioOnsetBubbleGate.State.SUPPRESSED_CONFIG);
    }

    private static void testServerThreadAckAndBoundedMaps() {
        RecordingSink sink = new RecordingSink();
        AudioOnsetBubbleGate gate = new AudioOnsetBubbleGate(sink, 20, 100, () -> true, 3, 4);
        for (int i = 0; i < 6; i++) {
            UUID u = UUID.randomUUID();
            gate.onLineReceived(u, i, i + 1L, "Line " + i, i);
            gate.onAudioPlaybackStarted(u, i, i + 1L, i + 1);
        }
        check("bounds: activeBySpeaker capped at 3", gate.activeSpeakerCount() == 3);
        check("bounds: completedTurns capped at 4", gate.completedTurnCount() == 4);
        gate.onWorldChanged();
        check("cleanup: world change clears active & completed",
            gate.activeSpeakerCount() == 0 && gate.completedTurnCount() == 0);

        ThreeWayLineCoordinator coord = new ThreeWayLineCoordinator(
            () -> true,
            (p, n, a, l) -> CompletableFuture.completedFuture(l),
            (p, n, id, a, l) -> true,
            2_500L,
            () -> true,
            2,
            3
        );
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 5; i++) {
            UUID npc = UUID.randomUUID();
            var r = coord.beginResolved(UUID.randomUUID(), player, npc, i, "greeting", "Hi " + i);
            coord.prepareAndDeliver(r).join();
            coord.acknowledgeDeliveredOnServerThread(r.interactionId(), player, npc, r.generation(), "greeting", "Hi " + i);
        }
        check("bounds: coord pairs capped at 2", coord.trackedPairCount() == 2);
        check("bounds: coord resolved capped at 3", coord.resolvedIdCount() == 3);
        check("bounds: coord delivered capped at 3", coord.deliveredIdCount() == 3);
    }

    private static void testCompatInactivePassthrough() {
        AtomicInteger rewrites = new AtomicInteger(0);
        AtomicInteger history = new AtomicInteger(0);
        ThreeWayLineCoordinator coord = new ThreeWayLineCoordinator(
            () -> false,
            (p, n, a, l) -> {
                rewrites.incrementAndGet();
                return CompletableFuture.completedFuture("SHOULD_NOT_RUN");
            },
            (p, n, id, a, l) -> {
                history.incrementAndGet();
                return true;
            },
            2_500L,
            () -> true
        );
        check("inactive: TOI voice allowed", coord.toiVoiceAllowed());
        var r = coord.beginResolved(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, "gift", "Native");
        var d = coord.prepareAndDeliver(r).join();
        check("inactive: passthrough native line", d.shouldDeliver() && "Native".equals(d.finalLine()) && rewrites.get() == 0);
        check("inactive: no history recorded", history.get() == 0);
    }
}
