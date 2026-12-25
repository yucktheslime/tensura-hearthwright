package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.NativeRuinRecon;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.LoadedStructureProof;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Actual native MCA offer and turn-in; real native Minecraft structure metadata staged in a disposable fixture. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class RuinReconProbe {
    private static final ResourceLocation QUEST=ResourceLocation.parse("tensura_hearthwright:adventurer_ruin_recon");
    @GameTest(template="floor",timeoutTicks=400,batch="ruin_recon_native")
    public static void actualNativeRuinRecon(GameTestHelper h){
        ServerLevel level=h.getLevel();BlockPos templatePos=h.absolutePos(new BlockPos(4,1,4));
        ChunkPos cp=new ChunkPos(templatePos);
        // The original variable template origin could straddle a chunk boundary, but the staged
        // native structure only has a reference in cp. Keep both actors and the actual piece
        // witness comfortably inside the one recorded native chunk, independent of test placement.
        BlockPos base=new BlockPos(cp.getMinBlockX()+5,templatePos.getY(),cp.getMinBlockZ()+5);
        // Test-only setup explicitly prepares the collision-check neighborhood. Production never requests full chunks.
        for(int x=cp.x-1;x<=cp.x+1;x++)for(int z=cp.z-1;z<=cp.z+1;z++)level.getChunk(x,z);
        var chunk=level.getChunkSource().getChunkNow(cp.x,cp.z);
        h.assertTrue(chunk!=null,"Fixture FULL chunk missing");
        Structure mine=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOptional(ResourceLocation.parse("minecraft:mineshaft")).orElseThrow();
        Map<Structure,StructureStart> starts=new HashMap<>(chunk.getAllStarts());Map<Structure,LongSet> refs=new HashMap<>();
        chunk.getAllReferences().forEach((k,v)->refs.put(k,new LongOpenHashSet(v)));
        Map<Structure,StructureStart> empty=new HashMap<>(starts);empty.remove(mine);chunk.setAllStarts(empty);
        Map<Structure,LongSet> noRef=new HashMap<>(refs);noRef.remove(mine);chunk.setAllReferences(noRef);
        for(int x=-1;x<=5;x++)for(int z=-1;z<=5;z++){
            BlockPos at=base.offset(x,0,z);
            level.setBlockAndUpdate(at.below(),Blocks.COBBLESTONE.defaultBlockState());
            level.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(at.above(),Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(at.above(2),Blocks.AIR.defaultBlockState());
        }
        var e=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        h.assertTrue(e instanceof AgeableMob,"Actual MCA adventurer missing");
        var npc=(AgeableMob)e;npc.setAge(0);npc.setPos(base.getX()+1.5,base.getY(),base.getZ()+1.5);
        h.assertTrue(level.addFreshEntity(npc),"Real MCA fixture not added");
        UUID original=npc.getUUID();
        var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"RuinReconProbe"));
        var stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"RuinReconWrongPlayer"));
        double px=base.getX()+3.5,py=base.getY(),pz=base.getZ()+1.5;p.setPos(px,py,pz);stranger.setPos(px,py,pz);
        Runnable cleanup=()->{RoadAdventurers.setRuinReconBusy(npc,false);npc.discard();p.discard();stranger.discard();chunk.setAllStarts(starts);chunk.setAllReferences(refs);};
        boolean scheduled=false;
        try{
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
            h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc)&&RoadAdventurers.usesNativeAdventurerJob(npc),"Real native Adventurer job not assigned");
            var offer=NativeRuinRecon.class.getDeclaredMethod("offerFor",ServerLevel.class,ServerPlayer.class,Mob.class);offer.setAccessible(true);
            var can=NativeRuinRecon.class.getDeclaredMethod("canOffer",ServerPlayer.class,Entity.class);can.setAccessible(true);
            var observe=NativeRuinRecon.class.getDeclaredMethod("observe",ServerPlayer.class);observe.setAccessible(true);
            var done=NativeRuinRecon.class.getDeclaredMethod("done",ServerPlayer.class);done.setAccessible(true);
            h.assertTrue(!Boolean.TRUE.equals(can.invoke(null,p,npc)),"Unproved recon was offerable");
            // Same real native MineshaftRoom fixture constructor as the independent loaded-structure proof probe.
            var room=StructureProofProbe.class.getDeclaredMethod("room",BlockPos.class);room.setAccessible(true);
            StructurePiece piece=(StructurePiece)room.invoke(null,base);
            var nativeStart=new StructureStart(mine,cp,0,new PiecesContainer(List.of(piece)));
            chunk.setStartForStructure(mine,nativeStart);chunk.addReferenceForStructure(mine,cp.toLong());
            h.assertTrue(LoadedStructureProof.forAdventurer(p,npc).filter(proof->proof.structureId().equals("minecraft:mineshaft")).isPresent(),"Exact loaded native structure evidence unavailable");
            h.assertTrue(Boolean.TRUE.equals(offer.invoke(null,level,p,npc)),"Actual native structure recon invitation failed");
            h.assertTrue(!RoadAdventurers.expeditionEligible(npc)&&RoadAdventurers.isAdventurer(npc),"Scoped recon pause didn't preserve original traveler");
            RoadAdventurers.setExpeditionBusy(npc,false);RoadAdventurers.setDungeonApproachBusy(npc,false);
            h.assertTrue(!RoadAdventurers.expeditionEligible(npc),"Unrelated journey cleanup released recon");
            h.assertTrue(Boolean.TRUE.equals(can.invoke(null,p,npc))&&!Boolean.TRUE.equals(can.invoke(null,stranger,npc)),"Private exact recon invitation gate failed");
            var caps=Class.forName("dev.otectus.mcaquests.state.QuestCapabilities");
            Object data=((Optional<?>)caps.getMethod("get",Player.class).invoke(null,p)).orElseThrow();
            var sessions=Class.forName("dev.otectus.mcaquests.quest.OfferSessionService");
            var dc=Class.forName("dev.otectus.mcaquests.state.PlayerQuestData");
            var cards=(List<?>)sessions.getMethod("currentOffers",ServerPlayer.class,Entity.class,dc,Set.class).invoke(null,p,npc,data,Set.of(QUEST));
            h.assertTrue(!cards.isEmpty(),"Native MCA recon offer absent");
            var manager=Class.forName("dev.otectus.mcaquests.quest.QuestManager");
            h.assertTrue(Boolean.TRUE.equals(manager.getMethod("accept",ServerPlayer.class,Entity.class,ResourceLocation.class).invoke(null,p,npc,QUEST)),"Native recon acceptance failed");
            Object active=((List<?>)dc.getMethod("active").invoke(data)).stream().filter(q->{try{return QUEST.equals(q.getClass().getMethod("questId").invoke(q));}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}}).findFirst().orElseThrow();
            h.assertTrue(((OptionalInt)active.getClass().getMethod("frozenReward",int.class).invoke(active,0)).isPresent(),"Native useful item was not frozen at acceptance");
            var turnIn=manager.getMethod("turnIn",ServerPlayer.class,Entity.class,ResourceLocation.class);
            int before=p.totalExperience;
            // Test-only restraint: no riding/navigation/physics drift during the actual observation.
            // Do not alter any production actor eligibility or dwell policy.
            npc.getNavigation().stop();npc.setNoAi(true);npc.setNoGravity(true);
            npc.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            p.setNoGravity(true);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            h.assertTrue(new ChunkPos(p.blockPosition()).equals(cp)&&new ChunkPos(npc.blockPosition()).equals(cp),
                "Both actors must start inside the staged native start chunk");
            final long[] restarted={-1L};
            observe.invoke(null,p);
            pairedDiagnostic(h,p,npc,"initial",false);
            h.assertTrue(!Boolean.TRUE.equals(done.invoke(null,p))&&!Boolean.TRUE.equals(turnIn.invoke(null,p,npc,QUEST)),"Existing physical presence auto-paid without observation");
            // The official FakePlayer is not a connected client; invoke exact production polling helper on actual server ticks.
            h.runAfterDelay(20,()->{
                try{
                    p.setPos(px+24,py,pz);observe.invoke(null,p);
                    var broken=pairedDiagnostic(h,p,npc,"interrupted",true);
                    h.assertTrue(broken.first()==-1L&&!Boolean.TRUE.equals(done.invoke(null,p)),"Lone/remote player failed to reset reconnaissance");
                    p.setPos(px,py,pz);observe.invoke(null,p);
                    var resumed=pairedDiagnostic(h,p,npc,"resumed",false);
                    restarted[0]=level.getServer().overworld().getGameTime();
                    h.assertTrue(resumed.first()==restarted[0]&&resumed.last()==restarted[0],"Paired observation did not restart at actual world tick");
                }catch(ReflectiveOperationException|RuntimeException ex){cleanup.run();throw new IllegalStateException(ex);}
            });
            for(int delay:new int[]{40,60,80,100})h.runAfterDelay(delay,()->{
                try{
                    observe.invoke(null,p);var sample=pairedDiagnostic(h,p,npc,"sample-"+delay,false);
                    h.assertTrue(sample.first()==restarted[0],"Continuous paired exact observation unexpectedly reset");
                    h.assertTrue(sample.last()-restarted[0]<100&&!Boolean.TRUE.equals(done.invoke(null,p)),"Interrupted survey finished before five new seconds");
                }
                catch(ReflectiveOperationException|RuntimeException ex){cleanup.run();throw new IllegalStateException(ex);}
            });
            h.runAfterDelay(130,()->{
                try{
                    observe.invoke(null,p);
                    var finalSample=pairedDiagnostic(h,p,npc,"final",false);
                    h.assertTrue(finalSample.first()==restarted[0]&&finalSample.last()-restarted[0]>=100,
                        "Final actual-world observation interval did not contain five uninterrupted seconds");
                    h.assertTrue(Boolean.TRUE.equals(done.invoke(null,p)),"Five seconds of paired exact real structure observation did not count: "+finalSample);
                    manager.getMethod("settleProgress",ServerPlayer.class).invoke(null,p);
                    h.assertTrue(Boolean.TRUE.equals(turnIn.invoke(null,p,npc,QUEST)),"Native recon final turn-in failed");
                    h.assertTrue(p.totalExperience-before==35,"Expected one exact 35 XP native payout");
                    h.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,p,npc,QUEST))&&p.totalExperience-before==35,"Duplicate reward accepted");
                    h.assertTrue(npc.isAlive()&&original.equals(npc.getUUID())&&level.getEntity(original)==npc,"Same original native NPC identity lost");
                    System.out.println("[RUIN_RECON_PROBE] actual native structure metadata, actual native career and offer/accept; interruption reset five-second paired exact proof, native frozen useful reward, 35 XP once");
                    h.succeed();
                }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                finally{cleanup.run();}
            });
            scheduled=true;
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        finally{if(!scheduled)cleanup.run();}
    }
    private record DwellSample(String phase,long first,long last){}
    /** Test-only precise failure diagnostics for every gate in NativeRuinRecon.observe. */
    private static DwellSample pairedDiagnostic(GameTestHelper h,ServerPlayer p,Mob npc,String label,boolean interrupted)throws ReflectiveOperationException{
        var level=p.serverLevel();long now=level.getServer().overworld().getGameTime();
        var cls=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.ReconData");
        var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);
        var of=cls.getDeclaredMethod("of",UUID.class);of.setAccessible(true);
        Object t=of.invoke(get.invoke(null,level),p.getUUID());h.assertTrue(t!=null,"Native recon context disappeared at "+label);
        var trip=t.getClass();
        var evidence=trip.getDeclaredMethod("evidence");evidence.setAccessible(true);
        var e=(LoadedStructureProof.Evidence)evidence.invoke(t);
        var phase=trip.getDeclaredMethod("phase");phase.setAccessible(true);
        var first=trip.getDeclaredMethod("first");first.setAccessible(true);
        var last=trip.getDeclaredMethod("last");last.setAccessible(true);
        var acceptedAt=trip.getDeclaredMethod("acceptedAt");acceptedAt.setAccessible(true);
        var limit=trip.getDeclaredMethod("limit");limit.setAccessible(true);
        var quest=trip.getDeclaredMethod("quest");quest.setAccessible(true);
        var qt=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.RuinReconQuestType");
        var nativeHeld=qt.getDeclaredMethod("held",ServerPlayer.class,UUID.class);nativeHeld.setAccessible(true);
        Object held=nativeHeld.invoke(null,p,npc.getUUID());
        Object instance=null;
        if(held!=null){var method=held.getClass().getDeclaredMethod("instance");method.setAccessible(true);instance=method.invoke(held);}
        boolean exactQuest=instance!=null&&instance.equals(quest.invoke(t));
        var state=new DwellSample(phase.invoke(t).toString(),(long)first.invoke(t),(long)last.invoke(t));
        boolean playerSafe=p.isAlive()&&!p.isSpectator()&&(p.getLastHurtByMob()==null||p.tickCount-p.getLastHurtByMobTimestamp()>=200);
        boolean npcSafe=level.getEntity(npc.getUUID())==npc&&npc.isAlive()&&npc.getTarget()==null&&(npc.getLastHurtByMob()==null||npc.tickCount-npc.getLastHurtByMobTimestamp()>=200);
        boolean nativeRole=RoadAdventurers.usesNativeAdventurerJob(npc);
        boolean withinDeadline=now>=(long)acceptedAt.invoke(t)&&now<(long)limit.invoke(t);
        boolean standing=RoadAdventurers.reconStanding(npc,e.witness());
        boolean originalProof=LoadedStructureProof.verify(level,e);
        boolean playerProof=LoadedStructureProof.verify(level,new LoadedStructureProof.Evidence(e.dimension(),e.structureId(),e.startChunk(),p.blockPosition(),e.piece()));
        boolean npcProof=LoadedStructureProof.verify(level,new LoadedStructureProof.Evidence(e.dimension(),e.structureId(),e.startChunk(),npc.blockPosition(),e.piece()));
        boolean nearPlayer=p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(e.witness()))<=16;
        boolean nearNpc=npc.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(e.witness()))<=16;
        var chunk=level.getChunkSource().getChunkNow(new ChunkPos(e.startChunk()).x,new ChunkPos(e.startChunk()).z);
        String detail=label+" tick="+now+" dwell="+state+" player="+p.position()+" npc="+npc.position()
            +" npcTicks="+npc.tickCount+" witness="+e.witness()+" start="+new ChunkPos(e.startChunk())+" status="+(chunk==null?"missing":chunk.getFullStatus())
            +" quest="+exactQuest+" deadline="+withinDeadline+" playerSafe="+playerSafe+" npcSafe="+npcSafe
            +" nativeRole="+nativeRole+" standing="+standing+" originalProof="+originalProof+" playerProof="+playerProof+" npcProof="+npcProof
            +" nearPlayer="+nearPlayer+" nearNpc="+nearNpc;
        System.out.println("[RUIN_RECON_PROBE] "+detail);
        h.assertTrue(exactQuest&&withinDeadline&&playerSafe&&npcSafe&&nativeRole&&standing&&originalProof&&npcProof&&nearNpc,
            "Native paired survey invariant failed: "+detail);
        if(interrupted)h.assertTrue(!nearPlayer&&!playerProof,"Intentional interruption still physically inside exact piece: "+detail);
        else h.assertTrue(nearPlayer&&playerProof,"Paired player must occupy exact recorded loaded piece: "+detail);
        return state;
    }
    @GameTest(template="floor",timeoutTicks=100,batch="ruin_recon_state")
    public static void reconExactContextAndDwellReset(GameTestHelper h){
        try{
            Class<?> cls=Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition.ReconData");
            Class<?> trip=Class.forName(cls.getName()+"$Trip"),phase=Class.forName(cls.getName()+"$Phase");
            var dc=cls.getDeclaredConstructor();dc.setAccessible(true);Object data=dc.newInstance();
            var rc=trip.getDeclaredConstructor(UUID.class,UUID.class,LoadedStructureProof.Evidence.class,long.class,phase,UUID.class,long.class,long.class,long.class);rc.setAccessible(true);
            Object offered=Arrays.stream(phase.getEnumConstants()).filter(v->v.toString().equals("OFFERED")).findFirst().orElseThrow();
            UUID player=UUID.randomUUID(),npc=UUID.randomUUID(),instance=UUID.randomUUID();
            var evidence=new LoadedStructureProof.Evidence("minecraft:overworld","minecraft:mineshaft",new ChunkPos(5,-7).toLong(),new BlockPos(81,64,-111),
                new LoadedStructureProof.Bounds(80,63,-112,89,67,-103));
            Object first=rc.newInstance(player,npc,evidence,100L,offered,null,0L,-1L,-1L);
            var reserve=cls.getDeclaredMethod("reserve",trip,long.class);reserve.setAccessible(true);
            h.assertTrue(Boolean.TRUE.equals(reserve.invoke(data,first,100L)),"Valid survey context rejected");
            Object duplicate=rc.newInstance(UUID.randomUUID(),UUID.randomUUID(),evidence,100L,offered,null,0L,-1L,-1L);
            h.assertTrue(!Boolean.TRUE.equals(reserve.invoke(data,duplicate,100L)),"Same actual structure start concurrently reserved twice");
            var bind=trip.getDeclaredMethod("bind",UUID.class,long.class);bind.setAccessible(true);
            Object active=bind.invoke(first,instance,120L);
            var limit=trip.getDeclaredMethod("limit");limit.setAccessible(true);
            h.assertTrue((long)limit.invoke(first)==2500L&&(long)limit.invoke(active)==24120L,"Native survey deadline arithmetic wrong");
            var observe=trip.getDeclaredMethod("observe",long.class,boolean.class);observe.setAccessible(true);
            Object half=observe.invoke(observe.invoke(observe.invoke(active,120L,true),140L,true),160L,true);
            var change=cls.getDeclaredMethod("change",trip,trip);change.setAccessible(true);change.invoke(data,first,half);
            var saved=((net.minecraft.world.level.saveddata.SavedData)data).save(new net.minecraft.nbt.CompoundTag(),h.getLevel().registryAccess());
            var load=cls.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
            Object restored=load.invoke(null,saved,h.getLevel().registryAccess());
            var of=cls.getDeclaredMethod("of",UUID.class);of.setAccessible(true);
            h.assertTrue(active.equals(of.invoke(restored,player)),"Exact evidence/instance persistence or unfinished dwell reset failed");
            var phaseMethod=trip.getDeclaredMethod("phase");phaseMethod.setAccessible(true);
            Object observed=active;
            for(long time=120;time<=220;time+=20)observed=observe.invoke(observed,time,true);
            h.assertTrue(phaseMethod.invoke(observed).toString().equals("OBSERVED"),"Continuous five-second observation did not count");
            Object interrupted=active;
            for(long time:new long[]{120,140,160,240,260,280})interrupted=observe.invoke(interrupted,time,true);
            h.assertTrue(phaseMethod.invoke(interrupted).toString().equals("ACTIVE"),"Missing observation gap falsely counted");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
}
