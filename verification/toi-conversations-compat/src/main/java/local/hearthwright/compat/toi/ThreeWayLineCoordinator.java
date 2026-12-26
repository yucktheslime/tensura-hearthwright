package local.hearthwright.compat.toi;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

/**
 * Pure-Java authoritative coordinator for the three-way integration:
 * - Hearthwright / MCA resolves the mechanical outcome EXACTLY ONCE per interactionId.
 * - TOI only rewrites already-authorized text within a bounded timeout (default 2500ms);
 *   never mutates state, never calls playerSpeaks, and falls back to the native line.
 * - Stale/superseded generations are rejected before delivery.
 * - Delivered history is NEVER logged before UI display or on async completion;
 *   acknowledgeDeliveredOnServerThread(...) logs ONCE strictly on the server thread.
 * - All tracking maps are bounded with FIFO eviction plus unload/world-change cleanup.
 * - Single voice authority remains MCA Reborn when compat mode is active.
 */
public final class ThreeWayLineCoordinator {
    public static final long DEFAULT_REWRITE_TIMEOUT_MS = 2_500L;
    public static final int DEFAULT_MAX_TRACKED_PAIRS = 512;
    public static final int DEFAULT_MAX_TRACKED_INTERACTIONS = 2_048;

    public static final Set<String> SUPPORTED_ACTIONS = Set.of(
        "greeting", "joke", "gift", "request", "helper", "quest"
    );

    public record PairKey(UUID playerUuid, UUID npcUuid) {
        public PairKey {
            Objects.requireNonNull(playerUuid, "playerUuid");
            Objects.requireNonNull(npcUuid, "npcUuid");
        }
    }

    public record ResolvedInteraction(
        UUID interactionId,
        UUID playerUuid,
        UUID npcUuid,
        int npcEntityId,
        long generation,
        String action,
        String nativeLine
    ) {
        public ResolvedInteraction {
            Objects.requireNonNull(interactionId, "interactionId");
            Objects.requireNonNull(playerUuid, "playerUuid");
            Objects.requireNonNull(npcUuid, "npcUuid");
            Objects.requireNonNull(action, "action");
            Objects.requireNonNull(nativeLine, "nativeLine");
        }
    }

    public record DeliveryDecision(
        boolean shouldDeliver,
        UUID interactionId,
        UUID npcUuid,
        int npcEntityId,
        long generation,
        String action,
        String finalLine,
        boolean usedToiRewrite,
        boolean recordedDelivered,
        String reason
    ) {}

    public interface CompatPolicyPort {
        boolean isCompatActive();
    }

    public interface RewritePort {
        CompletableFuture<String> rewriteResolvedLine(
            UUID playerUuid, UUID npcUuid, String action, String nativeLine
        );
    }

    public interface DeliveryLedgerPort {
        boolean recordDelivered(
            UUID playerUuid, UUID npcUuid, UUID interactionId, String action, String deliveredLine
        );
    }

    private final CompatPolicyPort policy;
    private final RewritePort rewriter;
    private final DeliveryLedgerPort ledger;
    private final long timeoutMs;
    private final BooleanSupplier onServerThread;
    private final int maxTrackedPairs;
    private final int maxTrackedInteractions;

    private final AtomicLong generationSeq = new AtomicLong(0L);
    private final Map<PairKey, Long> latestGeneration = new LinkedHashMap<>(16, 0.75f, false);
    private final Map<UUID, Boolean> resolvedIds = new LinkedHashMap<>(64, 0.75f, false);
    private final Map<UUID, ResolvedInteraction> awaitingAck = new LinkedHashMap<>(32, 0.75f, false);
    private final Map<UUID, Boolean> deliveredIds = new LinkedHashMap<>(64, 0.75f, false);

    public ThreeWayLineCoordinator(
        CompatPolicyPort policy,
        RewritePort rewriter,
        DeliveryLedgerPort ledger,
        long timeoutMs
    ) {
        this(
            policy,
            rewriter,
            ledger,
            timeoutMs,
            () -> true,
            DEFAULT_MAX_TRACKED_PAIRS,
            DEFAULT_MAX_TRACKED_INTERACTIONS
        );
    }

    public ThreeWayLineCoordinator(
        CompatPolicyPort policy,
        RewritePort rewriter,
        DeliveryLedgerPort ledger,
        long timeoutMs,
        BooleanSupplier onServerThread
    ) {
        this(
            policy,
            rewriter,
            ledger,
            timeoutMs,
            onServerThread,
            DEFAULT_MAX_TRACKED_PAIRS,
            DEFAULT_MAX_TRACKED_INTERACTIONS
        );
    }

    public ThreeWayLineCoordinator(
        CompatPolicyPort policy,
        RewritePort rewriter,
        DeliveryLedgerPort ledger,
        long timeoutMs,
        BooleanSupplier onServerThread,
        int maxTrackedPairs,
        int maxTrackedInteractions
    ) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.rewriter = Objects.requireNonNull(rewriter, "rewriter");
        this.ledger = Objects.requireNonNull(ledger, "ledger");
        this.timeoutMs = timeoutMs > 0L ? timeoutMs : DEFAULT_REWRITE_TIMEOUT_MS;
        this.onServerThread = onServerThread != null ? onServerThread : () -> true;
        this.maxTrackedPairs = Math.max(1, maxTrackedPairs);
        this.maxTrackedInteractions = Math.max(1, maxTrackedInteractions);
    }

    /**
     * When three-way compat is active, MCA Reborn is the single voice authority.
     * TOI's separate TTS is opted out (never deleted globally).
     */
    public boolean toiVoiceAllowed() {
        return !policy.isCompatActive();
    }

    /**
     * Registers a freshly resolved native interaction exactly once and returns its
     * monotonic generation token. Returns null if interactionId was already resolved.
     */
    public synchronized ResolvedInteraction beginResolved(
        UUID interactionId,
        UUID playerUuid,
        UUID npcUuid,
        int npcEntityId,
        String action,
        String nativeLine
    ) {
        if (interactionId == null || playerUuid == null || npcUuid == null
            || action == null || nativeLine == null || nativeLine.isBlank()) {
            return null;
        }
        if (resolvedIds.containsKey(interactionId)) {
            return null; // Already resolved: prevent duplicate mechanical outcomes.
        }
        resolvedIds.put(interactionId, Boolean.TRUE);
        evictOldest(resolvedIds, maxTrackedInteractions);
        long gen = generationSeq.incrementAndGet();
        latestGeneration.put(new PairKey(playerUuid, npcUuid), gen);
        evictOldest(latestGeneration, maxTrackedPairs);
        return new ResolvedInteraction(interactionId, playerUuid, npcUuid, npcEntityId, gen, action, nativeLine);
    }

    /**
     * Rewrites flavor text only (when compat is active and action is supported) and
     * enforces stale-generation rejection.
     *
     * IMPORTANT: Does NOT log delivered history here (neither before UI display nor on
     * async completion). Caller MUST invoke acknowledgeDeliveredOnServerThread(...)
     * once the line has actually been displayed/delivered.
     */
    public CompletableFuture<DeliveryDecision> prepareAndDeliver(ResolvedInteraction interaction) {
        if (interaction == null) {
            return CompletableFuture.completedFuture(new DeliveryDecision(
                false, null, null, -1, -1L, "", "", false, false, "null_interaction"
            ));
        }

        if (!policy.isCompatActive() || !SUPPORTED_ACTIONS.contains(interaction.action())) {
            return CompletableFuture.completedFuture(stageForDelivery(
                interaction, interaction.nativeLine(), false, "native_passthrough"
            ));
        }

        CompletableFuture<String> rewriteFuture;
        try {
            rewriteFuture = rewriter.rewriteResolvedLine(
                interaction.playerUuid(),
                interaction.npcUuid(),
                interaction.action(),
                interaction.nativeLine()
            );
        } catch (RuntimeException ex) {
            return CompletableFuture.completedFuture(stageForDelivery(
                interaction, interaction.nativeLine(), false, "rewrite_throw_fallback"
            ));
        }

        if (rewriteFuture == null) {
            return CompletableFuture.completedFuture(stageForDelivery(
                interaction, interaction.nativeLine(), false, "rewrite_null_fallback"
            ));
        }

        return rewriteFuture
            .completeOnTimeout(interaction.nativeLine(), timeoutMs, TimeUnit.MILLISECONDS)
            .handle((candidate, err) -> {
                if (err != null || candidate == null || candidate.isBlank()) {
                    return stageForDelivery(interaction, interaction.nativeLine(), false, "rewrite_error_fallback");
                }
                String trimmed = candidate.trim();
                boolean rewritten = !trimmed.equals(interaction.nativeLine().trim());
                return stageForDelivery(
                    interaction,
                    trimmed,
                    rewritten,
                    rewritten ? "toi_rewritten" : "toi_unchanged"
                );
            });
    }

    /**
     * Records delivered history ONCE strictly on the server thread after actual UI display/delivery.
     * Returns false (without writing) if called off the server thread, for a stale/unmatched
     * generation, when compat is inactive, or if this interactionId was already acknowledged.
     */
    public synchronized boolean acknowledgeDeliveredOnServerThread(
        UUID interactionId,
        UUID playerUuid,
        UUID npcUuid,
        long generation,
        String action,
        String deliveredLine
    ) {
        if (!policy.isCompatActive() || !onServerThread.getAsBoolean()) {
            return false;
        }
        if (interactionId == null || playerUuid == null || npcUuid == null
            || action == null || deliveredLine == null || deliveredLine.isBlank()) {
            return false;
        }
        ResolvedInteraction staged = awaitingAck.get(interactionId);
        if (staged == null
            || !staged.playerUuid().equals(playerUuid)
            || !staged.npcUuid().equals(npcUuid)
            || staged.generation() != generation) {
            return false;
        }
        PairKey key = new PairKey(playerUuid, npcUuid);
        Long current = latestGeneration.get(key);
        if (current == null || current.longValue() != generation) {
            awaitingAck.remove(interactionId);
            return false; // Stale generation: do not log history.
        }
        if (deliveredIds.containsKey(interactionId)) {
            awaitingAck.remove(interactionId);
            return false; // Already acknowledged.
        }
        deliveredIds.put(interactionId, Boolean.TRUE);
        evictOldest(deliveredIds, maxTrackedInteractions);
        awaitingAck.remove(interactionId);
        try {
            return ledger.recordDelivered(playerUuid, npcUuid, interactionId, action, deliveredLine);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public synchronized void resetPair(UUID playerUuid, UUID npcUuid) {
        if (playerUuid != null && npcUuid != null) {
            latestGeneration.remove(new PairKey(playerUuid, npcUuid));
            awaitingAck.entrySet().removeIf(e ->
                e.getValue().playerUuid().equals(playerUuid) && e.getValue().npcUuid().equals(npcUuid)
            );
        }
    }

    public synchronized void onEntityUnloaded(UUID npcUuid) {
        if (npcUuid == null) {
            return;
        }
        latestGeneration.entrySet().removeIf(e -> e.getKey().npcUuid().equals(npcUuid));
        awaitingAck.entrySet().removeIf(e -> e.getValue().npcUuid().equals(npcUuid));
    }

    public synchronized void onWorldChanged() {
        clearAll();
    }

    public synchronized void clearAll() {
        latestGeneration.clear();
        resolvedIds.clear();
        awaitingAck.clear();
        deliveredIds.clear();
    }

    public synchronized int trackedPairCount() {
        return latestGeneration.size();
    }

    public synchronized int resolvedIdCount() {
        return resolvedIds.size();
    }

    public synchronized int awaitingAckCount() {
        return awaitingAck.size();
    }

    public synchronized int deliveredIdCount() {
        return deliveredIds.size();
    }

    private synchronized DeliveryDecision stageForDelivery(
        ResolvedInteraction interaction,
        String line,
        boolean usedToiRewrite,
        String reason
    ) {
        PairKey key = new PairKey(interaction.playerUuid(), interaction.npcUuid());
        Long current = latestGeneration.get(key);
        if (current == null || current.longValue() != interaction.generation()) {
            return new DeliveryDecision(
                false, interaction.interactionId(), interaction.npcUuid(), interaction.npcEntityId(),
                interaction.generation(), interaction.action(), line, usedToiRewrite, false, "stale_generation"
            );
        }
        if (deliveredIds.containsKey(interaction.interactionId())) {
            return new DeliveryDecision(
                false, interaction.interactionId(), interaction.npcUuid(), interaction.npcEntityId(),
                interaction.generation(), interaction.action(), line, usedToiRewrite, false, "already_delivered"
            );
        }
        awaitingAck.put(interaction.interactionId(), interaction);
        evictOldest(awaitingAck, maxTrackedInteractions);
        return new DeliveryDecision(
            true, interaction.interactionId(), interaction.npcUuid(), interaction.npcEntityId(),
            interaction.generation(), interaction.action(), line, usedToiRewrite, false, reason
        );
    }

    private static <K, V> void evictOldest(Map<K, V> map, int maxEntries) {
        while (map.size() > maxEntries) {
            Iterator<K> it = map.keySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            it.next();
            it.remove();
        }
    }
}
