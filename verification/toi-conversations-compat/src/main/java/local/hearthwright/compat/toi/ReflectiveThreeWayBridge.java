package local.hearthwright.compat.toi;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Fail-closed reflective bridge connecting verified MCA: Conversations v1/client APIs
 * and the verified private TOI compatibility seam (rodwave/toi-compat-private-ci @ 7e173334).
 *
 * Verified private TOI seam (7e173334076ee7e926e6f93e8472d6ab1340c3f2; public f0bd6ae untouched):
 * - dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility:
 *   active(): boolean, customCompanions(): boolean, customVoice(): boolean, customDialogue(): boolean
 * - dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter:
 *   rewriteResolvedLine(ServerPlayer, VillagerEntityMCA, String, String): CompletableFuture<String>
 *   recordDelivered(ServerPlayer, VillagerEntityMCA, UUID, String, String): boolean
 *   reset(): void
 *
 * Verified MCA: Conversations public source (otectus/MCAConversations @ e5bdafe8, 2.1.2):
 * - dev.otectus.mcaconversations.api.v1.McaConversationsApi.isAvailable(): boolean
 * - dev.otectus.mcaconversations.McaConversationsConfig.spokenLineBubbles(): boolean
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.offerExternal(UUID, Component, int, long, int): boolean
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.forget(UUID): void
 * - dev.otectus.mcaconversations.client.attention.SpokenLines.clear(): void
 * Note: Verify exact 2.1.3 (CF 10561989, SHA-1 6096dbe5a07ee982cf7c6e9120888cf8cfc83e26) bytecode on Astra's runner.
 *
 * Zero hard imports of TOI, MCA: Conversations, MCA Reborn, or net.minecraft.client.
 */
public final class ReflectiveThreeWayBridge {
    public static final String MCA_CONV_API_CLASS = "dev.otectus.mcaconversations.api.v1.McaConversationsApi";
    public static final String MCA_CONV_CONFIG_CLASS = "dev.otectus.mcaconversations.McaConversationsConfig";
    public static final String SPOKEN_LINES_CLASS = "dev.otectus.mcaconversations.client.attention.SpokenLines";
    public static final String TOI_COMPAT_CLASS = "dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility";
    public static final String TOI_REWRITER_CLASS = "dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter";

    public static final String SERVER_PLAYER_TYPE = "net.minecraft.server.level.ServerPlayer";
    public static final String VILLAGER_MCA_TYPE = "net.conczin.mca.entity.VillagerEntityMCA";

    private ReflectiveThreeWayBridge() {
    }

    public static boolean isMcaConversationsAvailable() {
        try {
            Class<?> api = Class.forName(MCA_CONV_API_CLASS);
            Method m = api.getMethod("isAvailable");
            return Modifier.isStatic(m.getModifiers()) && Boolean.TRUE.equals(m.invoke(null));
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Reads MCA: Conversations [signals] spokenLineBubbles config reflectively.
     * Defaults to true when unreadable, matching McaConversationsConfig.spokenLineBubbles().
     */
    public static boolean isSpokenLineBubblesEnabled() {
        try {
            Class<?> cfg = Class.forName(MCA_CONV_CONFIG_CLASS);
            Method m = cfg.getMethod("spokenLineBubbles");
            return Modifier.isStatic(m.getModifiers()) ? Boolean.TRUE.equals(m.invoke(null)) : true;
        } catch (ReflectiveOperationException | LinkageError ex) {
            return true;
        }
    }

    /**
     * Fails closed to false when TOI's private NativeMcaCompatibility class
     * or optional hearthwright_toi_compat marker is absent.
     */
    public static boolean isToiCompatActive() {
        try {
            Class<?> cls = Class.forName(TOI_COMPAT_CLASS);
            Method m = cls.getMethod("active");
            return Modifier.isStatic(m.getModifiers()) && Boolean.TRUE.equals(m.invoke(null));
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Calls verified NativeLineRewriter.rewriteResolvedLine(ServerPlayer, VillagerEntityMCA, String, String)
     * reflectively, falling back cleanly to nativeLine when absent or failing.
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
            Method m = findStaticMethod(
                cls,
                "rewriteResolvedLine",
                SERVER_PLAYER_TYPE,
                VILLAGER_MCA_TYPE,
                "java.lang.String",
                "java.lang.String"
            );
            if (m != null) {
                Object out = m.invoke(null, serverPlayer, villagerMca, resolvedAction, nativeLine);
                if (out instanceof CompletableFuture<?> fut) {
                    return ((CompletableFuture<String>) fut).exceptionally(err -> nativeLine);
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // Fail closed to original native line.
        }
        return CompletableFuture.completedFuture(nativeLine);
    }

    /**
     * Calls verified NativeLineRewriter.recordDelivered(ServerPlayer, VillagerEntityMCA, UUID, String, String)
     * strictly after actual UI delivery on the server thread. Never throws.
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
            Method m = findStaticMethod(
                cls,
                "recordDelivered",
                SERVER_PLAYER_TYPE,
                VILLAGER_MCA_TYPE,
                "java.util.UUID",
                "java.lang.String",
                "java.lang.String"
            );
            if (m != null) {
                Object out = m.invoke(null, serverPlayer, villagerMca, interactionId, action, deliveredLine);
                return Boolean.TRUE.equals(out);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // Fail closed.
        }
        return false;
    }

    public static void resetToiDeliveredCache() {
        if (!isToiCompatActive()) {
            return;
        }
        try {
            Class<?> cls = Class.forName(TOI_REWRITER_CLASS);
            Method m = cls.getMethod("reset");
            if (Modifier.isStatic(m.getModifiers())) {
                m.invoke(null);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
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
        if (!isSpokenLineBubblesEnabled()) {
            return false;
        }
        try {
            Class<?> cls = Class.forName(SPOKEN_LINES_CLASS);
            Method m = findStaticMethod(
                cls,
                "offerExternal",
                "java.util.UUID",
                "net.minecraft.network.chat.Component",
                "int",
                "long",
                "int"
            );
            if (m != null) {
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

    private static Method findStaticMethod(Class<?> cls, String name, String... paramTypeNames) {
        for (Method m : cls.getMethods()) {
            if (!Modifier.isStatic(m.getModifiers()) || !m.getName().equals(name)) {
                continue;
            }
            Class<?>[] params = m.getParameterTypes();
            if (params.length != paramTypeNames.length) {
                continue;
            }
            boolean match = true;
            for (int i = 0; i < params.length; i++) {
                if (!params[i].getName().equals(paramTypeNames[i])) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return m;
            }
        }
        return null;
    }
}
