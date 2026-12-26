package dev.yucktheslime.tensurahearthwright.modules.dragon.look;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import dev.yucktheslime.tensurahearthwright.network.DragonLookPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The look of a dragon in human form, ours or Ice and Fire's. Anyone may change it with MCA's villager editor; its owner, and whoever runs the server, also by talking to it. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonLookHandler {
    private static final ResourceLocation EDITOR = ResourceLocation.fromNamespaceAndPath("mca", "villager_editor");
    private static final double REACH = 10;

    private DragonLookHandler() {}

    /** The dragon in human form behind this entity, or null. */
    public static LivingEntity person(net.minecraft.world.entity.Entity e) {
        if (e == null) return null;
        return e instanceof TrueDragonEntity dragon ? (dragon.isHumanoidForm() ? dragon : null) : IafPerson.person(e);
    }

    static boolean isEditor(ItemStack stack) {
        return !stack.isEmpty() && EDITOR.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    static boolean holdsEditor(Player player) {
        return isEditor(player.getItemInHand(InteractionHand.MAIN_HAND)) || isEditor(player.getItemInHand(InteractionHand.OFF_HAND));
    }

    /** Runs before the dragon's own right-click, so the editor never triggers the pact or riding. In dragon form nothing changes. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!isEditor(event.getItemStack())) return;
        LivingEntity dragon = person(event.getTarget());
        if (dragon == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new DragonLookPayload(dragon.getId(), DragonLookChoice.read(dragon), true));
        }
    }

    /** Its bonded player, or an operator. */
    public static boolean trusted(ServerPlayer player, LivingEntity dragon) {
        return player.hasPermissions(2) || player.isCreative() || player.getUUID().equals(dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.owner(dragon));
    }

    public static void open(ServerPlayer player, LivingEntity dragon) {
        PacketDistributor.sendToPlayer(player, new DragonLookPayload(dragon.getId(), DragonLookChoice.read(dragon), true));
    }

    /** A client asked for a look. Everything is checked again here. */
    public static void request(ServerPlayer player, int id, DragonLookChoice choice) {
        LivingEntity dragon = person(player.level().getEntity(id));
        if (dragon == null || !dragon.isAlive()) return;
        if (!player.isAlive() || player.isSpectator() || !(holdsEditor(player) || trusted(player, dragon)) || player.distanceToSqr(dragon) > REACH * REACH) return;
        if (choice != null && !choice.valid()) return;
        DragonLookChoice.write(dragon, choice);
        PacketDistributor.sendToPlayersTrackingEntity(dragon, new DragonLookPayload(id, choice, false));
    }

    /** Players who come near later see the look too. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if ((event.getTarget() instanceof TrueDragonEntity || IafPerson.is(event.getTarget())) && event.getEntity() instanceof ServerPlayer player) {
            var dragon = event.getTarget();
            DragonLookChoice c = DragonLookChoice.read(dragon);
            if (c != null) PacketDistributor.sendToPlayer(player, new DragonLookPayload(dragon.getId(), c, false));
        }
    }
}
