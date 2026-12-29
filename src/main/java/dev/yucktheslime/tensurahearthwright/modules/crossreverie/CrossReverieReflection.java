package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import java.util.*;

/** Ring reflects only attributed magic; use the original damage holder and native hurt pipeline.
 * No replacement projectile, repeated mana payment, changed health caps or forced damage. */
public final class CrossReverieReflection {
    private CrossReverieReflection(){}
    private static final TagKey<DamageType> MAGIC=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","reflectable_magic"));
    private static final TagKey<DamageType> PHYSICAL=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura","is_physical"));
    private static final TagKey<DamageType> DRAGON_BREATH=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","dragon_breath_exceptions"));
    private static final TagKey<DamageType> RETURNED=TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","non_reflectable_returns"));
    private static final ThreadLocal<Boolean> RETURNING=ThreadLocal.withInitial(()->false);
    private static final Map<ServerPlayer,Map<UUID,Long>> RECENT=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> LAST_WARD=new WeakHashMap<>();
    static boolean equipped(ServerPlayer p){return ringAuthorized(p)&&!CrossReverieChoice.protectedNow(p);}
    public static boolean gorgonImmune(Entity target){return target instanceof ServerPlayer holder&&ringAuthorized(holder);}
    private static boolean ringAuthorized(ServerPlayer p){
        if(p==null||!p.isAlive()||p.isCreative()||p.isSpectator()
            ||!p.serverLevel().getServer().isSameThread()
            ||CrossReverieAuthority.current(p).filter(s->s.hasRelic(CrossReverieRules.Relic.DEMON_LORD_RING)).isEmpty())return false;
        return wearingRing(p);
    }
    static boolean wearingRing(ServerPlayer p){
        return p.getMainHandItem().is(ModItems.DEMON_LORDS_RING.get())||p.getOffhandItem().is(ModItems.DEMON_LORDS_RING.get())
            ||ModList.get().isLoaded("curios")&&CuriosRing.equipped(p);
    }
    private static final class CuriosRing {
        static boolean equipped(ServerPlayer p){
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p)
                .flatMap(inv->inv.findFirstCurio(ModItems.DEMON_LORDS_RING.get())).isPresent();
        }
    }
    public static boolean magic(DamageSource s){
        if(s.is(DRAGON_BREATH)||s.is(RETURNED)||s.is(PHYSICAL))return false;
        if(s instanceof TensuraDamageSource ts&&ts.tensura$isPhysicalConverted())return false;
        if(s.is(MAGIC))return true;
        if(s instanceof TensuraDamageSource ts&&ts.tensura$getMagicType()!=null)return true;
        return ModList.get().isLoaded("irons_spellbooks")&&IronAdapter.isSpell(s);
    }
    private static LivingEntity originalCaster(Entity source){
        if(source instanceof Projectile projectile)source=projectile.getOwner();
        else if(source instanceof AreaEffectCloud cloud)source=cloud.getOwner();
        return source instanceof LivingEntity living?living:null;
    }
    private static boolean canReturn(ServerPlayer holder,LivingEntity caster){
        return caster!=null&&caster!=holder&&caster.isAlive()&&!caster.isRemoved()&&caster.level()==holder.level()
            &&equipped(holder);
    }
    private static void remember(ServerPlayer holder,LivingEntity caster){
        var map=RECENT.computeIfAbsent(holder,k->new HashMap<>());long now=holder.level().getGameTime();
        map.values().removeIf(until->until<now);
        if(map.size()<64||map.containsKey(caster.getUUID()))map.put(caster.getUUID(),now+3);
    }
    private static void show(ServerPlayer holder,LivingEntity caster){
        long now=holder.level().getGameTime(),last=LAST_WARD.getOrDefault(holder,Long.MIN_VALUE/2);
        if(now-last>=4){LAST_WARD.put(holder,now);CrossReverieReflectionCue.send(holder,caster);}

    }
    private static boolean returnDamage(ServerPlayer holder,LivingEntity caster,DamageSource source,float amount,java.util.function.Consumer<LivingEntity> onAccepted){
        return returnDamage(holder,caster,source,amount,onAccepted,false);
    }
    private static boolean returnDamage(ServerPlayer holder,LivingEntity caster,DamageSource source,float amount,java.util.function.Consumer<LivingEntity> onAccepted,boolean explicitMagic){
        return returnDamage(holder,caster,source,amount,onAccepted,explicitMagic,null);
    }
    private static boolean returnDamage(ServerPlayer holder,LivingEntity caster,DamageSource source,float amount,java.util.function.Consumer<LivingEntity> onAccepted,boolean explicitMagic,java.util.function.Consumer<Boolean> nativeOutcome){
        if(RETURNING.get()||!canReturn(holder,caster)||!explicitMagic&&!magic(source)||!Float.isFinite(amount)||amount<=0)return false;
        remember(holder,caster);
        RETURNING.set(true);
        try {
            // Preserve spell element, damage type tags and native defenses. The holder is now the attacker.
            var returned=returnedSource(source,holder);
            float before=caster.getHealth(); boolean accepted=caster.hurt(returned,amount);
            if(nativeOutcome!=null)nativeOutcome.accept(accepted);
            if(Boolean.getBoolean("hearthwright.diablo.attack.fixture")) System.out.println("DIABLO_REFLECTION return type="+returned.typeHolder().unwrapKey()+" amount="+amount+" source="+holder.getUUID()+" caster="+caster.getUUID()+" accepted="+accepted+" health="+before+"->"+caster.getHealth()+" invul="+caster.isInvulnerable()+" absorption="+caster.getAbsorptionAmount()+" hurtTime="+caster.invulnerableTime);
            if(accepted&&caster.isAlive()){
                if(onAccepted!=null)onAccepted.accept(caster);
                if(ModList.get().isLoaded("irons_spellbooks"))IronAdapter.status(source,caster);
            }
            show(holder,caster);
        }finally{RETURNING.remove();}
        return true;
    }
    private static DamageSource returnedSource(DamageSource source,ServerPlayer holder){
        if(ModList.get().isLoaded("irons_spellbooks")){
            DamageSource typed=IronAdapter.source(source,holder);
            if(typed!=null)return typed;
        }
        DamageSource returned=new DamageSource(source.typeHolder(),holder,holder);
        if(source instanceof TensuraDamageSource from&&returned instanceof TensuraDamageSource to){
            if(from.tensura$getMagicType()!=null)to.tensura$setMagicType(from.tensura$getMagicType());
            if(from.tensura$getElement()!=null)to.tensura$setElement(from.tensura$getElement());
        }
        return returned;
    }
    private static final class IronAdapter {
        static boolean isSpell(DamageSource source){return source instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource;}
        static DamageSource source(DamageSource source,ServerPlayer holder){
            if(!(source instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource spell))return null;
            // Match the installed native spell class and school; keep ordinary i-frame and lifesteal policy.
            return io.redspace.ironsspellbooks.damage.SpellDamageSource.source(holder,holder,spell.spell());
        }
        static void status(DamageSource source,LivingEntity target){
            if(source instanceof io.redspace.ironsspellbooks.damage.SpellDamageSource spell){
                int cold=spell.getFreezeTicks(),fire=spell.getFireTime();
                if(cold>0)target.setTicksFrozen(Math.max(target.getTicksFrozen(),cold));
                if(fire>0)target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(),fire));
            }
        }
    }
    static boolean explicitMagicDamage(ServerPlayer holder,LivingEntity caster,DamageSource source,float amount){return returnDamage(holder,caster,source,amount,null,true);}
    /** Scoped Ars Nouveau Explosion glyph: native constructor caster, actual calculated damage,
     * and exact native blast vector. No global vanilla explosion classification. */
    public static boolean arsExplosionDamage(Entity target,Entity originalCaster,DamageSource source,float amount,net.minecraft.world.level.Explosion explosion){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||CrossReverieArsAdapter.returningTo(holder)||!equipped(holder)
            ||source.is(DRAGON_BREATH)||source.is(RETURNED)||originalCaster==holder)return false;
        if(originalCaster instanceof LivingEntity caster&&!(caster instanceof net.neoforged.neoforge.common.util.FakePlayer)
            &&canReturn(holder,caster)&&!caster.ignoreExplosion(explosion)){
            returnDamage(holder,caster,source,amount,null,true);
        }
        // A known native spell with an unavailable caster is absorbed, never sent to a fake entity.
        return true;
    }
    /** Raw native player knockback vector is unmitigated. Return its magnitude and
     * vertical component, with horizontal travel toward the original caster; apply the
     * caster's actual explosion-knockback resistance, not the wearer's. */
    public static void arsExplosionImpulse(ServerPlayer holder,Entity originalCaster,net.minecraft.world.phys.Vec3 raw,
                                           net.minecraft.world.level.Explosion explosion){
        if(RETURNING.get()||!(originalCaster instanceof LivingEntity caster)
            ||caster instanceof net.neoforged.neoforge.common.util.FakePlayer
            ||!canReturn(holder,caster)||caster.ignoreExplosion(explosion)
            ||!Double.isFinite(raw.x)||!Double.isFinite(raw.y)||!Double.isFinite(raw.z))return;
        double resistance=net.minecraft.util.Mth.clamp(caster.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE),0,1);
        if(resistance>=1)return;
        var horizontal=caster.position().subtract(holder.position()).multiply(1,0,1).normalize();
        double magnitude=Math.sqrt(raw.x*raw.x+raw.z*raw.z);
        var impulse=new net.minecraft.world.phys.Vec3(horizontal.x*magnitude,raw.y,horizontal.z*magnitude).scale(1-resistance);
        caster.setDeltaMovement(caster.getDeltaMovement().add(impulse));caster.hurtMarked=true;caster.hasImpulse=true;
        show(holder,caster);
    }
    /** Exact Sun's Blessing hit paths. Only native Mowzie call-site mixins invoke these:
     * mobProjectile and source-less onFire are never globally classified as magic. */
    public static boolean mowzieSunstrike(Entity target,LivingEntity caster,DamageSource source,float amount,boolean fire){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||!equipped(holder))return false;
        if(caster==holder)return false;
        if(canReturn(holder,caster)){
            returnDamage(holder,caster,source,amount,accepted->{
                // Native Sunstrike clears i-frames after successful first hit and ignites
                // for three seconds only if its second fire hit succeeds.
                if(fire)accepted.igniteForSeconds(3.0f);
                else accepted.invulnerableTime=0;
            },true);
        }
        return true;
    }
    @FunctionalInterface
    public interface NativeMixedSunDamage{
        boolean apply(LivingEntity target,DamageSource projectile,float projectileAmount,DamageSource fire,float fireAmount);
    }
    /** For Solar Beam and Supernova, re-run native Mowzie DamageUtil exactly once on the real caster.
     * This preserves both independently mitigated damage components and native mixed-hit bookkeeping. */
    public static boolean mowzieMixedSun(LivingEntity target,DamageSource projectile,float projectileAmount,
                                       DamageSource fire,float fireAmount,boolean supernova,NativeMixedSunDamage damage){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||!equipped(holder))return false;
        LivingEntity caster=originalCaster(projectile.getEntity());
        if(caster==holder)return false;
        // Native DamageUtil is a no-op for allies. No phantom attack on an allied or invalid caster.
        if(!canReturn(holder,caster)||target.isAlliedTo(caster))return true;
        if(!Float.isFinite(projectileAmount)||!Float.isFinite(fireAmount)||projectileAmount<=0||fireAmount<=0)return true;
        remember(holder,caster);
        RETURNING.set(true);
        try {
            // Preserve native source-less fire component so native DamageUtil does not add
            // attacker knockback which was not present in the original spell.
            boolean hitFire=damage.apply(caster,returnedSource(projectile,holder),projectileAmount,fire,fireAmount);
            if(supernova&&hitFire&&caster.isAlive()){
                var away=caster.position().subtract(holder.position()).normalize();
                caster.knockback(0.4,-away.x,-away.z);
                caster.igniteForSeconds(5.0f);
            }
            show(holder,caster);
        }finally{RETURNING.remove();}
        return true;
    }
    /** Mowzie 1.8.2 uses vanilla source-less freeze damage followed by native FrozenData.
     * Only the exact Ice Breath / Ice Ball invocation supplies original caster provenance. */
    public static boolean mowzieIce(Entity effect,Entity target,DamageSource source,float amount,float freeze){
        if(!(target instanceof ServerPlayer holder)||!equipped(holder))return false;
        LivingEntity caster=MowzieAccess.caster(effect);
        return returnDamage(holder,caster,source,amount,e->MowzieAccess.freeze(e,freeze),true);
    }
    private static final class MowzieAccess {
        private static java.lang.reflect.Method caster,getData,addFreeze;
        private static Object frozenHolder;
        private static synchronized boolean init(){
            if(caster!=null&&getData!=null&&addFreeze!=null)return true;
            try{
                var magic=Class.forName("com.bobmowzie.mowziesmobs.server.entity.effects.EntityMagicEffect");
                var data=Class.forName("com.bobmowzie.mowziesmobs.server.capability.DataHandler");
                var frozen=Class.forName("com.bobmowzie.mowziesmobs.server.capability.FrozenData");
                caster=magic.getMethod("getCaster");
                getData=data.getMethod("getData",Entity.class,net.neoforged.neoforge.registries.DeferredHolder.class);
                frozenHolder=data.getField("FROZEN_DATA").get(null);
                addFreeze=frozen.getMethod("addFreezeProgress",LivingEntity.class,float.class);
                return true;
            }catch(ReflectiveOperationException|LinkageError ex){return false;}
        }
        static LivingEntity caster(Entity effect){
            if(!init())return null;
            try{return caster.invoke(effect) instanceof LivingEntity l?l:null;}catch(ReflectiveOperationException|IllegalArgumentException ex){return null;}
        }
        static void freeze(LivingEntity target,float amount){
            if(!init())return;
            try{addFreeze.invoke(getData.invoke(null,target,frozenHolder),target,amount);}catch(ReflectiveOperationException|IllegalArgumentException ignored){}
        }
    }
    /** Exact staff impulse provenance: reflect the native knockback itself, no invented health damage. */
    static boolean reflectStaffPulse(LivingEntity caster,LivingEntity target,double strength){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||!canReturn(holder,caster)
            ||!Double.isFinite(strength)||strength<=0)return false;
        RETURNING.set(true);
        try{CrossReverieStaffItem.knockAway(holder,caster,strength);show(holder,caster);}
        finally{RETURNING.remove();}
        return true;
    }
    /** Our own spells can additionally reflect their full accepted-hit status behavior. */
    static boolean nativeSpell(ServerPlayer caster,LivingEntity target,DamageSource source,float amount,java.util.function.Consumer<LivingEntity> onAccepted){
        return target instanceof ServerPlayer holder&&returnDamage(holder,caster,source,amount,onAccepted);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onMagicDamage(LivingIncomingDamageEvent event){
        if(event.isCanceled()||!(event.getEntity() instanceof ServerPlayer holder)||RETURNING.get()||CrossReverieArsAdapter.returningTo(holder))return;
        var source=event.getSource();
        if(!equipped(holder)||!magic(source)||!Float.isFinite(event.getAmount())||event.getAmount()<=0)return;
        LivingEntity caster=originalCaster(source.getEntity());
        if(caster==null)caster=originalCaster(source.getDirectEntity());
        boolean valid=canReturn(holder,caster);
        if(Boolean.getBoolean("hearthwright.diablo.attack.fixture")) System.out.println("DIABLO_REFLECTION incoming type="+source.typeHolder().unwrapKey()+" amount="+event.getAmount()+" holder="+holder.getUUID()+" caster="+(caster==null?"none":caster.getUUID())+" validCaster="+valid+" hp="+holder.getHealth());
        event.setCanceled(true);
        if(valid)returnDamage(holder,caster,source,event.getAmount(),null);
    }
    /** Earth Jail checks native accepted hurt before its resistance/aftereffect branch.
     * null means ordinary cast; false means ward intercepted but native return was not accepted. */
    public static Boolean tensuraEarthJailHit(LivingEntity target,DamageSource source,float amount,LivingEntity nativeCaster){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||!equipped(holder)||nativeCaster==holder
            ||!source.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.EARTH_ELEMENTAL)
            ||source.is(DRAGON_BREATH)||source.is(RETURNED))return null;
        boolean[] accepted={false};
        if(source.getEntity()==nativeCaster&&canReturn(holder,nativeCaster)
            &&!(nativeCaster instanceof net.neoforged.neoforge.common.util.FakePlayer))
            returnDamage(holder,nativeCaster,source,amount,null,true,value->accepted[0]=value);
        return accepted[0];
    }
    /** Mental Crush uses Tensura's direct spiritual pool, not the ordinary hurt event.
     * Only its exact native target selection may request this ward. */
    public static boolean mentalCrushWard(LivingEntity target,LivingEntity caster){
        return !RETURNING.get()&&target instanceof ServerPlayer holder&&holder!=caster&&equipped(holder);
    }
    public static LivingEntity mentalCrushRecipient(ServerPlayer holder,LivingEntity nativeCaster){
        return canReturn(holder,nativeCaster)&&!(nativeCaster instanceof net.neoforged.neoforge.common.util.FakePlayer)?nativeCaster:holder;
    }
    private static boolean mentalCrushEligible(ServerPlayer holder,LivingEntity nativeCaster){
        return canReturn(holder,nativeCaster)&&!(nativeCaster instanceof net.neoforged.neoforge.common.util.FakePlayer)
            &&!nativeCaster.isSpectator()&&!nativeCaster.hasInfiniteMaterials()
            &&(!(nativeCaster instanceof net.minecraft.world.entity.player.Player player)||!player.getAbilities().invulnerable)
            &&!io.github.manasmods.tensura.damage.TensuraDamageHelper.hasSpiritualDamageImmunity(nativeCaster.level(),nativeCaster,holder);
    }
    public static boolean mentalCrushSpiritual(ServerPlayer holder,LivingEntity nativeCaster,Entity actualSource,DamageSource source,float amount,float resistance){
        if(RETURNING.get()||actualSource!=nativeCaster||source.getEntity()!=nativeCaster
            ||!source.is(io.github.manasmods.tensura.damage.TensuraDamageTypes.MIND_CRUSH)
            ||!mentalCrushEligible(holder,nativeCaster))return false;
        RETURNING.set(true);
        try{
            boolean applied=io.github.manasmods.tensura.damage.TensuraDamageHelper.directSpiritualHurt(nativeCaster,holder,returnedSource(source,holder),amount,resistance);
            show(holder,nativeCaster);return applied;
        }finally{RETURNING.remove();}
    }
    /** Actual native aftereffects are independent of the spiritual event's accepted result.
     * Native absolute spiritual immunity still protects the returned recipient. */
    public static boolean mentalCrushStatus(ServerPlayer holder,LivingEntity nativeCaster,MobEffectInstance effect,
                                              java.util.function.BiConsumer<LivingEntity,ServerPlayer> apply){
        if(!mentalCrushEligible(holder,nativeCaster))return true;
        return tensuraNativeStatus(holder,effect,nativeCaster,apply);
    }
    /** Exact native Tensura status spell invocation, never a generic vanilla-effect classification. */
    public static boolean tensuraNativeStatus(LivingEntity target,MobEffectInstance effect,Entity origin){
        return tensuraNativeStatus(target,effect,origin,(caster,holder)->caster.addEffect(new MobEffectInstance(effect),holder));
    }
    /** Native callers that attach ability/source metadata supply their exact native apply operation. */
    public static boolean tensuraNativeStatus(LivingEntity target,MobEffectInstance effect,Entity origin,
                                               java.util.function.BiConsumer<LivingEntity,ServerPlayer> apply){
        if(RETURNING.get()||!(target instanceof ServerPlayer holder)||!equipped(holder)||origin==holder
            ||effect==null||effect.getEffect().value().isBeneficial())return false;
        LivingEntity caster=origin instanceof LivingEntity living?living:null;
        if(canReturn(holder,caster)&&!(caster instanceof net.neoforged.neoforge.common.util.FakePlayer)
            &&!caster.hasInfiniteMaterials()&&!caster.isSpectator()
            &&(!(caster instanceof net.minecraft.world.entity.player.Player player)||!player.getAbilities().invulnerable)){
            RETURNING.set(true);
            try{apply.accept(caster,holder);show(holder,caster);}
            finally{RETURNING.remove();}
        }
        // Exact harmful native spell with unavailable or protected caster is absorbed.
        return true;
    }
    /** Reflect source-attributed harmful spell effects. Do not guess the source of potions,
     * food, environmental or unrelated physical-effect applications. Pure magic mods must
     * expose the originating entity or a native adapter to participate. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onMagicEffect(MobEffectEvent.Applicable event){
        if(event.getResult()==MobEffectEvent.Applicable.Result.DO_NOT_APPLY||RETURNING.get()
            ||!(event.getEntity() instanceof ServerPlayer holder)||CrossReverieArsAdapter.returningTo(holder)||event.getEffectInstance()==null
            ||event.getEffectInstance().getEffect().value().isBeneficial())return;
        Entity origin=event.getEffectSource();LivingEntity caster=originalCaster(origin);
        boolean nativeMagic=false;
        if(event.getEffectInstance() instanceof io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance ts
            &&ts.tensura$getSourceAbility()!=null
            &&ts.tensura$getSourceAbility().getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic){
            nativeMagic=true;
            if(ts.tensura$getSource()!=null&&holder.serverLevel().getEntity(ts.tensura$getSource()) instanceof LivingEntity l)caster=l;
        }
        if(!equipped(holder))return;
        boolean attributed=nativeMagic||origin instanceof ThrownPotion||origin instanceof AreaEffectCloud
            ||origin instanceof Projectile&&Set.of("irons_spellbooks","ars_nouveau").contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(origin.getType()).getNamespace())
            ||caster!=null&&RECENT.getOrDefault(holder,Map.of()).getOrDefault(caster.getUUID(),-1L)>=holder.level().getGameTime();
        if(!attributed)return;
        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        if(!canReturn(holder,caster))return;
        RETURNING.set(true);
        try{caster.addEffect(new MobEffectInstance(event.getEffectInstance()),holder);show(holder,caster);}
        finally{RETURNING.remove();}
    }
}

