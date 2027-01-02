package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import java.util.*;
import com.mojang.brigadier.Command;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Traits;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.entity.ai.relationship.Personality;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
    static final TagKey<Item> LEGENDARY_SWORDS=TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"her_summon_legendary_swords"));
    private static final String APPEARANCE="hearthwright_her_summon_appearance";
    private static final String EP_STAGE="hearthwright_her_summon_ep_stage_v2";
    private HerSummonNative(){}
    public static boolean enabled(){return ModCompat.isMcaLoaded()&&ModCompat.isTensuraLoaded();}
    /** Zero native randomization/inheritance: our eligibility-gated one-time roll is authoritative. */
    public static void registerTrait(){
        if(enabled()&&trait==null)trait=Traits.get(TRAIT_ID).orElseGet(()->Traits.register(TRAIT_ID,0,0,true));
    }
    /** Final, server-authoritative MCA player setup and completed Great Sage; race does not enter the check. */
    public static boolean eligible(LivingEntity entity){
        if(!enabled()||!(entity instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator()||p.isCreative())return false;
        var tensura=TensuraStorages.getPlayerDataFrom(p);
        if(tensura==null||tensura.getInResetProgress()!=0)return false;
        PlayerSaveData d=PlayerSaveData.get(p);
        if(!d.isEntityDataSet()||d.getGender()!=Gender.FEMALE)return false;
        int age=d.getEntityData().getInt("AgeState");
        return age==AgeState.UNASSIGNED.ordinal()||age==AgeState.ADULT.ordinal();
    }
    public static boolean mayAcquire(LivingEntity actor){
        if(!eligible(actor)||!(actor.level() instanceof ServerLevel level))return false;
        State state=HerSummonSavedData.get(level).state();
        return state.phase()==Phase.UNBOUND||state.owns(actor.getUUID());
    }
    public static boolean authorized(ManasSkillInstance skill,LivingEntity actor){
        if(!(skill.getSkill() instanceof HerSummonMagic)||!mayAcquire(actor))return false;
        return SkillAPI.getSkillsFrom(actor).getSkill(skill.getSkill()).filter(x->x.getMastery()>=0&&!x.isTemporarySkill()).isPresent();
    }
    @SubscribeEvent public static void onPlayerTick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%100!=0||!enabled()||trait==null||!eligible(p))return;
        // The native tome/learning path grants the skill. Reflection of that unlock in MCA is descriptive, not another loot roll.
        if(SkillAPI.getSkillsFrom(p).getSkill(HerSummonRegistration.skill()).filter(x->x.getMastery()>=0&&!x.isTemporarySkill()).isEmpty())return;
        PlayerSaveData data=PlayerSaveData.get(p);CompoundTag n=data.getEntityData();CompoundTag t=n.getCompound("Traits");
        if(!t.getBoolean(TRAIT_ID.toString())){t.putBoolean(TRAIT_ID.toString(),true);n.put("Traits",t);data.setEntityData(n);}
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
        if(!(instance.getSkill() instanceof HerSummonMagic))return false;
        if(!enabled()||!(caster.level() instanceof ServerLevel level)||!authorized(instance,caster))return true;
        HerSummonSavedData data=HerSummonSavedData.get(level);State before=data.state();
        if(before.phase()==Phase.LOCKED){message(caster,"Her Summon contract is unavailable.");return true;}
        if(before.phase()!=Phase.UNBOUND&&!before.owns(caster.getUUID()))return true;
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
            actor.load(snapshot);if(before.uses()==0||actor.getHealth()<=1)actor.setHealth(Math.max(actor.getHealth(),actor.getMaxHealth()*.5f));
        }else{
            actor.setPos(position.x,position.y,position.z);
            actor.finalizeSpawn(level,level.getCurrentDifficultyAt(BlockPos.containing(position)),MobSpawnType.TRIGGERED,null);
            actor.setAge(0);actor.setAgeState(AgeState.ADULT);
            actor.setCustomName(Component.literal("Kang Jinkyung"));
            actor.setPersistenceRequired();
            HerSummonCombat.initialize(actor);
        }
        if(!safeStanding(level,actor,position))return true;
        actor.setSkin(HerSummonModels.skin(before.appearance()));actor.setSkinDye(0xffffffff);actor.setClothingLocked(true);actor.refreshDimensions();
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
        if(!(instance.getSkill() instanceof HerSummonMagic)||!(caster.level() instanceof ServerLevel level))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(!s.pending()||!s.owns(caster.getUUID())||!instance.getOrCreateTag().hasUUID("SummonUUID"))return;
        UUID actorId=instance.getOrCreateTag().getUUID("SummonUUID");
        Entity e=level.getEntity(actorId);
        if(e instanceof VillagerEntityMCA actor&&tagged(actor,s)&&!actor.isNoAi()&&actor.isAlive()){
            if(data.change(commit(s,caster.getUUID(),actorId,new Random(caster.getRandom().nextLong())))){
                data.forgetArchive();
                applyAppearance(actor,data.state());
                burst(level,actor.position());
                message(caster,"Her Summon: tier "+data.state().tier()+", utility "+data.state().supplies()+", uses "+data.state().uses());
            }
        }
    }
    public static boolean pendingLoaded(ManasSkillInstance instance,LivingEntity caster){
        if(!(instance.getSkill() instanceof HerSummonMagic)||!(caster.level() instanceof ServerLevel level))return false;
        State s=HerSummonSavedData.get(level).state();
        return s.pending()&&s.owns(caster.getUUID())&&instance.getOrCreateTag().hasUUID("SummonUUID")&&s.actor().equals(instance.getOrCreateTag().getUUID("SummonUUID"))&&tagged(level.getEntity(s.actor()),s);
    }
    public static void afterFailed(ManasSkillInstance instance,LivingEntity caster,boolean loadedBefore){
        if(!loadedBefore)return;
        if(!(instance.getSkill() instanceof HerSummonMagic)||!(caster.level() instanceof ServerLevel level))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(!s.pending()||!s.owns(caster.getUUID()))return;
        // Native removal clears the exact UUID; do not interpret chunk unload as cancellation.
        if(instance.getOrCreateTag().hasUUID("SummonUUID"))return;
        if(loaded(level.getServer(),s.actor())==null)data.change(abort(s,caster.getUUID(),s.actor()));
    }
    /** Dismissal writes native identity and inventory before the actor leaves; no death or drops. */
    public static boolean dismiss(LivingEntity caster){
        if(!enabled()||!(caster.level() instanceof ServerLevel level))return false;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(s.phase()!=Phase.MANIFESTED||!s.owns(caster.getUUID())||s.permanent())return false;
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
    static void applyAppearance(VillagerEntityMCA actor,State state){
        int stage=state.appearance();
        actor.setSkin(HerSummonModels.skin(stage));actor.setSkinDye(0xffffffff);actor.setClothingLocked(true);actor.refreshDimensions();
        // Set native personality on a progression transition only; never overwrite later player edits every tick.
        if(actor.getPersistentData().getInt(APPEARANCE)!=stage){
            actor.getVillagerBrain().setPersonality(switch(stage){case 1->Personality.GLOOMY;case 2->Personality.INTROVERTED;case 3,4,5->Personality.FRIENDLY;default->Personality.UPBEAT;});
            actor.getPersistentData().putInt(APPEARANCE,stage);
        }
        if(actor.getPersistentData().getInt(EP_STAGE)<stage){
            var hp=actor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            var damage=actor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            var cap=actor.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
            var aura=actor.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_AURA);
            double maxHp=stage==MAX_TIER?800:160+65d*(stage-1);
            double melee=stage==MAX_TIER?64:12+6d*(stage-1);
            double ep=baseEp(stage),magic=ep*.8,ap=ep*.2;
            var ex=TensuraStorages.getExistenceFrom(actor);
            if(hp!=null&&hp.getBaseValue()<maxHp){float before=actor.getMaxHealth();hp.setBaseValue(maxHp);actor.setHealth(Math.min(actor.getMaxHealth(),actor.getHealth()+Math.max(0,actor.getMaxHealth()-before)));}
            if(damage!=null&&damage.getBaseValue()<melee)damage.setBaseValue(melee);
            if(cap!=null&&cap.getBaseValue()<magic){double before=cap.getValue();cap.setBaseValue(magic);if(ex!=null)ex.setMagicule(Math.min(cap.getValue(),ex.getMagicule()+Math.max(0,cap.getValue()-before)));}
            if(aura!=null&&aura.getBaseValue()<ap){double before=aura.getValue();aura.setBaseValue(ap);if(ex!=null)ex.setAura(Math.min(aura.getValue(),ex.getAura()+Math.max(0,aura.getValue()-before)));}
            if(ex!=null)ex.markDirty();
            actor.getPersistentData().putInt(EP_STAGE,stage);
        }
    }
    private static boolean hasLegendary(VillagerEntityMCA actor){
        if(actor.getMainHandItem().is(LEGENDARY_SWORDS)||actor.getOffhandItem().is(LEGENDARY_SWORDS))return true;
        var inv=actor.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(LEGENDARY_SWORDS))return true;
        return false;
    }
    @SubscribeEvent public static void progressionTick(EntityTickEvent.Post ev){
        if(!enabled()||!(ev.getEntity() instanceof VillagerEntityMCA actor)||!(actor.level() instanceof ServerLevel level)||actor.tickCount%100!=0||actor.isNoAi()||!actor.isAlive()||!actor.getPersistentData().getBoolean(ACTOR))return;
        HerSummonSavedData data=HerSummonSavedData.get(level);State s=data.state();
        if(s.phase()!=Phase.MANIFESTED||!tagged(actor,s))return;
        if(actor.getPersistentData().getInt(EP_STAGE)<s.appearance())applyAppearance(actor,s);
        if(!s.legendary()&&hasLegendary(actor)){
            data.change(grantLegendary(s,actor.getUUID()));s=data.state();
            applyAppearance(actor,s);
            var owner=level.getServer().getPlayerList().getPlayer(s.owner());if(owner!=null)message(owner,s.mastered()?"Jinkyung mastered his Earth utilities. /hersummon stay lets him remain permanently.":"Legendary sword recognized. Continue mastering Earth utilities.");
        }
        // Never roll during a draft cast or unloaded identity; exhausted utility is the sole random-return gate.
        var owner=level.getServer().getPlayerList().getPlayer(s.owner());
        if(owner!=null&&owner.level()==level&&HerSummonContract.randomReturn(s,new Random(actor.getRandom().nextLong()))){
            if(dismissActor(data,s,actor))message(owner,"Jinkyung has unexpectedly returned to Earth.");
        }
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
        return s.owns(caster.getUUID())&&!s.permanent()&&(s.phase()==Phase.MANIFESTED||s.phase()==Phase.DISMISSED);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        if(!enabled())return;
        e.getDispatcher().register(Commands.literal("hersummon").then(Commands.literal("dismiss").executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();
            if(!dismiss(p)){ctx.getSource().sendFailure(Component.literal("No loaded Jinkyung bound to you."));return 0;}
            ctx.getSource().sendSuccess(()->Component.literal("Jinkyung returned to Earth."),false);return Command.SINGLE_SUCCESS;
        })).then(Commands.literal("stay").executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();HerSummonSavedData d=HerSummonSavedData.get(p.serverLevel());
            if(!d.change(stay(d.state(),p.getUUID()))){ctx.getSource().sendFailure(Component.literal("Only the bound summoner can choose permanent stay after mastery."));return 0;}
            ctx.getSource().sendSuccess(()->Component.literal("Jinkyung has chosen to remain in this world."),false);return Command.SINGLE_SUCCESS;
        })).then(Commands.literal("status").executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();State s=HerSummonSavedData.get(p.serverLevel()).state();
            ctx.getSource().sendSuccess(()->Component.literal(s.owns(p.getUUID())?"Her Summon: "+s.phase()+", tier "+s.tier()+", utilities "+s.supplies()+", durability "+(s.mastered()?"unlimited":s.uses())+", permanent "+s.permanent():(eligible(p)?"Eligible for the rare Her Summon magic tome.":"Not eligible: finalize female MCA character setup.")),false);return Command.SINGLE_SUCCESS;
        })).then(Commands.literal("maina")
            .then(Commands.literal("on").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                PlayerSaveData d=PlayerSaveData.get(p);
                if(!d.isEntityDataSet()||d.getGender()!=Gender.FEMALE){
                    ctx.getSource().sendFailure(Component.literal("Maina's optional costume is for a female MCA player."));
                    return 0;
                }
                CompoundTag n=d.getEntityData();
                CompoundTag persisted=p.getPersistentData().getCompound(PERSISTED);
                if(!persisted.getBoolean("hearthwright_maina_costume")){
                    persisted.putString("hearthwright_maina_prev_skin",n.getString("skin"));
                    persisted.putInt("hearthwright_maina_prev_dye",n.contains("skinDye")?n.getInt("skinDye"):0xffffffff);
                    persisted.putBoolean("hearthwright_maina_costume",true);
                    p.getPersistentData().put(PERSISTED,persisted);
                }
                n.putString("skin",HerSummonModels.MAINA_SKIN);
                n.putInt("skinDye",0xffffffff);
                d.setEntityData(n);
                ctx.getSource().sendSuccess(()->Component.literal("Equipped Maina's optional costume. Use /hersummon maina off to restore your skin."),false);
                return Command.SINGLE_SUCCESS;
            })).then(Commands.literal("off").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                CompoundTag persisted=p.getPersistentData().getCompound(PERSISTED);
                if(!persisted.getBoolean("hearthwright_maina_costume")){
                    ctx.getSource().sendFailure(Component.literal("Maina's costume is not equipped."));
                    return 0;
                }
                PlayerSaveData d=PlayerSaveData.get(p);
                CompoundTag n=d.getEntityData();
                String prev=persisted.getString("hearthwright_maina_prev_skin");
                if(prev.isEmpty()) n.remove("skin"); else n.putString("skin",prev);
                n.putInt("skinDye",persisted.getInt("hearthwright_maina_prev_dye"));
                d.setEntityData(n);
                persisted.remove("hearthwright_maina_costume");
                persisted.remove("hearthwright_maina_prev_skin");
                persisted.remove("hearthwright_maina_prev_dye");
                p.getPersistentData().put(PERSISTED,persisted);
                ctx.getSource().sendSuccess(()->Component.literal("Restored your original MCA appearance."),false);
                return Command.SINGLE_SUCCESS;
            })).then(Commands.literal("wand").executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();
                p.getInventory().add(new ItemStack(HerSummonModels.MAINA_WAND.get()));
                ctx.getSource().sendSuccess(()->Component.literal("Added Maina's Wand."),false);
                return Command.SINGLE_SUCCESS;
            }))
        ));
    }
}
