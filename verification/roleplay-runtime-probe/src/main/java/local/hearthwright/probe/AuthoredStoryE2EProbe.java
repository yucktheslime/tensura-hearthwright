package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryCatalog;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryEvents;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Real server-only authored story probes. The official FakePlayer is not admitted to the player list.
 * Invoke the same production StoryDirector.follow / StoryStage.tick steps that the one-second
 * director calls for a connected player. Never write progression/ending flags or invent native quests.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class AuthoredStoryE2EProbe {
    private static final String STORY = "dev.yucktheslime.tensurahearthwright.modules.roleplay.story.";
    private static final String QUEST = "dev.otectus.mcaquests.";

    private static Class<?> type(String name) throws ReflectiveOperationException { return Class.forName(STORY + name); }
    private static Class<?> nativeType(String name) throws ReflectiveOperationException { return Class.forName(QUEST + name); }
    private static Object call(Class<?> owner, String name, Object target, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        Method m = owner.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target,args);
    }
    private static Object field(Object target, String name) throws ReflectiveOperationException {
        var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);
    }
    private static Object readRecord(Object ledger, UUID giver, String story) throws ReflectiveOperationException {
        for (Object record : (List<?>)call(type("StorySavedData"),"live",ledger,new Class<?>[0]))
            if (giver.equals(field(record,"giver")) && story.equals(field(record,"story"))) return record;
        return null;
    }
    private static void at(Entity e, BlockPos pos) { e.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5); }
    private static void log(String s) { System.out.println("[AUTHORED_GAMEPLAY_PROBE] "+s); }

    private static AgeableMob actualResident(GameTestHelper h) throws ReflectiveOperationException {
        ServerLevel level=h.getLevel();
        for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)for(int y=0;y<=4;y++){
            if(y==0||y==4||x==1||x==7||z==1||z==7)
                level.setBlockAndUpdate(h.absolutePos(new BlockPos(x,y,z)),Blocks.OAK_PLANKS.defaultBlockState());
            else level.setBlockAndUpdate(h.absolutePos(new BlockPos(x,y,z)),Blocks.AIR.defaultBlockState());
        }
        var door=h.absolutePos(new BlockPos(4,1,1));
        level.setBlockAndUpdate(door,Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
        level.setBlockAndUpdate(door.above(),Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        var bed=h.absolutePos(new BlockPos(3,1,4));
        level.setBlockAndUpdate(bed,Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.FOOT));
        level.setBlockAndUpdate(bed.east(),Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.HEAD));
        var cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
        var manager=cls.getMethod("get",ServerLevel.class).invoke(null,level);
        var result=cls.getMethod("processBuilding",BlockPos.class).invoke(manager,bed);
        log("actual native MCA building scan: "+result);
        var entity=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        h.assertTrue(entity instanceof AgeableMob,"No real MCA resident");
        var npc=(AgeableMob)entity;
        npc.setAge(0);at(npc,h.absolutePos(new BlockPos(4,1,3)));
        h.assertTrue(level.addFreshEntity(npc),"MCA resident join failed");
        npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
        var residency=npc.getClass().getMethod("getResidency").invoke(npc);
        residency.getClass().getMethod("seekHome").invoke(residency);
        var home=(Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency);
        h.assertTrue(home.isPresent() && McaBridge.isMcaVillagerAdult(npc),"Native village/home adult not recognized");
        npc.setNoAi(true); // Keep the test giver beside the real recognized dwelling.
        return npc;
    }

    /** After 220 steps, and not before the camp's land is really there. */
    static void whenReady(GameTestHelper h,Object run,Runnable body) {
        int[] late={0};
        h.onEachTick(()->{
            if(late[0]<0||h.getTick()<220)return;
            if(!((Run)run).landReady()&&late[0]<400){late[0]++;return;}
            if(late[0]>0)System.out.println("[Stories] test: the land of the camp came "+late[0]+" steps late");
            late[0]=-1;
            body.run();
        });
    }

    private static final class Run {
        final GameTestHelper h;
        final ServerLevel level;
        final StoryScript story;
        final AgeableMob npc;
        final FakePlayer player;
        final Object ledger,record;
        final UUID circumstance;
        final BlockPos camp;
        final Set<Long> forcedByTest = new HashSet<>();

        Run(GameTestHelper h,String id) throws ReflectiveOperationException {
            this.h=h;level=h.getLevel();story=StoryCatalog.get(id);
            h.assertTrue(story!=null,"Authored story absent: "+id);
            npc=actualResident(h);
            player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Authored"+id.substring(0,Math.min(id.length(),6))));
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            h.assertTrue(!player.hasInfiniteMaterials(),"Survival price fixture unexpectedly has infinite materials");
            ledger=call(type("StorySavedData"),"get",null,new Class<?>[]{ServerLevel.class},level);
            // Test-only fixture: make surrounding ordinary terrain available to production site selection.
            // No candidate position or story flag is set by this fixture.
            Object home=call(type("McaHome"),"of",null,new Class<?>[]{Entity.class},npc);
            BlockPos center=(BlockPos)call(type("McaHome"),"center",home,new Class<?>[0]);
            warm(center,5);
            String why=(String)call(type("StoryDirector"),"start",null,
                new Class<?>[]{ServerLevel.class,type("StorySavedData"),StoryScript.class,Mob.class},level,ledger,story,npc);
            if (why != null && why.startsWith("there is no open ground")) {
                warm(center,8);
                why=(String)call(type("StoryDirector"),"start",null,
                    new Class<?>[]{ServerLevel.class,type("StorySavedData"),StoryScript.class,Mob.class},level,ledger,story,npc);
            }
            h.assertTrue(why==null,"Production authored story start rejected: "+why);
            record=readRecord(ledger,npc.getUUID(),id);
            h.assertTrue(record!=null,"Production story start did not create the saved record");
            circumstance=(UUID)field(record,"circumstance");
            camp=(BlockPos)field(record,"camp");
            h.assertTrue(circumstance!=null&&camp!=null&&!camp.equals(npc.blockPosition()),"Native circumstance/real site absent");
            hold(camp);
            log(id+" real native authored circumstance "+circumstance+" site="+camp);
        }

        void warm(BlockPos p,int radius) {
            // Synchronous test-only chunk preparation; not an engine chunk-forcing behavior.
            int cx=p.getX()>>4,cz=p.getZ()>>4;
            for(int x=cx-radius;x<=cx+radius;x++) for(int z=cz-radius;z<=cz+radius;z++) level.getChunk(x,z);
        }
        /** Held land arrives on other threads; until its people are loaded too, nobody can be found by name. */
        boolean landReady() {
            int cx=camp.getX()>>4,cz=camp.getZ()>>4;
            for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++)
                if(!level.areEntitiesLoaded(ChunkPos.asLong(x,z))||!level.isPositionEntityTicking(new BlockPos((x<<4)+8,camp.getY(),(z<<4)+8)))return false;
            return true;
        }
        void hold(BlockPos p) {
            int cx=p.getX()>>4,cz=p.getZ()>>4;
            for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
                long key=ChunkPos.asLong(x,z);
                if(!level.getForcedChunks().contains(key)){
                    level.setChunkForced(x,z,true);
                    forcedByTest.add(key);
                }
            }
        }

        String step() throws ReflectiveOperationException {return (String)field(record,"step");}
        Object held() throws ReflectiveOperationException {
            return call(type("QuestsLink"),"held",null,new Class<?>[]{ServerPlayer.class,String.class},player,story.quest());
        }
        String nativeStep() throws ReflectiveOperationException {
            Object held=held();
            h.assertTrue(held!=null,"Actual native quest is not active");
            return (String)call(held.getClass(),"step",held,new Class<?>[0]);
        }
        void assertStep(String expected) throws ReflectiveOperationException {
            h.assertTrue(expected.equals(step()),"Staged story expected "+expected+" but got "+step());
            h.assertTrue(expected.equals(nativeStep()),"Native quest expected "+expected+" but got "+nativeStep());
        }
        void follow() throws ReflectiveOperationException {
            call(type("StoryDirector"),"follow",null,
                new Class<?>[]{ServerLevel.class,type("StorySavedData"),type("StoryRecord"),StoryScript.class,ServerPlayer.class},
                level,ledger,record,story,player);
        }
        void stage() throws ReflectiveOperationException {
            h.assertTrue(Boolean.TRUE.equals(call(type("StoryStage"),"tick",null,
                new Class<?>[]{ServerLevel.class,type("StorySavedData"),type("StoryRecord"),StoryScript.class,ServerPlayer.class},
                level,ledger,record,story,player)),"Production story stage rejected camp");
        }
        void settle() throws ReflectiveOperationException {
            nativeType("quest.QuestManager").getMethod("settleProgress",ServerPlayer.class).invoke(null,player);
            follow();
        }
        void answer(String expected,String choice,String next) throws ReflectiveOperationException {
            assertStep(expected);
            StoryEvents.onAnswer(player,story.id(),expected,choice); // actual server answer handler, not a fabricated choice mutation
            settle();
            assertStep(next);
        }
        UUID opportunity() throws ReflectiveOperationException {
            var api=nativeType("api.narrative.NarrativeApi");
            var all=(List<?>)api.getMethod("availableOpportunities",MinecraftServer.class).invoke(null,level.getServer());
            for(Object row:all)if(circumstance.equals(row.getClass().getMethod("circumstanceId").invoke(row))
                &&story.quest().equals(row.getClass().getMethod("questDefinitionId").invoke(row).toString())
                &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))
                return (UUID)row.getClass().getMethod("opportunityId").invoke(row);
            return null;
        }
        Mob enterCamp() throws ReflectiveOperationException {
            UUID offer=opportunity();
            h.assertTrue(offer!=null,"Native MCA Quests did not publish this authored opportunity");
            h.assertTrue(Boolean.TRUE.equals(nativeType("quest.QuestManager").getMethod("acceptOpportunity",ServerPlayer.class,UUID.class).invoke(null,player,offer)),
                "Native MCA refused authored story acceptance");
            follow();
            assertStep(story.start());
            h.assertTrue(player.getUUID().equals(field(record,"player")),"Production director didn't bind the actual accepter");
            at(player,camp);
            stage();
            stage();
            h.assertTrue(level.getBlockState(camp.above()).is(Blocks.CAMPFIRE),"Production staged campfire missing");
            UUID leaderId=(UUID)field(record,"leader");
            h.assertTrue(leaderId!=null && level.getEntity(leaderId) instanceof Mob,"No real camp leader entity");
            Mob leader=(Mob)level.getEntity(leaderId);
            h.assertTrue(leader.isAlive()&&leader.isNoAi(),"Camp leader not waiting physically for parley");
            h.assertTrue(((List<?>)field(record,"crew")).size()==story.others().stream().mapToInt(StoryScript.Group::count).sum(),
                "Production camp party count differs from authored story");
            for(Object u:(List<?>)field(record,"crew"))h.assertTrue(level.getEntity((UUID)u) instanceof Mob,"Missing real crew entity");
            player.setPos(leader.getX()+1.5,leader.getY(),leader.getZ());
            settle();
            assertStep("parley");
            CompoundTag saved=(CompoundTag)call(type("StorySavedData"),"save",ledger,
                new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},new CompoundTag(),level.registryAccess());
            Object restored=call(type("StorySavedData"),"load",null,
                new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},saved,level.registryAccess());
            Object reloaded=readRecord(restored,npc.getUUID(),story.id());
            h.assertTrue(reloaded!=null&&leader.getUUID().equals(field(reloaded,"leader"))
                &&player.getUUID().equals(field(reloaded,"player"))&&"parley".equals(field(reloaded,"step")),
                "Actual saved story NBT round-trip lost camp identity, owner or native staged step");
            log(story.id()+" actual accepted native quest, loaded physical "+BuiltInRegistries.ENTITY_TYPE.getKey(leader.getType())+" and party, native found goal");
            return leader;
        }
        void turnIn(String ending,int xpBefore,int totalExpected) throws ReflectiveOperationException {
            assertStep(ending);
            player.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
            var turnIn=nativeType("quest.QuestManager").getMethod("turnIn",ServerPlayer.class,Entity.class,ResourceLocation.class);
            ResourceLocation quest=ResourceLocation.parse(story.quest());
            h.assertTrue(Boolean.TRUE.equals(turnIn.invoke(null,player,npc,quest)),"Native authored quest did not turn in");
            int after=player.totalExperience;
            h.assertTrue(after-xpBefore==totalExpected,"Authored branch XP expected "+totalExpected+" actual "+(after-xpBefore));
            h.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,quest))&&player.totalExperience==after,
                "Native authored quest duplicate turn-in paid again");
            follow();
            h.assertTrue(readRecord(ledger,npc.getUUID(),story.id())==null,"Completed story record was not released");
            h.assertTrue(!level.getBlockState(camp.above()).is(Blocks.CAMPFIRE),"Production completed-story camp cleanup not applied");
            log(story.id()+" real native final branch "+ending+" exact "+totalExpected+" XP once; duplicate refused and saved record/camp cleared.");
        }
        void cleanup() {
            try{
                if(readRecord(ledger,npc.getUUID(),story.id())!=null)
                    call(type("StoryDirector"),"end",null,new Class<?>[]{ServerLevel.class,type("StorySavedData"),type("StoryRecord"),StoryScript.class,String.class},
                        level,ledger,record,story,"test_cleanup");
            }catch(ReflectiveOperationException | RuntimeException ex){log("cleanup warning "+ex);}
            npc.discard();player.discard();
            for(long key:forcedByTest) {ChunkPos pos=new ChunkPos(key);level.setChunkForced(pos.x,pos.z,false);}
        }
    }

    @GameTest(template="floor",timeoutTicks=800,batch="authored_story_paid_branch")
    public static void authoredScholarPaidBranch(GameTestHelper h) {
        final Run run;
        try{run=new Run(h,"stars_on_stolen_paper");}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        whenReady(h,run,()->{
            try{
                var leader=run.enterCamp();
                h.assertTrue(leader.getType()==EntityType.ILLUSIONER,"Wrong real authored scholar leader type");
                int before=run.player.totalExperience;
                run.answer("parley","license","license_terms");
                h.assertTrue(!Boolean.TRUE.equals(call(type("StoryTalk"),"mayAnswer",null,new Class<?>[]{ServerPlayer.class,String.class,String.class},
                    run.player,run.story.id(),"buy")),"Paid answer incorrectly usable without validated server payment path");
                run.player.getInventory().add(new ItemStack(Items.EMERALD,5));
                int booksBefore=run.player.getInventory().countItem(Items.BOOK),lapisBefore=run.player.getInventory().countItem(Items.LAPIS_LAZULI);
                int emeraldBefore=run.player.getInventory().countItem(Items.EMERALD);
                run.answer("license_terms","buy","copy_permitted");
                h.assertTrue(run.player.getInventory().countItem(Items.EMERALD)==emeraldBefore-3,"Paid branch failed exact emerald debit");
                h.assertTrue(run.player.getInventory().countItem(Items.BOOK)==booksBefore+3
                    &&run.player.getInventory().countItem(Items.LAPIS_LAZULI)==lapisBefore+8,"Authored on-site spoils not delivered exactly");
                StoryEvents.onAnswer(run.player,run.story.id(),"license_terms","buy");
                h.assertTrue(run.player.getInventory().countItem(Items.EMERALD)==emeraldBefore-3
                    &&run.player.getInventory().countItem(Items.BOOK)==booksBefore+3,"Replay debited or awarded inventory twice");
                run.turnIn("copy_permitted",before,70); // authored 55 + native base 15
                h.succeed();
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}finally{run.cleanup();}
        });
    }

    @GameTest(template="floor",timeoutTicks=800,batch="authored_story_duel_branch")
    public static void authoredCaptainNonlethalDuel(GameTestHelper h) {
        final Run run;
        try{run=new Run(h,"captains_return");}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        whenReady(h,run,()->{
            FakePlayer bystander=new FakePlayer(run.level,new GameProfile(UUID.randomUUID(),"DuelObserver"));
            try{
                // Exact installed MCA Outlaws 0.3.1 native join behavior. In the expanded fixture
                // guarantee the legitimate optional spawn roll clears illager equipment, then restore
                // its normal configuration immediately. No native actor data or target is injected.
                java.lang.reflect.Field unarmedRoll=null;
                double originalRoll=0;
                if(net.neoforged.fml.ModList.get().isLoaded("mcaoutlaws")){
                    unarmedRoll=Class.forName("com.tato.mcaoutlaws.Config").getField("unarmedSpawnChance");
                    originalRoll=unarmedRoll.getDouble(null);
                    unarmedRoll.setDouble(null,1.0);
                }
                Mob leader;
                try{leader=run.enterCamp();}
                finally{if(unarmedRoll!=null)unarmedRoll.setDouble(null,originalRoll);}
                h.assertTrue(leader.getType()==EntityType.PILLAGER,"Wrong real authored captain leader type");
                h.assertTrue(leader.getMainHandItem().is(Items.IRON_SWORD),"Fresh authored captain lost its authored sword during native entity join");
                for(Object id:(List<?>)field(run.record,"crew")){
                    h.assertTrue(run.level.getEntity((UUID)id) instanceof Mob crew
                        &&crew.getMainHandItem().is(Items.CROSSBOW),"Fresh authored crew lost its authored crossbow during native entity join");
                }
                int before=run.player.totalExperience;
                run.answer("parley","duel_honor","duel_step");
                log("Captain wake gates: nativeOutlawSpawnRollForced="+(unarmedRoll!=null)
                    +", weapon="+leader.getMainHandItem()+", noAi="+leader.isNoAi()
                    +", target="+(leader.getTarget()==null?"none":leader.getTarget().getUUID())
                    +", hero="+run.player.getUUID()+", party="+field(run.record,"party")
                    +", resting="+field(run.record,"resting")+", leaderDown="+field(run.record,"leaderDown"));
                h.assertTrue(!leader.isNoAi()&&leader.getTarget()==run.player,"Native captain did not wake and target hero");
                for(Object id:(List<?>)field(run.record,"crew")){
                    h.assertTrue(run.level.getEntity((UUID)id) instanceof Mob crew
                        &&crew.isNoAi()&&crew.getTarget()==null,"Duel crew joined a one-on-one fight");
                }
                bystander.setPos(leader.getX()-1,leader.getY(),leader.getZ());
                float hp=leader.getHealth();
                leader.hurt(run.level.damageSources().playerAttack(bystander),100000f);
                h.assertTrue(leader.getHealth()==hp&&!Boolean.TRUE.equals(field(run.record,"leaderDown")),"Bystander unlawfully won duel");
                leader.invulnerableTime=0;
                leader.hurt(run.level.damageSources().playerAttack(run.player),100000f);
                h.assertTrue(leader.isAlive()&&Boolean.TRUE.equals(field(run.record,"leaderDown")),
                    "Actual duel damage did not yield nonlethally");
                run.settle();
                run.assertStep("honor_settled");
                h.assertTrue(run.level.getEntity(leader.getUUID())==leader,"Captain replaced before actual ending");
                run.turnIn("honor_settled",before,115); // authored 100 + native base 15
                h.succeed();
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}finally{bystander.discard();run.cleanup();}
        });
    }
}
