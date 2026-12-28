package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Reuses actual StoryTalk UI and authenticated answer transport. No fake archive item delivery. */
public final class CrossReverieChoice {
    private CrossReverieChoice(){}
    private static final String PREFIX="cross_reverie:";
    private static final Map<ServerPlayer,Session> OPEN=new WeakHashMap<>();
    private record Session(String token,long expiry,boolean protect,net.minecraft.server.level.ServerLevel level){}
    static boolean protectedNow(ServerPlayer p){
        var session=OPEN.get(p);
        return session!=null&&session.protect()&&session.level()==p.serverLevel()&&p.level().getGameTime()<=session.expiry();
    }
    static void open(ServerPlayer p){
        var data=CrossReverieSavedData.get(p);
        var current=data.progress(p.getUUID());
        if(current.isEmpty()||!current.get().ownsFacade()||p.isCreative()||p.isSpectator())return;
        var state=current.get();
        if(!state.canChoose()){
            p.displayClientMessage(Component.literal("Demon Lord from Another World: "+state.route()+"; tier "+state.tier()+". Archive inventory is not connected yet."),true);
            return;
        }
        Session old=OPEN.get(p);
        long now=p.level().getGameTime();
        Session session=old!=null&&old.level()==p.serverLevel()&&old.expiry()>=now?old:new Session(PREFIX+UUID.randomUUID(),now+600,data.reserveChoiceProtection(p.getUUID()),p.serverLevel());
        OPEN.put(p,session);
        PacketDistributor.sendToPlayer(p,new StoryTalkPayload(session.token(),"choose",-1,Component.literal("Demon Lord from Another World"),
            Component.literal("One permanent path. Crown unlocks common equipment and anime pages at once; Reclaim earns them through EP, genuine bosses and exploration, and reserves two later verified manga abilities. Your first skill remains yours. Archive item retrieval is not connected in this candidate."),
            List.of(new StoryTalkPayload.Answer("instant",Component.literal("Crown of the False King"),Component.literal("Immediate common entitlements. No later exclusive pages.")),
                new StoryTalkPayload.Answer("earned",Component.literal("Reclaim the Throne"),Component.literal("Five earned tiers; two later reserved manga pages.")))));
    }
    public static boolean answer(ServerPlayer p,String story,String answer){
        if(!story.startsWith(PREFIX))return false;
        Session session=OPEN.get(p);
        if(session==null||!session.token().equals(story))return true;
        OPEN.remove(p);
        if(session.level()==p.serverLevel()&&p.level().getGameTime()<=session.expiry()&&!p.isCreative()&&!p.isSpectator()&&p.isAlive()){
            Route choice=switch(answer){case "instant"->Route.INSTANT;case "earned"->Route.EARNED;default->Route.UNCHOSEN;};
            if(choice!=Route.UNCHOSEN&&CrossReverieSavedData.get(p).update(p.getUUID(),state->state.choose(choice)))
                p.sendSystemMessage(Component.literal("Permanent path chosen: "+choice+". Totally Not a Fraud retained."));
        }
        PacketDistributor.sendToPlayer(p,StoryTalkPayload.CLOSE);return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void onHurt(LivingIncomingDamageEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&protectedNow(p)&&!BossYield.absolute(event.getSource())
            ||event.getSource().getEntity() instanceof ServerPlayer by&&protectedNow(by))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void pre(LivingDamageEvent.Pre event){
        if(event.getEntity() instanceof ServerPlayer p&&protectedNow(p)&&!BossYield.absolute(event.getSource()))event.setNewDamage(0);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&protectedNow(p)&&!BossYield.absolute(event.getSource())){
            event.setCanceled(true);p.setHealth(Math.max(p.getHealth(),p.getMaxHealth()*0.3f));
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void noAttack(AttackEntityEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&protectedNow(p))event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer p){
            var s=OPEN.get(p);if(s!=null&&(s.level()!=p.serverLevel()||p.level().getGameTime()>s.expiry()))OPEN.remove(p);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p)OPEN.remove(p);
    }
}
