package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryEvents;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Additional real authored server cases. Reuses the private PR39 test-only fixture instead of
 * duplicating house/terrain/opportunity setup. No story field is written by either probe.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class AuthoredStoryConsequencesProbe {
    private static final String STORY = "dev.yucktheslime.tensurahearthwright.modules.roleplay.story.";
    private static final String QUEST = "dev.otectus.mcaquests.";

    private static Class<?> runType() throws ReflectiveOperationException {
        return Class.forName("local.hearthwright.probe.AuthoredStoryE2EProbe$Run");
    }
    private static Class<?> storyType(String name) throws ReflectiveOperationException {
        return Class.forName(STORY+name);
    }
    private static Object invoke(Class<?> owner,String name,Object target,Class<?>[] types,Object... args) throws ReflectiveOperationException {
        Method m=owner.getDeclaredMethod(name,types);m.setAccessible(true);
        try{return m.invoke(target,args);}
        catch(InvocationTargetException ex){
            if(ex.getCause() instanceof RuntimeException re)throw re;
            if(ex.getCause() instanceof Error error)throw error;
            throw ex;
        }
    }
    private static Object fixture(GameTestHelper h,String id) throws ReflectiveOperationException {
        var constructor=runType().getDeclaredConstructor(GameTestHelper.class,String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(h,id);
    }
    private static Object get(Object target,String key) throws ReflectiveOperationException {
        var field=target.getClass().getDeclaredField(key);field.setAccessible(true);return field.get(target);
    }
    private static Object run(Object target,String name,Class<?>[] types,Object... args) throws ReflectiveOperationException {
        return invoke(runType(),name,target,types,args);
    }
    private static Object run(Object target,String name) throws ReflectiveOperationException {
        return run(target,name,new Class<?>[0]);
    }
    private static boolean recordPresent(Object fixture) throws ReflectiveOperationException {
        Object ledger=get(fixture,"ledger"),record=get(fixture,"record");
        List<?> live=(List<?>)invoke(storyType("StorySavedData"),"live",ledger,new Class<?>[0]);
        return live.contains(record);
    }
    private static void cleanup(Object fixture) {
        if(fixture==null)return;
        try{run(fixture,"cleanup");}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    private static void log(String line){System.out.println("[AUTHORED_CONSEQUENCES_PROBE] "+line);}
    private static Class<?> manager() throws ReflectiveOperationException {return Class.forName(QUEST+"quest.QuestManager");}

    /** Same PR39 production-native entry path, except this story has a SOUL campfire. */
    private static Mob enterMidnightCamp(GameTestHelper h,Object fixture) throws ReflectiveOperationException {
        var level=(ServerLevel)get(fixture,"level");var p=(FakePlayer)get(fixture,"player");
        var story=(StoryScript)get(fixture,"story");var record=get(fixture,"record");
        UUID offer=(UUID)run(fixture,"opportunity");
        h.assertTrue(offer!=null,"No actual Midnight Wake native opportunity");
        h.assertTrue(Boolean.TRUE.equals(manager().getMethod("acceptOpportunity",ServerPlayer.class,UUID.class).invoke(null,p,offer)),
            "Native Midnight Wake acceptance refused");
        run(fixture,"follow");
        run(fixture,"assertStep",new Class<?>[]{String.class},story.start());
        BlockPos camp=(BlockPos)get(fixture,"camp");
        p.setPos(camp.getX()+0.5,camp.getY(),camp.getZ()+0.5);
        run(fixture,"stage");run(fixture,"stage");
        h.assertTrue(level.getBlockState(camp.above()).is(Blocks.SOUL_CAMPFIRE),"Actual Midnight Wake soul campfire absent");
        UUID leaderId=(UUID)get(record,"leader");
        h.assertTrue(level.getEntity(leaderId) instanceof Mob,"Actual wake leader absent");
        Mob leader=(Mob)level.getEntity(leaderId);
        h.assertTrue(leader.isAlive()&&leader.getType()==("OUTLAW".equals(String.valueOf(story.leader().kind()))?EntityType.PILLAGER:EntityType.WITHER_SKELETON),"Wrong physical leader "+leader.getType()+" for "+story.leader().kind());
        p.setPos(leader.getX()+1.5,leader.getY(),leader.getZ());
        run(fixture,"settle");
        run(fixture,"assertStep",new Class<?>[]{String.class},"parley");
        return leader;
    }

    @GameTest(template="floor",timeoutTicks=1000,batch="authored_story_dawn_failure")
    public static void midnightWakeDawnFailureHasNoPayout(GameTestHelper h) {
        ServerLevel level=h.getLevel();
        long originalTime=level.getDayTime();
        level.setDayTime(15000); // test world clock, not a story progress override
        final Object fixture;
        try{fixture=fixture(h,"midnight_wake");}
        catch(ReflectiveOperationException|RuntimeException ex){level.setDayTime(originalTime);throw new IllegalStateException(ex);}
        AuthoredStoryE2EProbe.whenReady(h,fixture,()->{
            try{
                Mob leader=enterMidnightCamp(h,fixture);
                var p=(FakePlayer)get(fixture,"player");var npc=(Mob)get(fixture,"npc");
                var story=(StoryScript)get(fixture,"story");var record=get(fixture,"record");
                BlockPos camp=(BlockPos)get(fixture,"camp");
                int before=p.totalExperience,emeralds=p.getInventory().countItem(Items.EMERALD),gold=p.getInventory().countItem(Items.GOLD_INGOT);
                h.assertTrue(leader.isAlive()&&"WAIT".equals(get(record,"party").toString()),"Wake was already resolved before dawn");
                h.assertTrue(!Boolean.TRUE.equals(invoke(storyType("StoryDirector"),"is",null,
                    new Class<?>[]{ServerPlayer.class,String.class,StoryScript.Fact.class},p,story.id(),StoryScript.Fact.DAWN)),"Test started after dawn");

                level.setDayTime(0);
                h.assertTrue(Boolean.TRUE.equals(invoke(storyType("StoryDirector"),"is",null,
                    new Class<?>[]{ServerPlayer.class,String.class,StoryScript.Fact.class},p,story.id(),StoryScript.Fact.DAWN)),"Production dawn condition did not observe actual world clock");
                run(fixture,"settle"); // native objective/graph engine, same director follow path
                Object held=run(fixture,"held");
                if(held!=null) {
                    h.assertTrue("dawn_missed".equals(run(fixture,"nativeStep")),"Expected authored failure terminal instead of successful ending");
                } else {
                    h.assertTrue(!recordPresent(fixture)||"dawn_missed".equals(get(record,"step")),"Native quest disappeared without authored failure cleanup");
                }
                // Real original giver turns in only a successful/ready quest. A failed authored graph must refuse.
                p.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
                var turn=manager().getMethod("turnIn",ServerPlayer.class,Entity.class,ResourceLocation.class);
                h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,p,npc,ResourceLocation.parse(story.quest()))),"Dawn failure incorrectly accepted quest turn-in");
                h.assertTrue(p.totalExperience==before&&p.getInventory().countItem(Items.EMERALD)==emeralds
                    &&p.getInventory().countItem(Items.GOLD_INGOT)==gold,"Failed authored branch paid XP or currency");
                // A failure ending can have the normal production 200-tick camp departure; allow it to finish.
                h.runAfterDelay(220,()->{
                    try{
                        if(recordPresent(fixture)){
                            run(fixture,"settle");
                            if(recordPresent(fixture))run(fixture,"stage");
                        }
                        h.assertTrue(!(level.getBlockState(camp.above()).getBlock() instanceof CampfireBlock),"Expired Wake campfire persisted after the normal departure window");
                        h.assertTrue(level.getEntity(leader.getUUID())==null||leader.isRemoved(),"Expired Wake retained a live staged herald");
                        h.assertTrue(p.totalExperience==before,"Delayed failed-quest XP reward");
                        h.assertTrue(!Boolean.TRUE.equals(turn.invoke(null,p,npc,ResourceLocation.parse(story.quest()))),"Delayed failure turn-in accepted");
                        log("Midnight Wake native acceptance + real camp and parley; actual dawn condition -> failed terminal/no turn-in/no XP/no currency, production camp departed. Ledger still active="+recordPresent(fixture));
                        h.succeed();
                    }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                    finally{level.setDayTime(originalTime);cleanup(fixture);}
                });
            }catch(ReflectiveOperationException|RuntimeException ex){
                level.setDayTime(originalTime);cleanup(fixture);throw new IllegalStateException(ex);
            }
        });
    }

    @GameTest(template="floor",timeoutTicks=1000,batch="authored_story_rescue_consequence")
    public static void minerPaidRescuePreservesCaptiveAndPayout(GameTestHelper h) {
        final Object fixture;
        try{fixture=fixture(h,"miner_beneath_the_ridge");}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        AuthoredStoryE2EProbe.whenReady(h,fixture,()->{
            Mob captive=null;
            try{
                var level=(ServerLevel)get(fixture,"level");var p=(FakePlayer)get(fixture,"player");
                var npc=(Mob)get(fixture,"npc");var story=(StoryScript)get(fixture,"story");var record=get(fixture,"record");
                Mob leader=(Mob)run(fixture,"enterCamp");
                h.assertTrue(leader.getType()==EntityType.PILLAGER,"Expected real authored salvage leader");
                UUID captiveId=(UUID)get(record,"captive");
                h.assertTrue(captiveId!=null&&level.getEntity(captiveId) instanceof Mob,"Actual staged captive absent");
                captive=(Mob)level.getEntity(captiveId);
                h.assertTrue(captive.isAlive()&&McaBridge.isMcaVillagerAdult(captive)
                    &&GoblinKidnappingService.isRestrainedCaptive(captive),"Real MCA captive was not restrained before rescue");
                BlockPos cage=(BlockPos)get(record,"cage");
                h.assertTrue(cage!=null&&bars(level,cage)>0,"Actual rescue cage had no iron bars");
                int heartsBefore=McaBridge.getHearts(captive,p),xpBefore=p.totalExperience;
                String originalName=captive.getName().getString();
                // Authored reputation_delta is awarded by MCA: Quests' graph engine to its
                // active ReputationBackend, not the separate base MCA Village.getReputation.
                int village=(int)get(record,"village");
                Object held=run(fixture,"held");
                Object nativeQuest=invoke(held.getClass(),"quest",held,new Class<?>[0]);
                var nativeVillage=(OptionalInt)nativeQuest.getClass().getMethod("villageId").invoke(nativeQuest);
                h.assertTrue(nativeVillage.isPresent()&&nativeVillage.getAsInt()==village,
                    "Native authored quest is not scoped to the actual resident's village");
                int initialRep=questStanding(p,village);
                var mcaRepBefore=McaBridge.getHomeVillageReputation(npc,p);
                p.getInventory().add(new ItemStack(Items.IRON_INGOT,8));
                int ironBefore=p.getInventory().countItem(Items.IRON_INGOT);
                // Both answers are production server choices, the latter validates the price and advances MCA's graph.
                run(fixture,"answer",new Class<?>[]{String.class,String.class,String.class},"parley","rescue","release_terms");
                h.assertTrue(questStanding(p,village)==initialRep,"Nonterminal negotiation awarded village standing");

                run(fixture,"answer",new Class<?>[]{String.class,String.class,String.class},"release_terms","buy","worker_bought");
                h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==ironBefore-6,"Paid rescue did not debit exactly six iron");
                h.assertTrue(level.getEntity(captiveId)==captive&&captive.isAlive()
                    &&captive.getUUID().equals(captiveId)&&originalName.equals(captive.getName().getString()),"Rescue replaced captive identity");
                h.assertTrue(!GoblinKidnappingService.isRestrainedCaptive(captive)&&bars(level,cage)==0,"Production rescue did not free the real captive or open cage");
                h.assertTrue(McaBridge.getHearts(captive,p)==heartsBefore+40,"Real captive relationship did not increase exactly once by 40");
                h.assertTrue(questStanding(p,village)==initialRep+13,"Authored terminal consequence did not award exact +13 native quest village standing");
                StoryEvents.onAnswer(p,story.id(),"release_terms","buy");
                h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT)==ironBefore-6&&McaBridge.getHearts(captive,p)==heartsBefore+40
                    &&questStanding(p,village)==initialRep+13,
                    "Replay repeated rescue price, relationship or native quest standing consequence");
                run(fixture,"turnIn",new Class<?>[]{String.class,int.class,int.class},"worker_bought",xpBefore,80);
                h.assertTrue(level.getEntity(captiveId)==captive&&captive.isAlive()&&captive.distanceToSqr(npc)<40*40,
                    "Completed story did not return the same captive toward the resident");
                int finalRep=questStanding(p,village);
                h.assertTrue(finalRep==initialRep+13,"Turn-in or duplicate turn-in changed authored terminal village standing");
                log("Miner paid rescue actual MCA captive UUID preserved +40 hearts once, cage cleared, six iron paid once, native 80 XP once; MCA Quests "
                    +reputationBackend()+" standing "+initialRep+" -> "+finalRep+" (exact +13 once), base MCA village score "
                    +mcaRepBefore+" -> "+McaBridge.getHomeVillageReputation(npc,p)+", returning villager survives camp cleanup");
                h.succeed();
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
            finally{cleanup(fixture);if(captive!=null)captive.discard();} // fixture-only cleanup after identity/return assertions
        });
    }

    private static int questStanding(ServerPlayer p,int village) throws ReflectiveOperationException {
        // Confirmed in actual MCA: Quests 2.0.6 bytecode: this public read calls QuestReputation.score
        // for the overworld community, which delegates to installed canonical or built-in fallback backend.
        var service=Class.forName(QUEST+"quest.reputation.ReputationService");
        var score=(OptionalInt)service.getMethod("villageReputation",net.minecraft.server.MinecraftServer.class,UUID.class,int.class)
            .invoke(null,p.getServer(),p.getUUID(),village);
        if(score.isEmpty())throw new IllegalStateException("Native quest reputation score unavailable");
        return score.getAsInt();
    }

    private static String reputationBackend() throws ReflectiveOperationException {
        var bridge=Class.forName(QUEST+"compat.ReputationBridge");
        Object backend=bridge.getMethod("backend").invoke(null);
        return (String)Class.forName(QUEST+"compat.ReputationBackend").getMethod("backendName").invoke(backend);
    }

    private static int bars(ServerLevel level,BlockPos at){
        int count=0;
        for(int y=0;y<2;y++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(level.getBlockState(at.offset(x,y,z)).is(Blocks.IRON_BARS))count++;
        return count;
    }
}
