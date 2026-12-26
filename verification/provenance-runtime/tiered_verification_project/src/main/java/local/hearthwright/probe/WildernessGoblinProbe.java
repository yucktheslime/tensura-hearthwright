package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.race.*;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.*;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class WildernessGoblinProbe {
    @GameTest(template="floor",timeoutTicks=100,batch="wilderness_goblin_ledger")
    public static void worldCapAndSavedIdentity(GameTestHelper h){
        var book=new WildernessGoblinLedger();
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        BlockPos origin=new BlockPos(1000,70,1000),far=origin.offset(200,0,0);
        h.assertTrue(book.reserve(a,origin,2),"Initial reserve");
        h.assertTrue(!book.reserve(b,origin.offset(10,0,10),2),"Nearby duplicate allowed");
        h.assertTrue(book.reserve(b,far,2)&&!book.reserve(c,far.offset(200,0,0),2),"Living cap not enforced");
        book.defer(800,1200);
        var saved=WildernessGoblinLedger.load(book.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        saved.observe(a,origin);h.assertTrue(saved.size()==2&&saved.nextAttempt()==2000,"Reload double counted or forgot attempt time");
        h.assertTrue(!saved.mayReserve(far.offset(200,0,0),2),"Unloaded identities no longer count");
        saved.removed(a);h.assertTrue(saved.reserve(c,origin,2)&&saved.size()==2,"Confirmed removal did not restore slot");
        h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=1000,batch="wilderness_goblin_actual")
    public static void actualNativeWildernessEncounterAndTitle(GameTestHelper h){
        ServerLevel level=h.getLevel();
        BlockPos origin=h.absolutePos(new BlockPos(4,1,4)).offset(2048,0,2048),second=origin.offset(256,0,0);
        List<ChunkPos> forced=new ArrayList<>();
        // Isolated fixture only: make two otherwise normal wilderness columns available. Production never forces chunks.
        for(BlockPos p:List.of(origin,second)){
            int cx=p.getX()>>4,cz=p.getZ()>>4;
            for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++)
                if(level.setChunkForced(x,z,true))forced.add(new ChunkPos(x,z));
        }
        long oldTime=level.getDayTime();level.setDayTime(1000);
        var p=NamedStrengthProbe.player(h);
        var book=WildernessGoblinLedger.get(level);
        boolean setting=SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.get();
        var actors=new ArrayList<Mob>();
        int[] initial={-1};
        boolean[] cleaned={false};
        Runnable cleanup=()->{
            if(cleaned[0])return;cleaned[0]=true;
            SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.set(setting);
            level.setDayTime(oldTime);
            for(Mob actor:actors){WorldTitleLedger.get(level).recordDeath(actor.getUUID(),level.getGameTime());if(!actor.isRemoved())actor.discard();}
            p.discard();for(ChunkPos cp:forced)level.setChunkForced(cp.x,cp.z,false);
        };
        h.runAfterDelay(900,()->{if(!cleaned[0]){cleanup.run();h.fail("Native wilderness fixture entity registration did not complete within 900 ticks");}});
        h.startSequence().thenWaitUntil(()->{
            for(BlockPos at:List.of(origin,second)){
                var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
                h.assertTrue(chunk!=null&&chunk.getFullStatus()==FullChunkStatus.ENTITY_TICKING,"Test wilderness chunk not ready");
            }
        }).thenExecute(()->{
            // The normal flat test world has no structure or settlement here. Restore actual safe grass and air for the fixture.
            for(BlockPos at:List.of(origin,second)){
                BlockPos site=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at);
                level.setBlockAndUpdate(site.below(),Blocks.GRASS_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(site,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(site.above(),Blocks.AIR.defaultBlockState());
            }
            initial[0]=book.size();
            try{
                BlockPos first=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,origin);
                p.setPos(first.getX()-56,first.getY(),first.getZ());
                SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.set(false);
                h.assertTrue(WildernessGoblinEncounters.tryAt(p,origin,WildernessGoblinEncounters.GOBLIN).isEmpty()&&book.size()==initial[0],"Disabled feature spawned an NPC");
                SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.set(true);
                Mob gob=WildernessGoblinEncounters.tryAt(p,origin,WildernessGoblinEncounters.GOBLIN).orElseThrow(()->new IllegalStateException("Native goblin encounter did not spawn at prepared safe loaded site "+first));
                actors.add(gob);
                h.assertTrue(WildernessGoblinEncounters.isEncounter(gob)&&book.contains(gob.getUUID())&&McaBridge.isMcaVillagerAdult(gob)&&VillagerRaceChange.current(gob).equals(WildernessGoblinEncounters.GOBLIN),"First encounter not genuine adult native MCA goblin");
                h.assertTrue(HumanoidSocialGate.canUseHumanoidSocial(gob)&&McaBridge.getFollowingPlayerUuid(gob).isEmpty()&&McaBridge.getCurrentAttackTarget(gob)==null,"Unowned sentient MCA did not retain natural social eligibility");
                h.assertTrue(WildernessGoblinEncounters.tryAt(p,origin,WildernessGoblinEncounters.HOBGOBLIN).isEmpty(),"Duplicate nearby encounter spawned");
                h.assertTrue(NemesisHandler.triggerEscape(level,gob,List.of())==null&&level.getEntity(gob.getUUID())==gob&&gob.isAlive(),"Encounter identity discarded by replacement escape");
                UUID id=gob.getUUID();String name=gob.getName().getString();
                Object cloth=gob.getClass().getMethod("getClothes").invoke(gob),hair=gob.getClass().getMethod("getHairStyleId").invoke(gob);
                h.assertTrue(cloth instanceof String&&!cloth.toString().isBlank()&&hair instanceof String&&!hair.toString().isBlank(),"Native MCA randomized appearance missing");
                CompoundTag tag=gob.saveWithoutId(new CompoundTag());
                gob.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                h.assertTrue(book.contains(id)&&book.size()==initial[0]+1,"Chunk unload wrongly released living encounter slot");
                Mob restored=(Mob)gob.getType().create(level);restored.load(tag);
                h.assertTrue(level.addFreshEntity(restored),"Real same UUID encounter reload did not join");
                actors.add(restored);h.assertTrue(restored.getUUID().equals(id)&&restored.getName().getString().equals(name)&&WildernessGoblinEncounters.isEncounter(restored)&&book.size()==initial[0]+1,"Reload duplicated or changed identity");
                h.assertTrue(cloth.equals(restored.getClass().getMethod("getClothes").invoke(restored))&&hair.equals(restored.getClass().getMethod("getHairStyleId").invoke(restored)),"Reload changed native appearance");
                BlockPos other=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,second);
                p.setPos(other.getX()-56,other.getY(),other.getZ());
                Mob hob=WildernessGoblinEncounters.tryAt(p,second,WildernessGoblinEncounters.HOBGOBLIN).orElseThrow(()->new IllegalStateException("Native hobgoblin encounter did not spawn at prepared safe loaded site "+other));
                actors.add(hob);
                var ga=restored.getData(ModAttachments.DESCENDANT_TENSURA.get()).appearance();
                var ha=hob.getData(ModAttachments.DESCENDANT_TENSURA.get()).appearance();
                h.assertTrue(McaBridge.isMcaVillagerAdult(hob)&&WildernessGoblinEncounters.isEncounter(hob)&&!hob.getUUID().equals(id)
                    &&VillagerRaceChange.current(hob).equals(WildernessGoblinEncounters.HOBGOBLIN)&&ga.humanoidForm()&&ha.humanoidForm()
                    &&!ga.subtypeId().equals(ha.subtypeId())&&ga.heightScale()!=ha.heightScale(),"Goblin and hobgoblin authentic native MCA visuals not distinct");
            }catch(ReflectiveOperationException ex){cleanup.run();throw new IllegalStateException(ex);}
            catch(RuntimeException ex){cleanup.run();throw ex;}
        }).thenWaitUntil(()->{
            h.assertTrue(actors.size()==3,"Prepared native encounter actors absent");
            Mob restored=actors.get(1),hob=actors.get(2);
            h.assertTrue(level.getEntity(restored.getUUID())==restored&&level.getEntity(hob.getUUID())==hob,
                "Native level exact actor lookup not yet visible after remote chunk entity registration");
        }).thenExecute(()->{
            Mob restored=actors.get(1),hob=actors.get(2);BlockPos other=hob.blockPosition();
            try {
                // Native damage/death pipeline, no fabricated progression or operator promotion.
                int hearts=McaBridge.getHearts(hob,p);UUID hobId=hob.getUUID();String hobName=hob.getName().getString();
                for(int i=0;i<TitleProgression.CHAMPION_KILLS;i++){
                    Mob enemy=EntityType.HUSK.create(level);enemy.moveTo(other.getX()+3.5,other.getY(),other.getZ()+.5);enemy.setNoAi(true);
                    h.assertTrue(level.addFreshEntity(enemy),"Natural enemy fixture join failed");enemy.setHealth(.1f);
                    enemy.hurt(level.damageSources().mobAttack(hob),Float.MAX_VALUE);
                    h.assertTrue(!enemy.isAlive(),"Actual native hostile death failed");enemy.discard();
                }
                var title=WorldTitleLedger.get(level).find(hob.getUUID()).orElseThrow();
                System.out.println("[WILDERNESS_GOBLIN_TITLE] record="+title+" actualUuid="+hob.getUUID()+" nativeName="+hob.getName().getString()+" originalName="+hobName+" sameLoadedActor="+(level.getEntity(hobId)==hob)+" nativeRace="+VillagerRaceChange.current(hob)+" heartsBefore="+hearts+" heartsAfter="+McaBridge.getHearts(hob,p)+" existingChampion="+WorldTitleLedger.get(level).holder(TitleProgression.Role.CHAMPION)+" betrayed="+hob.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed());
                h.assertTrue(title.role()==TitleProgression.Role.CHAMPION&&title.activeTitle(),"Actual native title role not awarded: "+title.role()+" victories="+title.victories());
                h.assertTrue(title.victories()==TitleProgression.CHAMPION_KILLS,"Actual victory count not exact: "+title.victories());
                h.assertTrue(hob.getUUID().equals(hobId)&&title.npc().equals(hobId)&&level.getEntity(hobId)==hob,"Native title changed encounter identity");
                h.assertTrue(hob.getName().getString().equals(hobName)&&title.name().equals(hobName),"Native title changed encounter name");
                h.assertTrue(VillagerRaceChange.current(hob).equals(WildernessGoblinEncounters.HOBGOBLIN),"Native title changed race");
                h.assertTrue(McaBridge.getHearts(hob,p)==hearts,"Native title changed relationship hearts: "+hearts+" -> "+McaBridge.getHearts(hob,p));
                hob.discard();restored.discard();
                h.assertTrue(book.size()==initial[0],"Confirmed administrative removal did not release exact slots");
                System.out.println("[WILDERNESS_GOBLIN_PROBE] actual native MCA goblin/hobgoblin, distinct humanoid appearance, native social/no forced ownership, same UUID unload/reload, proximity & disabled gates, replacement escape blocked, native twelve-kill title progression, removal cap cleanup");
            }finally{cleanup.run();}
        }).thenSucceed();
    }
}
