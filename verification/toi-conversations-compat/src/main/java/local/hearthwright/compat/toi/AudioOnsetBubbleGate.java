package local.hearthwright.compat.toi;

import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java client-side state machine synchronizing MCA: Conversations' overhead speech
 * bubble strictly to TRUE audible TTS playback onset (never text arrival or download start).
 *
 * Keys strictly on (speakerUuid, entityId, generation):
 * - Superseding lines cancel the previous pending or showing bubble for that speaker.
 * - Stale audio-onset callbacks with mismatched generation/entityId are ignored.
 * - Text-only fallback fires on explicit TTS disabled/error/unsupported or bounded timeout.
 * - Entity unload/removal and world/dimension change clear pending & active bubbles.
 */
public final class AudioOnsetBubbleGate {
    public enum State {
        IDLE,
        PENDING_AUDIO,
        SHOWING,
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

    public interface BubbleSink {
        boolean showExternalBubble(UUID speakerUuid, int entityId, String text, long nowTick, int durationTicks);

        void forgetSpeaker(UUID speakerUuid);

        void clearAll();
    }

    private final BubbleSink sink;
    private final int fallbackTimeoutTicks;
    private final int defaultDisplayTicks;

    private final Map<UUID, PendingLine> activeBySpeaker = new ConcurrentHashMap<>();

    public AudioOnsetBubbleGate(BubbleSink sink, int fallbackTimeoutTicks, int defaultDisplayTicks) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.fallbackTimeoutTicks = Math.max(1, fallbackTimeoutTicks);
        this.defaultDisplayTicks = Math.max(1, defaultDisplayTicks);
    }

    /**
     * Records a received line WITHOUT showing the overhead bubble yet.
     * Supersedes any prior pending/active line for the same speaker.
     */
    public PendingLine onLineReceived(UUID speakerUuid, int entityId, long generation, String text, long nowTick) {
        if (speakerUuid == null || entityId < 0 || text == null || text.isBlank()) {
            return null;
        }
        PendingLine existing = activeBySpeaker.get(speakerUuid);
        if (existing != null && existing.generation() > generation) {
            return null; // Ignore out-of-order older generation.
        }
        if (existing != null && existing.state() == State.SHOWING) {
            sink.forgetSpeaker(speakerUuid);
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
        return pending;
    }

    /**
     * Displays the bubble ONLY when actual audible TTS playback begins for the exact
     * matching (speakerUuid, entityId, generation).
     */
    public boolean onAudioPlaybackStarted(UUID speakerUuid, int entityId, long generation, long nowTick) {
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
    public boolean onTtsDisabledOrError(UUID speakerUuid, long generation, long nowTick) {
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
    public int tick(long nowTick) {
        int triggered = 0;
        Iterator<Map.Entry<UUID, PendingLine>> it = activeBySpeaker.entrySet().iterator();
        while (it.hasNext()) {
            PendingLine pending = it.next().getValue();
            if (pending.state() == State.PENDING_AUDIO && nowTick >= pending.fallbackAtTick()) {
                if (showNow(pending, nowTick)) {
                    triggered++;
                }
            }
        }
        return triggered;
    }

    public void onEntityRemoved(UUID speakerUuid) {
        if (speakerUuid != null) {
            activeBySpeaker.remove(speakerUuid);
            sink.forgetSpeaker(speakerUuid);
        }
    }

    public void onWorldChanged() {
        activeBySpeaker.clear();
        sink.clearAll();
    }

    public State stateOf(UUID speakerUuid) {
        PendingLine p = speakerUuid == null ? null : activeBySpeaker.get(speakerUuid);
        return p == null ? State.IDLE : p.state();
    }

    private boolean showNow(PendingLine pending, long nowTick) {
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
        } else {
            activeBySpeaker.remove(pending.speakerUuid());
        }
        return shown;
    }
}
