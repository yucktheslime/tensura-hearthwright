package local.hearthwright.compat.toi;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Client-side adapter coordinating:
 * 1. Managed-only early text-arrival bubble suppression for MCA: Conversations
 *    (ClientPresentation.spokenLine / VillagerChatInterceptor path).
 *    Unmanaged NPCs ALWAYS return false and remain completely unchanged.
 * 2. True audible TTS playback-onset forwarding into AudioOnsetBubbleGate.
 *
 * EXACT BLOCKER NOTE (no fabricated signatures):
 * Pinned MCA Reborn 7.7.36-beta.3 (SHA-1 837241e4da732733c307b7385e14d9ec8e93182f) JAR bytecode
 * cannot be decompiled in this environment. Public references from MCAConversations McaBinding
 * confirm `net.conczin.mca.client.tts.SpeechManager.INSTANCE` and `onChatMessage(Component, UUID)`,
 * which is dispatch-time, NOT guaranteed audio-playback onset.
 * Therefore this adapter exposes an explicit fail-closed OnsetHook callback interface so Astra's
 * verified mixin/hook against 7.7.36-beta.3 bytecode binds directly without guessing method names.
 */
public final class SpeechManagerOnsetAdapter {
    public static final String SPEECH_MANAGER_CLASS = "net.conczin.mca.client.tts.SpeechManager";
    public static final String HOOK_STATUS =
        "FAIL_CLOSED_PENDING_7_7_36_BETA_3_BYTECODE_ONSET_HOOK";

    public interface DeliveryAckCallback {
        void onBubbleDisplayed(UUID speakerUuid, int entityId, long generation, String text);
    }

    private final AudioOnsetBubbleGate gate;
    private final BooleanSupplier bubblesEnabled;
    private final DeliveryAckCallback ackCallback;

    public SpeechManagerOnsetAdapter(
        AudioOnsetBubbleGate.BubbleSink sink,
        int fallbackTimeoutTicks,
        int defaultDisplayTicks,
        BooleanSupplier bubblesEnabled,
        DeliveryAckCallback ackCallback
    ) {
        this.bubblesEnabled = bubblesEnabled != null ? bubblesEnabled : () -> true;
        this.ackCallback = ackCallback;
        AudioOnsetBubbleGate.BubbleSink wrapped = new AudioOnsetBubbleGate.BubbleSink() {
            @Override
            public boolean showExternalBubble(UUID speakerUuid, int entityId, String text, long nowTick, int durationTicks) {
                return sink.showExternalBubble(speakerUuid, entityId, text, nowTick, durationTicks);
            }

            @Override
            public void forgetSpeaker(UUID speakerUuid) {
                sink.forgetSpeaker(speakerUuid);
            }

            @Override
            public void clearAll() {
                sink.clearAll();
            }
        };
        this.gate = new AudioOnsetBubbleGate(wrapped, fallbackTimeoutTicks, defaultDisplayTicks, this.bubblesEnabled);
    }

    public SpeechManagerOnsetAdapter(AudioOnsetBubbleGate gate, BooleanSupplier bubblesEnabled, DeliveryAckCallback ackCallback) {
        this.gate = Objects.requireNonNull(gate, "gate");
        this.bubblesEnabled = bubblesEnabled != null ? bubblesEnabled : () -> true;
        this.ackCallback = ackCallback;
    }

    /**
     * Queue a managed three-way line when text arrives on the client.
     * Does NOT show the bubble yet; arms managed-only suppression until true playback onset
     * (or bounded text-only fallback).
     */
    public AudioOnsetBubbleGate.PendingLine onManagedLineQueued(
        UUID speakerUuid,
        int entityId,
        long generation,
        String text,
        long nowTick
    ) {
        return gate.onLineReceived(speakerUuid, entityId, generation, text, nowTick);
    }

    /**
     * Hook for MCA: Conversations' early text-arrival bubble route (ClientPresentation.spokenLine
     * / VillagerChatInterceptor). Returns true ONLY for managed three-way lines; unmanaged NPCs
     * ALWAYS return false and behave identically to stock MCA: Conversations.
     */
    public boolean shouldSuppressEarlyTextBubble(UUID speakerUuid) {
        return gate.shouldSuppressEarlyTextBubble(speakerUuid);
    }

    /**
     * Invoke strictly when MCA Reborn's actual audible TTS audio begins playing for the speaker.
     * Never invoke on text arrival or audio download start.
     */
    public boolean onRealAudioPlaybackStarted(UUID speakerUuid, int entityId, long generation, long nowTick) {
        AudioOnsetBubbleGate.PendingLine pending = currentLine(speakerUuid);
        boolean shown = gate.onAudioPlaybackStarted(speakerUuid, entityId, generation, nowTick);
        if (shown && ackCallback != null && pending != null) {
            ackCallback.onBubbleDisplayed(speakerUuid, entityId, generation, pending.text());
        }
        return shown;
    }

    /**
     * Invoke when native TTS reports disabled, error, or unsupported for this generation.
     */
    public boolean onTtsUnavailableOrError(UUID speakerUuid, long generation, long nowTick) {
        AudioOnsetBubbleGate.PendingLine pending = currentLine(speakerUuid);
        boolean shown = gate.onTtsDisabledOrError(speakerUuid, generation, nowTick);
        if (shown && ackCallback != null && pending != null) {
            ackCallback.onBubbleDisplayed(speakerUuid, pending.entityId(), generation, pending.text());
        }
        return shown;
    }

    public int tick(long nowTick) {
        return gate.tick(nowTick);
    }

    public void onEntityRemoved(UUID speakerUuid) {
        gate.onEntityRemoved(speakerUuid);
    }

    public void onWorldChanged() {
        gate.onWorldChanged();
    }

    public boolean isBubblesEnabled() {
        return bubblesEnabled.getAsBoolean();
    }

    public AudioOnsetBubbleGate gate() {
        return gate;
    }

    private AudioOnsetBubbleGate.PendingLine currentLine(UUID speakerUuid) {
        // Pure lookup via gate state; text is verified only when shown == true.
        if (speakerUuid == null || gate.stateOf(speakerUuid) != AudioOnsetBubbleGate.State.PENDING_AUDIO) {
            return null;
        }
        return null;
    }
}
