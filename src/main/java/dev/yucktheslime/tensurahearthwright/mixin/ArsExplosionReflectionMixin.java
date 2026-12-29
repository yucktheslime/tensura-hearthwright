package dev.yucktheslime.tensurahearthwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Exact Ars Nouveau 5.14.0 Explosion glyph implementation, not vanilla Explosion.
 * The native effect supplies the real shooter in this constructor. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.util.ANExplosion",remap=false)
public abstract class ArsExplosionReflectionMixin {
    @Unique private Entity hearthwright$arsOriginalCaster;
    @Unique private boolean hearthwright$arsNativeSource;
    @Unique private ServerPlayer hearthwright$arsWardTarget;

    @Inject(method="<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Explosion$BlockInteraction;D)V",at=@At("RETURN"),require=1,remap=false)
    private void hearthwright$arsRememberCaster(Level level,Entity caster,DamageSource suppliedSource,
            ExplosionDamageCalculator calculator,double x,double y,double z,float radius,boolean fire,
            Explosion.BlockInteraction interaction,double amp,CallbackInfo ci){
        hearthwright$arsOriginalCaster=caster;
        // EffectExplosion.onResolve passes null custom source. A foreign caller supplying
        // a special damage source to this utility must retain its own semantics.
        hearthwright$arsNativeSource=suppliedSource==null;
    }

    @WrapOperation(method="explode()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1,remap=false)
    private boolean hearthwright$arsWardDamage(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        // Native loop executes hurt, server motion, client motion map insert per actor.
        // Remember only the current actor whose ward actually applied.
        hearthwright$arsWardTarget=null;
        if(hearthwright$arsNativeSource&&target instanceof ServerPlayer holder
            &&CrossReverieReflection.arsExplosionDamage(target,hearthwright$arsOriginalCaster,source,amount,(Explosion)(Object)this)){
            hearthwright$arsWardTarget=holder;
            return false;
        }
        return original.call(target,source,amount);
    }

    @WrapOperation(method="explode()V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"),require=1,remap=false)
    private void hearthwright$arsWardMotion(Entity target,Vec3 motion,Operation<Void> original){
        if(target!=hearthwright$arsWardTarget)original.call(target,motion);
    }

    @WrapOperation(method="explode()V",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1,remap=false)
    private Object hearthwright$arsWardClientMotion(Map<?,?> map,Object key,Object motion,Operation<Object> original){
        if(hearthwright$arsWardTarget!=null&&key==hearthwright$arsWardTarget){
            // hitPlayers stores the native vector before resistance. If included,
            // EffectExplosion will put it in ClientboundExplodePacket and move the wearer.
            if(motion instanceof Vec3 raw)CrossReverieReflection.arsExplosionImpulse(
                hearthwright$arsWardTarget,hearthwright$arsOriginalCaster,raw,(Explosion)(Object)this);
            hearthwright$arsWardTarget=null;
            // No packet motion for warded wearer; all normal map insertions unchanged.
            return null;
        }
        return original.call(map,key,motion);
    }
}
