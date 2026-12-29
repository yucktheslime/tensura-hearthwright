package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.magic.summon.SummonOtherworlderMagic;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.registry.magic.SummoningMagics;
import io.github.manasmods.tensura.item.misc.MagicTomeItem;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.server.world.data.FamilyTree;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HerSummonFixture {
    private static void need(boolean b,String message){if(!b)throw new AssertionError(message);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("hearthwright.her.summon.fixture"))return;
        event.getDispatcher().register(Commands.literal("hersummonfixture").requires(s->s.hasPermission(2)).executes(c->{
            try{
                String result=run(c.getSource().getPlayerOrException());c.getSource().sendSuccess(()->Component.literal(result),false);return 1;
            }catch(Throwable error){error.printStackTrace();c.getSource().sendFailure(Component.literal("FAIL Her Summon "+error));return 0;}
        }));
    }
    private static void setSetup(ServerPlayer p,Gender gender,AgeState age,boolean complete){
        var player=PlayerSaveData.get(p);var n=player.getEntityData();
        n.putInt("Gender",gender.ordinal());n.putInt("AgeState",age.ordinal());
        player.setEntityData(n);player.setEntityDataSet(complete);
    }
    private static void cast(ServerLevel level,ServerPlayer woman,Vec3 circlePos,SummonOtherworlderMagic skill,ManasSkillInstance instance){
        instance.getOrCreateTag().remove("SummonUUID");instance.setCoolDowns(0);instance.markDirty();
        skill.summonMagicCircle(instance,woman,circlePos,0,0);
        MagicCircle circle=level.getEntitiesOfClass(MagicCircle.class,new AABB(circlePos,circlePos).inflate(2),x->x.getOwner()==woman&&x.getChargedEnergy()==0).stream().findFirst().orElseThrow();
        circle.setChargedEnergy(SummonOtherworlderMagic.CONFIG.magiculeCostTotal);
        woman.lookAt(EntityAnchorArgument.Anchor.EYES,circlePos);
        for(int i=0;i<=40;i++)skill.onHeld(instance,woman,i+1,0);
        System.out.println("HER_SUMMON native circle="+circle.getChargedEnergy()+" tag="+instance.getOrCreateTag());
        circle.discard();
    }
    private static String run(ServerPlayer p){
        ServerLevel level=p.serverLevel();
        HerSummonSavedData data=HerSummonSavedData.get(level);
        need(data.state().phase()==HerSummonContract.Phase.UNBOUND,"isolated empty ledger");
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        TensuraStorages.getPlayerDataFrom(p).setInResetProgress(0);
        HerSummonMagic skill=(HerSummonMagic)HerSummonRegistration.skill();
        var storage=SkillAPI.getSkillsFrom(p);
        var registry=level.registryAccess().registryOrThrow(SkillAPI.getSkillRegistry().key());
        var summoningTag=TagKey.create(SkillAPI.getSkillRegistry().key(),ResourceLocation.fromNamespaceAndPath("tensura","summoning_magic"));
        var epicTag=TagKey.create(SkillAPI.getSkillRegistry().key(),ResourceLocation.fromNamespaceAndPath("tensura","epic_tome_wizard_tower"));
        need(registry.getTag(summoningTag).orElseThrow().stream().anyMatch(h->h.value()==skill),"native Summoning tag");
        need(registry.getTag(epicTag).orElseThrow().stream().anyMatch(h->h.value()==skill),"native epic wizard tower tome tag");
        setSetup(p,Gender.FEMALE,AgeState.ADULT,false);need(!HerSummonNative.eligible(p),"uncommitted editor denial");
        setSetup(p,Gender.FEMALE,AgeState.CHILD,true);need(!HerSummonNative.eligible(p),"juvenile denial");
        setSetup(p,Gender.MALE,AgeState.ADULT,true);need(!HerSummonNative.eligible(p),"male denial");
        ItemStack rejected=MagicTomeItem.createForMagic(skill);
        ((MagicTomeItem)rejected.getItem()).releaseUsing(rejected,level,p,0);
        need(storage.getSkill(skill).isEmpty(),"male native tome rejects acquisition");
        setSetup(p,Gender.FEMALE,AgeState.ADULT,true);need(HerSummonNative.eligible(p),"female native setup");
        ItemStack tome=MagicTomeItem.createForMagic(skill);
        ((MagicTomeItem)tome.getItem()).releaseUsing(tome,level,p,0);
        var studied=storage.getSkill(skill).orElseThrow();
        // Fixture completes mastery so the native summon ritual can be tested; normal gameplay uses native learning progression.
        var learned=skill.createDefaultInstance();learned.setMastery(0);
        if(studied.getMastery()<0)need(SkillHelper.learnSkill(p,learned),"native learning completion");
        ManasSkillInstance instance=storage.getSkill(skill).orElseThrow();
        need(HerSummonNative.authorized(instance,p),"native registered authorization");
        Vec3 pos=p.position().add(0,0,4);
        var ordinary=SummoningMagics.SUMMON_OTHERWORLDER.get().createDefaultInstance();
        need(!HerSummonNative.prepare(ordinary,p,0,pos,"SummonUUID"),"ordinary Otherworlder remains untouched");
        cast(level,p,pos,skill,instance);
        var first=data.state();need(first.phase()==HerSummonContract.Phase.MANIFESTED&&first.owner().equals(p.getUUID()),"native first permanent bind "+first);
        var actor=(VillagerEntityMCA)level.getEntity(first.actor());
        need(actor!=null&&actor.getGenetics().getGender()==Gender.MALE&&actor.getAgeState()==AgeState.ADULT,"native MCA actor identity");
        need(HerSummonModels.SKIN.equals(actor.getSkin())&&actor.getVillagerBrain().getPersonality()==net.conczin.mca.entity.ai.relationship.Personality.GLOOMY,"native exact Jinkyung skin marker and gloomy personality");
        need(io.github.manasmods.tensura.util.EnergyHelper.getBaseMaxEP(actor)>=500000,"native starting EP");
        UUID familyId=FamilyTree.get(level).getOrCreate(actor).id();
        need(familyId.equals(first.actor()),"native family node UUID");
        actor.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
        setSetup(p,Gender.MALE,AgeState.ADULT,true);
        need(!HerSummonNative.authorized(instance,p),"copied/changed gender activation denied");
        setSetup(p,Gender.FEMALE,AgeState.ADULT,true);need(HerSummonNative.dismiss(p),"authorized dismissal");
        need(data.state().phase()==HerSummonContract.Phase.DISMISSED&&data.state().supplies().equals(first.supplies()),"dismissal does not reroll");
        need(level.getEntity(first.actor())==null||level.getEntity(first.actor()).isRemoved(),"no live duplicate");
        var saved=data.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
        var loaded=HerSummonSavedData.load(saved,level.registryAccess());
        need(loaded.state().equals(data.state())&&loaded.dormant().getUUID("UUID").equals(first.actor()),"persist dormant identity");
        cast(level,p,pos,skill,instance);
        var again=data.state();need(again.phase()==HerSummonContract.Phase.MANIFESTED&&again.generation()==2&&again.actor().equals(first.actor()),"same UUID resummon "+again);
        var restored=(VillagerEntityMCA)level.getEntity(again.actor());
        need(restored!=null&&restored.getMainHandItem().is(Items.IRON_SWORD),"local gear persists");
        need(FamilyTree.get(level).getOrCreate(restored).id().equals(familyId),"native family node preserved");
        need(again.supplies().equals(first.supplies())&&again.uses()==first.uses(),"early recall cannot refill or advance utility");
        need(HerSummonModels.SKIN.equals(restored.getSkin()),"native skin marker unchanged");
        restored.setNoAi(true);restored.getInventory().setItem(0,restored.getMainHandItem());restored.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        p.teleportTo(restored.getX()+1.9,restored.getY(),restored.getZ()-2.8);
        restored.lookAt(p,180,180);p.lookAt(EntityAnchorArgument.Anchor.EYES,restored.position().add(0,0.95,0));
        return "PASS Her Summon native Summoning tag, wizard tower tome, female finalized MCA setup, charged ritual, same UUID recall, gear family and skin marker";
    }
}
