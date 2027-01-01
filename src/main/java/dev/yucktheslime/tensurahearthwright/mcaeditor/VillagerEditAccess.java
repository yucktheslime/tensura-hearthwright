package dev.yucktheslime.tensurahearthwright.mcaeditor;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Who may change a villager's looks. Server side, and safe without MCA: the item is looked up by id. */
public final class VillagerEditAccess {
    private static final ResourceLocation EDITOR_ITEM = ResourceLocation.fromNamespaceAndPath("mca", "villager_editor");
    /** Longer than normal reach, because the villager keeps walking while the editor is open. */
    private static final double MAX_DISTANCE_SQR = 16.0 * 16.0;

    private VillagerEditAccess() {
    }

    /** The one tool that changes how others look. */
    public static boolean holdsEditor(Player player) {
        return player.isHolding(stack -> EDITOR_ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }

    /** Nobody changes somebody else without MCA's Villager Editor in hand, not even an operator. Other players only an operator. */
    public static boolean mayEdit(ServerPlayer player, LivingEntity target) {
        return holdsEditor(player) && (player.hasPermissions(2) || McaModularAppearanceBridge.isVillagerLike(target));
    }

    public static boolean inRange(ServerPlayer player, LivingEntity target) {
        return player.distanceToSqr(target) <= MAX_DISTANCE_SQR;
    }
}

