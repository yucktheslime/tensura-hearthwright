package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.UUID;

/**
 * Original server-authoritative signature powers. No optional-mod linkage, secondary mana,
 * block destruction, terrain placement, or client classes. Trigger only from confirmed
 * positive direct melee health damage. Execute derived actions after the outer damage call,
 * so they cannot re-enter the same damage transaction or inflate weapon kill progression.
 */
final class LegendarySignaturePowers {
    private LegendarySignaturePowers(){}
    private static final int MAX_TARGETS=24, MAX_QUEUED=512;
    private static final String SENTENCE="hearthwright_death_sentence", WARD="hearthwright_death_ward_ready";
    private record Attack(ServerLevel level,LivingEntity holder,LivingEntity victim,UUID legendId,String power,float amount,boolean execute){}
    private static final ArrayDeque<Attack> PENDING=new ArrayDeque<>();

    private record StrikeProof(LivingEntity holder,ItemStack weapon,UUID legendId,String power) {}
    private static final ThreadLocal<ElementalEdgeSettlement.Ledger<DamageContainer,LivingEntity,DamageSource,StrikeProof>>
        PROOFS=new ThreadLocal<>();

    /** Capture the actual held identity before later Pre subscribers can swap weapons. Uncharged nested hits
     * still get a marker when an outer strike is pending, using the existing proven LIFO pairing algorithm. */
    static void capture(LivingDamageEvent.Pre event){
        if(!(event.getEntity().level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var ledger=PROOFS.get();
        ElementalEdgeSettlement.Frame<DamageContainer,LivingEntity,DamageSource,StrikeProof> frame=null;
        if(ledger!=null){
            if(ledger.find(event.getContainer())!=null)return;
            frame=ledger.begin(event.getContainer(),event.getEntity(),event.getSource(),event.getOriginalDamage());
        }
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()
                ||!(event.getSource().getEntity() instanceof LivingEntity holder)
                ||!WeaponTraitHandler.isDirectMelee(event.getSource(),holder))return;
        var weapon=holder.getMainHandItem();
        var legend=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=WeaponTraitHandler.active(weapon);
        if(legend==null||traits==null)return;
        String power=LegacyWeaponRules.existingMajor(traits.traits());
        if(!isStrike(power))return;
        if(ledger==null){
            ledger=new ElementalEdgeSettlement.Ledger<>();PROOFS.set(ledger);
            frame=ledger.begin(event.getContainer(),event.getEntity(),event.getSource(),event.getOriginalDamage());
        }
        frame.trySettle();frame.reserve(new StrikeProof(holder,weapon,legend.legendId(),power));
    }
    static void confirmedHit(LivingDamageEvent.Post event) {
        if(!(event.getEntity().level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var ledger=PROOFS.get();if(ledger==null)return;
        var frame=ledger.finish(event.getEntity(),event.getSource(),event.getOriginalDamage());
        if(frame==null)return;
        var proof=frame.takePayment();if(ledger.isEmpty())PROOFS.remove();
        if(proof==null||!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()
                ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0)return;
        LivingEntity holder=proof.holder(),victim=event.getEntity();
        if(holder.getMainHandItem()!=proof.weapon())return;
        var legend=proof.weapon().get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=WeaponTraitHandler.active(proof.weapon());
        String power=proof.power();
        if(legend==null||traits==null||!proof.legendId().equals(legend.legendId())
                ||traits.level(power)<=0||!WeaponTraitHandler.eligibleEnemy(holder,victim))return;
        boolean execute=false;
        if("death_sentence".equals(power) && victim.isAlive()){
            String key=holder.getUUID()+":"+legend.legendId();
            var data=victim.getPersistentData();
            if(key.equals(data.getString(SENTENCE))) {
                if(PENDING.size()>=MAX_QUEUED)return; // retain mark; never silently consume execution
                data.remove(SENTENCE);execute=true;
            } else {
                data.putString(SENTENCE,key);
                particles(level,victim,ParticleTypes.SOUL,12);
                return;
            }
        }
        if(PENDING.size()>=MAX_QUEUED)return;
        PENDING.addLast(new Attack(level,holder,victim,legend.legendId(),power,event.getNewDamage(),execute));
    }
    private static boolean isStrike(String id) {
        return switch(id){
            case "death_sentence","glacial_prison","storm_vortex","inferno_eruption","thunder_chain",
                 "void_rift","seismic_pulse","tidal_cage","echo_strike" -> true;
            default -> false;
        };
    }
    static void flush(MinecraftServer server) {
        PROOFS.remove(); // interrupted/unofficial sequences retain no entity or stack references
        while(!PENDING.isEmpty()){
            Attack a=PENDING.removeFirst();
            if(a.level().getServer()!=server||a.holder().level()!=a.level()||!a.holder().isAlive()
                    ||a.victim().level()!=a.level()||!WeaponTraitHandler.majorEnabled())continue;
            // Keep all secondary effects on enemies only; even a death/ownership change in the
            // same tick cannot turn a formerly hostile target into collateral damage.
            if(!WeaponTraitHandler.eligibleEnemy(a.holder(),a.victim()))continue;
            WeaponTraitHandler.withChain(()->apply(a));
        }
    }
    private static void apply(Attack a) {
        var target=a.victim();
        var level=a.level();
        float scale=a.amount();
        switch(a.power()){
            case "death_sentence" -> {
                if(a.execute()&&target.isAlive()){particles(level,target,ParticleTypes.SOUL_FIRE_FLAME,20);target.kill();}
            }
            case "glacial_prison" -> {
                if(target.isAlive()){
                    effect(target,MobEffects.MOVEMENT_SLOWDOWN,160,8);
                    effect(target,MobEffects.WEAKNESS,160,4);
                    target.setTicksFrozen(Math.max(target.getTicksFrozen(),target.getTicksRequiredToFreeze()+100));
                    particles(level,target,ParticleTypes.SNOWFLAKE,26);
                }
            }
            case "storm_vortex" -> {
                for(var other:nearby(a,12,true)){
                    pushToward(other,target,.85,.65);
                    effect(other,MobEffects.LEVITATION,35,1);
                    particles(level,other,ParticleTypes.CLOUD,9);
                }
            }
            case "inferno_eruption" -> {
                for(var other:nearby(a,9,true)){
                    other.igniteForSeconds(8f);
                    magicDamage(a,other,Math.max(18f,multiply(scale,2f)));
                    particles(level,other,ParticleTypes.FLAME,14);
                }
            }
            case "thunder_chain" -> {
                for(var other:nearby(a,16,false)){
                    magicDamage(a,other,Math.max(12f,multiply(scale,1.5f)));
                    particles(level,other,ParticleTypes.ELECTRIC_SPARK,14);
                }
            }
            case "void_rift" -> {
                for(var other:nearby(a,14,true)){
                    pushToward(other,target,1.1,.06);
                    effect(other,MobEffects.MOVEMENT_SLOWDOWN,100,4);
                    magicDamage(a,other,Math.max(15f,multiply(scale,1.75f)));
                    particles(level,other,ParticleTypes.PORTAL,14);
                }
            }
            case "seismic_pulse" -> {
                for(var other:nearby(a,12,true)){
                    pushToward(other,target,-1.2,.45);
                    magicDamage(a,other,Math.max(10f,scale));
                    particles(level,other,ParticleTypes.POOF,10);
                }
            }
            case "tidal_cage" -> {
                for(var other:nearby(a,8,true)){
                    effect(other,MobEffects.MOVEMENT_SLOWDOWN,140,5);
                    effect(other,MobEffects.DIG_SLOWDOWN,140,5);
                    effect(other,MobEffects.DARKNESS,100,0);
                    Vec3 v=other.getDeltaMovement();other.setDeltaMovement(v.x*.15,Math.min(v.y,-.3),v.z*.15);
                    other.hurtMarked=true;
                    particles(level,other,ParticleTypes.SPLASH,18);
                }
            }
            case "echo_strike" -> {
                if(target.isAlive()) {
                    magicDamage(a,target,scale);
                    particles(level,target,ParticleTypes.SONIC_BOOM,1);
                }
            }
            default -> {}
        }
    }
    private static float multiply(float amount,float multiplier) {
        return (float)Math.min(Float.MAX_VALUE,(double)amount*multiplier);
    }
    private static ArrayList<LivingEntity> nearby(Attack a,double radius,boolean primary) {
        var out=new ArrayList<LivingEntity>(MAX_TARGETS);
        // The native bounded overload stops scanning after MAX_TARGETS matches; no whole-level enumeration.
        a.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),a.victim().getBoundingBox().inflate(radius),
            e->e.isAlive()&&(primary||e!=a.victim())&&e.distanceToSqr(a.victim())<=radius*radius
              &&WeaponTraitHandler.eligibleEnemy(a.holder(),e),out,MAX_TARGETS);
        return out;
    }
    private static void magicDamage(Attack a,LivingEntity target,float amount) {
        if(!target.isAlive()||!Float.isFinite(amount)||amount<=0||!WeaponTraitHandler.eligibleEnemy(a.holder(),target))return;
        // Vanilla hurt invulnerability can suppress an equal-sized follow-up in the same tick.
        // For this explicit magic echo/eruption only, bypass that window for one call; restore
        // the old protection afterwards rather than canceling normal hurt immunity indefinitely.
        int prior=target.invulnerableTime;
        target.invulnerableTime=0;
        try{target.hurt(a.level().damageSources().indirectMagic(a.holder(),a.holder()),amount);}
        finally{target.invulnerableTime=Math.max(prior,target.invulnerableTime);}
    }
    private static void pushToward(LivingEntity entity,LivingEntity center,double horizontal,double lift) {
        Vec3 direction=new Vec3(center.getX()-entity.getX(),0,center.getZ()-entity.getZ());
        Vec3 delta=direction.lengthSqr()>1e-6?direction.normalize().scale(horizontal):Vec3.ZERO;
        Vec3 old=entity.getDeltaMovement();
        entity.setDeltaMovement(old.add(delta.x,lift,delta.z));
        entity.hurtMarked=true;
    }
    private static void particles(ServerLevel level,LivingEntity target,ParticleOptions kind,int count) {
        level.sendParticles(kind,target.getX(),target.getY()+target.getBbHeight()*.5,target.getZ(),count,.35,.45,.35,.025);
    }
    private static void effect(LivingEntity target,Holder<MobEffect> status,int duration,int amplifier) {
        target.addEffect(new MobEffectInstance(status,duration,amplifier,false,false,true));
    }
    static void mitigate(LivingDamageEvent.Pre event) {
        if(!WeaponTraitHandler.majorEnabled()||event.getEntity().level().isClientSide
                ||event.getSource().getEntity()==null||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0)return;
        var traits=WeaponTraitHandler.active(event.getEntity().getMainHandItem());
        if(traits!=null&&traits.level("adaptive_aegis")>0)event.setNewDamage(event.getNewDamage()*.25f);
    }
    static void deathWard(LivingDeathEvent event) {
        LivingEntity holder=event.getEntity();
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()||event.isCanceled()
                ||!(holder.level() instanceof ServerLevel level))return;
        var traits=WeaponTraitHandler.active(holder.getMainHandItem());
        if(traits==null||traits.level("death_ward")==0)return;
        long now=level.getServer().overworld().getGameTime();
        var data=holder.getPersistentData();
        if(data.getLong(WARD)>now)return;
        data.putLong(WARD,now+1200);
        holder.setHealth(Math.max(1f,holder.getMaxHealth()*.5f));
        event.setCanceled(true);
        particles(level,holder,ParticleTypes.TOTEM_OF_UNDYING,30);
    }
    private static void refresh(LivingEntity target,Holder<MobEffect> status,int duration,int amplifier) {
        MobEffectInstance prior=target.getEffect(status);
        if(prior==null||prior.getAmplifier()<amplifier
                ||prior.getAmplifier()==amplifier&&prior.getDuration()<=5)effect(target,status,duration,amplifier);
    }
    static void rally(LivingEntity holder) {
        if(!(holder.level() instanceof ServerLevel level)||holder.tickCount%20!=0)return;
        var allies=new ArrayList<LivingEntity>(MAX_TARGETS);
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class),holder.getBoundingBox().inflate(12),
            e->e.isAlive()&&e!=holder&&e.distanceToSqr(holder)<=144
              &&(holder.isAlliedTo(e)||e.isAlliedTo(holder)
                 ||e instanceof TamableAnimal pet&&holder.getUUID().equals(pet.getOwnerUUID())
                 ||TensuraBridge.isNamedBy(e,holder.getUUID())),allies,MAX_TARGETS);
        allies.add(holder);
        for(var ally:allies){
            refresh(ally,MobEffects.DAMAGE_BOOST,25,5);
            refresh(ally,MobEffects.MOVEMENT_SPEED,25,2);
            refresh(ally,MobEffects.REGENERATION,25,3);
        }
    }
}
