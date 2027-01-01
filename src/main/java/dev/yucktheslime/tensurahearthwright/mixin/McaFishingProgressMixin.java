package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The native fishing action must actually deposit loot in the MCA worker inventory. */
@Pseudo
@Mixin(targets="net.conczin.mca.entity.ai.brain.tasks.chore.FishingTask",remap=false)
public abstract class McaFishingProgressMixin {
    @org.spongepowered.asm.mixin.Shadow private net.minecraft.core.BlockPos targetWater;
    @Redirect(method="tick(Lnet/minecraft/server/level/ServerLevel;Lnet/conczin/mca/entity/VillagerEntityMCA;J)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/SimpleContainer;addItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"),
        require=0,remap=false)
    private ItemStack tensuraHearthwright$actualCatch(SimpleContainer inventory,ItemStack caught,ServerLevel level,VillagerEntityMCA npc,long gameTime){
        if(!dev.yucktheslime.tensurahearthwright.compat.NativeMcaColonyJobs.permitAction(npc,targetWater))return caught;
        int count=caught.getCount();
        ItemStack remainder=inventory.addItem(caught);
        if(count>0&&remainder.getCount()<count)NpcProgression.completedNativeChore(npc,NpcProgression.Job.FISHER);
        return remainder;
    }
}
