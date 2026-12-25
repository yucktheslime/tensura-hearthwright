package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.LoadedStructureProof;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.StructureProofPolicy;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Real native registry, actual vanilla piece/start classes and actual loaded chunk references.
 * This fixture stages generated metadata in a GameTest chunk; does not assert natural worldgen occurred.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class StructureProofProbe {
    private static final ResourceLocation MINE=ResourceLocation.parse("minecraft:mineshaft");
    @SuppressWarnings({"rawtypes","unchecked"})
    private static StructurePiece room(BlockPos target)throws ReflectiveOperationException{
        Class<?> type=Class.forName("net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure$Type");
        Class<?> room=Class.forName("net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces$MineShaftRoom");
        Object normal=Enum.valueOf((Class)type,"NORMAL");
        var constructor=room.getDeclaredConstructor(int.class,RandomSource.class,int.class,int.class,type);constructor.setAccessible(true);
        var piece=(StructurePiece)constructor.newInstance(0,RandomSource.create(12345L),target.getX(),target.getZ(),normal);
        var box=piece.getBoundingBox();
        piece.move(target.getX()-box.minX(),target.getY()-box.minY(),target.getZ()-box.minZ());
        return piece;
    }
    private static Map<Structure,LongSet> copyRefs(LevelChunk chunk){
        Map<Structure,LongSet> copy=new HashMap<>();
        chunk.getAllReferences().forEach((k,v)->copy.put(k,new LongOpenHashSet(v)));
        return copy;
    }
    @GameTest(template="floor",timeoutTicks=180,batch="loaded_structure_proof")
    public static void actualLoadedStructureStartProof(GameTestHelper h){
        var level=h.getLevel();
        Structure mine=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOptional(MINE).orElseThrow();
        h.assertTrue(LoadedStructureProof.eligibleRegistered(level).contains(MINE.toString()),"Real registered vanilla mineshaft resource not proved eligible");
        var at=h.absolutePos(new BlockPos(4,1,4));
        ChunkPos queryPos=new ChunkPos(at);
        LevelChunk query=level.getChunkSource().getChunkNow(queryPos.x,queryPos.z);
        h.assertTrue(query!=null,"Actual GameTest query chunk not loaded");
        LevelChunk start=null;
        for(ChunkPos pos:List.of(new ChunkPos(queryPos.x+1,queryPos.z),new ChunkPos(queryPos.x-1,queryPos.z),new ChunkPos(queryPos.x,queryPos.z+1),new ChunkPos(queryPos.x,queryPos.z-1))){
            var loaded=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(loaded!=null){start=loaded;break;}
        }
        h.assertTrue(start!=null,"Need an already loaded adjacent structure start fixture chunk");
        Map<Structure,StructureStart> originalQueryStarts=new HashMap<>(query.getAllStarts()),originalStartStarts=new HashMap<>(start.getAllStarts());
        Map<Structure,LongSet> originalQueryRefs=copyRefs(query);
        try{
            // Remove only test fixture's relevant start/ref entries; restore every original map in finally.
            Map<Structure,StructureStart> noLocal=new HashMap<>(originalQueryStarts);noLocal.remove(mine);query.setAllStarts(noLocal);
            Map<Structure,StructureStart> noStart=new HashMap<>(originalStartStarts);noStart.remove(mine);start.setAllStarts(noStart);
            ChunkPos cold=new ChunkPos(queryPos.x+100000,queryPos.z+100000);
            h.assertTrue(level.getChunkSource().getChunkNow(cold.x,cold.z)==null,"Cold fixture unexpectedly loaded");
            Map<Structure,LongSet> onlyCold=copyRefs(query);onlyCold.put(mine,new LongOpenHashSet(new long[]{cold.toLong()}));query.setAllReferences(onlyCold);
            h.assertTrue(LoadedStructureProof.inside(level,at).filter(p->p.structureId().equals(MINE.toString())).isEmpty(),"Unloaded start was falsely verified");
            h.assertTrue(level.getChunkSource().getChunkNow(cold.x,cold.z)==null,"Read-only proof loaded a distant start");
            // Actual vanilla MineshaftRoom piece instance in native valid StructureStart whose start chunk is loaded.
            StructurePiece piece=room(at);
            StructureStart generated=new StructureStart(mine,start.getPos(),0,new PiecesContainer(List.of(piece)));
            h.assertTrue(generated.isValid(),"Native structure start fixture invalid");
            start.setStartForStructure(mine,generated);
            Map<Structure,LongSet> linked=copyRefs(query);
            linked.put(mine,new LongOpenHashSet(new long[]{start.getPos().toLong()}));query.setAllReferences(linked);
            var proof=LoadedStructureProof.inside(level,at).filter(p->p.structureId().equals(MINE.toString())).orElseThrow();
            h.assertTrue(proof.startChunk()==start.getPos().toLong()&&proof.witness().equals(at),"Actual piece witness or original start chunk lost");
            h.assertTrue(LoadedStructureProof.verify(level,proof),"Own exact start/piece proof could not revalidate");
            BlockPos outside=new BlockPos(at.getX(),piece.getBoundingBox().maxY()+1,at.getZ());
            h.assertTrue(LoadedStructureProof.inside(level,outside).filter(p->p.structureId().equals(MINE.toString())).isEmpty(),"Outside actual piece incorrectly proved");
            h.assertTrue(LoadedStructureProof.nearestLoaded(level,at,LoadedStructureProof.MAX_RADIUS+1).isEmpty(),"Unbounded query accepted");
            // Actual native NPC role and a real server player fixture can explicitly request this read-only evidence.
            var e=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            h.assertTrue(e instanceof AgeableMob,"Actual native adventurer fixture missing");
            var npc=(AgeableMob)e;npc.setAge(0);npc.setPos(at.getX()+0.5,at.getY(),at.getZ()+0.5);
            h.assertTrue(level.addFreshEntity(npc),"Native adventurer fixture could not enter world");
            var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"StructureProofProbe"));
            p.setPos(npc.getX()+1,npc.getY(),npc.getZ());
            try{
                npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
                h.assertTrue(RoadAdventurers.tryAssignAdventurer(npc)&&RoadAdventurers.usesNativeAdventurerJob(npc),"Actual native Adventurer career absent");
                var nearby=LoadedStructureProof.forAdventurer(p,npc).orElseThrow();
                h.assertTrue(nearby.structureId().equals(MINE.toString())&&nearby.startChunk()==proof.startChunk(),"Explicit adventurer proof did not retain exact original structure");
                h.assertTrue(npc.isAlive()&&level.getEntity(npc.getUUID())==npc,"Read-only proof changed native identity");
            }finally{npc.discard();p.discard();}
            // Native references disappearing invalidate old evidence; no fabricated recovery by nearby registry name.
            query.setAllReferences(onlyCold);
            h.assertTrue(!LoadedStructureProof.verify(level,proof),"Old saved proof survived removed native reference");
            h.assertTrue(level.getChunkSource().getChunkNow(cold.x,cold.z)==null,"Read-only proof loaded cold chunk during verification");
            System.out.println("[STRUCTURE_PROBE] real vanilla registered structure resource + native MineshaftRoom/StructureStart + loaded FULL reference + exact piece. Cold/unlinked/outside rejected without loading.");
            h.succeed();
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        finally{query.setAllStarts(originalQueryStarts);query.setAllReferences(originalQueryRefs);start.setAllStarts(originalStartStarts);}
    }
    @GameTest(template="floor",timeoutTicks=100,batch="structure_policy_probe")
    public static void exactGrimEditionPolicy(GameTestHelper h){
        h.assertTrue(StructureProofPolicy.grimAllowed(true,"2.0.5",false,null),"Known standard edition rejected");
        h.assertTrue(StructureProofPolicy.grimAllowed(false,null,true,"2.0.2"),"Known vanilla edition rejected");
        h.assertTrue(!StructureProofPolicy.grimAllowed(true,"2.0.5",true,"2.0.2"),"Conflicting editions allowed");
        h.assertTrue(!StructureProofPolicy.grimAllowed(false,null,false,null),"Absent editions allowed");
        h.assertTrue(!StructureProofPolicy.grimAllowed(true,"2.0.4",false,null),"Unreviewed version allowed");
        if(!LoadedStructureProof.grimEnabled())h.assertTrue(LoadedStructureProof.eligibleRegistered(h.getLevel()).stream().noneMatch(id->id.startsWith("grim_kingdoms:")),"Dormant Grim candidates offered by namespace alone");
        h.succeed();
    }
}
