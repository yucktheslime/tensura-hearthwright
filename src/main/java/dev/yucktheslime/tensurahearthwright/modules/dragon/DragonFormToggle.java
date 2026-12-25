package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The owner of a True Dragon sneaks and right-clicks it with an empty hand to change its form, both ways. The first change to a person still
 * needs the vessel or a dragon that shapes itself: DragonHumanizationService decides that, along with owner, trust and range.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonFormToggle {
    private DragonFormToggle() {}

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        var target = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
        if (!(target instanceof TrueDragonEntity dragon) || !event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        boolean toHuman = !dragon.isHumanoidForm();
        // Not the owner, or it hasn't learned to be a person: leave the click to the pact system.
        if (!DragonHumanizationService.canPerformRitual(dragon, player) || (toHuman && !DragonHumanizationService.mayEnterHumanoid(dragon))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (dragon.isVehicle() || dragon.isPassenger()) { say(player, "Get off first.", false); return; }
        if (!toHuman && !hasRoom((ServerLevel) dragon.level(), dragon)) { say(player, "It needs more open space to turn back.", false); return; }
        var result = DragonHumanizationService.requestForm(dragon, player, toHuman);
        if (result.success()) dragon.setActiveClip(toHuman ? "dragon_to_humanoid_transform" : "humanoid_to_dragon_transform", 45);
        say(player, !result.success() ? "It stays as it is." : toHuman ? "It takes human form." : "It returns to its dragon form.", result.success());
    }

    /** Most of the dragon's own space has to be free, or it would be stuck in a wall. */
    public static boolean hasRoom(ServerLevel level, TrueDragonEntity d) {
        var size = d.getType().getDimensions();
        double w = size.width() * d.getVisualScale() * 0.35, h = size.height() * d.getVisualScale() * 0.7;
        return level.noCollision(d, new AABB(d.getX() - w, d.getY() + 0.1, d.getZ() - w, d.getX() + w, d.getY() + h, d.getZ() + w));
    }

    private static void say(ServerPlayer player, String text, boolean good) {
        player.displayClientMessage(Component.literal("[Hearthwright] " + text).withStyle(good ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
    }
}
