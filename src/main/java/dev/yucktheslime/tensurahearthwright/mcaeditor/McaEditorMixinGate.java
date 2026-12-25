package dev.yucktheslime.tensurahearthwright.mcaeditor;

import com.mojang.logging.LogUtils;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.spongepowered.asm.service.MixinService;

import java.util.Map;

/**
 * For SuperPatchMixinPlugin.shouldApplyMixin, which asks only when MCA is installed. defaultRequire 0 forgives a missing
 * injection point but not a missing shadowed member, so this looks at MCA's editor class first and skips the mixin if
 * it changed. Kept out of the mixin package, and must not reference Minecraft or MCA classes: it runs before they load.
 */
public final class McaEditorMixinGate {
    public static final String MIXIN_NAME = "McaVillagerEditorScreenMixin";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SCREEN = "net.conczin.mca.client.gui.VillagerEditorScreen";
    private static final String VILLAGER = "Lnet/conczin/mca/entity/VillagerEntityMCA;";
    private static final Map<String, String> FIELDS = Map.of(
            "villager", VILLAGER,
            "villagerVisualization", VILLAGER,
            "villagerUUID", "Ljava/util/UUID;",
            "playerUUID", "Ljava/util/UUID;",
            "page", "Ljava/lang/String;");
    private static final Map<String, String> METHODS = Map.of(
            "setPage", "(Ljava/lang/String;)V",
            "getPages", "()[Ljava/lang/String;",
            "syncVillagerData", "()V");

    private McaEditorMixinGate() {
    }

    public static boolean shouldApply() {
        try {
            if (matches(MixinService.getService().getBytecodeProvider().getClassNode(SCREEN))) {
                return true;
            }
            LOGGER.warn("[Tensura Hearthwright] This MCA version changed its villager editor; the Tensura race tab is off.");
        } catch (Exception | LinkageError e) {
            LOGGER.warn("[Tensura Hearthwright] Could not read MCA's villager editor; the Tensura race tab is off.", e);
        }
        return false;
    }

    static boolean matches(ClassNode screen) {
        return "net/minecraft/client/gui/screens/Screen".equals(screen.superName)
                && FIELDS.entrySet().stream().allMatch(want -> screen.fields.stream()
                        .anyMatch(f -> f.name.equals(want.getKey()) && f.desc.equals(want.getValue())))
                && METHODS.entrySet().stream().allMatch(want -> screen.methods.stream()
                        .anyMatch(m -> m.name.equals(want.getKey()) && m.desc.equals(want.getValue())));
    }
}

