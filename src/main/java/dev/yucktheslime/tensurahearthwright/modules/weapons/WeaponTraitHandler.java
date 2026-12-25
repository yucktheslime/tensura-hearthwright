package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosRitualRules;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.Map;

public final class WeaponTraitHandler {
    private WeaponTraitHandler(){}
    private static boolean enabled(){return WeaponTraitConfig.get(WeaponTraitConfig.ENABLED)
        &&SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get();}
    private static final ClassValue<Boolean> BOSS_BAR=new ClassValue<>(){
        @Override protected Boolean computeValue(Class<?> cls){
            for(Class<?> c=cls;c!=null;c=c.getSuperclass()) for(var field:c.getDeclaredFields())
                if(BossEvent.class.isAssignableFrom(field.getType())&&!java.lang.reflect.Modifier.isStatic(field.getModifiers()))return true;
            return false;
        }
    };
    static boolean boss(LivingEntity victim){
        return victim!=null&&ChaosRitualRules.isBoss(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString(),
            victim instanceof Player,BOSS_BAR.get(victim.getClass()));
    }
    static boolean dragon(LivingEntity victim){
        return victim instanceof TrueDragonEntity||victim instanceof SecondaryDragonEntity||victim instanceof EnderDragon
            ||IafWyvernAscension.isIafWyvern(victim);
    }
    private static boolean directMelee(DamageSource source,LivingEntity attacker){
        return source.getDirectEntity()==attacker&&(source.is(DamageTypes.PLAYER_ATTACK)||source.is(DamageTypes.MOB_ATTACK)||source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
    }
    private static WeaponTraitsComponent active(ItemStack stack){
        WeaponLegendComponent l=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        return l!=null&&l.awakened()&&stack.getCount()==1?stack.get(ModDataComponents.WEAPON_TRAITS.get()):null;
    }
    private static boolean namedAlly(LivingEntity attacker,LivingEntity target){
        return attacker.level().getEntitiesOfClass(Mob.class,attacker.getBoundingBox().inflate(10),
            m->m.isAlive()&&m!=attacker&&m!=target&&m.getTarget()==target
                &&m.distanceToSqr(attacker)<=100&&TensuraBridge.isNamedBy(m,attacker.getUUID()))
            .stream().findFirst().isPresent();
    }
    /** Called before the legendary snapshot is persisted, so lost/recovered items retain exact new traits. */
    static void onLegendKill(LivingEntity holder,ItemStack weapon,WeaponLegendComponent legend,
                             LivingEntity victim,boolean awakening,boolean wasDirectMelee){
        if(!enabled()||holder.level().isClientSide||victim==null||victim instanceof Player||!legend.awakened()
            ||weapon.getCount()!=1||!wasDirectMelee)return;
        WeaponTraitsComponent before=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        Map<String,Integer> traits=WeaponTraitRules.advance(before.traits(),legend.legendId(),legend.kills(),
            SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get(),awakening||before.traits().isEmpty(),
            dragon(victim),boss(victim),WeaponTraitCompat.hostility(victim),WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION));
        int levels=traits.values().stream().mapToInt(Integer::intValue).sum();
        if(!traits.isEmpty())weapon.set(ModDataComponents.WEAPON_TRAITS.get(),
            new WeaponTraitsComponent(traits,before.magicules(),Math.max(before.capacity(),WeaponTraitRules.capacity(levels))));
        int soul=before.level("soul_drinker");
        if(soul>0){
            double victimEnergy=TensuraBridge.getMagicules(victim).orElse(0);
            if(Double.isFinite(victimEnergy)&&victimEnergy>0)
                TensuraBridge.restoreMagicules(holder,Math.min(25d*soul,victimEnergy*.02*soul));
        }
        int speed=before.level("bloodrush");
        if(speed>0)holder.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60+20*speed,Math.min(2,(speed-1)/2)));
    }
    /** Amount is changed once in the existing melee hit, not via a nested extra hurt call. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event){
        LivingEntity victim=event.getEntity();
        if(!enabled()||victim.level().isClientSide||!(event.getSource().getEntity() instanceof LivingEntity holder)
            ||!directMelee(event.getSource(),holder)||holder==victim||holder.isAlliedTo(victim)
            ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0)return;
        ItemStack weapon=holder.getMainHandItem();WeaponTraitsComponent c=active(weapon);if(c==null)return;
        boolean ally=c.level("oathbound")>0&&namedAlly(holder,victim);
        int elemental=c.level("elemental_edge");
        double cost=25d*elemental;
        boolean paid=false;
        double cap=WeaponTraitCompat.affixed(weapon)?Math.min(WeaponTraitConfig.AFFIX_CAP.get(),WeaponTraitConfig.DAMAGE_CAP.get()):WeaponTraitConfig.DAMAGE_CAP.get();
        boolean dragon=dragon(victim), boss=boss(victim);
        double hp=holder.getHealth()/Math.max(1f,holder.getMaxHealth());
        double freeBonus=WeaponTraitRules.damageBonus(c.traits(),dragon,boss,ally,hp,false,cap);
        double chargedBonus=WeaponTraitRules.damageBonus(c.traits(),dragon,boss,ally,hp,true,cap);
        // Pay only when the elemental edge really improves damage over free traits.
        if(elemental>0&&chargedBonus>freeBonus){
            if(c.magicules()>=cost){weapon.set(ModDataComponents.WEAPON_TRAITS.get(),c.store(c.magicules()-cost));paid=true;}
            else if(TensuraBridge.spendMagicules(holder,cost))paid=true;
        }
        double bonus=paid?chargedBonus:freeBonus;
        event.setNewDamage((float)Math.min(Float.MAX_VALUE,event.getNewDamage()*(1+bonus)));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onShield(LivingShieldBlockEvent event){
        LivingEntity defender=event.getEntity();
        if(!enabled()||defender.level().isClientSide||!event.getBlocked()
            ||!(event.getDamageSource().getEntity() instanceof LivingEntity holder)||!directMelee(event.getDamageSource(),holder)
            ||holder.isAlliedTo(defender)||event.getBlockedDamage()<=0)return;
        WeaponTraitsComponent c=active(holder.getMainHandItem());if(c==null)return;
        int guard=c.level("guard_breaker");
        if(guard>0&&event.getOriginalBlockedDamage()>=Math.max(4,12-guard*1.5)){
            if(defender instanceof Player player)player.disableShield();else defender.stopUsingItem();
        }
    }
    /** Explicit, reversible one-way infusion from the native magicule pool; no client claim of charge. */
    @SubscribeEvent
    public static void onInfuse(PlayerInteractEvent.RightClickItem event){
        if(!enabled()||!WeaponTraitConfig.get(WeaponTraitConfig.INFUSION)||event.getHand()!=InteractionHand.MAIN_HAND
            ||!(event.getEntity() instanceof ServerPlayer player)||!player.isShiftKeyDown()
            ||!player.getOffhandItem().isEmpty())return;
        ItemStack weapon=event.getItemStack();WeaponTraitsComponent c=active(weapon);
        if(c==null||c.level("elemental_edge")==0||player.getCooldowns().isOnCooldown(weapon.getItem()))return;
        double amount=WeaponTraitRules.chargeAmount(c.magicules(),c.capacity(),
            TensuraBridge.getMagicules(player).orElse(0),WeaponTraitConfig.TRANSFER.get());
        if(amount<=0||!TensuraBridge.spendMagicules(player,amount))return;
        weapon.set(ModDataComponents.WEAPON_TRAITS.get(),c.store(c.magicules()+amount));
        player.getCooldowns().addCooldown(weapon.getItem(),20);
        player.displayClientMessage(Component.literal("Infused "+(long)amount+" magicules into "+weapon.getHoverName().getString()),true);
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
    }
    static boolean isDirectMelee(DamageSource source,LivingEntity attacker){return directMelee(source,attacker);}
}
