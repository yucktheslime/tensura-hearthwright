package local.hearthwright.compat.toi;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Pure-Java client-side state machine synchronizing MCA: Conversations' overhead speech
 * bubble strictly to TRUE audible TTS playback onset (never text arrival or download start).
 *
 * Guarantees:
 * 1. Keys strictly on (speakerUuid, entityId, generation).
 * 2. Managed-only early bubble suppression: shouldSuppressEarlyTextBubble(uuid) returns true
 *    ONLY for managed three-way lines; unmanaged NPCs remain completely unchanged.
 * 3. Replay idempotence: duplicate onLineReceived with the same (speakerUuid, entityId, generation)
 *    after SHOWING (or PENDING_AUDIO / SUPPRESSED_CONFIG) MUST NOT re-arm the bubble or allow
 *    repeat onset. Distinct identical-text turns (new generation) MUST still play and display.
 * 4. Respects [signals] spokenLineBubbles config: when off, suppresses bubble rendering cleanly.
 * 5. Bounded tracking maps (activeBySpeaker & completedGenerations) plus unload/world-change cleanup.
 */
public final class AudioOnsetBubbleGate {
    public static final int DEFAULT_MAX_ACTIVE_SPEAKERS = 512;
    public static final int DEFAULT_MAX_COMPLETED_TURNS = 2_048;

    public enum State {
        IDLE,
        PENDING_AUDIO,
        SHOWING,
        SUPPRESSED_CONFIG,
        CLEARED
    }

    public record PendingLine(
        UUID speakerUuid,
        int entityId,
        long generation,
        String text,
        long queuedTick,
        long fallbackAtTick,
        int displayDurationTicks,
        State state
    ) {}

    public record TurnKey(UUID speakerUuid, int entityId, long generation) {
        public TurnKey {
            Objects.requireNonNull(speakerUuid, "speakerUuid");
        }
    }

    public interface BubbleSink {
        boolean showExternalBubble(UUID speakerUuid, int entityId, String text, long nowTick, int durationTicks);

        void forgetSpeaker(UUID speakerUuid);

        void clearAll();
    }

    private final BubbleSink sink;
    private final int fallbackTimeoutTicks;
    private final int defaultDisplayTicks;
    private final BooleanSupplier bubblesEnabled;
    private final int maxActiveSpeakers;
    private final int maxCompletedTurns;

    private final Map<UUID, PendingLine> activeBySpeaker;
    private final Map<TurnKey, State> completedTurns;

    public AudioOnsetBubbleGate(BubbleSink sink, int fallbackTimeoutTicks, int defaultDisplayTicks) {
        this(
            sink,
            fallbackTimeoutTicks,
            defaultDisplayTicks,
            () -> true,
            DEFAULT_MAX_ACTIVE_SPEAKERS,
            DEFAULT_MAX_COMPLETED_TURNS
        );
    }

    public AudioOnsetBubbleGate(
        BubbleSink sink,
        int fallbackTimeoutTicks,
        int defaultDisplayTicks,
        BooleanSupplier bubblesEnabled
    ) {
        this(
            sink,
            fallbackTimeoutTicks,
            defaultDisplayTicks,
            bubblesEnabled,
            DEFAULT_MAX_ACTIVE_SPEAKERS,
            DEFAULT_MAX_COMPLETED_TURNS
        );
    }

    public AudioOnsetBubbleGate(
        BubbleSink sink,
        int fallbackTimeoutTicks,
        int defaultDisplayTicks,
        BooleanSupplier bubblesEnabled,
        int maxActiveSpeakers,
        int maxCompletedTurns
    ) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.fallbackTimeoutTicks = Math.max(1, fallbackTimeoutTicks);
        this.defaultDisplayTicks = Math.max(1, defaultDisplayTicks);
        this.bubblesEnabled = bubblesEnabled != null ? bubblesEnabled : () -> true;
        this.maxActiveSpeakers = Math.max(1, maxActiveSpeakers);
        this.maxCompletedTurns = Math.max(1, maxCompletedTurns);
        this.activeBySpeaker = new LinkedHashMap<>(16, 0.75f, false);
        this.completedTurns = new LinkedHashMap<>(64, 0.75f, false);
    }

    /**
     * Records a received managed line WITHOUT showing the overhead bubble yet.
     *
     * Replay idempotence:
     * - Duplicate onLineReceived for the same (speakerUuid, entityId, generation) when
     *   already PENDING_AUDIO, SHOWING, SUPPRESSED_CONFIG, or previously completed is ignored
     *   and does NOT re-arm the bubble.
     * - A distinct identical-text turn with a strictly newer generation supersedes the prior
     *   turn normally and queues PENDING_AUDIO.
     */
    public synchronized PendingLine onLineReceived(
        UUID speakerUuid,
        int entityId,
        long generation,
        String text,
        long nowTick
    ) {
        if (speakerUuid == null || entityId < 0 || text == null || text.isBlank()) {
            return null;
        }
        TurnKey turnKey = new TurnKey(speakerUuid, entityId, generation);
        if (completedTurns.containsKey(turnKey)) {
            return null; // Replay of an already-shown/completed generation: never re-arm.
        }
        PendingLine existing = activeBySpeaker.get(speakerUuid);
        if (existing != null) {
            if (existing.generation() > generation) {
                return null; // Ignore out-of-order older generation.
            }
            if (existing.generation() == generation) {
                if (existing.entityId() == entityId) {
                    return existing; // Idempotent duplicate: preserve PENDING_AUDIO/SHOWING/SUPPRESSED_CONFIG.
                }
                return null; // Conflicting entityId for same generation: fail closed.
            }
            if (existing.state() == State.SHOWING) {
                sink.forgetSpeaker(speakerUuid);
            }
        }
        PendingLine pending = new PendingLine(
            speakerUuid,
            entityId,
            generation,
            text,
            nowTick,
            nowTick + fallbackTimeoutTicks,
            defaultDisplayTicks,
            State.PENDING_AUDIO
        );
        activeBySpeaker.put(speakerUuid, pending);
        evictOldestSpeakers();
        return pending;
    }

    /**
     * Managed-only early text-arrival bubble suppression predicate.
     * Returns true ONLY while the speaker has a managed line tracked in PENDING_AUDIO or SHOWING.
     * Unmanaged NPCs ALWAYS return false and remain completely unchanged.
     */
    public synchronized boolean shouldSuppressEarlyTextBubble(UUID speakerUuid) {
        if (speakerUuid == null) {
            return false;
        }
        PendingLine existing = activeBySpeaker.get(speakerUuid);
        return existing != null
            && (existing.state() == State.PENDING_AUDIO || existing.state() == State.SHOWING);
    }

    public synchronized boolean isManagedSpeaker(UUID speakerUuid) {
        return speakerUuid != null && activeBySpeaker.containsKey(speakerUuid);
    }

    /**
     * Displays the bubble ONLY when actual audible TTS playback begins for the exact
     * matching (speakerUuid, entityId, generation).
     */
    public synchronized boolean onAudioPlaybackStarted(UUID speakerUuid, int entityId, long generation, long nowTick) {
        if (speakerUuid == null) {
            return false;
        }
        PendingLine pending = activeBySpeaker.get(speakerUuid);
        if (pending == null || pending.state() != State.PENDING_AUDIO) {
            return false;
        }
        if (pending.entityId() != entityId || pending.generation() != generation) {
            return false; // Reject stale or wrong-entity audio callback.
        }
        return showNow(pending, nowTick);
    }

    /**
     * Immediate text-only fallback when native TTS reports disabled, error, or unsupported
     * for the exact matching generation.
     */
    public synchronized boolean onTtsDisabledOrError(UUID speakerUuid, long generation, long nowTick) {
        if (speakerUuid == null) {
            return false;
        }
        PendingLine pending = activeBySpeaker.get(speakerUuid);
        if (pending == null || pending.state() != State.PENDING_AUDIO || pending.generation() != generation) {
            return false;
        }
        return showNow(pending, nowTick);
    }

    /**
     * Periodic client tick: triggers bounded text-only fallback if TTS onset never arrived.
     */
    public synchronized int tick(long nowTick) {
        int triggered = 0;
        for (Map.Entry<UUID, PendingLine> entry : new LinkedHashMap<>(activeBySpeaker).entrySet()) {
            PendingLine pending = entry.getValue();
            if (pending.state() == State.PENDING_AUDIO && nowTick >= pending.fallbackAtTick()) {
                if (showNow(pending, nowTick)) {
                    triggered++;
                }
            }
        }
        return triggered;
    }

    public synchronized void onEntityRemoved(UUID speakerUuid) {
        if (speakerUuid != null) {
            activeBySpeaker.remove(speakerUuid);
            sink.forgetSpeaker(speakerUuid);
        }
    }

    public synchronized void onWorldChanged() {
        activeBySpeaker.clear();
        completedTurns.clear();
        sink.clearAll();
    }

    public synchronized State stateOf(UUID speakerUuid) {
        PendingLine p = speakerUuid == null ? null : activeBySpeaker.get(speakerUuid);
        return p == null ? State.IDLE : p.state();
    }

    public synchronized int activeSpeakerCount() {
        return activeBySpeaker.size();
    }

    public synchronized int completedTurnCount() {
        return completedTurns.size();
    }

    private boolean showNow(PendingLine pending, long nowTick) {
        TurnKey key = new TurnKey(pending.speakerUuid(), pending.entityId(), pending.generation());
        if (!bubblesEnabled.getAsBoolean()) {
            // Respect [signals] spokenLineBubbles = false; record terminal state so replay cannot re-arm.
            activeBySpeaker.put(
                pending.speakerUuid(),
                new PendingLine(
                    pending.speakerUuid(),
                    pending.entityId(),
                    pending.generation(),
                    pending.text(),
                    pending.queuedTick(),
                    pending.fallbackAtTick(),
                    pending.displayDurationTicks(),
                    State.SUPPRESSED_CONFIG
                )
            );
            recordCompleted(key, State.SUPPRESSED_CONFIG);
            return false;
        }
        boolean shown = sink.showExternalBubble(
            pending.speakerUuid(),
            pending.entityId(),
            pending.text(),
            nowTick,
            pending.displayDurationTicks()
        );
        if (shown) {
            activeBySpeaker.put(
                pending.speakerUuid(),
                new PendingLine(
                    pending.speakerUuid(),
                    pending.entityId(),
                    pending.generation(),
                    pending.text(),
                    pending.queuedTick(),
                    pending.fallbackAtTick(),
                    pending.displayDurationTicks(),
                    State.SHOWING
                )
            );
            recordCompleted(key, State.SHOWING);
        } else {
            activeBySpeaker.remove(pending.speakerUuid());
            recordCompleted(key, State.CLEARED);
        }
        return shown;
    }

    private void recordCompleted(TurnKey key, State state) {
        completedTurns.put(key, state);
        while (completedTurns.size() > maxCompletedTurns) {
            Iterator<TurnKey> it = completedTurns.keySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            it.next();
            it.remove();
        }
    }

    private void evictOldestSpeakers() {
        while (activeBySpeaker.size() > maxActiveSpeakers) {
            Iterator<Map.Entry<UUID, PendingLine>> it = activeBySpeaker.entrySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            Map.Entry<UUID, PendingLine> oldest = it.next();
            it.remove();
            sink.forgetSpeaker(oldest.getKey());
        }
    }
}
