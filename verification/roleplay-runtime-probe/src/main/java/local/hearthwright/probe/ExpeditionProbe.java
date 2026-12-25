package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.NativeExpeditions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Real native acceptance, exact bound-boss death, useful reward frozen once and double payment refused. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class ExpeditionProbe {
    private static final ResourceLocation QUEST=ResourceLocation.parse("tensura_hearthwright:adventurer_expedition");
    @GameTest(template="floor",timeoutTicks=300,batch="adventurer_expedition")
    public static void actualAdventurerBossExpedition(GameTestHelper helper){
        ServerLevel level=helper.getLevel();
        var male=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        helper.assertTrue(male instanceof AgeableMob,"Native MCA adult fixture missing");
        var npc=(AgeableMob)male;npc.setAge(0);
        var at=helper.absolutePos(new BlockPos(4,1,4));npc.setPos(at.getX()+0.5,at.getY(),at.getZ()+0.5);
        helper.assertTrue(level.addFreshEntity(npc),"Native MCA fixture could not enter world");
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"ExpeditionProbe"));
        player.setPos(at.getX()+1,at.getY(),at.getZ());
        var stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"ExpeditionStranger"));
        stranger.setPos(player.getX(),player.getY(),player.getZ());
        var bossType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("born_in_chaos_v1:fallen_chaos_knight"));
        var boss=(LivingEntity)bossType.create(level);
        var wrong=(LivingEntity)bossType.create(level);
        boss.setPos(at.getX()+5,at.getY(),at.getZ());wrong.setPos(at.getX()+6,at.getY(),at.getZ());
        if(boss instanceof Mob m)m.setNoAi(true);
        if(wrong instanceof Mob m)m.setNoAi(true);
        helper.assertTrue(level.addFreshEntity(boss)&&level.addFreshEntity(wrong),"Actual bosses not added");
        try{
            var road=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers");
            helper.assertTrue(Boolean.TRUE.equals(road.getMethod("tryAssignAdventurer",Entity.class).invoke(null,npc)),"Native home-free traveler assignment failed");
            var offer=NativeExpeditions.class.getDeclaredMethod("offerFor",ServerLevel.class,ServerPlayer.class,Mob.class,LivingEntity.class);
            offer.setAccessible(true);
            var check=NativeExpeditions.class.getDeclaredMethod("canOffer",ServerPlayer.class,Entity.class);check.setAccessible(true);
            helper.assertTrue(!Boolean.TRUE.equals(check.invoke(null,player,npc)),"Unobserved expedition was offerable");
            helper.assertTrue(Boolean.TRUE.equals(offer.invoke(null,level,player,npc,boss)),"Observed real boss was refused");
            helper.assertTrue(npc.isAlive()&&Boolean.TRUE.equals(check.invoke(null,player,npc)),"Exact adventurer/player invitation unavailable");
            helper.assertTrue(!Boolean.TRUE.equals(check.invoke(null,stranger,npc)),"Other player could take private invitation");
            helper.assertTrue(!Boolean.TRUE.equals(offer.invoke(null,level,player,npc,wrong)),"Second target replaced active invitation");
            var caps=Class.forName("dev.otectus.mcaquests.state.QuestCapabilities");
            Object data=((Optional<?>)caps.getMethod("get",Player.class).invoke(null,player)).orElseThrow();
            var sessions=Class.forName("dev.otectus.mcaquests.quest.OfferSessionService");
            var dataClass=Class.forName("dev.otectus.mcaquests.state.PlayerQuestData");
            var cards=(List<?>)sessions.getMethod("currentOffers",ServerPlayer.class,Entity.class,dataClass,Set.class).invoke(null,player,npc,data,Set.of(QUEST));
            helper.assertTrue(!cards.isEmpty(),"Native curated quest session did not expose the real offer");
            var manager=Class.forName("dev.otectus.mcaquests.quest.QuestManager");
            helper.assertTrue(Boolean.TRUE.equals(manager.getMethod("accept",ServerPlayer.class,Entity.class,ResourceLocation.class).invoke(null,player,npc,QUEST)),"Native opt-in acceptance failed");
            var activeList=(List<?>)dataClass.getMethod("active").invoke(data);
            Object active=activeList.stream().filter(q->{try{return QUEST.equals(q.getClass().getMethod("questId").invoke(q));}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}).findFirst().orElseThrow();
            var chosen=(java.util.OptionalInt)active.getClass().getMethod("frozenReward",int.class).invoke(active,0);
            helper.assertTrue(chosen.isPresent(),"Weighted native useful reward was not frozen on acceptance");
            var turnIn=manager.getMethod("turnIn",ServerPlayer.class,Entity.class,ResourceLocation.class);
            int xpBefore=player.totalExperience;
            wrong.hurt(level.damageSources().playerAttack(player),100000f);
            helper.assertTrue(!wrong.isAlive(),"Wrong same-type fixture did not die");
            helper.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Wrong identical boss UUID counted");
            boss.hurt(level.damageSources().playerAttack(player),100000f);
            helper.assertTrue(!boss.isAlive(),"Exact target did not die");
            manager.getMethod("settleProgress",ServerPlayer.class).invoke(null,player);
            helper.assertTrue(Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Exact boss expedition turn-in failed");
            helper.assertTrue(player.totalExperience-xpBefore==40,"Expected one native 40 XP payout");
            helper.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,QUEST)),"Duplicate expedition turn-in accepted");
            helper.assertTrue(player.totalExperience-xpBefore==40&&npc.isAlive(),"Duplicate payout or NPC replaced");
            System.out.println("[EXPEDITION_PROBE] real adventurer and exact boss UUID -> native opt-in -> wrong same-type kill rejected -> one frozen useful reward -> exact 40 XP");
            helper.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        finally{wrong.discard();boss.discard();player.discard();stranger.discard();npc.discard();}
    }
    @GameTest(template="floor",timeoutTicks=100,batch="adventurer_expedition_state")
    public static void expeditionDeadlineAndPersistence(GameTestHelper helper){
        try{
            Class<?> cls=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.ExpeditionData");
            Class<?> trip=Class.forName(cls.getName()+"$Trip"),phase=Class.forName(cls.getName()+"$Phase");
            var ctor=cls.getDeclaredConstructor();ctor.setAccessible(true);Object data=ctor.newInstance();
            var row=trip.getDeclaredConstructor(UUID.class,UUID.class,UUID.class,String.class,String.class,long.class,long.class,phase,UUID.class,long.class);row.setAccessible(true);
            Object offered=java.util.Arrays.stream(phase.getEnumConstants()).filter(v->v.toString().equals("OFFERED")).findFirst().orElseThrow();
            UUID p=UUID.randomUUID(),npc=UUID.randomUUID(),boss=UUID.randomUUID(),instance=UUID.randomUUID();
            Object t=row.newInstance(p,npc,boss,"minecraft:overworld","born_in_chaos_v1:fallen_chaos_knight",new BlockPos(4,64,4).asLong(),100L,offered,null,0L);
            var reserve=cls.getDeclaredMethod("reserve",trip,long.class);reserve.setAccessible(true);
            var limit=trip.getDeclaredMethod("limit");limit.setAccessible(true);
            helper.assertTrue((long)limit.invoke(t)==2500L,"Offer deadline not two minutes");
            helper.assertTrue(Boolean.TRUE.equals(reserve.invoke(data,t,100L)),"Valid offer reservation rejected");
            helper.assertTrue(!Boolean.TRUE.equals(reserve.invoke(data,t,100L)),"Same player/NPC/boss reservation repeated");
            var bind=trip.getDeclaredMethod("bind",UUID.class,long.class);bind.setAccessible(true);
            Object active=bind.invoke(t,instance,120L);
            helper.assertTrue((long)limit.invoke(active)==24120L,"Accepted deadline not one in-game day");
            var change=cls.getDeclaredMethod("change",trip,trip);change.setAccessible(true);change.invoke(data,t,active);
            var saved=((net.minecraft.world.level.saveddata.SavedData)data).save(new net.minecraft.nbt.CompoundTag(),helper.getLevel().registryAccess());
            var load=cls.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
            var restored=load.invoke(null,saved,helper.getLevel().registryAccess());
            var of=cls.getDeclaredMethod("of",UUID.class);of.setAccessible(true);
            helper.assertTrue(active.equals(of.invoke(restored,p)),"Exact active expedition lost on real NBT save/reload");
            var expire=trip.getDeclaredMethod("expired");expire.setAccessible(true);Object expired=expire.invoke(active);
            change.invoke(restored,active,expired);
            var busy=cls.getDeclaredMethod("busy",UUID.class);busy.setAccessible(true);
            helper.assertTrue(!Boolean.TRUE.equals(busy.invoke(restored,npc)),"Expired quest still holds NPC busy");
            helper.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
