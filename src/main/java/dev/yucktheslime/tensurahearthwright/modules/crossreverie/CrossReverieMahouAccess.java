package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Exact optional Mahou Tsukai 1.36.32 native caster bridge. */
public final class CrossReverieMahouAccess {
    private static Method beamCaster;
    // Native Zap entities are short-lived. Store exact paying actor identity from the
    // only native true-Zap construction call; never guess from an intermediary.
    private static final Map<Entity,UUID> ZAP_PAYERS=new WeakHashMap<>();
    private CrossReverieMahouAccess(){}

    public static void noteZapPayer(Entity nativeZap,Player payer){
        if(nativeZap.level() instanceof ServerLevel&&payer!=null&&payer.level()==nativeZap.level())
            ZAP_PAYERS.put(nativeZap,payer.getUUID());
    }

    public static LivingEntity zapPayer(Entity spell){
        if(!(spell.level() instanceof ServerLevel level))return null;
        UUID owner=ZAP_PAYERS.get(spell);
        if(owner==null)return null;
        Entity entity=level.getEntity(owner);
        // The native paying parameter is a Player, not the previous struck entity.
        return entity instanceof ServerPlayer payer&&!(payer instanceof FakePlayer)
            &&payer.isAlive()&&!payer.isRemoved()?payer:null;
    }

    public static boolean wardZap(Entity nativeZap,LivingEntity target,float amount){
        if(!(target instanceof ServerPlayer holder)||!(nativeZap.level() instanceof ServerLevel)
            ||!CrossReverieReflection.equipped(holder))return false;
        LivingEntity payer=zapPayer(nativeZap);
        if(payer!=null&&payer!=holder)
            CrossReverieReflection.explicitMagicDamage(holder,payer,target.damageSources().magic(),amount);
        // Source-less native Zap with unavailable payer is absorbed, never returned to the intermediary.
        return true;
    }

    public static LivingEntity reflectedZapStatusTarget(Entity spell,LivingEntity target){
        if(!(target instanceof ServerPlayer holder)||!CrossReverieReflection.equipped(holder))return null;
        LivingEntity payer=zapPayer(spell);
        return payer!=holder?payer:null;
    }

    /** Exact eligible Drain Life boundary hit; absorb if payer is unavailable. */
    public static boolean wardDrainLife(LivingEntity target,float amount,LivingEntity nativeCaster){
        if(!(target instanceof ServerPlayer holder)||!CrossReverieReflection.equipped(holder))return false;
        if(nativeCaster instanceof ServerPlayer payer&&!(payer instanceof FakePlayer)
            &&payer!=holder&&payer.level()==holder.level()&&payer.isAlive()&&!payer.isRemoved())
            CrossReverieReflection.explicitMagicDamage(holder,payer,target.damageSources().magic(),amount);
        return true;
    }

    public static boolean reflectFocused(Entity spell,LivingEntity target,LivingEntity actualCaster,DamageSource source,float amount){
        if(!(target instanceof ServerPlayer holder)||!(spell.level() instanceof ServerLevel)
            ||!CrossReverieReflection.equipped(holder))return false;
        // Native 1.36.32 getCasterId() incorrectly returns TARGET_ID.
        // The focused tick itself reads its live caster field: use exactly that object.
        if(actualCaster!=null&&actualCaster!=holder&&!(actualCaster instanceof FakePlayer)
            &&actualCaster.level()==holder.level()&&actualCaster.isAlive()&&!actualCaster.isRemoved())
            CrossReverieReflection.explicitMagicDamage(holder,actualCaster,source,amount);
        return true;
    }

    public static boolean reflect(Entity spell,Entity target,DamageSource source,float amount,boolean beam){
        // Existing exact Fallen Down native hook remains unchanged. No ID accessor guess for Lightning.
        if(!beam||!(target instanceof ServerPlayer holder)||!(spell.level() instanceof ServerLevel level)
            ||!CrossReverieReflection.equipped(holder))return false;
        try {
            if(beamCaster==null)beamCaster=spell.getClass().getMethod("getCasterUUID");
            Object id=beamCaster.invoke(spell);
            if(!(id instanceof UUID uuid))return false;
            Entity caster=level.getEntity(uuid);
            return caster instanceof LivingEntity living
                && CrossReverieReflection.explicitMagicDamage(holder,living,source,amount);
        }catch(ReflectiveOperationException|LinkageError|IllegalArgumentException ex){return false;}
    }
}
