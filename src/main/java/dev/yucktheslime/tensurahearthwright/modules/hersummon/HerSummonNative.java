package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import java.util.*;
import com.mojang.brigadier.Command;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Traits;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.registry.EntitiesMCA;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;

/** Explicit native MCA actor; no replacement of any pre-existing villager or player. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HerSummonNative {
    public static final String ACTOR="hearthwright_jinkyung", OWNER="hearthwright_her_summon_owner", GENERATION="hearthwright_her_summon_generation";
    private static final String ROLLED="hearthwright_her_summon_trait_roll", PERSISTED="PlayerPersisted";
    private static final ResourceLocation TRAIT_ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"her_summon");
    private static Traits.Trait trait;
    private HerSummonNative(){}
    public static boolean enabled(){return ModCompat.isMcaLoaded()&&ModCompat.isTensuraLoaded();}
    /** Zero native randomization/inheritance: our eligibility-gated one-time roll is authoritative. */
    public static void registerTrait(){
        if(enabled()&&trait==null)trait=Traits.get(TRAIT_ID).orElseGet(()->Traits.register(TRAIT_ID,0,0,true));
    }
    private static boolean adultFemale(LivingEntity actor){
        if(actor==null||!actor.isAlive()||actor.isSpectator())return false;
        if(actor instanceof ServerPlayer p){
            if(p.isCreative())return false;
            PlayerSaveData d=PlayerSaveData.get(p);
            if(!d.isEntityDataSet()||d.getGender()!=Gender.FEMALE)return false;
            // MCA's unset age is its ordinary adult-sized player model; explicitly juvenile forms are denied.
            int age=d.getEntityData().getInt("AgeState");
            return age==AgeState.UNASSIGNED.ordinal()||age==AgeState.ADULT.ordinal();
        }
        return actor instanceof VillagerEntityMCA v&&v.getGenetics().getGender()==Gender.FEMALE&&v.getAgeState()==AgeState.ADULT&&!v.isBaby();
    }
    private static boolean hasTrait(LivingEntity actor){
        if(trait==null)return false;
        if(actor instanceof ServerPlayer p)return PlayerSaveData.get(p).getEntityData().getCompound("Traits").getBoolean(TRAIT_ID.toString());
        return actor instanceof VillagerEntityMCA v&&v.getTraits().hasTrait(trait);
    }
    public static boolean eligible(LivingEntity entity){return enabled()&&adultFemale(entity)&&hasTrait(entity);}
    private static void roll(LivingEntity entity){
        if(!enabled()||trait==null||!adultFemale(entity)||!(entity.level() instanceof ServerLevel level))return;
        if(HerSummonSavedData.get(level).state().phase()!=Phase.UNBOUND)return;
        CompoundTag record=entity.getPersistentData();
        if(entity instanceof ServerPlayer)record=record.getCompound(PERSISTED);
        if(record.getBoolean(ROLLED))return;
        record.putBoolean(ROLLED,true);
        if(entity instanceof ServerPlayer)entity.getPersistentData().put(PERSISTED,record);
        if(hasTrait(entity)||entity.getRandom().nextDouble()>=HerSummonConfig.TRAIT_CHANCE.get())return;
        if(entity instanceof ServerPlayer p){
            PlayerSaveData d=PlayerSaveData.get(p);CompoundTag n=d.getEntityData(),t=n.getCompound("Traits");
            t.putBoolean(TRAIT_ID.toString(),true);n.put("Traits",t);d.setEntityData(n);
            p.displayClientMessage(Component.literal("A rare bond awakens: Her Summon."),false);
        }else if(entity instanceof VillagerEntityMCA v)v.getTraits().addTrait(trait);
    }
    @SubscribeEvent public static void onPlayerTick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer p&&p.tickCount%100==0)roll(p);
    }
    @SubscribeEvent public static void onEntityTick(EntityTickEvent.Post event){
        if(!enabled()||!(event.getEntity() instanceof VillagerEntityMCA v)||v.level().isClientSide||v.tickCount%100!=0)return;
        if(!v.getPersistentData().getBoolean(ACTOR))roll(v);
    }
    private static boolean tagged(Entity e,State s){
        return e!=null&&s.actor()!=null&&s.actor().equals(e.getUUID())&&e.getPersistentData().getBoolean(ACTOR)
            &&s.owner()!=null&&e.getPersistentData().hasUUID(OWNER)&&s.owner().equals(e.getPersistentData().getUUID(OWNER))
            &&e.getPersistentData().getLong(GENERATION)==s.generation()+(s.pending()?1:0);
    }
    private static Entity loaded(MinecraftServer server,UUID uuid){
        if(uuid==null)return null;
        for(ServerLevel level:server.getAllLevels()){Entity e=level.getEntity(uuid);if(e!=null&&!e.isRemoved())return e;}
        return null;
    }
    private static void message(LivingEntity owner,String text){if(owner instanceof ServerPlayer p)p.displayClientMessage(Component.literal(text),true);}
    private static void burst(ServerLevel level,Vec3 pos){
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,pos.x,pos.y+1,pos.z,20,0.5,0.8,0.5,0.02);
        level.sendParticles(ParticleTypes.END_ROD,pos.x,pos.y+1,pos.z,18,0.3,0.8,0.3,0.025);
    }
    /** Only invoked from the fully charged native Summon Otherworlder onHeld create call.
     * Foreign/non-trait casters are left entirely to normal Tensura. */
    public static boolean prepare(ManasSkillInstance instance,LivingEntity caster,int mode,Vec3 position,String summonId){
        if(!enabled()||!(caster.level() instanceof ServerLevel level)||!eligible(caster))return false;
        HerSummonSavedData data=HerSummonSavedData.get(level);State before=data.state();
        if(before.phase()==Phase.LOCKED){message(caster,"Her Summon contract is unavailable.");return true;}
        if(before.phase()!=Phase.UNBOUND&&!before.owns(caster.getUUID()))return false;
        if(before.phase()==Phase.MANIFESTED){
            Entity existing=loaded(level.getServer(),before.actor());
            if(existing instanceof VillagerEntityMCA v&&v.isAlive()&&tagged(v,before)&&v.level()==level&&safeStanding(level,v,position)){
                v.teleportTo(position.x,position.y,position.z);burst(level,position);
                // Let the real native call finish without regenerating supplies; no second actor is created.
                instance.getOrCreateTag().putUUID(summonId,v.getUUID());instance.markDirty();
            }else message(caster,"Jinkyung already exists. His current location must be loaded before recall.");
            return true;
        }
        if(before.pending()){message(caster,"The prior Her Summon ritual is still pending.");return true;}
        if(before.phase()!=Phase.UNBOUND&&before.phase()!=Phase.DISMISSED)return true;
        if(loaded(level.getServer(),before.actor())!=null){message(caster,"Existing Jinkyung must be resolved before recall.");return true;}
        VillagerEntityMCA actor=EntitiesMCA.MALE_VILLAGER.create(level);
        if(actor==null)return true;
        boolean returning=before.phase()==Phase.DISMISSED;
        if(returning){
            CompoundTag snapshot=data.dormant();
            if(!snapshot.hasUUID("UUID")||!before.actor().equals(snapshot.getUUID("UUID")))return true;
            actor.load(snapshot);
        }else{
            actor.setPos(position.x,position.y,position.z);
            actor.finalizeSpawn(level,level.getCurrentDifficultyAt(BlockPos.containing(position)),MobSpawnType.TRIGGERED,null);
            actor.setAge(0);actor.setAgeState(AgeState.ADULT);
            actor.setCustomName(Component.literal("Kang Jinkyung"));
            actor.setPersistenceRequired();
        }
        if(!safeStanding(level,actor,position))return true;
        actor.getPersistentData().putBoolean(ACTOR,true);actor.getPersistentData().putUUID(OWNER,caster.getUUID());
        actor.getPersistentData().putLong(GENERATION,before.generation()+1);
        actor.setNoAi(true);actor.noPhysics=true;
        Vec3 below=position.add(0,-1.5*actor.getBbHeight(),0);actor.setPos(below.x,below.y,below.z);
        var existence=TensuraStorages.getExistenceFrom(actor);
        if(existence!=null){existence.setTemporaryOwner(caster.getUUID());existence.markDirty();}
        State next=start(before,caster.getUUID(),actor.getUUID(),true);
        if(!data.change(next))return true;
        if(!level.addFreshEntity(actor)){data.change(abort(next,caster.getUUID(),actor.getUUID()));return true;}
        actor.lookAt(caster,30,30);
        instance.getOrCreateTag().putUUID(summonId,actor.getUUID());instance.markDirty();
        return true;
    }
    private static boolean safeStanding(ServerLevel level,VillagerEntityMCA actor,Vec3 pos){
        BlockPos b=BlockPos.containing(pos);
        return level.hasChunkAt(b)&&level.getWorldBorder().isWithinBounds(b)
            &&level.getBlockState(b.below()).isSolid()
            &&level.noCollision(actor,actor.getBoundingBox().move(pos.subtract(actor.position())));
    }
    public static boolean isActiveRecall(LivingEntity caster,UUID actor){
        if(!(caster.level() instanceof ServerLevel level))return false;
        State state=HerSummonSavedData.get(level).state();
        return state.phase()==Phase.MANIFESTED&&state.matches(caster.getUUID(),actor)&&tagged(level.getEntity(actor),state);
    }
    /** Native callForthSummon flips noAi off at tick 40 only after its own successful checks. */
    public static void afterHeld(ManasSkillInstance instance,LivingEntity caster){
        if(!(caster.level() instanceof ServerLevel level))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(!s.pending()||!s.owns(caster.getUUID())||!instance.getOrCreateTag().hasUUID("SummonUUID"))return;
        UUID actorId=instance.getOrCreateTag().getUUID("SummonUUID");
        Entity e=level.getEntity(actorId);
        if(e instanceof VillagerEntityMCA actor&&tagged(actor,s)&&!actor.isNoAi()&&actor.isAlive()){
            if(data.change(commit(s,caster.getUUID(),actorId,new Random(caster.getRandom().nextLong())))){
                data.forgetArchive();
                burst(level,actor.position());
                message(caster,"The Her Summon bond is complete.");
            }
        }
    }
    public static boolean pendingLoaded(ManasSkillInstance instance,LivingEntity caster){
        if(!(caster.level() instanceof ServerLevel level))return false;
        State s=HerSummonSavedData.get(level).state();
        return s.pending()&&s.owns(caster.getUUID())&&instance.getOrCreateTag().hasUUID("SummonUUID")&&s.actor().equals(instance.getOrCreateTag().getUUID("SummonUUID"))&&tagged(level.getEntity(s.actor()),s);
    }
    public static void afterFailed(ManasSkillInstance instance,LivingEntity caster,boolean loadedBefore){
        if(!loadedBefore)return;
        if(!(caster.level() instanceof ServerLevel level))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(!s.pending()||!s.owns(caster.getUUID()))return;
        // Native removal clears the exact UUID; do not interpret chunk unload as cancellation.
        if(instance.getOrCreateTag().hasUUID("SummonUUID"))return;
        if(loaded(level.getServer(),s.actor())==null)data.change(abort(s,caster.getUUID(),s.actor()));
    }
    /** Dismissal writes native identity and inventory before the actor leaves; no death or drops. */
    public static boolean dismiss(LivingEntity caster){
        if(!enabled()||!(caster.level() instanceof ServerLevel level)||!eligible(caster))return false;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(s.phase()!=Phase.MANIFESTED||!s.owns(caster.getUUID()))return false;
        Entity e=loaded(level.getServer(),s.actor());
        if(!(e instanceof VillagerEntityMCA actor)||!actor.isAlive()||!tagged(actor,s))return false;
        return dismissActor(data,s,actor);
    }
    private static boolean dismissActor(HerSummonSavedData data,State s,VillagerEntityMCA actor){
        if(!tagged(actor,s)||!(actor.level() instanceof ServerLevel level))return false;
        CompoundTag snapshot=actor.saveWithoutId(new CompoundTag());
        if(!snapshot.hasUUID("UUID")||!actor.getUUID().equals(snapshot.getUUID("UUID")))return false;
        data.archive(snapshot);
        if(!data.change(HerSummonContract.dismiss(s,s.owner(),s.actor())))return false;
        burst(level,actor.position());actor.discard();return true;
    }
    /** Fail closed on unexpected actor load; never use a fresh actor for an already manifested record. */
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent e){
        if(!enabled()||!(e.getLevel() instanceof ServerLevel level)||!e.getEntity().getPersistentData().getBoolean(ACTOR))return;
        State s=HerSummonSavedData.get(level).state();
        if(!(e.getEntity() instanceof VillagerEntityMCA)||!tagged(e.getEntity(),s)||s.phase()==Phase.DISMISSED||s.phase()==Phase.LOCKED)e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST) public static void onDeath(LivingDeathEvent event){
        if(!enabled()||!(event.getEntity() instanceof VillagerEntityMCA actor)||!(actor.level() instanceof ServerLevel level)||!actor.getPersistentData().getBoolean(ACTOR))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(s.phase()!=Phase.MANIFESTED||!tagged(actor,s))return;
        // A combat defeat returns Jinkyung to Earth rather than erasing family/gear or duplicating drops.
        actor.setHealth(1);
        if(dismissActor(data,s,actor))event.setCanceled(true);
    }
    public static boolean wantsDismiss(LivingEntity caster){
        if(!enabled()||!(caster.level() instanceof ServerLevel level)||!caster.isShiftKeyDown()||!eligible(caster))return false;
        State s=HerSummonSavedData.get(level).state();
        return s.owns(caster.getUUID())&&(s.phase()==Phase.MANIFESTED||s.phase()==Phase.DISMISSED);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        if(!enabled())return;
        e.getDispatcher().register(Commands.literal("hersummon").then(Commands.literal("dismiss").executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();
            if(!dismiss(p)){ctx.getSource().sendFailure(Component.literal("No loaded Jinkyung bound to you."));return 0;}
            ctx.getSource().sendSuccess(()->Component.literal("Jinkyung returned to Earth."),false);return Command.SINGLE_SUCCESS;
        })).then(Commands.literal("status").executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();State s=HerSummonSavedData.get(p.serverLevel()).state();
            ctx.getSource().sendSuccess(()->Component.literal(s.owns(p.getUUID())?"Her Summon: "+s.phase()+", supplies "+s.supplies():(eligible(p)?"Her Summon trait awakened.":"Her Summon trait unavailable.")),false);return Command.SINGLE_SUCCESS;
        })));
    }
}
