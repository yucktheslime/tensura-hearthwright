package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

/** Read-only evidence for merchant sightings. A saved destination alone is not an active physical road. */
public final class RoadMerchantEvidence {
    private RoadMerchantEvidence(){}
    public static boolean confirmedActiveTrip(Entity entity){
        if(!(entity instanceof Mob mob)||!(entity.level() instanceof ServerLevel level)
                ||mob.isNoAi()||!RoadAdventurers.roadIntegrationAvailable()||!RoadAdventurers.usesNativeAdventurerJob(mob)
                ||!RoadAdventurers.expeditionEligible(mob))return false;
        BlockPos destination=RoadAdventurers.currentDestination(mob).orElse(null);
        if(destination==null)return false;
        var spot=AtariRoads.nearest(level,mob.getBlockX(),mob.getBlockZ()).orElse(null);
        if(spot==null)return false; // absent/cold native cached road: never plan or force load
        var route=spot.route();
        RoadRoutePlanner.End target=null;
        for(var end:java.util.List.of(route.from(),route.to())){
            var sample=route.destination(end);
            if(destination.equals(new BlockPos(sample.x(),sample.y()+1,sample.z())))target=end;
        }
        if(target==null)return false;
        var step=RoadRoutePlanner.next(route,spot.index(),target,mob.getX(),mob.getZ()).orElse(null);
        if(step==null||step.arrived())return false;
        var current=route.sample(spot.index());
        if(Math.abs(mob.getY()-(current.y()+1))>3)return false;
        int cx=Math.floorDiv(current.x(),16),cz=Math.floorDiv(current.z(),16);
        for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++)
            if(!level.isLoaded(new BlockPos(x*16+8,current.y(),z*16+8)))return false;
        // Verify a genuine loaded walkable segment under the cached profile, not an NBT-only itinerary.
        for(int dy:new int[]{1,0,2,-1,-2}){
            BlockPos at=new BlockPos(current.x(),current.y()+dy,current.z());BlockPos below=at.below();
            if(!level.isLoaded(at)||!level.isLoaded(at.above())||!level.isLoaded(below)||Math.abs(mob.getY()-at.getY())>2)continue;
            var feet=level.getBlockState(at);var head=level.getBlockState(at.above());var floor=level.getBlockState(below);
            if(feet.is(Blocks.POWDER_SNOW)||feet.is(Blocks.SWEET_BERRY_BUSH)||feet.is(Blocks.FIRE)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))continue;
            if(floor.getFluidState().isEmpty()&&feet.getFluidState().isEmpty()&&head.getFluidState().isEmpty()
                &&!floor.getCollisionShape(level,below).isEmpty()
                &&feet.getCollisionShape(level,at).isEmpty()&&head.getCollisionShape(level,at.above()).isEmpty())return true;
        }
        return false;
    }
}
