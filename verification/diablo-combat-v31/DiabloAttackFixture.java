package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageSource;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** COPY INTO DISPOSABLE CI CHECKOUT ONLY. Never distribute or commit to production src.
 * Enabled solely by -Dhearthwright.diablo.attack.fixture=true on isolated server process.
 * This fixture seeds proof/energy through actual package-private ledger and native bridge;
 * actual press/release, native damage, cooldown and hostile guards are unchanged production code.
 */
@EventBusSubscriber(modid="tensura_hearthwright")
public final class DiabloAttackFixture {
    private static final String ENABLE="hearthwright.diablo.attack.fixture";
    private static final Map<UUID,Run> RUNS=new HashMap<>();
    private static final Map<UUID,String> LAST=new HashMap<>();
    private record Aftermath(Run run,long expiry){}
    private static final Map<UUID,Aftermath> AFTERMATH=new HashMap<>();
    private static boolean enabled(){return Boolean.getBoolean(ENABLE);}
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    private static class Run {
        final Page page; final String label; final int hold; final Mob hostile,secondary,neutral; final float hostileHealth,secondaryHealth,neutralHealth;
        final Vec3 secondStart,center;
        long stageTick; boolean started,release; int damageTick=-1; double expected,debit,minSecondDistance;
        Run(Page page,String label,int hold,Mob hostile,Mob secondary,Mob neutral,long tick){
            this.page=page;this.label=label;this.hold=hold;this.hostile=hostile;this.secondary=secondary;this.neutral=neutral;
            hostileHealth=hostile.getHealth();secondaryHealth=secondary.getHealth();neutralHealth=neutral.getHealth();apocalypsePrevHealth=hostileHealth;
            secondStart=secondary.position();center=hostile.position();minSecondDistance=secondStart.distanceTo(center);
            stageTick=tick;
        }
        int bulletShots;long bulletDeadline;
        int mineCount,coldDuration,coldAmplifier=-1;
        int bowStage,bleedHits,secondaryBleedHits;boolean woundBlindness,woundParalysis,secondBlindness,secondParalysis,mirrorBurnFirst,mirrorBurnSecond;float beamHealth=Float.NaN,secondBeamHealth=Float.NaN,bowPitch=Float.NaN,bowYaw=Float.NaN;
        Mob offBeam;float offBeamHealth;
        float matoiEarlyHealth=Float.NaN;
        int apocalypseHits,apocalypseLastHit=-1;float apocalypsePrevHealth;
        final Map<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState> apocalypseBlocks=new LinkedHashMap<>();
        int oldPreset=-1; io.github.manasmods.tensura.storage.ability.AbilitySlot oldSlot;
        boolean nativeHold;
        void cleanup(){hostile.discard();secondary.discard();neutral.discard();if(offBeam!=null)offBeam.discard();}
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!enabled())return;
        event.getDispatcher().register(Commands.literal("diabloattackfixture").requires(source->source.hasPermission(2))
            .then(Commands.literal("terrain_on").executes(ctx->{
                dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.CROSS_REVERIE_TERRAIN.set(true);
                ctx.getSource().sendSuccess(()->Component.literal("White Nova terrain mode: "+dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.CROSS_REVERIE_TERRAIN.get()),false);return 1;
            }))
            .then(Commands.literal("ars").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                boolean old=p.isInvulnerable();String result;
                try{p.setInvulnerable(false);result=ArsReflectionFixture.verify(p);}
                finally{p.setInvulnerable(old);}
                ctx.getSource().sendSuccess(()->Component.literal(result),false);return result.startsWith("PASS")?1:0;
            }))
            .then(Commands.literal("gorgon").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                var old=p.getOffhandItem().copy();boolean oldInvulnerable=p.isInvulnerable();
                String result;
                try{p.setInvulnerable(false);p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,new net.minecraft.world.item.ItemStack(dev.yucktheslime.tensurahearthwright.registry.ModItems.DEMON_LORDS_RING.get()));result=p.isInvulnerable()?"FAIL fixture could not remove external invulnerability":IafGorgonImmunityFixture.verify(p);}
                finally{p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,old);p.setInvulnerable(oldInvulnerable);}
                ctx.getSource().sendSuccess(()->Component.literal(result),false);return result.startsWith("PASS")?1:0;
            }))
            .then(Commands.literal("reflection_and_return").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                String result=verifyReflectionAndReturn(p);
                ctx.getSource().sendSuccess(()->Component.literal(result),false);return result.startsWith("PASS")?1:0;
            }))
            .then(Commands.literal("status").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                Run r=RUNS.get(p.getUUID());
                String result=r==null?LAST.getOrDefault(p.getUUID(),"NO_RESULT"):
                    "RUNNING "+r.page+" stage="+(!r.started?"SETUP":!r.release?"CHARGING":"ACTIVE")+" age="+(now(p)-r.stageTick);
                ctx.getSource().sendSuccess(()->Component.literal(result),false);return 1;
            }))
            .then(Commands.argument("page",StringArgumentType.word()).executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                Page page;String label=StringArgumentType.getString(ctx,"page").toUpperCase(Locale.ROOT);
                try{page=switch(label){case "FREEZIA","FREEZE_CLOSE"->Page.FREEZE_ZONE;case "SUPER_MINE"->Page.MAGIC_MINE;case "CHARGED_LIGHTNING"->Page.MATOI_IZUNA;case "GREATER_DARK_PRESS"->Page.DARK_PRESS;default->Page.valueOf(label);};}
                catch(IllegalArgumentException bad){ctx.getSource().sendFailure(Component.literal("Unknown combat page"));return 0;}
                String error=start(p,page,label);
                if(error!=null){ctx.getSource().sendFailure(Component.literal(error));return 0;}
                ctx.getSource().sendSuccess(()->Component.literal("STARTED "+label+"; poll diabloattackfixture status"),false);return 1;
            })));
    }
    private static boolean reflectionTrace;
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST,receiveCanceled=true)
    public static void reflectionIncomingTrace(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        if(reflectionTrace)System.out.println("DIABLO_REFLECTION trace incoming target="+event.getEntity().getUUID()+" type="+event.getSource().typeHolder().unwrapKey()+" amount="+event.getAmount()+" canceled="+event.isCanceled());
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void reflectionPreTrace(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event){
        if(reflectionTrace)System.out.println("DIABLO_REFLECTION trace pre target="+event.getEntity().getUUID()+" amount="+event.getNewDamage());
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void reflectionPostTrace(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(reflectionTrace)System.out.println("DIABLO_REFLECTION trace post target="+event.getEntity().getUUID()+" amount="+event.getNewDamage());
    }
    private static String verifyReflectionAndReturn(ServerPlayer p){
        String pools=prepareNativePools(p);if(pools!=null)return pools;
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        var origin=p.position();var level=p.serverLevel();
        var caster=spawn(p,EntityType.ZOMBIE,origin.add(0,0,4));
        if(caster==null)return "FAIL reflection caster spawn";
        boolean oldInvulnerable=p.isInvulnerable();
        try{
            p.setInvulnerable(false);
            if(p.isInvulnerable()||p.getAbilities().invulnerable)return "FAIL external fixture invulnerability still enabled";
            var ring=new net.minecraft.world.item.ItemStack(dev.yucktheslime.tensurahearthwright.registry.ModItems.DEMON_LORDS_RING.get());
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,ring);
            var registry=level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
            if(!CrossReverieReflection.equipped(p))return "FAIL entitled ring offhand";
            for(String id:List.of("minecraft:magic","tensura:magic","irons_spellbooks:fire_magic")){
                var key=net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse(id));
                var source=new DamageSource(registry.getHolderOrThrow(key),caster,caster);
                if(!CrossReverieReflection.magic(source))return "FAIL native magic tag "+id;
                float before=p.getHealth(),enemy=caster.getHealth();p.invulnerableTime=0;caster.invulnerableTime=0;
                var playerData=TensuraStorages.getPlayerDataFrom(p);
                int nativeDodge=playerData==null?-1:playerData.getDodgeInvulnerability();
                if(playerData!=null){playerData.setDodgeInvulnerability(0);playerData.markDirty();}
                boolean hurt; reflectionTrace=true; try{hurt=p.hurt(source,20);} finally{reflectionTrace=false;if(playerData!=null&&nativeDodge>0){playerData.setDodgeInvulnerability(nativeDodge);playerData.markDirty();}}
                System.out.println("DIABLO_REFLECTION fixture id="+id+" playerHurt="+hurt+" player="+before+"->"+p.getHealth()+" caster="+enemy+"->"+caster.getHealth()+" priorDodge="+nativeDodge+" playerInvul="+p.isInvulnerable()+" playerAbilityInvul="+p.getAbilities().invulnerable+" casterInvul="+caster.isInvulnerable()+" casterAbsorption="+caster.getAbsorptionAmount()+" casterMagicResist="+caster.getAttributeValue(TensuraAttributes.MAGIC_RESISTANCE)+" casterMagicInterference="+caster.getAttributeValue(TensuraAttributes.MAGIC_INTERFERENCE));
                if(p.getHealth()!=before||caster.getHealth()>=enemy)return "FAIL damage not returned "+id+" player="+p.getHealth()+" caster="+caster.getHealth();
            }
            float wearerHp=p.getHealth(),casterHp=caster.getHealth();p.invulnerableTime=0;
            p.hurt(new DamageSource(registry.getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.MAGIC)),5);
            if(p.getHealth()!=wearerHp||caster.getHealth()!=casterHp)return "FAIL sourceless magic ward";
            var physical=new DamageSource(registry.getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK),caster,caster);
            if(CrossReverieReflection.magic(physical))return "FAIL physical attack misclassified";
            for(String id:List.of("minecraft:dragon_breath","tensura:flame_breath","tensura:ice_breath","tensura_hearthwright:true_dragon","tensura_hearthwright:chaos_dragon")){
                var key=net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse(id));
                if(CrossReverieReflection.magic(new DamageSource(registry.getHolderOrThrow(key),caster,caster)))return "FAIL dragon breath was reflectable "+id;
            }
            // Mowzie's exact Ice Crystal entity uses a source-less freeze call. Exercise its
            // actual hitEntities bytecode and native FrozenData, not the compatibility helper alone.
            try{
                var mm=Class.forName("com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBreath");
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mowziesmobs:ice_breath"));
                var breath=(net.minecraft.world.entity.Entity)mm.getConstructor(EntityType.class,net.minecraft.world.level.Level.class,LivingEntity.class).newInstance(type,level,caster);
                breath.setPos(caster.getX(),p.getY()+p.getBbHeight()*.5,caster.getZ());breath.setYRot(180);breath.setXRot(0);
                var data=Class.forName("com.bobmowzie.mowziesmobs.server.capability.DataHandler");
                var getter=data.getMethod("getData",net.minecraft.world.entity.Entity.class,net.neoforged.neoforge.registries.DeferredHolder.class);
                var attachment=data.getField("FROZEN_DATA").get(null);var frozen=getter.invoke(null,caster,attachment);var playerFrozen=getter.invoke(null,p,attachment);
                var progress=frozen.getClass().getMethod("getFreezeProgress");float f=((Number)progress.invoke(frozen)).floatValue(),pf=((Number)progress.invoke(playerFrozen)).floatValue(),hp=p.getHealth();
                p.invulnerableTime=0;caster.invulnerableTime=0;mm.getMethod("hitEntities").invoke(breath);
                if(p.getHealth()!=hp||((Number)progress.invoke(playerFrozen)).floatValue()!=pf||((Number)progress.invoke(frozen)).floatValue()<=f)return "FAIL Mowzie native ice/freeze reflection";
                breath.discard();
            }catch(ReflectiveOperationException ex){return "FAIL Mowzie pinned native test "+ex;}
            String gorgon=IafGorgonImmunityFixture.verify(p);if(!gorgon.startsWith("PASS IAF"))return gorgon;
            System.out.println("DIABLO_ATTACK_TEST "+gorgon);
            String arsArea=ArsAreaDelayReflectionFixture.verify(p);if(!arsArea.startsWith("PASS Ars"))return arsArea;System.out.println("DIABLO_ATTACK_TEST "+arsArea);
            String arsExplosion=ArsExplosionReflectionFixture.verify(p);if(!arsExplosion.startsWith("PASS Ars"))return arsExplosion;System.out.println("DIABLO_ATTACK_TEST "+arsExplosion);
            String solar=MowzieSolarReflectionFixture.verify(p);if(!solar.startsWith("PASS Mowzie"))return solar;System.out.println("DIABLO_ATTACK_TEST "+solar);
            String mahou=MahouEmrysReflectionFixture.verify(p);if(!mahou.startsWith("PASS Mahou"))return mahou;System.out.println("DIABLO_ATTACK_TEST "+mahou);
            // Verify exact staff impulse provenance and ring return on an actual native mob.
            caster.setPos(origin.x+2,origin.y,origin.z);caster.setDeltaMovement(Vec3.ZERO);
            var kbAttr=caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if(kbAttr==null)return "FAIL staff pulse native knockback attribute";
            kbAttr.setBaseValue(0);
            Vec3 wearerVelocity=p.getDeltaMovement();float wearerBefore=p.getHealth(),foeBefore=caster.getHealth();
            if(!CrossReverieReflection.reflectStaffPulse(caster,p,2.8)||caster.getDeltaMovement().x<.5
                ||!p.getDeltaMovement().equals(wearerVelocity)||p.getHealth()!=wearerBefore||caster.getHealth()!=foeBefore)
                return "FAIL ring did not return exact magical impulse";
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,oldOff);
            var staff=new net.minecraft.world.item.ItemStack(dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get());
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,staff);
            var item=(CrossReverieStaffItem)staff.getItem();
            p.setShiftKeyDown(false);
            p.getPersistentData().remove("hearthwright_staff_pulse_ready");
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            double pulseCost=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*.01;
            double initial=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            Mob pig=spawn(p,EntityType.PIG,origin.add(-2,0,0));
            if(pig==null)return "FAIL staff pulse neutral spawn";
            try{
                pig.setDeltaMovement(Vec3.ZERO);item.interactLivingEntity(staff,p,pig,hand);
                if(!near(initial,TensuraBridge.getMagicules(p).orElse(Double.NaN),.001)||pig.getDeltaMovement().lengthSqr()>1e-6)return "FAIL neutral was affected by staff";
            }finally{pig.discard();}
            caster.setPos(origin.x+6,origin.y,origin.z);caster.setDeltaMovement(Vec3.ZERO);
            item.interactLivingEntity(staff,p,caster,hand);
            if(!near(initial,TensuraBridge.getMagicules(p).orElse(Double.NaN),.001)||caster.getDeltaMovement().lengthSqr()>1e-6)return "FAIL distant staff pulse accepted";
            caster.setPos(origin.x+2,origin.y,origin.z);caster.setDeltaMovement(Vec3.ZERO);
            Vec3 foePos=caster.position();float foeHp=caster.getHealth();
            item.interactLivingEntity(staff,p,caster,hand);
            double paid=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            if(!near(initial-paid,pulseCost,.001)||caster.getDeltaMovement().x<.5||!caster.position().equals(foePos)||caster.getHealth()!=foeHp)
                return "FAIL staff impulse native knockback/debit/identity";
            Vec3 momentum=caster.getDeltaMovement();item.interactLivingEntity(staff,p,caster,hand);
            if(!near(paid,TensuraBridge.getMagicules(p).orElse(Double.NaN),.001)||!caster.getDeltaMovement().equals(momentum))return "FAIL staff pulse cooldown charged twice";
            caster.setDeltaMovement(Vec3.ZERO);
            System.out.println("DIABLO_ATTACK_TEST PASS staff magic impulse, native resistance/event path, neutral/range guards, one-time mana debit, ring impulse return");
            // Use the player's actual current standing position after the prior native tests.
            // A fractional airborne spawn (e.g. 100.1) is not a valid return anchor.
            Vec3 marked=p.position();
            if(!CrossReverieStaffItem.safe(p,marked)){
                Vec3 standing=new Vec3(marked.x,Math.floor(marked.y),marked.z);
                if(!CrossReverieStaffItem.safe(p,standing))
                    return "FAIL Return Magic fixture mark unsafe current="+marked+" floor="+standing+" ground="+level.getBlockState(net.minecraft.core.BlockPos.containing(standing.add(0,-.08,0)));
                p.connection.teleport(standing.x,standing.y,standing.z,p.getYRot(),p.getXRot());
                marked=standing;
            }
            if(p.getCooldowns().isOnCooldown(item))return "FAIL staff impulse improperly used Return Magic cooldown";
            p.setShiftKeyDown(true);
            var bind=item.use(level,p,hand);
            p.setShiftKeyDown(false);
            if(!bind.getResult().consumesAction())return "FAIL Return Magic location bind result="+bind.getResult()+" at="+marked;
            p.connection.teleport(marked.x+3,marked.y,marked.z,p.getYRot(),p.getXRot());
            double before=TensuraBridge.getMagicules(p).orElse(Double.NaN),expected=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*.04;
            boolean safeBeforeRecall=CrossReverieStaffItem.safe(p,marked);
            var recall=item.use(level,p,hand);
            double after=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            if(p.position().distanceToSqr(marked)>.02||!near(before-after,expected,.001)||!p.getCooldowns().isOnCooldown(item))
                return "FAIL Return Magic location or debit bind="+bind.getResult()+" recall="+recall.getResult()+" safe="+safeBeforeRecall+" marked="+marked+" actual="+p.position()+" debit="+(before-after)+" expected="+expected+" cooldown="+p.getCooldowns().isOnCooldown(item);
            if(CrossReverieStaffItem.safe(p,marked.add(0,-1,0)))return "FAIL unsafe teleport destination accepted";
            p.getCooldowns().removeCooldown(item);
            p.setShiftKeyDown(true);item.interactLivingEntity(staff,p,caster,net.minecraft.world.InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);
            caster.setPos(origin.x+6,origin.y,origin.z);Vec3 target=caster.position();
            item.use(level,p,net.minecraft.world.InteractionHand.MAIN_HAND);
            if(p.position().distanceTo(target)>4||!caster.position().equals(target))return "FAIL moving entity anchor";
            return "PASS reflection native vanilla/Tensura/Iron damage, Mowzie Ice Crystal freeze, physical exclusion, Return Magic location/entity, staff contact impulse and ring return";
        }finally{
            p.setInvulnerable(oldInvulnerable);p.getPersistentData().remove("hearthwright_staff_pulse_ready");
            p.setShiftKeyDown(false);p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,oldMain);p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,oldOff);
            p.connection.teleport(origin.x,origin.y,origin.z,p.getYRot(),p.getXRot());caster.discard();
        }
    }
    private static Mob spawn(ServerPlayer p,EntityType<? extends Mob> type,Vec3 at){
        Mob mob=type.create(p.serverLevel());
        if(mob==null)return null;
        mob.moveTo(at.x,at.y,at.z,0,0);mob.setNoAi(true);mob.setNoGravity(type==EntityType.PIG);mob.setSilent(true);mob.setPersistenceRequired();
        if(type==EntityType.ZOMBIE){
            var health=mob.getAttribute(Attributes.MAX_HEALTH);if(health==null){mob.discard();return null;}health.setBaseValue(4096);mob.setHealth(mob.getMaxHealth());
            mob.setCustomName(Component.literal("Elite test target"));mob.setCustomNameVisible(true);
        }
        if(!p.serverLevel().addFreshEntity(mob)){mob.discard();return null;}
        if(type==EntityType.ZOMBIE){mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);mob.setHealth(mob.getMaxHealth());if(mob.getMaxHealth()<2000){mob.discard();return null;}}
        return mob;
    }
    private static String nativeState(ServerPlayer p){
        IExistence e=TensuraStorages.getExistenceFrom(p);
        return "alive="+p.isAlive()+" health="+p.getHealth()+" creative="+p.isCreative()+" spectator="+p.isSpectator()
            +" ep="+TensuraBridge.getEp(p).orElse(Double.NaN)
            +" mana="+(e==null?Double.NaN:e.getMagicule())+"/"+EnergyHelper.getMaxMagicule(p)
            +" aura="+(e==null?Double.NaN:e.getAura())+"/"+EnergyHelper.getMaxAura(p)
            +" spiritual="+(e==null?Double.NaN:e.getSpiritualHealth())+"/"+p.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
    }
    /** Seed only the current native pools within their existing race/attribute maxima.
     * No setEP (which distributes EP into aura/mana), no inflated maximum, no fake pool,
     * no health protection or poison bypass. The ordinary native survival rules stay active.
     * The synthetic 1m score is restricted to the disposable Hearthwright progression ledger. */
    private static String prepareNativePools(ServerPlayer p){
        IExistence e=TensuraStorages.getExistenceFrom(p);
        if(e==null)return "FAIL missing native existence";
        double maxMana=EnergyHelper.getMaxMagicule(p),maxAura=EnergyHelper.getMaxAura(p);
        double maxSpirit=p.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
        if(!Double.isFinite(maxMana)||maxMana<=0||!Double.isFinite(maxAura)||maxAura<0
            ||!Double.isFinite(maxSpirit)||maxSpirit<=0)return "FAIL native capacity not initialized "+nativeState(p);
        e.setAura(maxAura*.25);
        e.setMagicule(maxMana*.90);
        e.setSpiritualHealth(maxSpirit);
        e.markDirty();
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN);
        if(!Double.isFinite(ep)||ep<=0||!near(e.getMagicule(),maxMana*.90,Math.max(.001,maxMana*1e-7))
            ||!Double.isFinite(e.getAura())||e.getAura()>maxAura)return "FAIL native pool preparation "+nativeState(p);
        return null;
    }
    private static boolean tag(DamageSource source,String id){
        return source.is(TagKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("minecraft",id)));
    }
    /** Actual loaded native registry and tag behavior for both spell classes. */
    private static String verifyDamageTags(ServerPlayer p){
        var registry=p.serverLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for(Page page:Page.values()){
            if(!CrossReverieSpells.implemented(page))continue;
            var key=CrossReverieSpells.damageType(page);
            String expected=(page==Page.MATOI_IZUNA||page==Page.LIGHTNING_BULLET)?"cross_reverie_lightning":(page==Page.NARAKU||CrossReverieAttackProfiles.darkFamily(page))?"cross_reverie_void":page.grand?"cross_reverie_ultimate":"cross_reverie_spell";
            if(!key.location().getPath().equals(expected))return "FAIL wrong selected damage key "+page+" "+key.location();
            var source=new DamageSource(registry.getHolderOrThrow(key),p,p);
            if((page==Page.MATOI_IZUNA||page==Page.LIGHTNING_BULLET)!=tag(source,"is_lightning"))return "FAIL native lightning tag "+page;
            for(String id:List.of("bypasses_armor","bypasses_resistance","bypasses_effects")){
                if(tag(source,id)!=(page.grand||(page==Page.NARAKU||CrossReverieAttackProfiles.darkFamily(page))&&id.equals("bypasses_armor")))return "FAIL damage tag mismatch "+page+" "+id;
            }
            for(String id:List.of("bypasses_invulnerability","bypasses_cooldown")){
                if(tag(source,id))return "FAIL forbidden damage tag "+page+" "+id;
            }
        }
        System.out.println("DIABLO_ATTACK_TEST PASS native ordinary/grand damage registry tags; invulnerability/cooldown unchanged");
        return null;
    }
    private static String start(ServerPlayer p,Page page,String label){
        if(!enabled()||!p.isAlive()||p.isCreative()||p.isSpectator()||p.isShiftKeyDown())
            return "FAIL use survival in disposable loaded test arena "+nativeState(p);
        if(RUNS.containsKey(p.getUUID()))return "FAIL fixture cast already running";
        var previous=AFTERMATH.remove(p.getUUID());if(previous!=null)previous.run.cleanup();
        if(!CrossReverieSpells.implemented(page))return "FAIL page not implemented";
        String damageTagFailure=verifyDamageTags(p);
        if(damageTagFailure!=null)return damageTagFailure;
        var data=CrossReverieSavedData.get(p);
        var claim=data.tryClaim(p.getUUID(),Origin.HUMAN,true,true,false,false,1,0);
        if(claim!=CrossReverieLedger.Claim.CLAIMED&&claim!=CrossReverieLedger.Claim.ALREADY_OWNER)
            return "FAIL deterministic disposable claim "+claim;
        data.update(p.getUUID(),s->s.measureBareEp(1_000_000)
            .creditCast(UUID.randomUUID(),true,false).creditCast(UUID.randomUUID(),true,false).creditCast(UUID.randomUUID(),true,false)
            .creditSurvival(UUID.randomUUID(),true,true,false));
        if(!data.claimedRelic(Relic.DEMON_LORD_RING)){
            var unlocked=data.progress(p.getUUID()).orElseThrow();
            if(!unlocked.hasRelic(Relic.DEMON_LORD_RING)||unlocked.hasRelic(Relic.STAFF_OF_CROSS_REVERIE)||unlocked.route()!=Route.UNCHOSEN)return "FAIL ring not eligible before route";
            var ringItem=dev.yucktheslime.tensurahearthwright.registry.ModItems.DEMON_LORDS_RING.get();
            NativeCrossReverie.reconcile(p);NativeCrossReverie.reconcile(p);
            int rings=0;for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(ringItem))rings+=p.getInventory().getItem(i).getCount();
            if(rings!=1||!data.claimedRelic(Relic.DEMON_LORD_RING))return "FAIL starter ring one-time delivery before route: "+rings;
            System.out.println("DIABLO_ATTACK_TEST PASS starter ring delivered exactly once before route");
        }
        data.update(p.getUUID(),s->{
            var e=s.measureBareEp(requiredEp(MAX_TIER)).choose(Route.EARNED);
            for(int i=0;i<requiredBosses(MAX_TIER);i++)e=e.creditBoss(UUID.randomUUID(),"fixture_boss_"+i,true,true,false);
            for(int i=0;i<requiredSites(MAX_TIER);i++)e=e.creditSite("fixture_site_"+i,true,false);
            return e;
        });
        if(data.progress(p.getUUID()).filter(s->s.route()==Route.EARNED&&s.hasPage(page)).isEmpty())return "FAIL fixture progression";
        if(data.remaining(p.getUUID(),page,now(p))!=0)return "FAIL persisted/shared cooldown not expired";
        // Learn native skills normally before measuring existing race maxima and replenishing.
        NativeCrossReverie.reconcile(p);
        String energyFailure=prepareNativePools(p);
        if(energyFailure!=null)return energyFailure;
        System.out.println("DIABLO_ATTACK_TEST SETUP "+page+" "+nativeState(p));
        if(!CrossReverieSpells.available(p,page))return "FAIL server entitlement/ability gate";
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),0);
        Vec3 forward=p.getLookAngle().multiply(1,0,1).normalize();
        if(forward.lengthSqr()<.5)return "FAIL horizontal aim";
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        int hold=switch(label){case "FREEZIA"->65;case "SUPER_MINE"->CrossReverieAttackProfiles.SUPER_MINE_HOLD;case "GREATER_DARK_PRESS"->55;case "CHARGED_LIGHTNING"->CrossReverieAttackProfiles.MATOI_HOLD_TICKS;case "BLACK_HOLE_ARROW"->CrossReverieAttackProfiles.DARK_ARROW_HOLD;case "GRAVITY_ABYSS"->CrossReverieAttackProfiles.DARK_GRAVITY_HOLD;case "BLACK_WELL"->CrossReverieAttackProfiles.DARK_WELL_HOLD;default->page.chargeTicks;};
        Vec3 center=p.position().add(forward.scale(page==Page.ABSOLUTE_ZERO||label.equals("FREEZE_CLOSE")?2.0:7));
        // Separate hostile and neutral targets both within all area-effect radii.
        Mob hostile=spawn(p,EntityType.ZOMBIE,center);
        Mob secondary=spawn(p,EntityType.ZOMBIE,label.equals("FREEZIA")||page==Page.GRAVITY_ABYSS?center.add(forward.scale(5)):center.add(side.scale(page==Page.MAGIC_MINE?4.8:2.8)));
        Mob neutral=spawn(p,EntityType.PIG,center.add(side.scale(-1.8)));
        if(hostile==null||secondary==null||neutral==null){
            if(hostile!=null)hostile.discard();
            if(secondary!=null)secondary.discard();
            if(neutral!=null)neutral.discard();
            return "FAIL spawn fixture targets; use normal difficulty, no daylight";
        }
        if(!WeaponTraitHandler.eligibleEnemy(p,hostile)||!WeaponTraitHandler.eligibleEnemy(p,secondary)||WeaponTraitHandler.eligibleEnemy(p,neutral)){
            hostile.discard();secondary.discard();neutral.discard();return "FAIL native hostile/neutral guards";
        }
        Run run=new Run(page,label,hold,hostile,secondary,neutral,now(p));
        if(page==Page.GRAVITY_ABYSS){run.offBeam=spawn(p,EntityType.ZOMBIE,center.add(side.scale(6)));if(run.offBeam==null||!WeaponTraitHandler.eligibleEnemy(p,run.offBeam)){run.cleanup();return "FAIL off-corridor native target";}run.offBeamHealth=run.offBeam.getHealth();}
        if(page==Page.APOCALYPSE_ABYSS){var floor=net.minecraft.core.BlockPos.containing(center).below();for(int x=-10;x<=10;x+=2)for(int z=-10;z<=10;z+=2)for(int y=0;y<=2;y++){var pos=floor.offset(x,y,z);run.apocalypseBlocks.put(pos,p.serverLevel().getBlockState(pos));}}
        RUNS.put(p.getUUID(),run);
        LAST.remove(p.getUUID());return null;
    }
    private static void finish(ServerPlayer p,Run r,String result){
        if(Float.isFinite(r.bowPitch))p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),r.bowPitch);
        if((r.page.rapid()||r.page==Page.LIGHTNING_BULLET)&&r.oldSlot!=null){
            var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(p);
            var learned=storage.getSkill(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","sovereigns_facade")).orElse(null);
            if(r.nativeHold&&learned!=null){storage.handleSkillRelease(learned,0,r.page.ordinal()+1,false);r.nativeHold=false;}
            var ability=TensuraStorages.getAbilityFrom(p);
            if(ability!=null){ability.setAbilitySlot(r.oldPreset,0,r.oldSlot);ability.markDirty();}r.oldSlot=null;
        }
        RUNS.remove(p.getUUID(),r);LAST.put(p.getUUID(),result);
        if(result.startsWith("PASS "))AFTERMATH.put(p.getUUID(),new Aftermath(r,now(p)+120));else r.cleanup();
        System.out.println("DIABLO_ATTACK_TEST "+result);
    }
    private static void fail(ServerPlayer p,Run r,String why){finish(p,r,"FAIL "+r.page+" "+why);}
    private static boolean near(double a,double b,double tolerance){return Double.isFinite(a)&&Double.isFinite(b)&&Math.abs(a-b)<=tolerance;}
    private static boolean damaged(LivingEntity e,float initial){return !e.isAlive()||e.getHealth()<initial-.01f;}
    private static Page inputPage(Run r){
        if(r.label.equals("CHARGED_LIGHTNING"))return Page.LIGHTNING_BULLET;
        if(r.label.equals("FREEZIA"))return Page.FREEZE_ZONE;
        return switch(r.page){case BLACK_HOLE_ARROW,BLACK_WELL,GRAVITY_ABYSS->Page.DARK_ARC_SEEK;default->r.page;};
    }
    private static int minDelay(Page page){
        return switch(page){
            case AERO_SHREDDER -> 7;
            case GRAVITY_ABYSS -> CrossReverieAttackProfiles.MULTIPLEX_BEAM-1;
            case MULTIPLEX_MAGIC -> 10;
            case MATOI_IZUNA -> CrossReverieAttackProfiles.MATOI_WRAP_TICKS-1;
            case BLACK_HOLE_ARROW -> 8;
            case ABSOLUTE_ZERO,FLARE_BURST -> 3;
            case BLACK_WELL -> 17;
            case ANNIHILATION_SPHERE -> 23;
            case WHITE_NOVA -> 63;
            case INFINITY_DETONATION -> 17;
            case DARK_PRESS -> 11;
            case NARAKU -> 11;
            case APOCALYPSE_ABYSS -> 23;
            default -> 1;
        };
    }
    /** Special fixture uses the exact Manas ability activation/release commands and native
     * TickingSkill hold path, rather than simulating rapid shots via direct cast calls. */
    private static void lightningTapTick(ServerPlayer p,Run r,long age){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(p);var id=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","sovereigns_facade");var instance=storage.getSkill(id).orElse(null);int key=0,mode=Page.LIGHTNING_BULLET.ordinal()+1;long time=now(p);var data=CrossReverieSavedData.get(p);
        if(instance==null){fail(p,r,"native tap skill unavailable");return;}
        if(!r.started){if(age<3)return;var ability=TensuraStorages.getAbilityFrom(p);if(ability==null||ability.getAbilitySlots().isEmpty()){fail(p,r,"native tap preset unavailable");return;}r.oldPreset=ability.getActivePreset();r.oldSlot=ability.getAbilitySlot(key);ability.setAbilitySlot(key,instance.getSkill(),mode);ability.markDirty();if(!ability.isAbilityInActivePreset(key,instance.getSkill(),mode)){fail(p,r,"native tap slot unavailable");return;}r.expected=magiculeCost(r.page,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));r.started=true;}
        if(damaged(r.hostile,r.hostileHealth)&&r.damageTick<0)r.damageTick=(int)age;
        if(damaged(r.secondary,r.secondaryHealth)||damaged(r.neutral,r.neutralHealth)){fail(p,r,"unfocused tap collateral");return;}
        if(r.nativeHold){double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);storage.handleSkillRelease(instance,key,mode,false);r.nativeHold=false;double after=TensuraBridge.getMagicules(p).orElse(Double.NaN);long remaining=data.remaining(p.getUUID(),r.page,time);if(!near(before-after,r.expected,Math.max(.0001,r.expected*1e-8))||remaining!=r.page.cooldownTicks()){fail(p,r,"tap release must debit exactly once and commit five ticks");return;}r.debit+=before-after;r.bulletShots++;r.bulletDeadline=time+remaining;storage.handleSkillRelease(instance,key,mode,false);if(!near(after,TensuraBridge.getMagicules(p).orElse(Double.NaN),.0001)||data.remaining(p.getUUID(),r.page,time)!=remaining){fail(p,r,"duplicate tap release debited or reset deadline");return;}return;}
        if(r.bulletShots==4){if(time<r.bulletDeadline+10)return;if(r.damageTick<0||!r.hostile.isAlive()||!r.secondary.isAlive()){fail(p,r,"missing durable native tap contact");return;}finish(p,r,"PASS LIGHTNING_BULLET nativeTaps="+r.bulletShots+" totalDebit="+r.debit+" expectedPerShot="+r.expected+" firstDamageTick="+r.damageTick+" fiveTickCadence=true neutralHealth="+r.neutral.getHealth()+" durableTargetsSurvived=true");return;}
        if(time<r.bulletDeadline)return;
        double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);if(!storage.startHoldSkill(id,key,mode)||!CrossReverieSpells.held(p,r.page)){fail(p,r,"native tap press rejected after saved cadence");return;}r.nativeHold=true;if(!near(before,TensuraBridge.getMagicules(p).orElse(Double.NaN),.0001)||data.remaining(p.getUUID(),r.page,time)!=0){fail(p,r,"tap press prematurely fired/debited");return;}
    }
    private static void bulletTick(ServerPlayer p,Run r,long age){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(p);
        var id=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","sovereigns_facade");
        int mode=r.page.ordinal()+1,key=0;
        long time=now(p);
        var data=CrossReverieSavedData.get(p);
        if(!r.started){
            if(age<3)return;
            double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            double cost=magiculeCost(r.page,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
            var learned=storage.getSkill(id).orElse(null);var ability=TensuraStorages.getAbilityFrom(p);
            if(learned==null||ability==null||ability.getAbilitySlots().isEmpty()){fail(p,r,"native skill/active preset unavailable");return;}
            r.oldPreset=ability.getActivePreset();r.oldSlot=ability.getAbilitySlot(key);
            ability.setAbilitySlot(key,learned.getSkill(),mode);ability.markDirty();
            if(!ability.isAbilityInActivePreset(key,learned.getSkill(),mode)){fail(p,r,"native slot match failed");return;}
            if(!storage.startHoldSkill(id,key,mode)){fail(p,r,"native bullet press rejected; mastery="+learned.getMastery()+" cooldown="+learned.onCoolDown(mode)+" nativeAvailable="+learned.canActivateSkill(p,mode));return;}r.nativeHold=true;
            double after=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            if(!near(before-after,cost,Math.max(.0001,cost*1e-8))){fail(p,r,"first bullet must debit exactly once");return;}
            long remaining=data.remaining(p.getUUID(),r.page,time);
            if(remaining!=r.page.cooldownTicks()){fail(p,r,"persisted bullet cadence missing");return;}
            // Simulated duplicate native press must never debit or start another shot this tick.
            storage.startHoldSkill(id,key,mode);
            if(!near(after,TensuraBridge.getMagicules(p).orElse(Double.NaN),.0001)||data.remaining(p.getUUID(),r.page,time)!=remaining){
                fail(p,r,"duplicate bullet press debited or reset deadline");return;
            }
            if(damaged(r.hostile,r.hostileHealth)){fail(p,r,"bullet hit before native flight tick");return;}
            r.expected=cost;r.debit=before-after;r.bulletShots=1;r.bulletDeadline=time+remaining;r.started=true;r.stageTick=time;return;
        }
        if(damaged(r.hostile,r.hostileHealth)&&r.damageTick<0)r.damageTick=(int)age;
        if(damaged(r.neutral,r.neutralHealth)||damaged(r.secondary,r.secondaryHealth)){fail(p,r,"bullet hurt another fixture target");return;}
        long remaining=data.remaining(p.getUUID(),r.page,time),deadline=time+remaining;
        if(!r.release){
            if(remaining>0&&deadline>r.bulletDeadline){
                if(deadline-r.bulletDeadline<r.page.cooldownTicks()){fail(p,r,"bullet cadence accelerated");return;}
                r.bulletDeadline=deadline;r.bulletShots++;
            }
            if(age<(r.page==Page.HEAVENS_FALL?25:18))return;
            if(r.bulletShots!=4){fail(p,r,"native hold emitted "+r.bulletShots+" shots instead of four");return;}
            var instance=storage.getSkill(id).orElse(null);
            if(instance==null){fail(p,r,"native bullet skill vanished");return;}
            double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            storage.handleSkillRelease(instance,key,mode,false);r.nativeHold=false;
            if(!near(before,TensuraBridge.getMagicules(p).orElse(Double.NaN),.0001)
                ||CrossReverieSpells.held(p,inputPage(r))){fail(p,r,"native bullet release did not stop fire");return;}
            r.stageTick=time;r.release=true;return;
        }
        if(remaining>0&&deadline>r.bulletDeadline||CrossReverieSpells.held(p,inputPage(r))){
            fail(p,r,"bullet fired after native release");return;
        }
        if(age<10)return;
        if(r.damageTick<0||!r.hostile.isAlive()||!r.secondary.isAlive()){
            fail(p,r,"missing genuine bullet contact or durable fixture victim died");return;
        }
        finish(p,r,"PASS "+r.page+" nativeShots="+r.bulletShots+" firstDebit="+r.debit+" expectedPerShot="+r.expected
            +" firstDamageTick="+r.damageTick+" neutralHealth="+r.neutral.getHealth()+" secondHostileHit=false durableTargetsSurvived=true nativeReleaseStopped=true");
    }
    @SubscribeEvent public static void countBleed(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(!enabled()||event.getNewDamage()<=0||!(event.getSource().getEntity() instanceof ServerPlayer p))return;
        Run r=RUNS.get(p.getUUID());if(r==null||r.page!=Page.GRAVITY_ABYSS||(event.getEntity()!=r.hostile&&event.getEntity()!=r.secondary))return;
        var key=net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","cross_reverie_bleed"));
        if(event.getSource().is(key)){if(event.getEntity()==r.hostile)r.bleedHits++;else r.secondaryBleedHits++;}
    }
    /** Actual native projectile entities, engine impact and native damage sources; fixture
     * seeds their emission, it does not pretend to test a player's external spell-slot UX. */
    private static void bowTick(ServerPlayer p,Run r,long age){
        if(damaged(r.neutral,r.neutralHealth)){fail(p,r,"mirror harmed neutral fixture entity");return;}
        if(Float.isFinite(r.bowYaw)&&(r.bowStage==1&&age>=13||r.bowStage==2&&age>=68)){p.connection.teleport(p.getX(),p.getY(),p.getZ(),r.bowYaw,r.bowPitch);r.bowYaw=Float.NaN;}
        if(damaged(r.hostile,r.hostileHealth)&&r.damageTick<0)r.damageTick=(int)age;
        if(r.bowStage==0&&age>=3){
            if(damaged(r.hostile,r.hostileHealth)||damaged(r.secondary,r.secondaryHealth)){fail(p,r,"mirror auto-attacked without native projectile");return;}
            if(!net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")){fail(p,r,"Iron native projectile unavailable in pinned CI");return;}
            Vec3 gate=CrossReverieSpells.bowGateCenter(p);
            if(gate==null||gate.y-p.getEyeY()<3||gate.subtract(p.getEyePosition()).horizontalDistance()>.5){fail(p,r,"overhead gate missing");return;}
            Vec3 rear=gate.subtract(p.getEyePosition()).normalize();
            r.bowYaw=p.getYRot();r.bowPitch=p.getXRot();p.connection.teleport(p.getX(),p.getY(),p.getZ(),r.bowYaw,-90);
            var missile=new io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile(p.serverLevel(),p);
            missile.setDamage(10);missile.setPos(p.getEyePosition().add(rear.scale(.6)));missile.shoot(rear);
            if(!p.serverLevel().addFreshEntity(missile)){fail(p,r,"native Iron projectile spawn rejected");return;}
            r.bowStage=1;
        }
        if(r.bowStage==1&&age>=58){
            int[] counts=CrossReverieSpells.bowCounts(p);
            if(counts[0]!=1||counts[1]!=2||counts[2]<4||counts[3]!=1||!damaged(r.hostile,r.hostileHealth)||!damaged(r.secondary,r.secondaryHealth)){fail(p,r,"one Iron input, two distinct accepted native outputs and sustained void missing "+Arrays.toString(counts)+" health="+r.hostile.getHealth()+"/"+r.secondary.getHealth());return;}
            var spell=io.github.manasmods.tensura.registry.magic.SpiritualMagics.FIRE_BOLT.get();
            var bolt=new io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile(p.serverLevel(),p);
            bolt.setSkill(p,spell.createDefaultInstance(),spell,0);bolt.setDamage(10);bolt.setBurnTicks(40);bolt.setSpeed(1.2f);bolt.setNoGravity(true);
            Vec3 gate=CrossReverieSpells.bowGateCenter(p);if(gate==null){fail(p,r,"overhead gate expired");return;}Vec3 rear=gate.subtract(p.getEyePosition()).normalize();
            r.bowYaw=p.getYRot();r.bowPitch=p.getXRot();p.connection.teleport(p.getX(),p.getY(),p.getZ(),r.bowYaw,-90);
            bolt.setPos(p.getEyePosition().add(rear.scale(.6)));bolt.shootFromRot(rear);
            if(!p.serverLevel().addFreshEntity(bolt)){fail(p,r,"native Tensura projectile spawn rejected");return;}
            r.bowStage=2;
        }
        if(r.bowStage==2){r.mirrorBurnFirst|=r.hostile.isOnFire();r.mirrorBurnSecond|=r.secondary.isOnFire();}
        if(r.bowStage==2&&age>=120){
            int[] counts=CrossReverieSpells.bowCounts(p);
            if(counts[0]!=2||counts[1]!=4||counts[2]<8||counts[3]!=2||!r.hostile.isAlive()||!r.secondary.isAlive()||!r.mirrorBurnFirst||!r.mirrorBurnSecond){fail(p,r,"two native inputs, four native outputs, burn and lingering separate void missing "+Arrays.toString(counts)+" burn="+r.mirrorBurnFirst+"/"+r.mirrorBurnSecond);return;}
            finish(p,r,"PASS "+r.label+" nativeDebit="+r.debit+" expected="+r.expected+" firstDamageTick="+r.damageTick+" neutralHealth="+r.neutral.getHealth()+" secondHostileHit=true durableTargetsSurvived=true nativeGateCrossings="+counts[0]+" nativeGateAccepted="+counts[1]+" nativeGateVoid="+counts[2]+" nativeMirrorCopies="+counts[3]+" nativeBurnFirst="+r.mirrorBurnFirst+" nativeBurnSecond="+r.mirrorBurnSecond);return;
        }
    }
    @SubscribeEvent public static void countPortalVoid(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(!enabled()||event.getNewDamage()<=0||!(event.getSource().getEntity() instanceof ServerPlayer p))return;
        Run r=RUNS.get(p.getUUID());if(r==null||r.page!=Page.MULTIPLEX_MAGIC||(event.getEntity()!=r.hostile&&event.getEntity()!=r.secondary))return;
        var key=net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura","space_elemental"));
        if(event.getSource().is(key)){if(event.getEntity()==r.hostile)r.bleedHits++;else r.secondaryBleedHits++;}
    }
    /** An idle portal must wait, then multiply one fed projectile into homing copies with lingering void. */
    private static void portalTick(ServerPlayer p,Run r,long age){
        if(damaged(r.neutral,r.neutralHealth)){fail(p,r,"portal harmed neutral fixture entity");return;}
        if(damaged(r.hostile,r.hostileHealth)&&r.damageTick<0)r.damageTick=(int)age;
        if(r.bowStage==0&&age>=10){
            if(damaged(r.hostile,r.hostileHealth)||damaged(r.secondary,r.secondaryHealth)||CrossReverieSpells.portalCopies(p)!=0){fail(p,r,"portal fired without an input");return;}
            Vec3 gate=CrossReverieSpells.portalCenter(p);
            if(gate==null){fail(p,r,"waiting portal missing");return;}
            Vec3 from=p.getEyePosition(),dir=gate.subtract(from).normalize();
            var arrow=new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(),p,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW),null);
            arrow.setPos(from.add(dir.scale(.5)));arrow.setNoGravity(true);arrow.shoot(dir.x,dir.y,dir.z,1.2f,0);
            if(!p.serverLevel().addFreshEntity(arrow)){fail(p,r,"arrow spawn rejected");return;}
            r.bowStage=1;
        }
        if(r.bowStage==1&&age>=20){
            r.mineCount=CrossReverieSpells.portalCopies(p);
            if(r.mineCount<2||r.mineCount>CrossReverieAttackProfiles.MULTIPLEX_MAX_COPIES){fail(p,r,"fed projectile was not multiplied copies="+r.mineCount);return;}
            r.bowStage=2;
        }
        if(r.bowStage==2&&age>=20+CrossReverieAttackProfiles.PORTAL_FLIGHT+CrossReverieAttackProfiles.PORTAL_CLOSE+CrossReverieAttackProfiles.VOID_DURATION+20){
            if(r.damageTick<10||!damaged(r.secondary,r.secondaryHealth)||r.bleedHits<2||r.secondaryBleedHits<2||CrossReverieSpells.portalCenter(p)!=null){
                fail(p,r,"portal copies or lingering void missing first="+r.damageTick+" void="+r.bleedHits+"/"+r.secondaryBleedHits);return;
            }
            finish(p,r,"PASS "+r.label+" nativeDebit="+r.debit+" expected="+r.expected+" firstDamageTick="+r.damageTick+" neutralHealth="+r.neutral.getHealth()
                +" secondHostileHit=true portalCopies="+r.mineCount+" voidHits="+r.bleedHits+"/"+r.secondaryBleedHits+" durableTargetsSurvived="+(r.hostile.isAlive()&&r.secondary.isAlive()));
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!enabled()||!(event.getEntity() instanceof ServerPlayer p))return;
        var aftermath=AFTERMATH.get(p.getUUID());if(aftermath!=null&&now(p)>=aftermath.expiry){AFTERMATH.remove(p.getUUID());aftermath.run.cleanup();}
        Run r=RUNS.get(p.getUUID());if(r==null)return;
        long age=now(p)-r.stageTick;
        if(!p.isAlive()||p.isCreative()||p.isSpectator()||r.hostile.level()!=p.level()){
            fail(p,r,"actor state changed "+nativeState(p));return;
        }
        if(r.page==Page.LIGHTNING_BULLET){lightningTapTick(p,r,age);return;}
        if(r.page.rapid()){bulletTick(p,r,age);return;}
        if(!r.started){
            if(age<3)return;
            if(damaged(r.hostile,r.hostileHealth)||damaged(r.neutral,r.neutralHealth)){
                fail(p,r,"environment damaged targets before cast");return;
            }
            double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            CrossReverieSpells.press(p,inputPage(r));
            double after=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            if(!near(before,after,.0001)||!CrossReverieSpells.held(p,inputPage(r))){
                fail(p,r,"press rejected or debited before release");return;
            }
            r.started=true;r.stageTick=now(p);return;
        }
        if(!r.release){
            if(r.label.equals("CHARGED_LIGHTNING")&&(damaged(r.hostile,r.hostileHealth)||CrossReverieSavedData.get(p).remaining(p.getUUID(),Page.LIGHTNING_BULLET,now(p))!=0)){fail(p,r,"held lightning prematurely fired");return;}
            if(age<r.hold)return;
            if(damaged(r.hostile,r.hostileHealth)||damaged(r.neutral,r.neutralHealth)){
                fail(p,r,"damage during charge");return;
            }
            double before=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            r.expected=CrossReverieAttackProfiles.castCost(r.label.equals("FREEZE_CLOSE")?Page.ABSOLUTE_ZERO:r.page,age,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
            boolean ok=CrossReverieSpells.release(p,inputPage(r));
            double after=TensuraBridge.getMagicules(p).orElse(Double.NaN);
            r.debit=before-after;
            if(!ok||!near(r.debit,r.expected,Math.max(.0001,r.expected*1e-8))){
                fail(p,r,"release/debit expected="+r.expected+" actual="+r.debit+" accepted="+ok+" "+nativeState(p));return;
            }
            if(CrossReverieSavedData.get(p).remaining(p.getUUID(),r.page,now(p))<=0){
                fail(p,r,"persisted cooldown not committed");return;
            }
            if(CrossReverieSpells.release(p,inputPage(r))||!near(after,TensuraBridge.getMagicules(p).orElse(Double.NaN),.0001)){
                fail(p,r,"duplicate release charged again");return;
            }
            if(damaged(r.hostile,r.hostileHealth)){fail(p,r,"instant damage before first projectile/field tick");return;}
            if(r.page==Page.MAGIC_MINE){
                var places=CrossReverieSpells.minePositions(p);
                r.mineCount=places.size();
                boolean held=CrossReverieAttackProfiles.superMine(r.hold);
                if(!held&&r.mineCount!=1||held&&(r.mineCount<2||r.mineCount>CrossReverieAttackProfiles.MAGIC_MINE_MAX)){fail(p,r,"wrong native trap count "+r.mineCount);return;}
                for(int i=0;i<places.size();i++)for(int j=0;j<i;j++)if(places.get(i).distanceToSqr(places.get(j))<4){fail(p,r,"overlapping trap positions");return;}
                var first=places.get(0);r.hostile.moveTo(first.x,first.y,first.z,0,0);
                if(held){var second=places.stream().max(java.util.Comparator.comparingDouble(v->v.distanceToSqr(first))).orElseThrow();r.secondary.moveTo(second.x,second.y,second.z,0,0);}
            }
            r.release=true;r.stageTick=now(p);return;
        }
        if(r.page==Page.DARK_ARC_SEEK){bowTick(p,r,age);return;}
        if(r.page==Page.MULTIPLEX_MAGIC){portalTick(p,r,age);return;}
        if(damaged(r.neutral,r.neutralHealth)){fail(p,r,"neutral target hurt");return;}
        if(!r.secondary.isRemoved())r.minSecondDistance=Math.min(r.minSecondDistance,r.secondary.position().distanceTo(r.center));
        if(damaged(r.hostile,r.hostileHealth)&&r.damageTick<0)r.damageTick=(int)age;
        if(r.damageTick>=0&&r.hostile.isAlive()&&(CrossReverieAttackProfiles.iceFamily(r.page)||r.page==Page.CROSS_BLIZZARD)){
            var effect=r.hostile.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            if(effect!=null&&effect.getDuration()>r.coldDuration){r.coldDuration=effect.getDuration();r.coldAmplifier=effect.getAmplifier();}
        }
        if(r.damageTick>=0&&r.damageTick<minDelay(r.label.equals("FREEZE_CLOSE")?Page.ABSOLUTE_ZERO:r.page)){
            fail(p,r,"premature native damage at "+r.damageTick);return;
        }
        if(r.page==Page.APOCALYPSE_ABYSS&&r.hostile.getHealth()<r.apocalypsePrevHealth-.01f){r.apocalypseHits++;r.apocalypseLastHit=(int)age;r.apocalypsePrevHealth=r.hostile.getHealth();}
        Page actual=r.label.equals("FREEZE_CLOSE")?Page.ABSOLUTE_ZERO:r.page;
        var profile=CrossReverieAttackProfiles.forCast(actual,r.hold);
        if(r.page==Page.MATOI_IZUNA&&age>=CrossReverieAttackProfiles.MATOI_WRAP_TICKS+3&&age<CrossReverieAttackProfiles.MATOI_FINAL_TICKS-3&&!Float.isFinite(r.matoiEarlyHealth))r.matoiEarlyHealth=r.hostile.getHealth();
        if(r.page==Page.GRAVITY_ABYSS){
            if(r.offBeam==null||r.page==Page.GRAVITY_ABYSS&&damaged(r.offBeam,r.offBeamHealth)){fail(p,r,"off-corridor hostile hit");return;}
            if(age>=CrossReverieAttackProfiles.MULTIPLEX_BEAM+4&&age<CrossReverieAttackProfiles.MULTIPLEX_BEAM+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY&&!Float.isFinite(r.beamHealth)){r.beamHealth=r.hostile.getHealth();r.secondBeamHealth=r.secondary.getHealth();}
            if(age>=CrossReverieAttackProfiles.MULTIPLEX_BEAM+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY){var effect=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.PARALYSIS);
                r.woundBlindness|=r.hostile.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);r.woundParalysis|=r.hostile.hasEffect(effect);
                r.secondBlindness|=r.secondary.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);r.secondParalysis|=r.secondary.hasEffect(effect);}
        }
        int end=r.page==Page.GRAVITY_ABYSS?CrossReverieAttackProfiles.MULTIPLEX_BEAM+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY+CrossReverieAttackProfiles.MULTIPLEX_WOUND_DURATION+35:profile.flightTicks()+profile.delayTicks()+profile.waveTicks()+12;
        if(age<end)return;
        if(r.page==Page.GRAVITY_ABYSS&&(!Float.isFinite(r.beamHealth)||r.beamHealth>=r.hostileHealth-.01f||r.hostile.getHealth()>=r.beamHealth-.01f||r.bleedHits==0||!r.woundBlindness||!r.woundParalysis||!Float.isFinite(r.secondBeamHealth)||r.secondBeamHealth>=r.secondaryHealth-.01f||r.secondary.getHealth()>=r.secondBeamHealth-.01f||r.secondaryBleedHits==0||!r.secondBlindness||!r.secondParalysis)){fail(p,r,"missing two accepted corridor beam/delayed native bleed/void/blindness/paralysis survivors");return;}
        if(r.page==Page.MATOI_IZUNA&&(!Float.isFinite(r.matoiEarlyHealth)||r.matoiEarlyHealth>=r.hostileHealth-.01f||r.hostile.getHealth()>=r.matoiEarlyHealth-.01f)){fail(p,r,"Matoi missing first electrocution or final pillar damage");return;}
        if(r.page==Page.MATOI_IZUNA&&r.hostile.isAlive()){
            var effect=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.PARALYSIS);
            var status=r.hostile.getEffect(effect);
            if(status==null||status.getAmplifier()!=4||status.getDuration()<80||r.hostile.getAttributeValue(Attributes.MOVEMENT_SPEED)>1e-6||r.neutral.hasEffect(effect)){fail(p,r,"Matoi native paralysis missing/nonlocking/neutral affected");return;}
        }
        if(r.damageTick<0){fail(p,r,"no real hostile health loss "+nativeState(p));return;}
        if(r.page==Page.APOCALYPSE_ABYSS&&(r.apocalypseHits<2||r.apocalypseLastHit<88)){fail(p,r,"missing sustained elemental/final native damage hits="+r.apocalypseHits+" last="+r.apocalypseLastHit);return;}
        boolean survived=r.hostile.isAlive()&&r.secondary.isAlive();
        boolean hard=CrossReverieAttackProfiles.hardFreeze(actual,profile);
        if(r.page==Page.NARAKU&&(r.hostile.isAlive()||r.secondary.isAlive())){fail(p,r,"Naraku execution did not defeat ordinary caught fixture hostiles");return;}
        if(!survived&&!hard&&r.page!=Page.NARAKU){fail(p,r,"durable display victim died");return;}
        boolean singleMine=r.page==Page.MAGIC_MINE&&!CrossReverieAttackProfiles.superMine(r.hold);
        if((CrossReverieAttackProfiles.iceFamily(r.page)||r.page==Page.CROSS_BLIZZARD)&&r.hostile.isAlive()){
            int expectedAmp=r.label.equals("FREEZIA")?1:hard?6:3;
            if(r.coldAmplifier!=expectedAmp||r.coldDuration<=(expectedAmp==1?75:expectedAmp==6?110:5)){fail(p,r,"missing native frost/slowness amp="+r.coldAmplifier+" duration="+r.coldDuration);return;}
        }
        if(profile.targetBudget()>1&&!singleMine&&!damaged(r.secondary,r.secondaryHealth)){
            fail(p,r,"area failed to hurt second hostile");return;
        }
        if((profile.targetBudget()==1||singleMine)&&damaged(r.secondary,r.secondaryHealth)){
            fail(p,r,"focused attack hit second hostile");return;
        }
        for(var entry:r.apocalypseBlocks.entrySet())if(!p.serverLevel().getBlockState(entry.getKey()).equals(entry.getValue())){fail(p,r,"Apocalypse domain changed terrain "+entry.getKey());return;}
        finish(p,r,"PASS "+r.label+" nativeDebit="+r.debit+" expected="+r.expected+" firstDamageTick="+r.damageTick
            +" neutralHealth="+r.neutral.getHealth()+" secondHostileHit="+damaged(r.secondary,r.secondaryHealth)
            +" mineCount="+r.mineCount+" coldDuration="+r.coldDuration+" coldAmplifier="+r.coldAmplifier+" secondMinDistance="+r.minSecondDistance+" durableTargetsSurvived="+survived+" intentionalLethalFreeze="+(!survived&&hard)+" intentionalNarakuExecution="+(r.page==Page.NARAKU&&!survived)+" hostileHealth="+r.hostile.getHealth()+"/"+r.hostile.getMaxHealth());
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){if(!enabled()||!(event.getEntity() instanceof ServerPlayer p))return;Run r=RUNS.get(p.getUUID());if(r!=null)fail(p,r,"fixture actor disconnected");var after=AFTERMATH.remove(p.getUUID());if(after!=null)after.run.cleanup();}
}
