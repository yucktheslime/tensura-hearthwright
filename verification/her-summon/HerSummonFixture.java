package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.summon.SummonOtherworlderMagic;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.registry.magic.SummoningMagics;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.Traits;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.registry.EntitiesMCA;
import net.conczin.mca.server.world.data.FamilyTree;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class HerSummonFixture {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"her_summon");
    private static void need(boolean b,String message){if(!b)throw new AssertionError(message);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("hearthwright.her.summon.fixture"))return;
        event.getDispatcher().register(Commands.literal("hersummonfixture").requires(s->s.hasPermission(2)).executes(c->{
            try{
                String result=run(c.getSource().getLevel(),c.getSource().getPosition());c.getSource().sendSuccess(()->Component.literal(result),false);return 1;
            }catch(Throwable error){error.printStackTrace();c.getSource().sendFailure(Component.literal("FAIL Her Summon "+error));return 0;}
        }));
    }
    private static VillagerEntityMCA villager(ServerLevel level,Vec3 pos,boolean female){
        VillagerEntityMCA v=(female?EntitiesMCA.FEMALE_VILLAGER:EntitiesMCA.MALE_VILLAGER).create(level);
        need(v!=null,"MCA native create");v.setPos(pos.x,pos.y,pos.z);
        v.finalizeSpawn(level,level.getCurrentDifficultyAt(BlockPos.containing(pos)),MobSpawnType.TRIGGERED,null);
        v.setAge(0);v.setAgeState(AgeState.ADULT);v.setNoAi(true);
        need(level.addFreshEntity(v),"MCA native add");return v;
    }
    /** Use the real native magic circle, precharged in this isolated fixture. The actual native
     * onHeld ritual completes the 40-step animation/callback. Initial mana debit is not asserted here. */
    private static void cast(ServerLevel level,VillagerEntityMCA woman,Vec3 circlePos,SummonOtherworlderMagic skill,ManasSkillInstance instance){
        instance.getOrCreateTag().remove("SummonUUID");instance.markDirty();
        skill.summonMagicCircle(instance,woman,circlePos,0,0);
        MagicCircle circle=level.getEntitiesOfClass(MagicCircle.class,new AABB(circlePos,circlePos).inflate(2),x->x.getOwner()==woman&&x.getChargedEnergy()==0).stream().findFirst().orElseThrow();
        circle.setChargedEnergy(SummonOtherworlderMagic.CONFIG.magiculeCostTotal);
        woman.lookAt(EntityAnchorArgument.Anchor.EYES,circlePos);
        for(int i=0;i<=40;i++)skill.onHeld(instance,woman,i+1,0);
        System.out.println("HER_SUMMON native circle="+circle.getChargedEnergy()+" tag="+instance.getOrCreateTag());
        circle.discard();
    }
    private static String run(ServerLevel level,Vec3 base){
        HerSummonSavedData data=HerSummonSavedData.get(level);
        need(data.state().phase()==HerSummonContract.Phase.UNBOUND,"isolated empty ledger");
        var nativeTrait=Traits.get(ID).orElseThrow();
        VillagerEntityMCA woman=villager(level,base,true),other=villager(level,base.add(-4,0,0),true);
        VillagerEntityMCA man=villager(level,base.add(-6,0,0),false);
        VillagerEntityMCA child=villager(level,base.add(-8,0,0),true);child.setBaby(true);
        for(VillagerEntityMCA v:List.of(woman,other,man,child))v.getTraits().addTrait(nativeTrait);
        need(HerSummonNative.eligible(woman)&&HerSummonNative.eligible(other)&&!HerSummonNative.eligible(man)&&!HerSummonNative.eligible(child),"female/adult gate");
        SummonOtherworlderMagic skill=(SummonOtherworlderMagic)SummoningMagics.SUMMON_OTHERWORLDER.get();
        ManasSkillInstance instance=skill.createDefaultInstance();
        Vec3 pos=base.add(0,0,4);
        cast(level,woman,pos,skill,instance);
        var first=data.state();need(first.phase()==HerSummonContract.Phase.MANIFESTED&&first.owner().equals(woman.getUUID()),"native first permanent bind "+first);
        var actor=(VillagerEntityMCA)level.getEntity(first.actor());
        need(actor!=null&&actor.getGenetics().getGender()==net.conczin.mca.entity.ai.relationship.Gender.MALE&&actor.getAgeState()==AgeState.ADULT,"native MCA actor identity");
        var family=FamilyTree.get(level).getOrCreate(actor);UUID familyId=family.id();
        need(familyId.equals(first.actor()),"native family node UUID");
        actor.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
        need(!HerSummonNative.dismiss(other),"foreign dismissal rejection");
        need(HerSummonNative.dismiss(woman),"authorized dismissal");
        need(data.state().phase()==HerSummonContract.Phase.DISMISSED&&data.state().supplies().equals(first.supplies()),"dismissal does not reroll");
        need(level.getEntity(first.actor())==null||level.getEntity(first.actor()).isRemoved(),"no live duplicate");
        // Serialize actual SavedData, not a fabricated state.
        var saved=data.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
        var loaded=HerSummonSavedData.load(saved,level.registryAccess());
        need(loaded.state().equals(data.state())&&loaded.dormant().getUUID("UUID").equals(first.actor()),"persist dormant identity");
        ManasSkillInstance recall=skill.createDefaultInstance();
        cast(level,woman,pos,skill,recall);
        var again=data.state();need(again.phase()==HerSummonContract.Phase.MANIFESTED&&again.generation()==2&&again.actor().equals(first.actor()),"same UUID resummon "+again);
        var restored=(VillagerEntityMCA)level.getEntity(again.actor());
        need(restored!=null&&restored.getMainHandItem().is(Items.IRON_SWORD),"local gear persists");
        need(FamilyTree.get(level).getOrCreate(restored).id().equals(familyId),"native family node preserved");
        need(again.supplies().size()>=3&&again.supplies().size()<=5,"genuine return randomized supplies");
        return "PASS Her Summon native charged ritual, one permanent MCA owner, age/sex gate, dormant save and same UUID recall, local gear and family identity";
    }
}
