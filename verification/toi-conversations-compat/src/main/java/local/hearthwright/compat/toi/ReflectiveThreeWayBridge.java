package local.hearthwright.compat.toi;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Fail-closed reflective bridge connecting verified MCA: Conversations v1/client APIs
 * and Astra's proposed TOI compatibility seam (without hard-linking missing classes).
 *
 * Verified on public source:
 * - dev.otectus.mcaconversations.api.v1.McaConversationsApi.isAvailable() [c9d122f3, API_VERSION=1]
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.offerExternal(UUID, Component, int, long, int)
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.forget(UUID)
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.clear()
 *
 * Proposed seam (NOT present on public TOI 0.6.4 f0bd6ae; fails closed when absent):
 * - dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility.active():boolean
 * - dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter.rewriteResolvedLine(...)
 * - dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter.recordDelivered(...)
 */
public final class ReflectiveThreeWayBridge {
    public static final String MCA_CONV_API_CLASS = "dev.otectus.mcaconversations.api.v1.McaConversationsApi";
    public static final String SPOKEN_LINES_CLASS = "dev.otectus.mcaconversations.client.attention.SpokenLines";
    public static final String TOI_COMPAT_CLASS = "dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility";
    public static final String TOI_REWRITER_CLASS = "dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter";

    private ReflectiveThreeWayBridge() {
    }

    public static boolean isMcaConversationsAvailable() {
        try {
            Class<?> api = Class.forName(MCA_CONV_API_CLASS);
            Method m = api.getMethod("isAvailable");
            Object result = m.invoke(null);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Fails closed to false when TOI's proposed NativeMcaCompatibility class
     * or optional hearthwright_toi_compat marker is absent.
     */
    public static boolean isToiCompatActive() {
        try {
            Class<?> cls = Class.forName(TOI_COMPAT_CLASS);
            Method m = cls.getMethod("active");
            Object result = m.invoke(null);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Calls Astra's proposed NativeLineRewriter.rewriteResolvedLine reflectively,
     * falling back cleanly to the original nativeLine when absent or failing.
     */
    @SuppressWarnings("unchecked")
    public static CompletableFuture<String> rewriteResolvedLine(
        Object serverPlayer,
        Object villagerMca,
        String resolvedAction,
        String nativeLine
    ) {
        if (nativeLine == null || nativeLine.isBlank()) {
            return CompletableFuture.completedFuture("");
        }
        if (!isToiCompatActive() || serverPlayer == null || villagerMca == null || resolvedAction == null) {
            return CompletableFuture.completedFuture(nativeLine);
        }
        try {
            Class<?> cls = Class.forName(TOI_REWRITER_CLASS);
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals("rewriteResolvedLine") || m.getParameterCount() != 4) {
                    continue;
                }
                Object out = m.invoke(null, serverPlayer, villagerMca, resolvedAction, nativeLine);
                if (out instanceof CompletableFuture<?> fut) {
                    return ((CompletableFuture<String>) fut)
                        .exceptionally(err -> nativeLine);
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // Fail closed to original native line.
        }
        return CompletableFuture.completedFuture(nativeLine);
    }

    /**
     * Calls NativeLineRewriter.recordDelivered once after actual delivery (server thread).
     * Never throws; returns false if seam is absent.
     */
    public static boolean recordDelivered(
        Object serverPlayer,
        Object villagerMca,
        UUID interactionId,
        String action,
        String deliveredLine
    ) {
        if (!isToiCompatActive() || serverPlayer == null || villagerMca == null
            || interactionId == null || action == null || deliveredLine == null) {
            return false;
        }
        try {
            Class<?> cls = Class.forName(TOI_REWRITER_CLASS);
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals("recordDelivered") || m.getParameterCount() != 5) {
                    continue;
                }
                Object out = m.invoke(null, serverPlayer, villagerMca, interactionId, action, deliveredLine);
                return Boolean.TRUE.equals(out);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // Fail closed.
        }
        return false;
    }

    /**
     * Client-side helper matching verified SpokenLines.offerExternal(UUID, Component, int, long, int).
     * Caller passes net.minecraft.network.chat.Component instance to avoid hard server dependency.
     */
    public static boolean showSpokenLineBubble(
        UUID speakerUuid,
        Object componentText,
        int entityId,
        long nowTick,
        int durationTicks
    ) {
        if (speakerUuid == null || componentText == null || entityId < 0 || durationTicks <= 0) {
            return false;
        }
        try {
            Class<?> cls = Class.forName(SPOKEN_LINES_CLASS);
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals("offerExternal") || m.getParameterCount() != 5) {
                    continue;
                }
                Object out = m.invoke(null, speakerUuid, componentText, entityId, nowTick, durationTicks);
                return Boolean.TRUE.equals(out);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // Fail closed.
        }
        return false;
    }

    public static void forgetSpeakerBubble(UUID speakerUuid) {
        if (speakerUuid == null) {
            return;
        }
        try {
            Class<?> cls = Class.forName(SPOKEN_LINES_CLASS);
            cls.getMethod("forget", UUID.class).invoke(null, speakerUuid);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
    }

    public static void clearAllBubbles() {
        try {
            Class<?> cls = Class.forName(SPOKEN_LINES_CLASS);
            cls.getMethod("clear").invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
    }
}
