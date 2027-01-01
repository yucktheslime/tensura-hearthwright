package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import java.util.List;
import java.util.Comparator;
import java.util.LinkedHashMap;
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
    private record Attack(ServerLevel level,LivingEntity holder,LivingEntity victim,UUID legendId,UUID generation,String power,float amount,boolean execute){}
    private static final ArrayDeque<Attack> PENDING=new ArrayDeque<>();

    private record StrikeProof(LivingEntity holder,ItemStack weapon,UUID legendId,List<String> powers,
                               LivingEntity mirrorShooter,float mirrorDamage) {}
    private record KillProof(ServerLevel level,LivingEntity holder,ItemStack weapon,UUID legendId,
                             LivingDeathEvent death,List<String> powers){}
    private static final ArrayDeque<KillProof> KILLS=new ArrayDeque<>();
    private record Crit(UUID holder,UUID target,UUID legend,long tick){}
    private static final ThreadLocal<Crit> CRIT=new ThreadLocal<>();
    private record CounterKey(UUID holder,UUID weapon,String power){}
    private static final class Counter {int hits,tempo;long until,ready,last;}
    private static final LinkedHashMap<CounterKey,Counter> COUNTERS=new LinkedHashMap<>(64,.75f,true);
    private static Counter counter(LivingEntity holder,UUID id,String power){
        var key=new CounterKey(holder.getUUID(),id,power);
        long now=holder.level().getGameTime();
        Counter c=COUNTERS.computeIfAbsent(key,k->new Counter());
        if(now<c.last||now-c.last>2400){c.hits=0;c.tempo=0;c.until=0;c.ready=0;}
        c.last=now;
        while(COUNTERS.size()>4096){var it=COUNTERS.entrySet().iterator();it.next();it.remove();}
        return c;
    }
    private static boolean strong(LivingEntity e){return WeaponTraitHandler.boss(e)||WeaponTraitHandler.dragon(e);}
    static boolean spirit(LivingEntity e){return e.getType().is(EntityTypeTags.UNDEAD)
        ||TensuraBridge.hasRaceTag(e,"tensura:races/spiritual")||TensuraBridge.hasRaceTag(e,"tensura:races/undead");}
    static void critical(CriticalHitEvent event){
        if(event.getEntity().level().isClientSide)return;
        CRIT.remove();
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()||!event.isCriticalHit())return;
        var holder=event.getEntity();var stack=holder.getMainHandItem();var traits=WeaponTraitHandler.active(stack,holder);
        var legend=stack.get(ModDataComponents.WEAPON_LEGEND.get());
        Entity target=event.getTarget();if(target instanceof PartEntity<?> part)target=part.getParent();
        if(traits!=null&&traits.level("law_of_collapse")>0&&legend!=null&&target instanceof LivingEntity living
                &&WeaponTraitHandler.eligibleEnemy(holder,living))
            CRIT.set(new Crit(holder.getUUID(),living.getUUID(),legend.legendId(),holder.level().getGameTime()));
    }
    private static boolean criticalProof(LivingEntity holder,LivingEntity victim,UUID id){
        var proof=CRIT.get();
        if(proof==null||!proof.holder().equals(holder.getUUID())||!proof.target().equals(victim.getUUID())
                ||!proof.legend().equals(id)||proof.tick()!=holder.level().getGameTime())return false;
        CRIT.remove();return true;
    }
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
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining())return;
        LivingEntity holder=null,mirrorShooter=null;
        ItemStack weapon=ItemStack.EMPTY;
        var source=event.getSource();
        // A mirror takes the shot before the shot's own powers are looked at.
        if(source.is(DamageTypeTags.IS_PROJECTILE)&&source.getEntity() instanceof LivingEntity shooter
                &&Float.isFinite(event.getNewDamage())&&event.getNewDamage()>0&&mirrors(event.getEntity(),shooter)){
            holder=event.getEntity();mirrorShooter=shooter;weapon=holder.getMainHandItem();
        }else if(source.getEntity() instanceof LivingEntity attacker){
            weapon=WeaponTraitHandler.weaponOf(source,attacker);
            if(!weapon.isEmpty())holder=attacker;
        }
        if(holder==null)return;
        var legend=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=WeaponTraitHandler.active(weapon,holder);
        if(legend==null||traits==null)return;
        List<String> powers;
        float mirrorDamage=0;
        if(mirrorShooter!=null){
            if(traits.level("mirror_reflection")==0||!WeaponTraitHandler.eligibleEnemy(holder,mirrorShooter))return;
            mirrorDamage=multiply(event.getNewDamage(),2f);
            event.setNewDamage(0f);
            powers=List.of("mirror_reflection");
        }else{
            if(traits.level("spirit_bane")>0&&spirit(event.getEntity())&&WeaponTraitHandler.eligibleEnemy(holder,event.getEntity())
                    &&Float.isFinite(event.getNewDamage())&&event.getNewDamage()>0)
                event.setNewDamage(multiply(event.getNewDamage(),3f));
            powers=LegacyWeaponRules.existingMajors(traits.traits()).stream().filter(LegendarySignaturePowers::isStrike).toList();
            if(powers.isEmpty())return;
        }
        if(ledger==null){
            ledger=new ElementalEdgeSettlement.Ledger<>();PROOFS.set(ledger);
            frame=ledger.begin(event.getContainer(),event.getEntity(),event.getSource(),event.getOriginalDamage());
        }
        frame.trySettle();frame.reserve(new StrikeProof(holder,weapon,legend.legendId(),powers,mirrorShooter,mirrorDamage));
    }
    private static boolean mirrors(LivingEntity holder,LivingEntity shooter){
        var traits=WeaponTraitHandler.active(holder.getMainHandItem(),holder);
        return traits!=null&&traits.level("mirror_reflection")>0&&WeaponTraitHandler.eligibleEnemy(holder,shooter);
    }
    static void confirmedHit(LivingDamageEvent.Post event) {
        if(!(event.getEntity().level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var ledger=PROOFS.get();if(ledger==null)return;
        var frame=ledger.finish(event.getEntity(),event.getSource(),event.getOriginalDamage());
        if(frame==null)return;
        var proof=frame.takePayment();if(ledger.isEmpty())PROOFS.remove();
        if(proof==null||!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining())return;
        LivingEntity holder=proof.holder(),victim=event.getEntity();
        if((proof.mirrorShooter()!=null?holder.getMainHandItem():WeaponTraitHandler.weaponOf(event.getSource(),holder))!=proof.weapon())return;
        var legend=proof.weapon().get(ModDataComponents.WEAPON_LEGEND.get());
        var traits=WeaponTraitHandler.active(proof.weapon(),holder);
        if(legend==null||traits==null||!proof.legendId().equals(legend.legendId()))return;
        if(proof.mirrorShooter()!=null){
            if(traits.level("mirror_reflection")>0&&event.getNewDamage()==0f&&PENDING.size()<MAX_QUEUED
                    &&WeaponTraitHandler.eligibleEnemy(holder,proof.mirrorShooter()))
                PENDING.addLast(new Attack(level,holder,proof.mirrorShooter(),legend.legendId(),WeaponLegendRegistry.token(proof.weapon()),"mirror_reflection",proof.mirrorDamage(),false));
            return;
        }
        if(!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0||!WeaponTraitHandler.eligibleEnemy(holder,victim))return;
        for(String power:proof.powers()){
            if(traits.level(power)<=0||PENDING.size()>=MAX_QUEUED)continue;
            boolean execute=false;
            if("death_sentence".equals(power)){
                if(!victim.isAlive())continue;
                String key=holder.getUUID()+":"+legend.legendId();
                var data=victim.getPersistentData();
                if(key.equals(data.getString(SENTENCE))){data.remove(SENTENCE);execute=true;}
                else{data.putString(SENTENCE,key);LegendVfx.play(holder,victim,"death_sentence",LegendVfxCue.HIT);particles(level,victim,ParticleTypes.SOUL,12);continue;}
            }
            if("final_judgment".equals(power)){
                if(!victim.isAlive()||strong(victim)||victim.getHealth()>victim.getMaxHealth()*.2f)continue;
                execute=true;
            }
            if("gravity_well".equals(power)||"starfall".equals(power)){
                Counter c=counter(holder,legend.legendId(),power);int step="starfall".equals(power)?8:5;
                c.hits=(c.hits+1)%step;if(c.hits!=0)continue;
            }
            if("law_of_collapse".equals(power)){
                if(!criticalProof(holder,victim,legend.legendId())&&!WeaponTraitHandler.criticalShot(event.getSource(),holder))continue;
                Counter c=counter(holder,legend.legendId(),power);long now=level.getGameTime();
                if(now<c.ready)continue;c.ready=now+20;
            }
            if("shadow_step".equals(power)&&!holder.isShiftKeyDown())continue;
            PENDING.addLast(new Attack(level,holder,victim,legend.legendId(),WeaponLegendRegistry.token(proof.weapon()),power,event.getNewDamage(),execute));
        }
    }
    private static boolean isStrike(String id) {
        return switch(id){
            case "death_sentence","glacial_prison","storm_vortex","inferno_eruption","thunder_chain",
                 "void_rift","seismic_pulse","tidal_cage","echo_strike","law_of_collapse","stormcaller",
                 "winters_grasp","gravity_well","final_judgment","crimson_pact","plague_bearer","starfall",
                 "aegis_shatter","shadow_step","magicule_feedback","rulers_command" -> true;
            default -> false;
        };
    }
    private static boolean isKill(String id){
        return switch(id){
            case "winters_grasp","ashen_wake","plague_bearer","blood_tempo","bulwark","mirage",
                 "predators_gluttony","eternal_oath","world_eaters_echo" -> true;
            default -> false;
        };
    }
    static void queueKill(ServerLevel level,LivingEntity holder,ItemStack weapon,LivingDeathEvent event){
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()||event.isCanceled()||KILLS.size()>=MAX_QUEUED
                ||WeaponTraitHandler.weaponOf(event.getSource(),holder)!=weapon)return;
        var legend=weapon.get(ModDataComponents.WEAPON_LEGEND.get());var traits=WeaponTraitHandler.active(weapon,holder);
        if(legend==null||traits==null)return;
        List<String> powers=LegacyWeaponRules.existingMajors(traits.traits()).stream().filter(LegendarySignaturePowers::isKill).toList();
        if(!WeaponTraitHandler.eligibleEnemy(holder,event.getEntity())){
            if(!dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBody.eligible(holder,event.getEntity()))return;
            powers=powers.stream().filter("predators_gluttony"::equals).toList();
        }
        if(!powers.isEmpty())
            KILLS.addLast(new KillProof(level,holder,weapon,legend.legendId(),event,powers));
    }
    static void flush(MinecraftServer server) {
        PROOFS.remove(); CRIT.remove(); // interrupted/unofficial sequences retain no entity or stack references
        long tick=server.overworld().getGameTime();
        if(tick%200==0)COUNTERS.entrySet().removeIf(e->tick-e.getValue().last>2400);
        while(!PENDING.isEmpty()){
            Attack a=PENDING.removeFirst();
            if(a.level().getServer()!=server||a.holder().level()!=a.level()||!a.holder().isAlive()
                    ||a.victim().level()!=a.level()||!WeaponTraitHandler.majorEnabled()||!WeaponLegendRegistry.get(a.level()).current(a.legendId(),a.generation()))continue;
            // Keep all secondary effects on enemies only; even a death/ownership change in the
            // same tick cannot turn a formerly hostile target into collateral damage.
            if(!WeaponTraitHandler.eligibleEnemy(a.holder(),a.victim()))continue;
            WeaponTraitHandler.withChain(()->apply(a));
        }
        while(!KILLS.isEmpty()){
            var k=KILLS.removeFirst();
            var victim=k.death().getEntity();
            if(k.level().getServer()!=server||k.death().isCanceled()||victim.isAlive()||k.holder().level()!=k.level()
                    ||!k.holder().isAlive()||!WeaponTraitHandler.majorEnabled()
                    ||WeaponTraitHandler.weaponOf(k.death().getSource(),k.holder())!=k.weapon())continue;
            boolean enemy=WeaponTraitHandler.eligibleEnemy(k.holder(),victim);
            boolean human=dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBody.eligible(k.holder(),victim);
            if(!enemy&&!human)continue;
            var legend=k.weapon().get(ModDataComponents.WEAPON_LEGEND.get());
            var traits=WeaponTraitHandler.active(k.weapon(),k.holder());
            if(legend==null||traits==null||!legend.legendId().equals(k.legendId()))continue;
            WeaponTraitHandler.withChain(()->{for(String power:k.powers())if(traits.level(power)>0&&(enemy||human&&"predators_gluttony".equals(power)))applyKill(k,victim,power);});
        }
    }
    /** The effect players see is reported around the real work, from positions read before it. */
    private static void apply(Attack a) {
        LegendVfx.begin(a.level(),a.holder(),a.victim(),a.power(),a.execute()&&"death_sentence".equals(a.power())?LegendVfxCue.SECOND:LegendVfxCue.HIT);
        try{applyPower(a);}finally{LegendVfx.end();}
    }
    private static void applyPower(Attack a) {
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
            case "final_judgment" -> {if(a.execute()&&target.isAlive()&&!strong(target)){particles(level,target,ParticleTypes.SOUL,20);target.kill();}}
            case "crimson_pact" -> a.holder().heal(Math.min(scale*.15f,a.holder().getMaxHealth()*.10f));
            case "winters_grasp" -> {if(target.isAlive()){freeze(target);particles(level,target,ParticleTypes.SNOWFLAKE,14);}}
            case "plague_bearer" -> {if(target.isAlive())effect(target,MobEffects.WITHER,100,1);}
            case "stormcaller" -> {
                LivingEntity from=target;var struck=new ArrayList<LivingEntity>();struck.add(target);float damage=scale*.6f;
                for(int jump=0;jump<4;jump++){
                    LivingEntity center=from;
                    var next=enemies(level,a.holder(),center,8,false).stream().filter(e->!struck.contains(e))
                        .min(Comparator.comparingDouble(center::distanceToSqr)).orElse(null);
                    if(next==null)break;
                    particles(level,next,ParticleTypes.ELECTRIC_SPARK,18);
                    magicDamage(a,next,damage);struck.add(next);from=next;damage*=.8f;
                }
            }
            case "gravity_well" -> {for(var other:nearby(a,10,false))if(!strong(other)){
                pushToward(other,target,1.1,.25);effect(other,MobEffects.MOVEMENT_SLOWDOWN,60,2);particles(level,other,ParticleTypes.REVERSE_PORTAL,10);}}
            case "starfall" -> {for(var other:nearby(a,6,false)){magicDamage(a,other,multiply(scale,1.5f));particles(level,other,ParticleTypes.END_ROD,18);}}
            case "law_of_collapse" -> {for(var other:nearby(a,6,false)){
                magicDamage(a,other,multiply(scale,.7f));other.stopUsingItem();if(!strong(other))pushToward(other,target,-1.4,.25);
                particles(level,other,ParticleTypes.EXPLOSION,2);}}
            case "mirror_reflection" -> {if(target.isAlive()){magicDamage(a,target,scale);particles(level,target,ParticleTypes.ENCHANT,20);}}
            case "aegis_shatter" -> {if(target.isAlive()){target.setAbsorptionAmount(0);target.stopUsingItem();particles(level,target,ParticleTypes.CRIT,14);}}
            case "magicule_feedback" -> {if(target.isAlive())siphon(a.holder(),target,scale);}
            case "shadow_step" -> {if(target.isAlive())shadowStep(a.holder(),target,level);}
            case "rulers_command" -> {for(var other:nearby(a,10,true))if(!strong(other)){
                other.stopUsingItem();if(other instanceof Mob m&&m.getTarget()==a.holder())m.setTarget(null);
                effect(other,MobEffects.WEAKNESS,100,4);effect(other,MobEffects.MOVEMENT_SLOWDOWN,80,4);
                pushToward(other,target,-.9,.12);particles(level,other,ParticleTypes.SOUL,9);}}
            default -> {}
        }
    }
    private static float multiply(float amount,float multiplier) {
        return (float)Math.min(Float.MAX_VALUE,(double)amount*multiplier);
    }
    private static ArrayList<LivingEntity> nearby(Attack a,double radius,boolean primary) {
        return enemies(a.level(),a.holder(),a.victim(),radius,primary);
    }
    static ArrayList<LivingEntity> enemies(ServerLevel level,LivingEntity holder,LivingEntity center,double radius,boolean primary) {
        var out=new ArrayList<LivingEntity>(MAX_TARGETS);
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class),center.getBoundingBox().inflate(radius),
            e->e.isAlive()&&(primary||e!=center)&&e.distanceToSqr(center)<=radius*radius
              &&WeaponTraitHandler.eligibleEnemy(holder,e),out,MAX_TARGETS);
        return out;
    }
    private static void freeze(LivingEntity target){
        target.setTicksFrozen(Math.min(400,Math.max(target.getTicksFrozen(),target.getTicksRequiredToFreeze())+80));
        effect(target,MobEffects.MOVEMENT_SLOWDOWN,60,3);
    }
    private static void siphon(LivingEntity holder,LivingEntity victim,float dealt){
        double source=TensuraBridge.getMagicules(victim).orElse(0),current=TensuraBridge.getMagicules(holder).orElse(0),
            max=TensuraBridge.getMaxMagicules(holder).orElse(0);
        double amount=Math.min(Math.min(source,Math.max(0,max-current)),Math.max(250d,(double)dealt*100d));
        if(!Double.isFinite(amount)||amount<=0||!TensuraBridge.spendMagicules(victim,amount))return;
        double restored=TensuraBridge.restoreMagicules(holder,amount);
        if(restored<amount)TensuraBridge.restoreMagicules(victim,amount-Math.max(0,restored));
    }
    private static void shadowStep(LivingEntity holder,LivingEntity target,ServerLevel level){
        if(holder.isPassenger()||holder.distanceToSqr(target)>64)return;
        Vec3 forward=Vec3.directionFromRotation(0,target.getYRot());
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        double distance=(target.getBbWidth()+holder.getBbWidth())*.5+.75;
        for(Vec3 offset:List.of(forward.scale(-distance),side.scale(distance),side.scale(-distance))){
            Vec3 point=target.position().add(offset);
            BlockPos feet=BlockPos.containing(point.x,point.y,point.z);
            if(!level.hasChunkAt(feet)||!level.isInWorldBounds(feet)||!level.getWorldBorder().isWithinBounds(feet)
                    ||!level.getFluidState(feet).isEmpty()||!level.getFluidState(feet.above()).isEmpty()
                    ||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP))continue;
            AABB box=holder.getBoundingBox().move(point.subtract(holder.position()));
            if(!level.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))
                    ||!level.hasChunkAt(BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                    ||!level.noCollision(holder,box))continue;
            particles(level,holder,ParticleTypes.LARGE_SMOKE,12);
            holder.teleportTo(point.x,point.y,point.z);
            holder.setDeltaMovement(Vec3.ZERO);holder.hurtMarked=true;
            particles(level,holder,ParticleTypes.LARGE_SMOKE,12);return;
        }
    }
    static ArrayList<LivingEntity> allies(ServerLevel level,LivingEntity holder,double radius){
        var out=new ArrayList<LivingEntity>(MAX_TARGETS);
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class),holder.getBoundingBox().inflate(radius),
            e->e.isAlive()&&e!=holder&&e.distanceToSqr(holder)<=radius*radius&&friend(holder,e),out,MAX_TARGETS);
        return out;
    }
    private static boolean friend(LivingEntity holder,LivingEntity e){
        return holder.isAlliedTo(e)||e.isAlliedTo(holder)
            ||e instanceof TamableAnimal pet&&holder.getUUID().equals(pet.getOwnerUUID())
            ||TensuraBridge.isNamedBy(e,holder.getUUID())
            ||WeaponTraitHandler.dragon(e)&&holder.getUUID().equals(dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.owner(e));
    }
    private static String aspect(LivingEntity target){
        if(WeaponTraitHandler.dragon(target))return "dragon";
        if(spirit(target))return "spirit";
        if(target.getType().is(EntityTypeTags.AQUATIC))return "aquatic";
        if(target.getType().is(EntityTypeTags.ARTHROPOD))return "arthropod";
        return "beast";
    }
    private static final String ASPECT="hearthwright_predator_aspect";
    private static void applyKill(KillProof k,LivingEntity victim,String power){
        LegendVfx.begin(k.level(),k.holder(),victim,power,"winters_grasp".equals(power)||"plague_bearer".equals(power)?LegendVfxCue.SECOND:LegendVfxCue.HIT);
        try{applyKillPower(k,victim,power);}finally{LegendVfx.end();}
    }
    private static void applyKillPower(KillProof k,LivingEntity victim,String power){
        var holder=k.holder();var level=k.level();
        var a=new Attack(level,holder,victim,k.legendId(),WeaponLegendRegistry.token(k.weapon()),power,0f,false);
        float blast=Math.min(60f,6f+victim.getMaxHealth()*.25f); // Claude's authored elemental kill burst
        switch(power){
            case "winters_grasp" -> {for(var e:nearby(a,5,false)){magicDamage(a,e,blast);if(e.isAlive())freeze(e);particles(level,e,ParticleTypes.SNOWFLAKE,16);}}
            case "ashen_wake" -> {for(var e:nearby(a,5,false)){magicDamage(a,e,blast);if(e.isAlive())e.igniteForSeconds(6);particles(level,e,ParticleTypes.FLAME,16);}}
            case "plague_bearer" -> {for(var e:nearby(a,8,false).stream().sorted(Comparator.comparingDouble(victim::distanceToSqr)).limit(4).toList()){
                effect(e,MobEffects.WITHER,160,2);effect(e,MobEffects.WEAKNESS,160,1);particles(level,e,ParticleTypes.SOUL,12);}}
            case "blood_tempo" -> {Counter c=counter(holder,k.legendId(),power);long now=level.getGameTime();c.tempo=now>=c.until?1:Math.min(10,c.tempo+1);c.until=now+240;}
            case "bulwark" -> {var old=holder.getEffect(MobEffects.ABSORPTION);if(old==null||old.getAmplifier()<4)
                effect(holder,MobEffects.ABSORPTION,600,Math.min(4,old==null?0:old.getAmplifier()+1));}
            case "mirage" -> {effect(holder,MobEffects.INVISIBILITY,80,0);effect(holder,MobEffects.MOVEMENT_SPEED,80,2);
                for(var e:enemies(level,holder,holder,16,false))if(e instanceof Mob m&&!strong(e)&&m.getTarget()==holder)m.setTarget(null);
                particles(level,holder,ParticleTypes.LARGE_SMOKE,25);}
            case "predators_gluttony" -> {
                CustomData.update(DataComponents.CUSTOM_DATA,k.weapon(),tag->tag.putString(ASPECT,aspect(victim)));
                var legend=k.weapon().get(ModDataComponents.WEAPON_LEGEND.get());
                if(legend!=null)WeaponLegendHandler.persistLegend(level,holder,k.weapon(),legend);
                dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowBody.legendaryConsumed(holder,victim);
            }
            case "eternal_oath" -> {
                var friends=allies(level,holder,16);double pool=Math.max(0,TensuraBridge.getMagicules(victim).orElse(0))*.25d;
                for(var friend:friends){friend.heal(friend.getMaxHealth()*.5f);if(Double.isFinite(pool))TensuraBridge.restoreMagicules(friend,pool/Math.max(1,friends.size()));particles(level,friend,ParticleTypes.HEART,8);}
            }
            case "world_eaters_echo" -> {if(WeaponTraitHandler.boss(victim))for(var e:nearby(a,16,false)){
                magicDamage(a,e,Math.max(30f,victim.getMaxHealth()*.25f));particles(level,e,ParticleTypes.SONIC_BOOM,1);}}
            default -> {}
        }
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
        LegendVfx.touch(target);
        if(LegendVfx.enabled()){ // the custom effect carries the show; keep a pinch of vanilla particles, without the two big ones that would cover it
            if(kind==ParticleTypes.SONIC_BOOM||kind==ParticleTypes.EXPLOSION)return;
            count=Math.max(1,count/3);
        }
        level.sendParticles(kind,target.getX(),target.getY()+target.getBbHeight()*.5,target.getZ(),count,.35,.45,.35,.025);
    }
    private static void effect(LivingEntity target,Holder<MobEffect> status,int duration,int amplifier) {
        target.addEffect(new MobEffectInstance(status,duration,amplifier,false,false,true));
    }
    static void mitigate(LivingDamageEvent.Pre event) {
        if(!WeaponTraitHandler.majorEnabled()||event.getEntity().level().isClientSide
                ||event.getSource().getEntity()==null||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0)return;
        var traits=WeaponTraitHandler.active(event.getEntity().getMainHandItem(),event.getEntity());
        if(traits!=null&&traits.level("adaptive_aegis")>0){
            event.setNewDamage(event.getNewDamage()*.25f);
            LegendVfx.play(event.getEntity(),event.getSource().getEntity() instanceof LivingEntity attacker?attacker:event.getEntity(),"adaptive_aegis",LegendVfxCue.HIT);
        }
    }
    static void deathWard(LivingDeathEvent event) {
        LivingEntity holder=event.getEntity();
        if(!WeaponTraitHandler.majorEnabled()||WeaponTraitHandler.chaining()||event.isCanceled()
                ||!(holder.level() instanceof ServerLevel level))return;
        var traits=WeaponTraitHandler.active(holder.getMainHandItem(),holder);
        if(traits==null||traits.level("death_ward")==0&&traits.level("second_dawn")==0)return;
        boolean dawn=traits.level("second_dawn")>0;
        if(dawn&&event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        long now=level.getServer().overworld().getGameTime();
        var data=holder.getPersistentData();
        // Single cooldown across both revive-family powers, including a legacy saved Claude cooldown.
        long ready=Math.max(data.getLong(WARD),data.getLong("hearthwright_second_dawn"));
        if(ready>now)return;
        data.putLong(WARD,now+(dawn?12000:1200));
        holder.setHealth(Math.max(1f,holder.getMaxHealth()*.5f));
        event.setCanceled(true);
        if(dawn){holder.clearFire();effect(holder,MobEffects.REGENERATION,200,2);effect(holder,MobEffects.DAMAGE_RESISTANCE,100,3);
            for(var e:enemies(level,holder,holder,6,false))if(!strong(e))pushToward(e,holder,-1.6,.2);}
        LegendVfx.play(holder,holder,dawn?"second_dawn":"death_ward",LegendVfxCue.HIT);
        particles(level,holder,ParticleTypes.TOTEM_OF_UNDYING,dawn?90:30);
    }
    private static void refresh(LivingEntity target,Holder<MobEffect> status,int duration,int amplifier) {
        MobEffectInstance prior=target.getEffect(status);
        if(prior==null||prior.getAmplifier()<amplifier
                ||prior.getAmplifier()==amplifier&&prior.getDuration()<=5)effect(target,status,duration,amplifier);
    }
    /** Two powers are only awake part of the time; the rest always show while held. */
    static boolean showsWhileHeld(LivingEntity holder,String power){
        if("predators_gluttony".equals(power))
            return !holder.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(ASPECT).isEmpty();
        if(!"blood_tempo".equals(power))return true;
        var legend=holder.getMainHandItem().get(ModDataComponents.WEAPON_LEGEND.get());
        if(legend==null)return false;
        Counter c=COUNTERS.get(new CounterKey(holder.getUUID(),legend.legendId(),power));
        return c!=null&&c.tempo>0&&holder.level().getGameTime()<c.until;
    }
    static void held(LivingEntity holder,WeaponTraitsComponent traits){
        if(!(holder.level() instanceof ServerLevel level)||holder.tickCount%20!=0)return;
        if(traits.level("sovereign_rally")>0){
            var friends=allies(level,holder,12);friends.add(holder);
            for(var ally:friends){
                refresh(ally,MobEffects.DAMAGE_BOOST,25,5);refresh(ally,MobEffects.MOVEMENT_SPEED,25,2);
                refresh(ally,MobEffects.REGENERATION,25,3);
            }
        }
        if(traits.level("demon_lords_ambition")>0)for(var e:enemies(level,holder,holder,10,false)){
            if(!strong(e)&&e.getMaxHealth()<=holder.getMaxHealth()*3){refresh(e,MobEffects.WEAKNESS,50,2);refresh(e,MobEffects.MOVEMENT_SLOWDOWN,50,2);}
        }
        if(traits.level("all_seeing")>0){
            refresh(holder,MobEffects.NIGHT_VISION,300,0);
            for(var e:enemies(level,holder,holder,28,false))refresh(e,MobEffects.GLOWING,40,0);
        }
        if(traits.level("warlords_banner")>0)for(var e:allies(level,holder,14)){
            refresh(e,MobEffects.DAMAGE_BOOST,50,1);refresh(e,MobEffects.DAMAGE_RESISTANCE,50,0);refresh(e,MobEffects.REGENERATION,50,0);
        }
        if(traits.level("blood_tempo")>0){
            var legend=holder.getMainHandItem().get(ModDataComponents.WEAPON_LEGEND.get());
            if(legend!=null){Counter c=counter(holder,legend.legendId(),"blood_tempo");
                if(c.tempo>0&&level.getGameTime()<c.until){int step=(c.tempo-1)/3;
                    refresh(holder,MobEffects.DAMAGE_BOOST,30,step);refresh(holder,MobEffects.DIG_SPEED,30,step+1);refresh(holder,MobEffects.MOVEMENT_SPEED,30,step);
                }else c.tempo=0;
            }
        }
        if(traits.level("predators_gluttony")>0){
            String aspect=holder.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(ASPECT);
            switch(aspect){
                case "dragon" -> {refresh(holder,MobEffects.DAMAGE_BOOST,30,4);refresh(holder,MobEffects.FIRE_RESISTANCE,30,0);}
                case "spirit" -> {refresh(holder,MobEffects.DAMAGE_RESISTANCE,30,3);refresh(holder,MobEffects.NIGHT_VISION,220,0);}
                case "aquatic" -> {refresh(holder,MobEffects.WATER_BREATHING,30,0);refresh(holder,MobEffects.DOLPHINS_GRACE,30,1);refresh(holder,MobEffects.MOVEMENT_SPEED,30,2);}
                case "arthropod" -> {refresh(holder,MobEffects.MOVEMENT_SPEED,30,3);refresh(holder,MobEffects.JUMP,30,2);}
                case "beast" -> {refresh(holder,MobEffects.DAMAGE_BOOST,30,3);refresh(holder,MobEffects.MOVEMENT_SPEED,30,1);}
                default -> {}
            }
        }
    }
}
