package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Forward only completed native block work, not time spent or proximity. */
@Pseudo
@Mixin(targets="net.conczin.mca.entity.ai.brain.tasks.chore.HarvestingTask",remap=false)
public abstract class McaHarvestProgressMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method="plantSeeds",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tensuraHearthwright$guardPlant(ServerLevel level,net.conczin.mca.entity.VillagerEntityMCA npc,BlockPos pos,net.minecraft.world.level.block.Block crop,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(!dev.yucktheslime.tensurahearthwright.compat.NativeMcaColonyJobs.permitAction(npc,pos))ci.cancel();
    }
    @org.spongepowered.asm.mixin.injection.Inject(method="bonemealCrop",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tensuraHearthwright$guardBonemeal(ServerLevel level,net.conczin.mca.entity.VillagerEntityMCA npc,BlockPos pos,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(!dev.yucktheslime.tensurahearthwright.compat.NativeMcaColonyJobs.permitAction(npc,pos))ci.cancel();
    }
    @Redirect(method="harvestCrops(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"),
        require=0,remap=false)
    private boolean tensuraHearthwright$actualWork(ServerLevel level,BlockPos pos,boolean drops,Entity actor){
        if(actor instanceof LivingEntity worker&&!dev.yucktheslime.tensurahearthwright.compat.NativeMcaColonyJobs.permitAction(worker,pos))return false;
        var before=level.getBlockState(pos);
        boolean success=level.destroyBlock(pos,drops,actor);
        if(success&&!before.isAir()&&!level.getBlockState(pos).equals(before)&&actor instanceof LivingEntity npc)
            NpcProgression.completedNativeChore(npc,NpcProgression.Job.FARMER);
        return success;
    }
}
