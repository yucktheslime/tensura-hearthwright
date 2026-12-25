package local.hearthwright.probe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Predicate;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class StoryMaintenanceProbe {
    private static final String NS="dev.yucktheslime.tensurahearthwright.modules.roleplay.story.";
    private static Class<?> kind(String name) throws ReflectiveOperationException {return Class.forName(NS+name);}
    private static Object call(Class<?> type,String name,Object on,Class<?>[] args,Object... values) throws ReflectiveOperationException {
        Method m=type.getDeclaredMethod(name,args);m.setAccessible(true);return m.invoke(on,values);
    }
    private static Object fresh() throws ReflectiveOperationException {
        var constructor=kind("StorySavedData").getDeclaredConstructor();constructor.setAccessible(true);return constructor.newInstance();
    }
    private static Object run(Object data,String name,Class<?>[] args,Object... values) throws ReflectiveOperationException {
        return call(data.getClass(),name,data,args,values);
    }
    private static CompoundTag save(Object data,ServerLevel level) throws ReflectiveOperationException {
        return (CompoundTag)run(data,"save",new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},new CompoundTag(),level.registryAccess());
    }
    private static Object reload(CompoundTag t,ServerLevel level) throws ReflectiveOperationException {
        return call(kind("StorySavedData"),"load",null,new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},t,level.registryAccess());
    }
    private static boolean truceAt(Object data,BlockPos p,long now) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(run(data,"truceAt",new Class<?>[]{BlockPos.class,long.class},p,now));
    }
    private static void truce(Object data,BlockPos p,long until) throws ReflectiveOperationException {
        run(data,"truce",new Class<?>[]{BlockPos.class,long.class},p,until);
    }
    private static boolean resting(Object data,int village,String story,long now) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(run(data,"resting",new Class<?>[]{int.class,String.class,long.class},village,story,now));
    }
    private static void queue(Object data,BlockPos p) throws ReflectiveOperationException {
        run(data,"queueEmber",new Class<?>[]{BlockPos.class},p);
    }
    private static int queued(Object data,ServerLevel level) throws ReflectiveOperationException {
        return save(data,level).getList("embers",Tag.TAG_COMPOUND).size();
    }
    private static void sweep(Object data,ServerLevel level) throws ReflectiveOperationException {
        call(kind("StoryStage"),"sweep",null,new Class<?>[]{ServerLevel.class,kind("StorySavedData")},level,data);
    }

    @GameTest(template="floor",timeoutTicks=120,batch="story_maintenance_bounds")
    public static void boundedExpiryAndExactRadiusAcrossSave(GameTestHelper h){
        var level=h.getLevel();
        try{
            Object data=fresh();
            long now=250000L;
            BlockPos center=new BlockPos(-161,64,-161),expired=new BlockPos(4000,64,4000);
            truce(data,center,now+30);truce(data,center,now+1000);truce(data,center,now+20);
            truce(data,expired,now);
            h.assertTrue(truceAt(data,new BlockPos(-3,64,-161),now),"Cross-cell negative-coordinate truce lost");
            h.assertTrue(!truceAt(data,new BlockPos(0,64,-161),now),"Truce radius became wider");
            h.assertTrue(!truceAt(data,new BlockPos(-161,225,-161),now),"Truce query ignored vertical distance");
            h.assertTrue(!truceAt(data,expired,now),"Expired truce should be false before pruning");
            h.assertTrue(truceAt(data,center,now+500),"Shorter duplicate shortened original truce");
            for(int i=0;i<150;i++){
                run(data,"rest",new Class<?>[]{int.class,String.class,long.class,long.class},i,"test",now-10,now-10);
                truce(data,new BlockPos(5000+i*200,64,5000),now-10);
                run(data,"happened",new Class<?>[]{String.class,long.class},"expired_"+i,1L);
            }
            run(data,"rest",new Class<?>[]{int.class,String.class,long.class,long.class},1000,"keep",now+1000,now+1000);
            run(data,"happened",new Class<?>[]{String.class,long.class},"recent",now);
            h.assertTrue(!resting(data,0,"test",now)&&resting(data,1000,"keep",now),"Cooldown behavior before cleanup changed");
            CompoundTag before=save(data,level);
            run(data,"pruneExpired",new Class<?>[]{long.class},now);
            CompoundTag once=save(data,level);
            int restRemoved=before.getCompound("rest").getAllKeys().size()-once.getCompound("rest").getAllKeys().size();
            int trucesRemoved=before.getList("truces",Tag.TAG_COMPOUND).size()-once.getList("truces",Tag.TAG_COMPOUND).size();
            int historyRemoved=before.getCompound("happened").getAllKeys().size()-once.getCompound("happened").getAllKeys().size();
            h.assertTrue(restRemoved>0&&restRemoved<=64&&trucesRemoved>0&&trucesRemoved<=64&&historyRemoved>0&&historyRemoved<=64,
                "A maintenance cycle exceeded expiry work budget or removed nothing");
            Object restored=reload(once,level);
            for(int i=0;i<8;i++)run(restored,"pruneExpired",new Class<?>[]{long.class},now);
            CompoundTag done=save(restored,level);
            h.assertTrue(done.getCompound("rest").getAllKeys().size()==2&&done.getCompound("happened").getAllKeys().size()==1
                &&done.getList("truces",Tag.TAG_COMPOUND).size()==1,"Expired history did not compact after bounded maintenance/reload");
            h.assertTrue(resting(restored,1000,"keep",now)&&truceAt(restored,center,now+500)
                &&!truceAt(restored,expired,now),"Live cooldown or truce changed after pruning/reload");

            // Persisted schema-1 list may contain old duplicate centers; same max time must survive.
            CompoundTag legacy=new CompoundTag();legacy.putInt("schema",1);
            var peace=new ListTag();
            for(long until:new long[]{now+20,now+1000,now+5}){
                CompoundTag one=new CompoundTag();one.putLong("at",center.asLong());one.putLong("until",until);peace.add(one);
            }
            legacy.put("truces",peace);
            var migrated=reload(legacy,level);
            h.assertTrue(save(migrated,level).getList("truces",Tag.TAG_COMPOUND).size()==1
                &&truceAt(migrated,center,now+500),"Legacy duplicate truces did not migrate losslessly");
            System.out.println("[STORY_MAINTENANCE_PROBE] expiry batch removed "+restRemoved+" cooldown, "+trucesRemoved+" truce, "+historyRemoved+" history entries <=64 each; exact negative/radius/vertical checks and native save/reload.");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="story_maintenance_embers")
    public static void fairDeferredSweepAndLiveCampCleanup(GameTestHelper h) {
        var level=h.getLevel();
        try{
            Object data=fresh();
            BlockPos eventual=new BlockPos(80,64,0);
            for(int i=0;i<=80;i++)queue(data,new BlockPos(i,64,0));
            int[] visited={0};Set<BlockPos> seen=new HashSet<>();
            Predicate<BlockPos> simulated=p->{visited[0]++;seen.add(p);return p.equals(eventual);};
            for(int i=0;i<3;i++){
                int prev=visited[0];
                int count=(int)run(data,"sweepEmbers",new Class<?>[]{Predicate.class},simulated);
                h.assertTrue(count==visited[0]-prev&&count<=32,"Deferred sweep exceeded its 32-position work budget");
            }
            h.assertTrue(seen.size()==81&&queued(data,level)==80,"Unloaded entries starved later sites or were silently lost");
            Object restored=reload(save(data,level),level);
            h.assertTrue(queued(restored,level)==80,"Actual NBT save lost pending unloaded cleanup");
            // Physical world cleanup through exact production StoryStage methods.
            Object worldQueue=fresh();
            BlockPos live=h.absolutePos(new BlockPos(5,1,5)), delayed=h.absolutePos(new BlockPos(2,1,2));
            for(int i=0;i<80;i++)queue(worldQueue,live.offset(4096+32*i,0,4096));
            queue(worldQueue,delayed);
            level.setBlockAndUpdate(live,Blocks.HAY_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(live.above(),Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(delayed,Blocks.HAY_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(delayed.above(),Blocks.CAMPFIRE.defaultBlockState());
            call(kind("StoryStage"),"retireSite",null,new Class<?>[]{ServerLevel.class,kind("StorySavedData"),BlockPos.class},level,worldQueue,live);
            h.assertTrue(!level.getBlockState(live).is(Blocks.HAY_BLOCK)&&!(level.getBlockState(live.above()).getBlock() instanceof CampfireBlock)
                &&queued(worldQueue,level)==81,"Fresh completion cleanup was blocked by historical queue");
            sweep(worldQueue,level);
            h.assertTrue(level.getBlockState(delayed.above()).is(Blocks.CAMPFIRE),"First sweep jumped past bounded queue cursor");
            sweep(worldQueue,level);sweep(worldQueue,level);
            h.assertTrue(!level.getBlockState(delayed).is(Blocks.HAY_BLOCK)&&!(level.getBlockState(delayed.above()).getBlock() instanceof CampfireBlock),
                "Later loaded camp was starved by unavailable older entries");
            System.out.println("[STORY_MAINTENANCE_PROBE] 32 checks/cycle; all 81 visited in three cycles, 80 pending persisted; real new loaded camp cleared immediately and old loaded camp eventually cleared.");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
