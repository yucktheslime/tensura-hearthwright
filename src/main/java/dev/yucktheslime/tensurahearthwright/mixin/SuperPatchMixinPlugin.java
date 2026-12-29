package dev.yucktheslime.tensurahearthwright.mixin;

import com.mojang.logging.LogUtils;
import dev.yucktheslime.tensurahearthwright.mcaeditor.McaEditorMixinGate;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gates optional MCA Reborn mixins so the Super Patch loads cleanly even if MCA is not installed,
 * AND verifies in postApply that every require = 0 MCA Mixin target actually matched its method descriptor
 * so future MCA updates (e.g., 7.8.x) never silently drop hooks without a clear one-time warning.
 */
public final class SuperPatchMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MIXIN_PKG = "dev.yucktheslime.tensurahearthwright.mixin.";

    private static final Map<String, String> EXPECTED_MCA_TARGETS = Map.of(
        MIXIN_PKG + "BabyItemMixin", "birthChild(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)Lnet/conczin/mca/entity/VillagerEntityMCA;",
        MIXIN_PKG + "PregnancyMixin", "procreate(Lnet/minecraft/world/entity/Entity;)V",
        MIXIN_PKG + "VillagerCommandHandlerMixin", "handle(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z",
        MIXIN_PKG + "ServerInteractionManagerMixin", "procreate(Lnet/minecraft/server/level/ServerPlayer;)V",
        MIXIN_PKG + "McaRoleplayQuestionMixin", "getValidAnswers(Lnet/minecraft/server/level/ServerPlayer;Lnet/conczin/mca/entity/VillagerEntityMCA;)Ljava/util/List;",
        MIXIN_PKG + "McaRoleplayDialogueMixin", "selectAnswer(Lnet/conczin/mca/entity/VillagerEntityMCA;Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V"
    );

    private static volatile boolean mcaPresentStatic = false;
    private static volatile boolean conversationsPresent = false;
    private static final Set<String> VERIFIED_MIXINS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> FAILED_MIXINS = new ConcurrentHashMap<>();
    private static final AtomicBoolean WARNED_ONCE = new AtomicBoolean(false);

    private boolean mcaPresent;

    @Override
    public void onLoad(String mixinPackage) {
        this.mcaPresent = FMLLoader.getLoadingModList() != null
            && FMLLoader.getLoadingModList().getModFileById("mca") != null;
        mcaPresentStatic = this.mcaPresent;
        conversationsPresent = FMLLoader.getLoadingModList() != null
            && FMLLoader.getLoadingModList().getModFileById("mcaconversations") != null;
    }

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (targetClassName.startsWith("dev.yucktheslime.tradeofimmersion.")) {
            return mcaPresent && FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById("tradeofimmersion") != null;
        }
        if (targetClassName.startsWith("dev.yucktheslime.mcabodyshapes.")) {
            return mcaPresent && FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById("mcabodyshapes") != null;
        }
        if (mixinClassName.endsWith(".McaJinkyungItemLayerMixin")) return mcaPresent;
        if (mixinClassName.endsWith(".TensuraHerSummonMixin")) return mcaPresent && FMLLoader.getLoadingModList()!=null && FMLLoader.getLoadingModList().getModFileById("tensura")!=null;
        if(mixinClassName.endsWith(".DeathKnightRaceMixin")||mixinClassName.endsWith(".DeathKnightRaceStorageMixin"))
            return FMLLoader.getLoadingModList()!=null && FMLLoader.getLoadingModList().getModFileById("ascension")!=null;
        if (targetClassName.startsWith("stepsword.mahoutsukai.")) return FMLLoader.getLoadingModList()!=null && FMLLoader.getLoadingModList().getModFileById("mahoutsukai")!=null;
        if (targetClassName.startsWith("com.hollingsworth.arsnouveau.")) return FMLLoader.getLoadingModList()!=null && FMLLoader.getLoadingModList().getModFileById("ars_nouveau")!=null;
        if (targetClassName.startsWith("com.bobmowzie.mowziesmobs.")) return FMLLoader.getLoadingModList()!=null && FMLLoader.getLoadingModList().getModFileById("mowziesmobs")!=null;
        if (targetClassName.startsWith("com.minecolonies.")) return mcaPresent && FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("minecolonies") != null;
        if (targetClassName.startsWith("com.jaden.mcacolonycompat.")) {
            return mcaPresent && FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById("mca_colony_compat") != null;
        }
        if (targetClassName.startsWith("com.iafenvoy.iceandfire.") || mixinClassName.endsWith(".WyvernDisplayNameMixin") || mixinClassName.endsWith(".IafWyvernGeometryMixin")) {
            return FMLLoader.getLoadingModList() != null
                && FMLLoader.getLoadingModList().getModFileById("iceandfire") != null;
        }
        if (targetClassName.startsWith("dev.otectus.mcaconversations.")) return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("mcaconversations") != null;
        if (targetClassName.startsWith("dev.otectus.mcaquests.")) return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("mcaquests") != null && FMLLoader.getLoadingModList().getModFileById("xaerominimap") != null;
        if (targetClassName.startsWith("com.joelj.mcasocial.") || mixinClassName.endsWith(".HeardMessageMixin")) return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("mcasocial") != null;
        if (targetClassName.startsWith("dev.tensurablade.")) return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("tensura_blade") != null;
        if (targetClassName.startsWith("dev.otectus.mcakingdoms.")) return FMLLoader.getLoadingModList() != null && FMLLoader.getLoadingModList().getModFileById("mcakingdoms") != null;
        if (mixinClassName.endsWith("." + McaEditorMixinGate.MIXIN_NAME)) {
            return mcaPresent && McaEditorMixinGate.shouldApply();
        }
        if (isRoleplayMixin(mixinClassName)) return mcaPresent && !conversationsPresent;
        if (targetClassName.startsWith("net.conczin.mca.")) {
            return mcaPresent;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        String expectedSig = EXPECTED_MCA_TARGETS.get(mixinClassName);
        if (expectedSig == null || targetClass == null) return;

        int parenIdx = expectedSig.indexOf('(');
        String expectedName = expectedSig.substring(0, parenIdx);
        String expectedDesc = expectedSig.substring(parenIdx);

        boolean foundTargetMethod = false;
        boolean foundInjectedHandler = false;

        for (MethodNode mn : targetClass.methods) {
            if (expectedName.equals(mn.name) && expectedDesc.equals(mn.desc)) {
                foundTargetMethod = true;
            }
            if (mn.name != null && mn.name.contains("tensuraHearthwright$")) {
                foundInjectedHandler = true;
            }
        }

        if (foundTargetMethod && foundInjectedHandler) {
            VERIFIED_MIXINS.add(mixinClassName);
        } else {
            String reason = !foundTargetMethod
                ? "expected target method " + expectedSig + " not found on " + targetClassName
                : "injected handler not present on " + targetClassName;
            FAILED_MIXINS.put(mixinClassName, reason);
            LOGGER.warn("[Tensura Hearthwright] Mixin target mismatch for {}: {} (MCA version may have changed signatures).", mixinClassName, reason);
        }
    }

    /**
     * Logs a single clear warning on server startup if MCA is installed but any require = 0
     * MCA Mixin target failed to apply or did not match its expected signature.
     */
    /** MCA target classes of the optional mixins; mixins only transform a class when it is first loaded. */
    private static final Map<String, String> MCA_TARGET_CLASSES = Map.of(
        MIXIN_PKG + "BabyItemMixin", "net.conczin.mca.item.BabyItem",
        MIXIN_PKG + "PregnancyMixin", "net.conczin.mca.entity.ai.Pregnancy",
        MIXIN_PKG + "VillagerCommandHandlerMixin", "net.conczin.mca.entity.interaction.VillagerCommandHandler",
        MIXIN_PKG + "ServerInteractionManagerMixin", "net.conczin.mca.server.ServerInteractionManager",
        MIXIN_PKG + "McaRoleplayQuestionMixin", "net.conczin.mca.resources.data.dialogue.Question",
        MIXIN_PKG + "McaRoleplayDialogueMixin", "net.conczin.mca.resources.Dialogues"
    );

    /**
     * Loads (without initializing) any MCA mixin target that has not been loaded yet, so its mixin is applied
     * and verified by postApply before the report runs. ServerInteractionManager is otherwise only loaded on the
     * first player-to-player marriage/proposal/procreate interaction, which made the startup report claim it was
     * "not transformed" even though the mixin itself is correct.
     */
    private static boolean isRoleplayMixin(String name) {
        return name.endsWith(".McaRoleplayQuestionMixin") || name.endsWith(".McaRoleplayDialogueMixin");
    }
    public static boolean roleplayHooksVerified() {
        return !conversationsPresent && VERIFIED_MIXINS.contains(MIXIN_PKG + "McaRoleplayQuestionMixin")
            && VERIFIED_MIXINS.contains(MIXIN_PKG + "McaRoleplayDialogueMixin");
    }

    private static void loadPendingMcaTargets() {
        ClassLoader loader = SuperPatchMixinPlugin.class.getClassLoader();
        for (Map.Entry<String, String> entry : MCA_TARGET_CLASSES.entrySet()) {
            String mixinName = entry.getKey();
            if (conversationsPresent && isRoleplayMixin(mixinName)) continue;
            if (VERIFIED_MIXINS.contains(mixinName) || FAILED_MIXINS.containsKey(mixinName)) continue;
            try {
                Class.forName(entry.getValue(), false, loader);
            } catch (Throwable t) {
                LOGGER.debug("[Tensura Hearthwright] Could not preload MCA mixin target {}: {}", entry.getValue(), t.toString());
            }
        }
    }

    public static void reportUnappliedMixinsOnce() {
        if (!mcaPresentStatic || !WARNED_ONCE.compareAndSet(false, true)) return;

        loadPendingMcaTargets();

        List<String> issues = new ArrayList<>();
        for (Map.Entry<String, String> entry : EXPECTED_MCA_TARGETS.entrySet()) {
            String mixinName = entry.getKey();
            if (conversationsPresent && isRoleplayMixin(mixinName)) continue;
            if (!VERIFIED_MIXINS.contains(mixinName)) {
                String detail = FAILED_MIXINS.getOrDefault(mixinName, "class not transformed / target not applied");
                issues.add(mixinName.substring(MIXIN_PKG.length()) + " -> " + detail);
            }
        }

        if (!issues.isEmpty()) {
            LOGGER.warn(
                "[Tensura Hearthwright] One or more optional (require = 0) MCA Mixin targets did not apply cleanly — procreation/adoption/inheritance hooks may be degraded on this MCA version: {}",
                String.join("; ", issues)
            );
        } else {
            LOGGER.info("[Tensura Hearthwright] Verified all {} MCA Reborn Mixin targets applied cleanly.", EXPECTED_MCA_TARGETS.size() - (conversationsPresent ? 2 : 0));
        }
    }
}

