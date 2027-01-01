package dev.yucktheslime.tensurahearthwright.modules.social;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Owner-authoritative bridge for converted and already-existing named MCA subordinates.
 * No new NPCs, inventory copies, forced chunks, professions or artificial ownership. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class SubordinateOrders {
    private static final String ROOT="hearthwright_subordinate_orders";
    private static final String PROTECT="protect";
    private static final Map<ServerPlayer,OpenInventory> OPEN=new WeakHashMap<>();
    private record OpenInventory(LivingEntity npc, AbstractContainerMenu menu){}
    private SubordinateOrders(){}

    public static boolean authorized(ServerPlayer owner, LivingEntity npc, double range){
        return owner!=null&&npc!=null&&owner.isAlive()&&!owner.isSpectator()&&npc.isAlive()
            &&owner.level()==npc.level()&&owner.distanceToSqr(npc)<=range*range
            &&McaBridge.isMcaVillager(npc)&&McaBridge.isMcaCombatAge(npc)
            &&HumanoidSocialGate.canUseHumanoidSocial(npc)
            &&owner.getUUID().equals(TensuraSocialCallbackBridge.permanentOwner(npc))
            &&TensuraBridge.isNamedBy(npc,owner.getUUID());
    }

    // Exact MCA 7.7.36-beta.3 ABI; no static MCA dependency when optional mod is absent.
    @SuppressWarnings({"rawtypes","unchecked"})
    private static boolean move(LivingEntity npc,ServerPlayer owner,String mode){
        try{
            Object brain=npc.getClass().getMethod("getVillagerBrain").invoke(npc);
            Class<? extends Enum> type=Class.forName("net.conczin.mca.entity.ai.MoveState").asSubclass(Enum.class);
            Object state=Enum.valueOf(type,mode);
            brain.getClass().getMethod("setMoveState",type,Player.class).invoke(brain,state,owner);
            return state.equals(brain.getClass().getMethod("getMoveState").invoke(brain))
                &&(!mode.equals("FOLLOW")||McaBridge.getFollowingPlayerUuid(npc).filter(owner.getUUID()::equals).isPresent());
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }

    public static boolean order(ServerPlayer owner,LivingEntity npc,String action){
        if(!authorized(owner,npc,8)||!owner.hasLineOfSight(npc)){
            if(owner!=null)owner.displayClientMessage(Component.literal("That is not your nearby named subordinate."),true);
            return false;
        }
        var state=npc.getPersistentData().getCompound(ROOT);
        if("inventory".equals(action)){
            if(!(npc instanceof MenuProvider menu)||owner.openMenu(menu).isEmpty()){
                owner.displayClientMessage(Component.literal("The native MCA inventory could not be opened."),true);
                return false;
            }
            OPEN.put(owner,new OpenInventory(npc,owner.containerMenu));
            return true;
        }
        if(!"free".equals(action)&&hasEmployment(npc)){
            owner.displayClientMessage(Component.literal("Release the existing colony job before issuing a movement order."),true);return false;
        }
        String nativeMode=switch(action){case "follow","protect"->"FOLLOW";case "stay"->"STAY";case "free"->"MOVE";default->"";};
        if(nativeMode.isEmpty()||!move(npc,owner,nativeMode)){
            owner.displayClientMessage(Component.literal("MCA could not accept that movement order."),true);
            return false;
        }
        // Explicit order replaces previous tactical target, never the permanent owner.
        state.putString("mode",action);
        state.remove("attacker");state.remove("until");state.remove("next_attack");
        npc.getPersistentData().put(ROOT,state);
        owner.displayClientMessage(Component.literal(npc.getDisplayName().getString()+": "+action),true);
        return true;
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var node=Commands.argument("target",EntityArgument.entity());
        for(String action:new String[]{"follow","stay","protect","inventory","free"})
            node.then(Commands.literal(action).executes(c->{
                ServerPlayer owner=c.getSource().getPlayerOrException();
                Entity target=EntityArgument.getEntity(c,"target");
                return target instanceof LivingEntity npc&&order(owner,npc,action)?1:0;
            }));
        event.getDispatcher().register(Commands.literal("hearthwright").then(Commands.literal("subordinate").then(node)));
    }

    private static boolean hasEmployment(LivingEntity npc){
        for(String key:new String[]{"hearthwright_mca_colony_job","hearthwright_native_builder","hearthwright_native_miner","hearthwright_native_guard"})
            if(npc.getPersistentData().contains(key))return true;
        return false;
    }
    private static boolean activelyFollowing(ServerPlayer owner,Mob npc){
        return owner!=null&&!npc.isNoAi()&&!hasEmployment(npc)&&dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders.nativeFollower(npc,owner);
    }
    /** Real owner-assault evidence only. Never treat casual proximity as an order to kill. */
    private static boolean threat(ServerPlayer owner,LivingEntity npc,LivingEntity enemy){
        if(enemy==null||enemy==owner||enemy==npc||enemy instanceof Player||!enemy.isAlive()||enemy.level()!=owner.level()
            ||enemy instanceof OwnableEntity o&&o.getOwnerUUID()!=null
            ||enemy instanceof TamableAnimal t&&t.isTame()
            ||McaBridge.isMcaVillager(enemy)||TensuraBridge.protectedGuardTarget(enemy)
            ||TensuraSocialCallbackBridge.permanentOwner(enemy)!=null
            ||owner.isAlliedTo(enemy)||npc.isAlliedTo(enemy)||KingdomCompatBridge.areAllied(npc,enemy))return false;
        return enemy instanceof Enemy || enemy instanceof Mob m&&m.getTarget()==owner;
    }
    @SubscribeEvent public static void defend(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer owner)||!(owner.level() instanceof ServerLevel level)
            ||!(event.getSource().getEntity() instanceof LivingEntity enemy))return;
        for(Mob npc:level.getEntitiesOfClass(Mob.class,owner.getBoundingBox().inflate(20),mob->
                authorized(owner,mob,20)&&activelyFollowing(owner,mob)&&PROTECT.equals(mob.getPersistentData().getCompound(ROOT).getString("mode")))){
            if(!threat(owner,npc,enemy))continue;
            var state=npc.getPersistentData().getCompound(ROOT);
            state.putUUID("attacker",enemy.getUUID());state.putLong("until",level.getGameTime()+200);
            npc.getPersistentData().put(ROOT,state);
        }
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer owner){
            OpenInventory entry=OPEN.get(owner);
            if(entry!=null){
                if(owner.containerMenu!=entry.menu())OPEN.remove(owner);
                else if(!authorized(owner,entry.npc(),8)||!owner.hasLineOfSight(entry.npc())){owner.closeContainer();OPEN.remove(owner);}
            }
            return;
        }
        if(!(event.getEntity() instanceof Mob npc)||!(npc.level() instanceof ServerLevel level)
            ||npc.tickCount%10!=0||!npc.getPersistentData().contains(ROOT))return;
        var state=npc.getPersistentData().getCompound(ROOT);
        if(!PROTECT.equals(state.getString("mode"))||!state.hasUUID("attacker"))return;
        UUID master=TensuraSocialCallbackBridge.permanentOwner(npc);
        ServerPlayer owner=master==null?null:level.getServer().getPlayerList().getPlayer(master);
        LivingEntity enemy=level.getEntity(state.getUUID("attacker")) instanceof LivingEntity living?living:null;
        if(!authorized(owner,npc,24)||!activelyFollowing(owner,npc)||enemy==null||!npc.canAttack(enemy)||!threat(owner,npc,enemy)
            ||level.getGameTime()>=state.getLong("until")||owner.distanceToSqr(enemy)>24*24){
            state.remove("attacker");state.remove("until");state.remove("next_attack");npc.getNavigation().stop();
            npc.getPersistentData().put(ROOT,state);return;
        }
        // MCA's ordinary citizens may have no attack behavior even with a Tensura master.
        // This bounded response uses the native NPC's attributes, weapon and actual doHurtTarget.
        if(npc.distanceToSqr(enemy)>6.25||!npc.hasLineOfSight(enemy)){
            npc.getNavigation().moveTo(enemy,1.12);
        }else if(level.getGameTime()>=state.getLong("next_attack")){
            npc.getNavigation().stop();npc.swing(InteractionHand.MAIN_HAND);
            npc.doHurtTarget(enemy);state.putLong("next_attack",level.getGameTime()+20);
            npc.getPersistentData().put(ROOT,state);
        }
    }
}
