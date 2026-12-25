package dev.yucktheslime.tensurahearthwright.modules.roleplay.structures;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;

/**
 * Read-only actual registered worldgen structure proof for a later opt-in expedition.
 * Never uses /locate, StructureManager.getStructureAt, getChunk, a ticket, a worldgen planner, or a spawn.
 * A loaded FULL chunk references an already-generated valid native StructureStart and its actual piece extent.
 * This proves generated structure metadata, not intact walls, walkability, occupants, or an unlooted chest.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class LoadedStructureProof {
    public static final int MAX_RADIUS=32, MAX_CHUNK_READS=64, MAX_REFS=16, MAX_PIECES=512;
    private LoadedStructureProof(){}
    public record Bounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        static Bounds of(BoundingBox box){return new Bounds(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ());}
    }
    public record Evidence(String dimension,String structureId,long startChunk,BlockPos witness,Bounds piece) {
        public Evidence {Objects.requireNonNull(dimension);Objects.requireNonNull(structureId);Objects.requireNonNull(witness);Objects.requireNonNull(piece);witness=witness.immutable();}
    }
    private static boolean serverThread(ServerLevel level){return level!=null&&level.getServer().isSameThread();}
    private static String version(String id){
        return ModList.get().getModContainerById(id).map(c->c.getModInfo().getVersion().toString()).orElse(null);
    }
    public static boolean grimEnabled(){
        boolean s=ModList.get().isLoaded(StructureProofPolicy.GRIM_STANDARD),v=ModList.get().isLoaded(StructureProofPolicy.GRIM_VANILLA);
        return StructureProofPolicy.grimAllowed(s,version(StructureProofPolicy.GRIM_STANDARD),v,version(StructureProofPolicy.GRIM_VANILLA));
    }
    /** Read registry IDs and actual data-pack resource, never guess a mod's internal class or namespace entry. */
    private static Map<String,Structure> candidates(ServerLevel level){
        Map<String,Structure> allowed=new LinkedHashMap<>();
        try{
            Registry<Structure> registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            List<String> ids=new ArrayList<>(StructureProofPolicy.VANILLA);
            if(grimEnabled())ids.addAll(StructureProofPolicy.GRIM);
            for(String name:ids){
                ResourceLocation id=ResourceLocation.parse(name);
                Structure value=registry.getOptional(id).orElse(null);
                if(value==null||!id.equals(registry.getKey(value)))continue;
                ResourceLocation resource=ResourceLocation.fromNamespaceAndPath(id.getNamespace(),"worldgen/structure/"+id.getPath()+".json");
                if(level.getServer().getResourceManager().getResource(resource).isEmpty())continue;
                allowed.put(name,value);
            }
        }catch(RuntimeException|LinkageError ex){return Map.of();}
        return allowed;
    }
    /** Diagnostic registry/resource eligibility, not a generated-world proof. */
    public static Set<String> eligibleRegistered(ServerLevel level){
        return serverThread(level)?Set.copyOf(candidates(level).keySet()):Set.of();
    }
    private static final class Query {
        final ServerLevel level;
        final Map<String,Structure> allowed;
        final Map<Long,LevelChunk> loaded=new HashMap<>();
        final Set<Long> attempted=new HashSet<>();
        int inspectedStarts;
        Query(ServerLevel level){this.level=level;allowed=candidates(level);}
        LevelChunk chunk(long packed){
            if(attempted.contains(packed))return loaded.get(packed);
            if(attempted.size()>=MAX_CHUNK_READS)return null;
            attempted.add(packed);
            ChunkPos pos=new ChunkPos(packed);
            // ServerChunkCache#getChunkNow is a nonblocking lookup of loaded LevelChunk; reject NeoForge's temporarily inaccessible loading chunk.
            LevelChunk chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(chunk==null||chunk.getFullStatus()==FullChunkStatus.INACCESSIBLE)return null;
            loaded.put(packed,chunk);
            return chunk;
        }
        StructureStart start(Structure structure,long packed){
            if(inspectedStarts>=MAX_CHUNK_READS)return null;
            inspectedStarts++;
            LevelChunk full=chunk(packed);
            if(full==null)return null;
            StructureStart start=full.getStartForStructure(structure);
            if(start==null||!start.isValid()||start.getStructure()!=structure||start.getChunkPos().toLong()!=packed||start.getPieces().size()>MAX_PIECES)return null;
            return start;
        }
    }
    private static int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    private static double distance(BlockPos from,BlockPos to){
        double x=(double)from.getX()-to.getX(),y=(double)from.getY()-to.getY(),z=(double)from.getZ()-to.getZ();
        return x*x+y*y+z*z;
    }
    /** Closest actual piece-extent coordinate inside this already FULL chunk. No assertion it is walkable. */
    private static BlockPos witness(ServerLevel level,ChunkPos chunk,BoundingBox box,BlockPos origin){
        int x1=Math.max(box.minX(),chunk.getMinBlockX()),x2=Math.min(box.maxX(),chunk.getMaxBlockX());
        int z1=Math.max(box.minZ(),chunk.getMinBlockZ()),z2=Math.min(box.maxZ(),chunk.getMaxBlockZ());
        int y1=Math.max(box.minY(),level.getMinBuildHeight()),y2=Math.min(box.maxY(),level.getMaxBuildHeight()-1);
        if(x1>x2||y1>y2||z1>z2)return null;
        return new BlockPos(clamp(origin.getX(),x1,x2),clamp(origin.getY(),y1,y2),clamp(origin.getZ(),z1,z2));
    }
    private static Evidence bestIn(Query query,LevelChunk chunk,String id,Structure structure,long key,BlockPos origin,int radius,Evidence best){
        StructureStart start=query.start(structure,key);
        if(start==null)return best;
        double max=(double)radius*radius;
        for(var piece:start.getPieces()){
            BoundingBox box=piece.getBoundingBox();
            BlockPos at=witness(query.level,chunk.getPos(),box,origin);
            if(at==null||distance(origin,at)>max)continue;
            if(best==null||distance(origin,at)<distance(origin,best.witness()))
                best=new Evidence(query.level.dimension().location().toString(),id,key,at,Bounds.of(box));
        }
        return best;
    }
    /**
     * A bounded exact proximity survey, no scans beyond a 32-block cube and max 64 distinct chunk lookups + 64 start
     * inspections (current full chunks and referenced full start chunks). Empty is "not proved",
     * not an assertion that the world contains no dungeon.
     */
    public static Optional<Evidence> nearestLoaded(ServerLevel level,BlockPos origin,int radius){
        if(!serverThread(level)||origin==null||radius<0||radius>MAX_RADIUS||Math.abs((long)origin.getX())>30000000L||Math.abs((long)origin.getZ())>30000000L
            ||origin.getY()<level.getMinBuildHeight()||origin.getY()>=level.getMaxBuildHeight())return Optional.empty();
        try{
            Query query=new Query(level);if(query.allowed.isEmpty())return Optional.empty();
            List<ChunkPos> around=new ArrayList<>();
            int minX=Math.floorDiv(origin.getX()-radius,16),maxX=Math.floorDiv(origin.getX()+radius,16);
            int minZ=Math.floorDiv(origin.getZ()-radius,16),maxZ=Math.floorDiv(origin.getZ()+radius,16);
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)around.add(new ChunkPos(x,z));
            around.sort(Comparator.comparingDouble(p->distance(origin,new BlockPos(p.getMiddleBlockX(),origin.getY(),p.getMiddleBlockZ()))));
            Evidence best=null;
            for(ChunkPos pos:around){
                LevelChunk chunk=query.chunk(pos.toLong());if(chunk==null)continue;
                var references=chunk.getAllReferences();
                for(var entry:query.allowed.entrySet()){
                    Structure structure=entry.getValue();String id=entry.getKey();
                    // Local starts and already recorded references only; no neighborhood exploration for missing starts.
                    if(chunk.getStartForStructure(structure)!=null)best=bestIn(query,chunk,id,structure,pos.toLong(),origin,radius,best);
                    var refs=references.get(structure);
                    if(refs==null||refs.size()>MAX_REFS)continue;
                    for(long packed:refs){
                        if(packed==pos.toLong())continue;
                        best=bestIn(query,chunk,id,structure,packed,origin,radius,best);
                    }
                    if(best!=null&&best.witness().equals(origin))return Optional.of(best);
                }
            }
            return Optional.ofNullable(best);
        }catch(RuntimeException|LinkageError ex){return Optional.empty();}
    }
    /** Exact current position inside an actual loaded piece, not the surrounding overall bounding box. */
    public static Optional<Evidence> inside(ServerLevel level,BlockPos at){return nearestLoaded(level,at,0);}
    /**
     * Recheck the exact saved proof: registry/resource, same original start chunk and loaded piece
     * extent at its specific witness, not a replacement structure nearby with the same identifier.
     */
    public static boolean verify(ServerLevel level,Evidence evidence){
        if(!serverThread(level)||evidence==null||!level.dimension().location().toString().equals(evidence.dimension()))return false;
        try{
            Query q=new Query(level);Structure s=q.allowed.get(evidence.structureId());if(s==null)return false;
            long here=new ChunkPos(evidence.witness()).toLong();
            LevelChunk chunk=q.chunk(here);if(chunk==null)return false;
            var refs=chunk.getAllReferences().get(s);
            if(here!=evidence.startChunk()&&(refs==null||refs.size()>MAX_REFS||!refs.contains(evidence.startChunk())))return false;
            StructureStart start=q.start(s,evidence.startChunk());if(start==null)return false;
            for(var piece:start.getPieces()){
                BoundingBox box=piece.getBoundingBox();
                if(Bounds.of(box).equals(evidence.piece())&&box.isInside(evidence.witness())&&evidence.witness().equals(witness(level,chunk.getPos(),box,evidence.witness())))return true;
            }
        }catch(RuntimeException|LinkageError ignored){}
        return false;
    }
    /**
     * Explicit dialog/interaction caller may use this read-only evidence for the same living native
     * Adventurer. It does NOT reserve, start, award, relocate or mutate either actor.
     */
    public static Optional<Evidence> forAdventurer(ServerPlayer player,Mob adventurer){
        if(player==null||adventurer==null||!player.isAlive()||player.isSpectator()||(player.getLastHurtByMob()!=null&&player.tickCount-player.getLastHurtByMobTimestamp()<200)||!(adventurer.level() instanceof ServerLevel level)
            ||player.serverLevel()!=level||!adventurer.isAlive()||level.getEntity(adventurer.getUUID())!=adventurer
            ||!serverThread(level)||player.distanceToSqr(adventurer)>20*20||!RoadAdventurers.expeditionEligible(adventurer)
            ||!RoadAdventurers.usesNativeAdventurerJob(adventurer))return Optional.empty();
        BlockPos anchor=RoadAdventurers.verifiedDungeonApproach(adventurer,0)
            .filter(pos->adventurer.blockPosition().closerThan(pos,96)).orElse(adventurer.blockPosition());
        return nearestLoaded(level,anchor,MAX_RADIUS);
    }
    /** Explicit admin diagnostic: no automatic event start and no coordinate disclosure to unrelated players. */
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_structure_proof").requires(s->s.hasPermission(2)).executes(ctx->{
            var source=ctx.getSource();ServerLevel level=source.getLevel();
            var proof=nearestLoaded(level,BlockPos.containing(source.getPosition()),MAX_RADIUS);
            if(proof.isEmpty()){source.sendFailure(Component.literal("No eligible loaded generated structure piece proved here; no locate or chunk generation attempted."));return 0;}
            Evidence evidence=proof.get();
            source.sendSuccess(()->Component.literal("Verified generated structure metadata: "+evidence.structureId()+" | loaded piece witness "+evidence.witness()+" | original start chunk "+new ChunkPos(evidence.startChunk())+" | not proof of occupants, intact blocks, loot, or entry path."),false);
            return 1;
        }));
    }
}
