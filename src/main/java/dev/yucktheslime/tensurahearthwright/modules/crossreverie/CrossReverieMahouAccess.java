package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.lang.reflect.Method;
import java.util.UUID;

/** Optional exact Mahou Tsukai 1.36.32 native caster bridge, not integration-tested. */
public final class CrossReverieMahouAccess {
    private static Method lightningCaster,beamCaster;
    private CrossReverieMahouAccess(){}
    public static boolean reflect(Entity spell,Entity target,DamageSource source,float amount,boolean beam){
        if(!(target instanceof ServerPlayer holder)||!(spell.level() instanceof ServerLevel level)
            ||!CrossReverieReflection.equipped(holder))return false;
        try {
            Entity caster;
            if(beam){
                if(beamCaster==null)beamCaster=spell.getClass().getMethod("getCasterUUID");
                Object id=beamCaster.invoke(spell);
                if(!(id instanceof UUID uuid))return false;
                caster=level.getEntity(uuid);
            }else{
                if(lightningCaster==null)lightningCaster=spell.getClass().getMethod("getCasterId");
                Object id=lightningCaster.invoke(spell);
                if(!(id instanceof Integer number)||number<0)return false;
                caster=level.getEntity(number);
            }
            // Parent must expose this package-private explicit gate using existing
            // returnDamage(holder,caster,source,amount,null,true).
            return caster instanceof LivingEntity living
                && CrossReverieReflection.explicitMagicDamage(holder,living,source,amount);
        }catch(ReflectiveOperationException|LinkageError|IllegalArgumentException ex){return false;}
    }
}
