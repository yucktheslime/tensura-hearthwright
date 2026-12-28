package dev.yucktheslime.tensurahearthwright.modules.awareness;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.api.WorldAwareness;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import java.util.*;

/** Small actual NPC-local witness memory. Only witnessed events, no global gossip or private identities. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class WitnessMemory {
    private WitnessMemory(){}
    private static final String KEY="hearthwright_witness_v1";
    private static final Map<ServerLevel,long[]> LIMITS=new WeakHashMap<>();
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event){
        LivingEntity victim=event.getEntity();
        if(!(victim.level() instanceof ServerLevel level)||(!(victim instanceof Enemy)&&!McaBridge.isMcaVillager(victim)))return;
        if(victim.isInvisible())return;
        record(level,victim,null,"I saw a "+WorldAwareness.entityLabel(victim)+" defeated nearby.");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hurt(LivingDamageEvent.Post event){
        LivingEntity victim=event.getEntity();
        if(!(victim.level() instanceof ServerLevel level)||event.getNewDamage()<=0||!(victim instanceof Player||McaBridge.isMcaVillager(victim))
            ||!(event.getSource().getEntity() instanceof LivingEntity attacker)||!(attacker instanceof Enemy)||attacker.isInvisible()||victim.isInvisible())return;
        record(level,victim,attacker,"I saw a "+WorldAwareness.entityLabel(attacker)+" attack nearby.");
    }
    private static void record(ServerLevel level,LivingEntity focus,LivingEntity attacker,String line){
        if(!level.getServer().isSameThread())return;
        long now=level.getGameTime();long[] limit=LIMITS.computeIfAbsent(level,l->new long[2]);
        if(limit[0]!=now){limit[0]=now;limit[1]=0;}
        if(limit[1]++>=2)return;
        var observers=level.getEntitiesOfClass(LivingEntity.class,focus.getBoundingBox().inflate(20,10,20),
            e->e!=focus&&e.distanceToSqr(focus)<=20*20&&McaBridge.isMcaVillager(e)&&e.isAlive());
        observers.sort(Comparator.comparingDouble(focus::distanceToSqr));
        int checks=0,wrote=0;
        for(LivingEntity observer:observers){
            if(++checks>12||wrote>=6)break;
            if(!WorldAwareness.mayTalk(observer)||!observer.hasLineOfSight(focus)||attacker!=null&&(observer.distanceToSqr(attacker)>24*24||!observer.hasLineOfSight(attacker)))continue;
            var old=observer.getPersistentData().getCompound(KEY);
            if(old.getString("line").equals(line)&&now-old.getLong("time")<=200)continue;
            CompoundTag fact=new CompoundTag();fact.putString("line",line);fact.putLong("time",now);
            observer.getPersistentData().put(KEY,fact);wrote++;
        }
    }
    public static String last(LivingEntity observer,long now){
        var fact=observer.getPersistentData().getCompound(KEY);
        long elapsed=now-fact.getLong("time");
        if(elapsed<0||elapsed>24000)return "";
        String line=fact.getString("line");
        return line.length()>100?"":line;
    }
}
