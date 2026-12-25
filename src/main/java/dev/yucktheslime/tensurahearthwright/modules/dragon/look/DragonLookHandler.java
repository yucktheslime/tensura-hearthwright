package dev.yucktheslime.tensurahearthwright.modules.dragon.look;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.network.DragonLookPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** MCA's villager editor also works on a True Dragon in human form. Anyone holding one may use it; no bond is needed. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonLookHandler {
    private static final ResourceLocation EDITOR = ResourceLocation.fromNamespaceAndPath("mca", "villager_editor");
    private static final double REACH = 10;

    private DragonLookHandler() {}

    static boolean isEditor(ItemStack stack) {
        return !stack.isEmpty() && EDITOR.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    static boolean holdsEditor(Player player) {
        return isEditor(player.getItemInHand(InteractionHand.MAIN_HAND)) || isEditor(player.getItemInHand(InteractionHand.OFF_HAND));
    }

    /** Runs before the dragon's own right-click, so the editor never triggers the pact or riding. In dragon form nothing changes. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof TrueDragonEntity dragon) || !dragon.isHumanoidForm() || !isEditor(event.getItemStack())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new DragonLookPayload(dragon.getId(), DragonLookChoice.read(dragon), true));
        }
    }

    /** A client asked for a look. Everything is checked again here. */
    public static void request(ServerPlayer player, int id, DragonLookChoice choice) {
        if (!(player.level().getEntity(id) instanceof TrueDragonEntity dragon) || !dragon.isAlive() || !dragon.isHumanoidForm()) return;
        if (!player.isAlive() || player.isSpectator() || !holdsEditor(player) || player.distanceToSqr(dragon) > REACH * REACH) return;
        if (choice != null && !choice.valid()) return;
        DragonLookChoice.write(dragon, choice);
        PacketDistributor.sendToPlayersTrackingEntity(dragon, new DragonLookPayload(id, choice, false));
    }

    /** Players who come near later see the look too. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof TrueDragonEntity dragon && event.getEntity() instanceof ServerPlayer player) {
            DragonLookChoice c = DragonLookChoice.read(dragon);
            if (c != null) PacketDistributor.sendToPlayer(player, new DragonLookPayload(dragon.getId(), c, false));
        }
    }
}
