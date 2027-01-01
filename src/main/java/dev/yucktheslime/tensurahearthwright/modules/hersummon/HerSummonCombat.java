package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload;
import dev.yucktheslime.tensurahearthwright.network.HerSummonLearnedPayload;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;

/** Native MCA combat access layered onto the single server-authorized Jinkyung.
 * No aggressive targeting by proximity alone, terrain edits, item drops or second mana pool.
 * Four story-demonstrated Earth item effects only; unknown imported objects remain unimplemented. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HerSummonCombat {
    private static final String INITIALIZED="hearthwright_jinkyung_combat_initialized";
    private static final double RANGE=28, LEASH=36;
    private static final Map<VillagerEntityMCA,Combat> ACTIVE=new WeakHashMap<>();
    private record Threat(UUID target,long expires){}
    private record Cast(EarthItem item,LearnedMove learned,UUID target,long release,long expire,long generation){}
    private record CoilField(Vec3 center,long expires,long generation){}
    private static final class Combat {Threat threat;Cast cast;CoilField field;long cooldown,drawn;int cursor;}
    private HerSummonCombat(){}
    /** Initial adaptation values, not invented canon EP claims. Never reset progress on recall. */
    public static void initialize(VillagerEntityMCA actor){
        if(actor.getPersistentData().getBoolean(INITIALIZED))return;
        var health=actor.getAttribute(Attributes.MAX_HEALTH);if(health!=null)health.setBaseValue(160);
        var melee=actor.getAttribute(Attributes.ATTACK_DAMAGE);if(melee!=null)melee.setBaseValue(12);
        var speed=actor.getAttribute(Attributes.MOVEMENT_SPEED);if(speed!=null)speed.setBaseValue(.33);
        var magic=actor.getAttribute(TensuraAttributes.MAX_MAGICULE);var aura=actor.getAttribute(TensuraAttributes.MAX_AURA);
        if(magic!=null)magic.setBaseValue(baseEp(1)*.8);if(aura!=null)aura.setBaseValue(baseEp(1)*.2);
        var existence=TensuraStorages.getExistenceFrom(actor);
        if(existence!=null){if(magic!=null)existence.setMagicule(magic.getValue());if(aura!=null)existence.setAura(aura.getValue());existence.markDirty();}
        actor.setHealth(actor.getMaxHealth());actor.getPersistentData().putBoolean(INITIALIZED,true);
    }
    private static boolean actorMatches(VillagerEntityMCA actor,State state){
        return state.phase()==Phase.MANIFESTED&&state.actor()!=null&&state.actor().equals(actor.getUUID())
         &&state.owner()!=null&&actor.getPersistentData().getBoolean(HerSummonNative.ACTOR)
         &&actor.getPersistentData().hasUUID(HerSummonNative.OWNER)&&state.owner().equals(actor.getPersistentData().getUUID(HerSummonNative.OWNER))
         &&actor.getPersistentData().getLong(HerSummonNative.GENERATION)==state.generation();
    }
    private static ServerPlayer owner(ServerLevel level,State state){
        return state.owner()==null?null:level.getServer().getPlayerList().getPlayer(state.owner());
    }
    private static boolean safeHostile(VillagerEntityMCA actor,ServerPlayer owner,LivingEntity enemy){
        return owner!=null&&owner.isAlive()&&!owner.isSpectator()&&owner.level()==actor.level()
            &&actor.distanceToSqr(owner)<=LEASH*LEASH&&enemy instanceof Enemy&&enemy.isAlive()&&enemy.level()==actor.level()
            &&enemy!=actor&&enemy!=owner&&!actor.isAlliedTo(enemy)&&!enemy.isAlliedTo(actor)&&!owner.isAlliedTo(enemy)&&!enemy.isAlliedTo(owner)
            &&actor.canAttack(enemy)&&actor.distanceToSqr(enemy)<=RANGE*RANGE&&owner.distanceToSqr(enemy)<=LEASH*LEASH;
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void durability(LivingDamageEvent.Pre event){
        if(!HerSummonNative.enabled()||!(event.getEntity() instanceof VillagerEntityMCA actor)||!(actor.level() instanceof ServerLevel level)||!actor.getPersistentData().getBoolean(HerSummonNative.ACTOR))return;
        State state=HerSummonSavedData.get(level).state();if(!actorMatches(actor,state)||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        if(!(event.getSource().getEntity() instanceof LivingEntity attacker)||attacker==actor)return;
        double ours=io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(actor);
        double theirs=io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(attacker);
        float amount=event.getNewDamage();if(Float.isFinite(amount)&&amount>0)event.setNewDamage((float)(amount*resistance(theirs,ours)));
    }
    private static float power(VillagerEntityMCA actor,float base){
        double ep=io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(actor);
        return (float)(base*Math.max(1,Math.min(5,1+(ep/500000d-1)*.45)));
    }
    @SubscribeEvent public static void attacked(LivingDamageEvent.Post event){
        if(!HerSummonNative.enabled()||!(event.getEntity().level() instanceof ServerLevel level)
            ||!Float.isFinite(event.getNewDamage())||event.getNewDamage()<=0)return;
        State state=HerSummonSavedData.get(level).state();
        if(state.phase()!=Phase.MANIFESTED)return;
        Entity e=level.getEntity(state.actor());if(!(e instanceof VillagerEntityMCA actor)||!actorMatches(actor,state)||actor.isNoAi())return;
        ServerPlayer summoner=owner(level,state);if(summoner==null)return;
        LivingEntity target=null;
        if(event.getEntity()==summoner||event.getEntity()==actor){
            if(event.getSource().getEntity() instanceof LivingEntity mob)target=mob;
        }else if(event.getSource().getEntity()==summoner)target=event.getEntity();
        if(!safeHostile(actor,summoner,target))return;
        Combat c=ACTIVE.computeIfAbsent(actor,v->new Combat());
        // Preserve a committed cast/attack against its actual original target.
        if(c.cast==null)c.threat=new Threat(target.getUUID(),level.getGameTime()+200);
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!HerSummonNative.enabled()||!(event.getEntity() instanceof VillagerEntityMCA actor)||!(actor.level() instanceof ServerLevel level)
            ||actor.isNoAi()||!actor.isAlive()||!actor.getPersistentData().getBoolean(HerSummonNative.ACTOR))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State state=data.state();
        if(!actorMatches(actor,state))return;
        ServerPlayer owner=owner(level,state);
        if(owner==null||owner.level()!=level||!owner.isAlive()||owner.isSpectator())return;
        Combat c=ACTIVE.computeIfAbsent(actor,v->new Combat());long now=level.getGameTime();
        if(c.field!=null){
            CoilField field=c.field;
            if(now>=field.expires()||field.generation()!=state.generation()||actor.distanceToSqr(field.center())>16*16)c.field=null;
            else if((field.expires()-now)%12==0)coilPulse(level,actor,owner,field.center());
        }
        // MCA puts his weapon away on its own; the sword stays out for a few more seconds of the fight.
        if(now<c.drawn&&actor.getMainHandItem().isEmpty())equipLegendary(actor);
        if(c.cast!=null){
            Cast cast=c.cast;
            if(cast.generation()!=state.generation()||now>cast.expire()||actor.distanceToSqr(owner)>LEASH*LEASH){c.cast=null;return;}
            Entity t=level.getEntity(cast.target());LivingEntity target=t instanceof LivingEntity l?l:null;
            if(target==null||!target.isAlive()){c.cast=null;return;}
            actor.getNavigation().stop();actor.getLookControl().setLookAt(target,40,40);
            if(now>=cast.release()){
                c.cast=null;c.cooldown=now+(cast.item()==EarthItem.MOSQUITO_COIL?85:55);
                if(cast.learned()!=null)releaseLearned(level,state,actor,owner,target,cast.learned());
                else release(level,data,state,actor,owner,target,cast.item());
            }
            return;
        }
        if(now<c.cooldown||actor.tickCount%5!=0)return;
        LivingEntity enemy=c.threat!=null&&now<=c.threat.expires()&&level.getEntity(c.threat.target()) instanceof LivingEntity t?t:null;
        if(!safeHostile(actor,owner,enemy)){
            if(c.threat!=null)McaBridge.clearAttackTargetIfMatches(actor,c.threat.target());c.threat=null;enemy=null;
        }
        LivingEntity heal=owner.getHealth()<owner.getMaxHealth()-1?owner:actor.getHealth()<actor.getMaxHealth()-1?actor:hurtFriend(level,actor,owner);
        EarthItem item=state.supplies().isEmpty()?null:state.supplies().getFirst();
        if(state.mastered()){
            if(heal!=null&&energy(actor,cost(EarthItem.PHARMACY_KIT)))item=EarthItem.PHARMACY_KIT;
            else if(enemy!=null){
                // Only advance for a committed attack: a target briefly out of sight
                // must not silently consume the learned-attack turn.
                int rotation=Math.floorMod(c.cursor,7);
                if(rotation==0&&energy(actor,3500)&&actor.getSensing().hasLineOfSight(enemy)){
                    LearnedMove move=null;
                    // Close up he strikes with his bare hand when the sword is not drawn, and every second time anyway.
                    boolean close=actor.distanceToSqr(enemy)<=6*6,drawn=actor.getMainHandItem().is(HerSummonNative.LEGENDARY_SWORDS);
                    if(close&&(!drawn||Math.floorDiv(c.cursor,7)%2!=0))move=LearnedMove.MANA_STRIKE;
                    else if(actor.distanceToSqr(enemy)<=24*24&&equipLegendary(actor))move=LearnedMove.MAGICAL_BLADE;
                    else if(close)move=LearnedMove.MANA_STRIKE;
                    if(move!=null){
                        McaBridge.clearAttackTargetIfMatches(actor,enemy.getUUID());
                        actor.getNavigation().stop();actor.getLookControl().setLookAt(enemy,30,30);
                        int charge=move==LearnedMove.MAGICAL_BLADE?34:20;if(move==LearnedMove.MAGICAL_BLADE)c.drawn=now+charge+10;
                        c.cast=new Cast(null,move,enemy.getUUID(),now+charge,now+charge+5,state.generation());c.cursor++;
                        HerSummonLearnedPayload.send(level,actor,move,0,charge,actor.getEyePosition(),enemy.getEyePosition());
                        return;
                    }
                }
                EarthItem[] attacks={EarthItem.SPRAY,EarthItem.BATTERY_MOUSE,EarthItem.LIGHTER,EarthItem.LASER_POINTER,EarthItem.MOSQUITO_COIL,EarthItem.ENERGY_TONIC};item=attacks[Math.max(0,rotation-1)];
            }
            else item=null;
        }
        LivingEntity intended=(item==EarthItem.BANDAGE||item==EarthItem.PHARMACY_KIT)?heal:enemy;
        if(item!=null&&intended!=null&&actor.distanceToSqr(intended)<=range(item)*range(item)
              &&(intended==actor||actor.getSensing().hasLineOfSight(intended))&&energy(actor,cost(item))){
            if(enemy!=null)McaBridge.clearAttackTargetIfMatches(actor,enemy.getUUID());
            actor.getNavigation().stop();actor.getLookControl().setLookAt(intended,30,30);
            int charge=switch(item){case LASER_POINTER->24;case SPRAY->30;case BATTERY_MOUSE->34;case LIGHTER->28;case BANDAGE->16;case PHARMACY_KIT->36;case MOSQUITO_COIL->34;case ENERGY_TONIC->25;};
            c.cast=new Cast(item,null,intended.getUUID(),now+charge,now+charge+5,state.generation());
            if(state.mastered()&&intended==enemy)c.cursor++;
            HerSummonCastPayload.send(level,actor,item,0,charge,actor.getEyePosition(),intended.getEyePosition());
            return;
        }
        if(enemy!=null){
            // Regular native weapon/hand attack fallback, never replacing the player's gifted gear.
            if(actor.getMainHandItem().isEmpty()){
                var inv=actor.getInventory();
                for(int j=0;j<inv.getContainerSize();j++){
                    var stack=inv.getItem(j);
                    if(stack.getItem() instanceof net.minecraft.world.item.SwordItem||stack.getItem() instanceof net.minecraft.world.item.AxeItem){
                        actor.setItemSlot(EquipmentSlot.MAINHAND,stack);break; // stays in the bag, see equipLegendary
                    }
                }
            }
            McaBridge.setAttackTarget(actor,enemy);
            if(actor.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof JinkyungMelee))
                actor.goalSelector.addGoal(3,new JinkyungMelee(actor));
        }else if(actor.distanceToSqr(owner)>7*7&&actor.distanceToSqr(owner)<LEASH*LEASH){
            // No forcing new native relationship/order state, just approach the active summoner.
            actor.getNavigation().moveTo(owner,1.0);
        }
    }
    private static final class JinkyungMelee extends MeleeAttackGoal {
        final VillagerEntityMCA actor;JinkyungMelee(VillagerEntityMCA actor){super(actor,1.15,false);this.actor=actor;}
        boolean valid(){
            if(!(actor.level() instanceof ServerLevel level))return false;State state=HerSummonSavedData.get(level).state();
            Combat c=ACTIVE.get(actor);LivingEntity t=actor.getTarget();return actorMatches(actor,state)&&c!=null&&c.cast==null&&c.threat!=null&&t!=null
                &&c.threat.target().equals(t.getUUID())&&level.getGameTime()<=c.threat.expires()&&safeHostile(actor,owner(level,state),t);
        }
        @Override public boolean canUse(){return valid()&&super.canUse();}
        @Override public boolean canContinueToUse(){return valid()&&super.canContinueToUse();}
    }
    private static double range(EarthItem item){return switch(item){case LASER_POINTER->28;case SPRAY->20;case BATTERY_MOUSE->24;case LIGHTER->14;case BANDAGE->10;case PHARMACY_KIT->10;case MOSQUITO_COIL->10;case ENERGY_TONIC->18;};}
    private static double cost(EarthItem item){return switch(item){case LASER_POINTER->1200;case SPRAY->1400;case BATTERY_MOUSE->1700;case LIGHTER->1600;case BANDAGE->250;case PHARMACY_KIT->1800;case MOSQUITO_COIL->2400;case ENERGY_TONIC->2200;};}
    /** Another player close by who has not just attacked his summoner or him. */
    private static boolean friend(VillagerEntityMCA actor,ServerPlayer owner,LivingEntity who){
        return who instanceof ServerPlayer p&&p!=owner&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&p.level()==actor.level()&&actor.distanceToSqr(p)<=10*10
            &&owner.getLastHurtByMob()!=p&&actor.getLastHurtByMob()!=p;
    }
    private static LivingEntity hurtFriend(ServerLevel level,VillagerEntityMCA actor,ServerPlayer owner){
        ServerPlayer worst=null;for(ServerPlayer p:level.players())if(friend(actor,owner,p)&&p.getHealth()<p.getMaxHealth()-1&&(worst==null||p.getHealth()/p.getMaxHealth()<worst.getHealth()/worst.getMaxHealth()))worst=p;
        return worst;
    }
    private static boolean energy(VillagerEntityMCA actor,double cost){
        var e=TensuraStorages.getExistenceFrom(actor);
        return e!=null&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=cost;
    }
    private static void release(ServerLevel level,HerSummonSavedData data,State s,VillagerEntityMCA actor,ServerPlayer owner,LivingEntity target,EarthItem item){
        if(!actorMatches(actor,s)||s.supplies().isEmpty()||!s.supplies().contains(item)||!energy(actor,cost(item))||actor.distanceToSqr(target)>range(item)*range(item))return;
        boolean healing=item==EarthItem.BANDAGE||item==EarthItem.PHARMACY_KIT;
        if(healing){
            if((target!=owner&&target!=actor&&!friend(actor,owner,target))||!target.isAlive()||target.getHealth()>=target.getMaxHealth()||actor.distanceToSqr(target)>RANGE*RANGE)return;
        }else if(!safeHostile(actor,owner,target))return;
        if(target!=actor&&!actor.getSensing().hasLineOfSight(target))return;
        // Break once when the actual spell is released. A resisted native hit is still expenditure.
        State next=spend(s,actor.getUUID(),item);if(!s.mastered()&&!data.change(next))return;if(next.appearance()!=s.appearance())HerSummonNative.applyAppearance(actor,next);
        var existence=TensuraStorages.getExistenceFrom(actor);existence.setMagicule(Math.max(0,existence.getMagicule()-cost(item)));existence.markDirty();
        actor.swing(InteractionHand.MAIN_HAND,true);
        Vec3 from=actor.getEyePosition().add(actor.getLookAngle().scale(.35)),to=target.getEyePosition();
        if(healing){
            target.heal(item==EarthItem.BANDAGE?Math.min(14,target.getMaxHealth()*.3f):Math.min(70,target.getMaxHealth()*.75f));
            sound(level,target.position(),item==EarthItem.BANDAGE?"bandage":"pharmacy",item==EarthItem.BANDAGE?1.5f:6);
        }else if(item==EarthItem.SPRAY){
            // Story-inspired aerosol flash and blast; no terrain edits. Distinct from Claude's laser work.
            Vec3 center=target.getBoundingBox().getCenter();
            for(LivingEntity hit:level.getEntitiesOfClass(LivingEntity.class,target.getBoundingBox().inflate(5),e->safeHostile(actor,owner,e)&&e.distanceToSqr(target)<25&&actor.getSensing().hasLineOfSight(e)))
                nativeHit(level,actor,hit,TensuraDamageTypes.LIGHT_ELEMENTAL,power(actor,350));
            sound(level,target.position(),"spray",8);
        }else if(item==EarthItem.BATTERY_MOUSE){
            // Ch5–6: the wireless mouse/battery serves as the Earth lightning conduit. No terrain edits.
            for(LivingEntity hit:level.getEntitiesOfClass(LivingEntity.class,target.getBoundingBox().inflate(4),e->safeHostile(actor,owner,e)&&e.distanceToSqr(target)<16&&actor.getSensing().hasLineOfSight(e)))
                nativeHit(level,actor,hit,TensuraDamageTypes.LIGHTNING_ELEMENTAL,power(actor,310));
            level.playSound(null,target.blockPosition(),SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.NEUTRAL,1.1f,.8f);
        }else if(item==EarthItem.MOSQUITO_COIL){
            // Ch11-12: bounded golden field around the summoner's defender, not terrain destruction.
            to=actor.position().add(0,.12,0);
            ACTIVE.computeIfAbsent(actor,v->new Combat()).field=new CoilField(to,level.getGameTime()+80,s.generation());
            coilPulse(level,actor,owner,to);
            level.playSound(null,actor.blockPosition(),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.NEUTRAL,1f,.55f);
        }else if(item==EarthItem.ENERGY_TONIC){
            // Ch18: temporary cyan aura, aerial burst and concentrated magical breath; no permanent flight.
            actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,140,2));
            actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST,140,2));
            actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,140,0));
            actor.setDeltaMovement(actor.getDeltaMovement().add(0,.65,0));
            actor.hurtMarked=true;
            for(LivingEntity hit:level.getEntitiesOfClass(LivingEntity.class,target.getBoundingBox().inflate(3),
                e->safeHostile(actor,owner,e)&&e.distanceToSqr(target)<=9&&actor.getSensing().hasLineOfSight(e)))
                nativeHit(level,actor,hit,TensuraDamageTypes.MAGIC_GENERIC,power(actor,345));
            level.playSound(null,actor.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.NEUTRAL,1.2f,.7f);
        }else if(item==EarthItem.LASER_POINTER){
            // One thin line that goes through everybody who stands in it. The land only looks melted, no block is ever touched.
            Vec3 dir=to.subtract(from).normalize();double reach=from.distanceTo(to)+24;
            for(LivingEntity enemy:level.getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(reach),e->e==target||safeHostile(actor,owner,e)&&actor.getSensing().hasLineOfSight(e))){
                Vec3 dv=enemy.getBoundingBox().getCenter().subtract(from);double along=dv.dot(dir);
                if(enemy==target||along>0&&along<reach&&dv.subtract(dir.scale(along)).length()<=1.6+enemy.getBbWidth()*.5)nativeHit(level,actor,enemy,TensuraDamageTypes.LIGHT_ELEMENTAL,power(actor,enemy==target?700:450));
            }
            sound(level,actor.position(),"laser",10);
        }else{
            // Narrow directional sweep, no fire block placements, and only the selected threat plus hostile enemies actually in its corridor.
            Vec3 dir=to.subtract(from).normalize();
            var candidates=level.getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(14),e->safeHostile(actor,owner,e)&&actor.getSensing().hasLineOfSight(e));
            for(LivingEntity enemy:candidates){
                Vec3 dv=enemy.getBoundingBox().getCenter().subtract(from);double along=dv.dot(dir);
                double lateral=dv.subtract(dir.scale(along)).lengthSqr();
                if(enemy==target||along>=0&&along<=14&&lateral<=Math.pow(1+along*.16,2)){
                    if(nativeHit(level,actor,enemy,TensuraDamageTypes.FIRE_ELEMENTAL,power(actor,220)))enemy.igniteForSeconds(3);
                }
            }
            sound(level,actor.position(),"lighter",3);
        }
        HerSummonCastPayload.send(level,actor,item,1,switch(item){case LASER_POINTER->80;case SPRAY->64;case BATTERY_MOUSE->55;case LIGHTER->64;case BANDAGE->44;case PHARMACY_KIT->80;case MOSQUITO_COIL->80;case ENERGY_TONIC->70;},from,to);
    }
    /** Our own sound, heard about sixteen blocks away for each point of volume; the files themselves are no louder for it. */
    private static void sound(ServerLevel level,Vec3 at,String name,float volume){
        var event=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","her_summon."+name));
        level.playSound(null,at.x,at.y+1,at.z,net.minecraft.core.Holder.direct(event),SoundSource.NEUTRAL,volume,1f);
    }
    private static void coilPulse(ServerLevel level,VillagerEntityMCA actor,ServerPlayer owner,Vec3 center){
        var box=new net.minecraft.world.phys.AABB(center.x-8,center.y-2,center.z-8,center.x+8,center.y+7,center.z+8);
        for(LivingEntity hit:level.getEntitiesOfClass(LivingEntity.class,box,e->safeHostile(actor,owner,e)&&e.distanceToSqr(center)<=64&&actor.getSensing().hasLineOfSight(e))){
            nativeHit(level,actor,hit,TensuraDamageTypes.FIRE_ELEMENTAL,power(actor,78));
        }
    }
    /** MCA empties a villager's hands after a fight, so what he fights with stays in his bag and his hand only holds that same stack.
     * Taking it out of the bag would lose it for good. */
    private static boolean equipLegendary(VillagerEntityMCA actor){
        var inv=actor.getInventory();
        for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND})if(!keep(actor,slot))return actor.getMainHandItem().is(HerSummonNative.LEGENDARY_SWORDS);
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(HerSummonNative.LEGENDARY_SWORDS)){
            if(actor.getOffhandItem()==inv.getItem(i))actor.setItemSlot(EquipmentSlot.OFFHAND,net.minecraft.world.item.ItemStack.EMPTY);
            if(actor.getMainHandItem()!=inv.getItem(i))actor.setItemSlot(EquipmentSlot.MAINHAND,inv.getItem(i));
            return true;
        }
        return false;
    }
    /** What is only in his hand goes into the bag as well. False if there is no room for it. */
    private static boolean keep(VillagerEntityMCA actor,EquipmentSlot slot){
        var held=actor.getItemBySlot(slot);if(held.isEmpty())return true;var inv=actor.getInventory();int free=-1;
        for(int i=0;i<inv.getContainerSize();i++){var in=inv.getItem(i);if(in==held||net.minecraft.world.item.ItemStack.matches(in,held))return true;if(in.isEmpty()&&free<0)free=i;}
        if(free<0)return false;
        inv.setItem(free,held);return true;
    }
    private static void releaseLearned(ServerLevel level,State s,VillagerEntityMCA actor,ServerPlayer owner,LivingEntity target,LearnedMove move){
        boolean blade=move==LearnedMove.MAGICAL_BLADE;
        double range=blade?24:6;
        if(!s.mastered()||!actorMatches(actor,s)||!energy(actor,3500)||!safeHostile(actor,owner,target)
            ||actor.distanceToSqr(target)>range*range||!actor.getSensing().hasLineOfSight(target)
            ||blade&&!equipLegendary(actor))return;
        var ex=TensuraStorages.getExistenceFrom(actor);ex.setMagicule(Math.max(0,ex.getMagicule()-3500));ex.markDirty();
        actor.swing(InteractionHand.MAIN_HAND,true);
        Vec3 from=actor.getEyePosition().add(actor.getLookAngle().scale(.35)),to=target.getBoundingBox().getCenter();
        Vec3 dir=to.subtract(from).normalize();
        for(LivingEntity hit:level.getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(range),
            e->safeHostile(actor,owner,e)&&actor.getSensing().hasLineOfSight(e))){
            Vec3 dv=hit.getBoundingBox().getCenter().subtract(from);double along=dv.dot(dir);
            if(hit==target||along>=0&&along<=range&&dv.subtract(dir.scale(along)).lengthSqr()<Math.pow(blade?1.5+along*.13:1.4,2))
                nativeHit(level,actor,hit,blade?TensuraDamageTypes.AURA_SLASH:TensuraDamageTypes.MAGIC_GENERIC,power(actor,blade?480:300));
        }
        // Native sword damage rules remain meaningful; Earth utility mastery is independent.
        if(blade){actor.getMainHandItem().hurtAndBreak(1,actor,EquipmentSlot.MAINHAND);ACTIVE.computeIfAbsent(actor,v->new Combat()).drawn=level.getGameTime()+160;}
        level.playSound(null,actor.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.NEUTRAL,1.2f,.55f);
        HerSummonLearnedPayload.send(level,actor,move,1,blade?55:34,from,to);
        if(Boolean.getBoolean("hearthwright.her.summon.fixture"))System.out.println("HER_SUMMON learned release "+move);
    }
    private static boolean nativeHit(ServerLevel level,VillagerEntityMCA actor,LivingEntity target,ResourceKey<DamageType> kind,float amount){
        return target.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(kind),actor,actor),amount);
    }
}
