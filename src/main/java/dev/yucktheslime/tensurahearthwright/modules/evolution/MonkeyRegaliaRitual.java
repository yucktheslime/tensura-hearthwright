package dev.yucktheslime.tensurahearthwright.modules.evolution;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.item.MonkeyKingCrownItem;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Explicit owner-authorized gifts, not normal MCA gift-menu interception. Native
 * crown/staff equipment slots must truly contain the items; no command/packet XP injection,
 * fake boss kills, fake player statistics, extra staff, or equipment overwrite. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class MonkeyRegaliaRitual {
    private MonkeyRegaliaRitual(){}
    public static final ResourceLocation STAFF=ResourceLocation.fromNamespaceAndPath("mortal_cultivation","ruyi_jingu_bang");
    public static boolean staff(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&STAFF.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
    public static boolean equipped(LivingEntity npc){
        return npc!=null&&MonkeyKingCrownItem.is(npc.getItemBySlot(EquipmentSlot.HEAD))
            &&staff(npc.getItemBySlot(EquipmentSlot.MAINHAND));
    }
    /** Called by server-owned interaction only; never advances arbitrary players or pets. */
    static boolean authorized(ServerPlayer owner,LivingEntity npc){
        return owner!=null&&npc instanceof Mob&&npc.isAlive()&&!npc.level().isClientSide&&owner.isAlive()&&!owner.isSpectator()
            &&owner.level()==npc.level()&&owner.distanceToSqr(npc)<=36d&&McaBridge.isMcaVillagerAdult(npc)
            &&TensuraBridge.isNamedBy(npc,owner.getUUID());
    }
    private static boolean offer(PlayerInteractEvent event){
        return event.getHand()==InteractionHand.MAIN_HAND&&event.getEntity().isShiftKeyDown()
            &&(MonkeyKingCrownItem.is(event.getItemStack())||staff(event.getItemStack()));
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void giftAt(PlayerInteractEvent.EntityInteractSpecific event){
        if(offer(event)&&event.getTarget() instanceof LivingEntity npc&&handle(event,npc)){
            event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void gift(PlayerInteractEvent.EntityInteract event){
        if(offer(event)&&event.getTarget() instanceof LivingEntity npc&&handle(event,npc)){
            event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    private static boolean handle(PlayerInteractEvent event,LivingEntity npc){
        // Leave non-monkey MCA actors and non-sneaking native menu/gift interactions untouched.
        if(!McaBridge.isMcaVillager(npc)||!MonkeyRegaliaPolicy.monkey(VillagerRaceChange.current(npc)))return false;
        if(!(event.getEntity() instanceof ServerPlayer player))return true;
        if(!authorized(player,npc)){
            message(player,"Only the nearby adult monkey's magical namer can bestow the regalia.");return true;
        }
        String visual=VillagerRaceChange.current(npc);
        if(!NativeNpcEvolution.initialize(npc,visual)||!visual.equals(NativeNpcEvolution.current(npc))){
            message(player,"This monkey's native race is unavailable or mismatched. No item transferred.");return true;
        }
        ItemStack offered=event.getItemStack();
        EquipmentSlot slot=MonkeyKingCrownItem.is(offered)?EquipmentSlot.HEAD:EquipmentSlot.MAINHAND;
        ItemStack old=npc.getItemBySlot(slot);
        if(!old.isEmpty()){
            // Already complete via the actual equipment inventory? A deliberate gift-click
            // may consecrate the existing set without eating another copy.
            if(equipped(npc)){consecrate(player,npc);return true;}
            message(player,"That equipment slot is occupied. Clear it in MCA's inventory before gifting the regalia.");return true;
        }
        ItemStack single=offered.copyWithCount(1);
        npc.setItemSlot(slot,single);
        ItemStack received=npc.getItemBySlot(slot);
        if(received.getCount()!=1||!ItemStack.isSameItemSameComponents(received,single)){
            message(player,"MCA declined that equipment slot. No item transferred.");return true;
        }
        if(npc instanceof Mob mob)mob.setGuaranteedDrop(slot);
        if(!player.hasInfiniteMaterials())offered.shrink(1);
        if(equipped(npc))consecrate(player,npc);
        else message(player,"Regalia gifted. Equip the other piece to invoke the Monkey King's rite.");
        return true;
    }
    private static void consecrate(ServerPlayer player,LivingEntity npc){
        String from=NativeNpcEvolution.current(npc),next=MonkeyRegaliaPolicy.ritualTarget(from);
        if(next.isEmpty()){
            message(player,"Both pieces equipped. This monkey's current lineage will not be downgraded or replaced.");return;
        }
        var uuid=npc.getUUID();
        // Native ManasCore evolution runs the cancellable SET_RACE event, preserves prior
        // race-instance serialization, reapplies native attributes/intrinsic abilities, and
        // does not teleport a non-player. This distinct gear rite intentionally supplies
        // an alternative to player-only EP/achievement requirements; nothing fakes them.
        if(!NativeNpcEvolution.evolveByRegalia(npc,player,next)
                ||!uuid.equals(npc.getUUID())||npc.isRemoved()){
            message(player,"The native race rite was declined. Your gifted equipment remains with the same monkey.");return;
        }
        VillagerRaceChange.evolveAppearance(npc,next);
        message(player,npc.getDisplayName().getString()+" has received the Monkey King's regalia and awakened as Sun Wukong!");
    }
    private static void message(ServerPlayer player,String text){
        player.displayClientMessage(Component.literal(text),true);
    }
}
