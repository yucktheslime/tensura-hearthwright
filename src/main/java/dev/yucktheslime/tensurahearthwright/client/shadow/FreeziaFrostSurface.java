package dev.yucktheslime.tensurahearthwright.client.shadow;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** Bounded client-only frost coating on the actual loaded terrain and foliage.
 * Never replaces world blocks, touches block entities, or forces a chunk. */
public final class FreeziaFrostSurface {
    private FreeziaFrostSurface(){}
    public record Face(int x,int y,int z,int face,double distance){}
    private static final int MAX=1600;
    private static final Direction[] SIDES={Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH};
    public static List<Face> capture(ClientLevel level,Vec3 center){
        List<Face> found=new ArrayList<>();
        BlockPos origin=BlockPos.containing(center);
        for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
            double d=Math.hypot(dx,dz);if(d>16)continue;
            int x=origin.getX()+dx,z=origin.getZ()+dz;
            if(!level.getChunkSource().hasChunk(x>>4,z>>4))continue;
            int top=Math.min(origin.getY()+13,level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)-1);
            int low=Math.max(level.getMinBuildHeight()+1,origin.getY()-4);
            boolean ground=false;
            for(int y=top;y>=low;y--){
                BlockPos pos=new BlockPos(x,y,z);var state=level.getBlockState(pos);
                if(state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty())continue;
                boolean tree=state.is(BlockTags.LEAVES)||state.is(BlockTags.LOGS);
                if(!tree&&!state.isFaceSturdy(level,pos,Direction.UP))continue;
                if(level.getBlockState(pos.above()).isAir()&&!ground){
                    found.add(new Face(x,y,z,0,d));if(!tree)ground=true;
                }else if(!tree&&y<=origin.getY()){
                    found.add(new Face(x,y,z,0,d));ground=true;
                }
                if(tree)for(int i=0;i<SIDES.length;i++){
                    BlockPos adj=pos.relative(SIDES[i]);
                    if(level.getChunkSource().hasChunk(adj.getX()>>4,adj.getZ()>>4)&&level.getBlockState(adj).isAir())
                        found.add(new Face(x,y,z,i+1,d));
                }
                if(ground||found.size()>=MAX)break;
            }
        }
        return found.stream().sorted(java.util.Comparator.comparingDouble(Face::distance)).limit(MAX).toList();
    }
}
