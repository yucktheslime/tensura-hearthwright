package dev.yucktheslime.tensurahearthwright.modules.dragon;
import dev.yucktheslime.tensurahearthwright.modules.boss.*;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.nbt.CompoundTag;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;

/** Extra focused/wide elemental casting on the SAME IAF dragon; native attacks are never replaced.
 * A pending cast is in-memory, cancels on unload/restart, and cannot deal damage from a packet.
 */
public final class IafTrueDragonBreath {
    private IafTrueDragonBreath(){}
    private static final String KEY="tensura_hearthwright:iaf_breath_resource_v1";
    private record Pending(UUID target,BreathAttackMode mode,long due){}
    private static final Map<LivingEntity,Pending> pending=new WeakHashMap<>();
    /** Called from shared damage targeting filter to protect native owner and fellow owned dragons. */
    public static boolean isProtectedTarget(LivingEntity caster,LivingEntity target){
        if(!IafWyvernAscension.isIafWyvern(caster))return false;
        UUID owner=IafWyvernAscension.realOwner(caster);
        if(owner==null)return false;
        return owner.equals(target.getUUID())||owner.equals(IafWyvernAscension.realOwner(target));
    }
    private static DragonBreathResource resource(LivingEntity e){
        var r=new DragonBreathResource(150.0,0.35,IafWyvernAscension.affinity(e));
        var tag=e.getPersistentData();
        if(tag.contains(KEY))r.loadFromTag(tag.getCompound(KEY));
        r.setAffinity(IafWyvernAscension.affinity(e));
        r.setStardustLineageUnlocked(false);return r;
    }
    private static void save(LivingEntity e,DragonBreathResource r){e.getPersistentData().put(KEY,r.saveToTag());}
    private static boolean targetValid(LivingEntity e,LivingEntity target,BreathAttackMode mode){
        return target!=null&&target.isAlive()&&target.level()==e.level()&&target!=e
            &&!e.isAlliedTo(target)&&!isProtectedTarget(e,target)
            &&e.distanceToSqr(target)<=mode.baseRangeBlocks()*mode.baseRangeBlocks()&&e.hasLineOfSight(target);
    }
    private static boolean active(LivingEntity e){
        return e.level() instanceof ServerLevel&&e.isAlive()&&IafSoftAccess.aliveDragon(e)&&IafWyvernAscension.hasTrueDragonAbilities(e)
            &&SuperPatchConfig.DRAGON_BREATH_V042_ENABLED.get()&&!e.isVehicle()&&!e.isPassenger();
    }
    public static boolean begin(LivingEntity e,LivingEntity target,BreathAttackMode mode){
        if(e==null||mode==null||mode==BreathAttackMode.STARDUST_NOVA||!active(e)||pending.containsKey(e)
            ||IafSoftAccess.breathingOrUnknown(e)||!targetValid(e,target,mode))return false;
        ServerLevel level=(ServerLevel)e.level();long now=level.getGameTime();
        if(DragonBreathController.isOnCooldown(e.getId(),now)||!resource(e).canCast(mode,false))return false;
        boolean humanoid=IafWyvernAscension.visual(e).humanoid();
        float scale=visualScale(e,humanoid);
        DragonBreathController.beginBreathTelegraph(level,e,mode,IafWyvernAscension.affinity(e),humanoid,scale);
        pending.put(e,new Pending(target.getUUID(),mode,now+mode.telegraphTicks()));
        return true;
    }
    private static float visualScale(LivingEntity e,boolean humanoid){
        return humanoid?1f:Math.max(1f,IafSoftAccess.renderSize(e)/3f);
    }
    /** Optional AI entry: native breath wins whenever active, and custom charge aborts if native breath starts. */
    public static void tick(LivingEntity e){
        if(!active(e)){pending.remove(e);return;}
        ServerLevel level=(ServerLevel)e.level();
        var r=resource(e);r.tickRegen();save(e,r);
        var cast=pending.get(e);
        if(cast!=null){
            var entity=level.getEntity(cast.target());
            LivingEntity target=entity instanceof LivingEntity l?l:null;
            if(IafSoftAccess.breathingOrUnknown(e)||!targetValid(e,target,cast.mode())){pending.remove(e);return;}
            if(level.getGameTime()>=cast.due()){
                pending.remove(e); // exactly one discharge request
                boolean humanoid=IafWyvernAscension.visual(e).humanoid();
                DragonBreathController.executeBreathDischarge(level,e,r,cast.mode(),BossPhase.AWAKENED,humanoid,visualScale(e,humanoid));
                save(e,r);
            }
        }else if(e.tickCount%100==0&&e instanceof Mob m&&m.getTarget()!=null){
            BreathAttackMode mode=e.distanceToSqr(m.getTarget())>144?BreathAttackMode.FOCUSED_DISCHARGE:BreathAttackMode.WIDE_SUSTAINED_BREATH;
            begin(e,m.getTarget(),mode);
        }
    }
}
