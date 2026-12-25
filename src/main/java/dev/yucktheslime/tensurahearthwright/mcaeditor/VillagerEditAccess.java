package dev.yucktheslime.tensurahearthwright.mcaeditor;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Who may change a villager's looks. Server side, and safe without MCA: the item is looked up by id. */
public final class VillagerEditAccess {
    private static final ResourceLocation EDITOR_ITEM = ResourceLocation.fromNamespaceAndPath("mca", "villager_editor");
    /** Longer than normal reach, because the villager keeps walking while the editor is open. */
    private static final double MAX_DISTANCE_SQR = 16.0 * 16.0;

    private VillagerEditAccess() {
    }

    /**
     * MCA opens a villager's editor only through the Villager Editor item, and MCA 7.8.5 checks exactly this when
     * saving: operators, or someone holding that item. MCA 7.7.36 does not check at all, so this is stricter there.
     */
    public static boolean mayEdit(ServerPlayer player, LivingEntity target) {
        return player.hasPermissions(2) || (McaModularAppearanceBridge.isVillagerLike(target)
                && player.isHolding(stack -> EDITOR_ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))));
    }

    public static boolean inRange(ServerPlayer player, LivingEntity target) {
        return player.distanceToSqr(target) <= MAX_DISTANCE_SQR;
    }
}

