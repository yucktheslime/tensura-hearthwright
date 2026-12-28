package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One server-side crosshair selection grants persistent support to the recipient's actual UUID. */
public final class BackgroundSupport {
    private BackgroundSupport(){}
    private static final double REACH=12;
    private static final Set<LivingEntity> APPLIED=Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
    private record AbsorptionProbe(DamageSource source,float before,long tick){}
    private static final Map<ServerPlayer,AbsorptionProbe> ABSORPTION=Collections.synchronizedMap(new WeakHashMap<>());
    private static ShadowOwnership grants(ServerLevel level){return ShadowOwnership.get(level);}
    private static final ResourceLocation SPEED=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","background_support_speed"),
        STRENGTH=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","background_support_strength");

    public static boolean canGrant(ServerPlayer p) {
        var s=ShadowSlime.of(p);
        return SuperPatchConfig.SHADOW_SLIME.get() && ShadowSlime.owner(p)
            && TensuraBridge.isSlimeRace(p) && s.color()==ShadowRules.BLACK
            && !s.choosing() && p.isAlive() && !p.isSpectator();
    }

    public static boolean select(ServerPlayer p) {
        if (!canGrant(p)) { p.displayClientMessage(ShadowSlime.text("support.denied"),true); return false; }
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(REACH));
        var wall=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(wall.getType()!=HitResult.Type.MISS) end=wall.getLocation();
        var hit=ProjectileUtil.getEntityHitResult(p.level(),p,eye,end,new AABB(eye,end).inflate(1),
            e -> e instanceof LivingEntity living && living!=p && living.isAlive() && !living.isSpectator() && living.isPickable(),0.15f);
        if(hit==null || !(hit.getEntity() instanceof LivingEntity target)
            || wall.getType()!=HitResult.Type.MISS && hit.getLocation().distanceToSqr(eye)>=wall.getLocation().distanceToSqr(eye)) {
            p.displayClientMessage(ShadowSlime.text("support.aim"),true); return false;
        }
        if(!ShadowOwnership.get(p).grant(p.getUUID(),target.getUUID()))return false;
        APPLIED.add(target);
        modifiers(target,true);
        p.displayClientMessage(ShadowSlime.text("support.granted",target.getDisplayName()),true);
        return true;
    }
    /** Namespaced transient modifiers avoid replacing or deleting potion effects from other sources. */
    private static void modifiers(LivingEntity e, boolean enabled) {
        SlimeForm.put(e.getAttribute(Attributes.MOVEMENT_SPEED),SPEED,enabled && !e.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)?0.2:0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        SlimeForm.put(e.getAttribute(Attributes.ATTACK_DAMAGE),STRENGTH,enabled && !e.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)?3:0,AttributeModifier.Operation.ADD_VALUE);
    }
    public static void tick(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || e.tickCount%10!=0) return;
        boolean active=SuperPatchConfig.SHADOW_SLIME.get() && grants(level).supports(e.getUUID()) && e.isAlive() && !e.isSpectator();
        if(active) { APPLIED.add(e); modifiers(e,true); }
        else if(APPLIED.remove(e)) modifiers(e,false);
        // Equivalent to the previous Regeneration I cadence without replacing/removing external potion effects.
        if(active && e.tickCount%50==0 && e.getHealth()<e.getMaxHealth() && !e.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)) e.heal(1f);
    }
    /** Pre takes the absorption snapshot after normal protection stages, before absorption is debited.
     * Post reports actual remaining health damage. An absorbed hit still counts when its own
     * matched source reduced golden hearts; canceled/no-damage hits do not auto-revoke.
     */
    public static void beforeSettledHit(ServerPlayer victim,DamageSource source,float damage) {
        ABSORPTION.remove(victim);
        if(damage>0 && source.getEntity() instanceof LivingEntity attacker
            && grants(victim.serverLevel()).owns(victim.getUUID())
            && grants(victim.serverLevel()).supports(attacker.getUUID()))
            ABSORPTION.put(victim,new AbsorptionProbe(source,victim.getAbsorptionAmount(),victim.level().getGameTime()));
    }
    public static void afterSettledHit(ServerPlayer victim,DamageSource source,float damage) {
        var probe=ABSORPTION.remove(victim);
        boolean absorbed=probe!=null && probe.source()==source && probe.tick()==victim.level().getGameTime()
            && victim.getAbsorptionAmount()<probe.before();
        if((damage>0 || absorbed) && source.getEntity() instanceof LivingEntity attacker) hitOwner(victim,attacker);
    }
    private static void hitOwner(ServerPlayer victim, LivingEntity attacker) {
        if (attacker==victim || attacker.level()!=victim.level()) return;
        var grants=ShadowOwnership.get(victim);
        if (!grants.owns(victim.getUUID()) || !grants.supports(attacker.getUUID())) return;
        grants.revoke(victim.getUUID(),attacker.getUUID());
        APPLIED.remove(attacker);
        modifiers(attacker,false);
        victim.displayClientMessage(ShadowSlime.text("support.revoked",attacker.getDisplayName()),true);
    }
}
