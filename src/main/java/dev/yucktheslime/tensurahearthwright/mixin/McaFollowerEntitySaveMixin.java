package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional exact MCA native serialization seam. No entity replacement or recurring scan. */
@Pseudo
@Mixin(targets="net.conczin.mca.entity.VillagerEntityMCA",remap=false)
public abstract class McaFollowerEntitySaveMixin {
    @Inject(method="addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("TAIL"),require=0,remap=false)
    private void tensuraHearthwright$writeResume(CompoundTag saved,CallbackInfo ci){
        NativeFollowerOrders.writeNativeResume((Entity)(Object)this,saved);
    }
    @Inject(method="readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("TAIL"),require=0,remap=false)
    private void tensuraHearthwright$readResume(CompoundTag saved,CallbackInfo ci){
        NativeFollowerOrders.readNativeResume((Entity)(Object)this,saved);
    }
}
