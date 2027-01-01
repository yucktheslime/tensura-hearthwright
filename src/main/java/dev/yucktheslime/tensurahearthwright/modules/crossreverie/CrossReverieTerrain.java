package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.EventHooks;
import java.util.*;

/** White Nova's separate, terrain mode with its own switch. Conservative natural ground only;
 * never direct section-palette writes, containers, chunk generation, unsafe async callbacks.
 */
final class CrossReverieTerrain {
    private CrossReverieTerrain(){}
    private static final Map<ServerPlayer,Job> JOBS=new WeakHashMap<>();
    private static final int COLUMN_BUDGET=24,MOST_COLUMNS=420,HOME=9;
    /** The whole scar has to be there when the light draws back, about two seconds after the impact, without the server losing a tick over it. */
    private static final long TIME_BUDGET=9_000_000L;
    private static final Set<Block> EARTH=Set.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.SAND,Blocks.RED_SAND,Blocks.STONE,Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE,Blocks.TUFF);
    private static final class Job {
        final ServerLevel level;final BlockPos center;final int radius;final int[] ordered;int cursor;
        final Map<BlockPos,BlockState> basinFloors=new HashMap<>();boolean basinChecked,rubble;
        Job(ServerPlayer p,Vec3 at,int radius){level=p.serverLevel();center=BlockPos.containing(at.x,at.y,at.z);this.radius=radius;ordered=CrossReverieTerrainOrder.disc(radius);}
    }
    static void start(ServerPlayer p,Vec3 at,int radius){
        if(!SuperPatchConfig.CROSS_REVERIE_TERRAIN.get()||radius<1||radius>64||JOBS.containsKey(p))return;
        JOBS.put(p,new Job(p,at,radius));
    }
    /** Boss-sized rubble crater for Apocalypse Abyss: same default-off gate, no magma or lava. */
    static void rubble(ServerPlayer p,Vec3 at,int radius){
        if(!SuperPatchConfig.CROSS_REVERIE_TERRAIN.get()||radius<1||radius>8||JOBS.containsKey(p))return;
        Job j=new Job(p,at,radius);j.rubble=true;j.basinChecked=true;JOBS.put(p,j);
    }
    /** Cross Blizzard's opt-in terrain ice: exposed water becomes vanilla frosted ice, which melts back on its own. */
    static void frost(ServerPlayer p,Vec3 at,int radius){
        if(!SuperPatchConfig.CROSS_REVERIE_TERRAIN.get()||radius<1||radius>16)return;
        ServerLevel l=p.serverLevel();BlockPos c=BlockPos.containing(at.x,at.y,at.z);
        int placed=0;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(dx*dx+dz*dz>radius*radius||placed>=256)continue;
            int x=c.getX()+dx,z=c.getZ()+dz;
            LevelChunk chunk=l.getChunkSource().getChunkNow(x>>4,z>>4);if(chunk==null)continue;
            int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            if(Math.abs(y-c.getY())>6)continue;
            BlockPos pos=new BlockPos(x,y,z);BlockState old=l.getBlockState(pos);
            if(!old.is(Blocks.WATER)||!old.getFluidState().isSource()||!l.getBlockState(pos.above()).isAir())continue;
            if(!l.getWorldBorder().isWithinBounds(pos)||!l.mayInteract(p,pos)||protectedColumn(l,x,y,z,chunk))continue;
            if(l.setBlock(pos,Blocks.FROSTED_ICE.defaultBlockState(),3)){l.scheduleTick(pos,Blocks.FROSTED_ICE,60+l.random.nextInt(60));placed++;}
        }
    }
    static void clear(ServerPlayer p){JOBS.remove(p);}
    static void tick(ServerPlayer p){
        Job j=JOBS.get(p);
        if(j==null)return;
        if(!SuperPatchConfig.CROSS_REVERIE_TERRAIN.get()||!p.isAlive()||p.isCreative()||p.isSpectator()||p.serverLevel()!=j.level){clear(p);return;}
        int done=0;long began=System.nanoTime();
        while(j.cursor<j.ordered.length&&(done<COLUMN_BUDGET||done<MOST_COLUMNS&&!j.rubble&&System.nanoTime()-began<TIME_BUDGET)){
            done++;
            int n=j.ordered[j.cursor++],dx=CrossReverieTerrainOrder.x(n,j.radius),dz=CrossReverieTerrainOrder.z(n,j.radius);
            double far=Math.hypot(dx,dz)/j.radius;if(far>1)continue;
            convert(p,j,j.center.getX()+dx,j.center.getZ()+dz,far);
        }
        if(!j.basinChecked&&j.basinFloors.size()==25){
            j.basinChecked=true;
            finishLavaBasin(p,j);
        }
        if(j.cursor>=j.ordered.length)clear(p);
    }
    /** The ground below grass, flowers, snow and wild trees. Anything else on top, such as a roof or a fence, counts as the surface and stops it. */
    private static int ground(ServerLevel l,int x,int top,int z){
        boolean tree=false;int y=top;
        for(int k=0;k<40;k++,y--){
            BlockState s=l.getBlockState(new BlockPos(x,y,z));
            if(s.isAir())continue;
            if(!s.getFluidState().isEmpty()||s.hasBlockEntity())return y;
            if(s.is(net.minecraft.tags.BlockTags.LEAVES)){if(s.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).orElse(false))return y;tree=true;continue;}
            if(tree&&s.is(net.minecraft.tags.BlockTags.LOGS))continue;
            if(s.canBeReplaced()||s.is(net.minecraft.tags.BlockTags.FLOWERS)||s.is(net.minecraft.tags.BlockTags.SAPLINGS)||s.is(Blocks.BROWN_MUSHROOM)||s.is(Blocks.RED_MUSHROOM))continue;
            return y;
        }
        return y;
    }
    /** Boxes of everything a structure has built near the surface of one chunk, looked up once; null while its start is not loaded. A mine far below protects nothing up here. */
    private record Built(long key,long when,List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes){}
    private static final Map<ServerLevel,Map<Long,Built>> BUILT=new WeakHashMap<>();
    private static boolean built(ServerLevel level,LevelChunk chunk,int x,int y,int z){
        if(chunk.getAllReferences().isEmpty())return false;
        long key=chunk.getPos().toLong(),now=level.getGameTime();var known=BUILT.computeIfAbsent(level,l->new HashMap<>());Built b=known.get(key);
        if(b==null||now-b.when()>200||now<b.when()){
            if(known.size()>600)known.clear();
            List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes=new ArrayList<>();
            for(var entry:chunk.getAllReferences().entrySet())for(long at:entry.getValue()){
                if(boxes==null)break;
                LevelChunk home=level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(at),net.minecraft.world.level.ChunkPos.getZ(at));
                if(home==null){boxes=null;break;}
                var start=home.getStartForStructure(entry.getKey());if(start==null||!start.isValid())continue;
                for(var piece:start.getPieces())boxes.add(piece.getBoundingBox());
            }
            b=new Built(key,now,boxes);known.put(key,b);
        }
        if(b.boxes()==null)return true;
        for(var box:b.boxes())if(x>=box.minX()-3&&x<=box.maxX()+3&&z>=box.minZ()-3&&z<=box.maxZ()+3&&box.maxY()>=y-8&&box.minY()<=y+24)return true;
        return false;
    }
    private static boolean protectedColumn(ServerLevel level,int x,int y,int z,LevelChunk chunk){
        if(chunk==null||built(level,chunk,x,y,z)||level.isCloseToVillage(new BlockPos(x,y,z),2))return true;
        // Fail closed near untracked chunk boundaries and any loaded container/block entity.
        for(int cx=(x-HOME)>>4;cx<=(x+HOME)>>4;cx++)for(int cz=(z-HOME)>>4;cz<=(z+HOME)>>4;cz++){
            LevelChunk other=level.getChunkSource().getChunkNow(cx,cz);if(other==null)return true;
            for(BlockPos pos:other.getBlockEntities().keySet()){
                int dx=pos.getX()-x,dz=pos.getZ()-z;
                if(dx*dx+dz*dz<=HOME*HOME&&Math.abs(pos.getY()-y)<24)return true;
            }
        }
        return false;
    }
    private static void convert(ServerPlayer p,Job j,int x,int z,double far){
        ServerLevel l=j.level;
        LevelChunk chunk=l.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null)return;
        int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15),y=j.rubble?top:ground(l,x,top,z);
        if(y<l.getMinBuildHeight()+5||Math.abs(y-j.center.getY())>18||protectedColumn(l,x,y,z,chunk))return;
        int dx=x-j.center.getX(),dz=z-j.center.getZ();
        int depth=j.rubble?(int)Math.floor(3*(1-far*far)):(int)Math.floor(4*(1-far)*(1-far)); // shallow outer ring, deeper but bounded center
        // A small level pocket at the impact center; the surrounding scar forms its rim.
        if(!j.rubble&&Math.max(Math.abs(dx),Math.abs(dz))>3&&CrossReverieTerrainPattern.magmaCrack(dx,dz,j.radius,j.center.getX(),j.center.getZ()))depth=Math.min(5,depth+2);
        if(j.radius>=8&&Math.max(Math.abs(dx),Math.abs(dz))<=1)depth=4;
        List<BlockPos> positions=new ArrayList<>();List<BlockState> states=new ArrayList<>();
        for(int k=0;k<=depth;k++){
            BlockPos at=new BlockPos(x,y-k,z);BlockState old=l.getBlockState(at);
            if(!l.getWorldBorder().isWithinBounds(at)||!l.mayInteract(p,at)||old.hasBlockEntity()||!old.getFluidState().isEmpty()||!EARTH.contains(old.getBlock()))return;
            var breakEvent=new BlockEvent.BreakEvent(l,at,old,p);
            if(NeoForge.EVENT_BUS.post(breakEvent).isCanceled()||!EventHooks.onEntityDestroyBlock(p,at,old)
                ||l.getChunkSource().getChunkNow(x>>4,z>>4)!=chunk||!l.getBlockState(at).equals(old))return;
            positions.add(at);states.add(old);
        }
        // Standard loaded block updates only; no direct asynchronous chunk changes.
        for(int i=0;i<positions.size();i++){
            BlockPos at=positions.get(i);
            if(l.getChunkSource().getChunkNow(x>>4,z>>4)!=chunk||!l.getBlockState(at).equals(states.get(i)))return;
            BlockState to;
            if(i<depth)to=Blocks.AIR.defaultBlockState();
            else if(j.rubble)to=(switch(Math.floorMod(x*31+z*17,4)){case 0->Blocks.COBBLESTONE;case 1->Blocks.GRAVEL;case 2->Blocks.COBBLED_DEEPSLATE;default->Blocks.TUFF;}).defaultBlockState();
            else if(CrossReverieTerrainPattern.magmaCrack(x-j.center.getX(),z-j.center.getZ(),j.radius,j.center.getX(),j.center.getZ()))to=Blocks.MAGMA_BLOCK.defaultBlockState();
            else if(far>.72){
                // Burnt less and less toward the edge, without any pattern in it.
                int mix=Math.floorMod((x*73856093)^(z*19349663)^((x*z)>>3),100);double burnt=(1-far)/.28;
                to=(mix<burnt*70?Blocks.BLACKSTONE:states.get(i).is(Blocks.SAND)||states.get(i).is(Blocks.RED_SAND)?states.get(i).getBlock():mix<82?Blocks.COARSE_DIRT:mix<93?Blocks.TUFF:Blocks.GRAVEL).defaultBlockState();
            }
            else if(far<.2&&Math.floorMod(x*31+z*17,11)==0)to=Blocks.OBSIDIAN.defaultBlockState();
            else to=Blocks.BLACKSTONE.defaultBlockState();
            if(!l.setBlock(at,to,3))return;
            if(i==0)for(int k=top;k>y;k--)l.setBlock(new BlockPos(x,k,z),Blocks.AIR.defaultBlockState(),2|16); // what grew there
            if(i==depth&&Math.max(Math.abs(dx),Math.abs(dz))<=2)j.basinFloors.put(at,to);
        }
    }
    /**
     * Add exactly one vanilla lava source as soon as the pocket is excavated, only if every block of
     * a small enclosed basin was successfully converted. Uneven or protected land
     * can prevent the source without affecting the rest of the approved crater.
     */
    private static void finishLavaBasin(ServerPlayer p,Job j){
        if(j.radius<8||j.basinFloors.size()!=25)return;
        ServerLevel l=j.level;
        BlockPos floor=j.basinFloors.keySet().stream()
            .filter(pos->pos.getX()==j.center.getX()&&pos.getZ()==j.center.getZ()).findFirst().orElse(null);
        if(floor==null)return;
        BlockPos source=floor.above();
        // Require an intact 3x3 floor and solid five-by-five rim. No underground
        // escape or new source into a protected/unloaded column.
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            boolean inner=Math.max(Math.abs(dx),Math.abs(dz))<=1;
            BlockPos barrier=(inner?floor:source).offset(dx,0,dz);
            LevelChunk chunk=l.getChunkSource().getChunkNow(barrier.getX()>>4,barrier.getZ()>>4);
            BlockState expected=j.basinFloors.get(barrier);
            if(chunk==null||expected==null||!l.getBlockState(barrier).equals(expected)
                ||!l.getWorldBorder().isWithinBounds(barrier)||!l.mayInteract(p,barrier)
                ||protectedColumn(l,barrier.getX(),barrier.getY(),barrier.getZ(),chunk))return;
            if(inner){
                BlockPos above=barrier.above();
                if(!l.getWorldBorder().isWithinBounds(above)||!l.mayInteract(p,above)||!l.getBlockState(above).isAir())return;
            }
        }
        // The underlying source block and its spill basin passed the same native
        // block-break/claim hooks as the crater; only the previously cleared air
        // becomes lava. Standard block updates schedule ordinary vanilla fluid ticks.
        l.setBlock(source,Blocks.LAVA.defaultBlockState(),3);
    }

}
