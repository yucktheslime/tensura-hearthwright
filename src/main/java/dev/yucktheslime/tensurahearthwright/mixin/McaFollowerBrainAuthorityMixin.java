package dev.yucktheslime.tensurahearthwright.mixin;

import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders;
import net.conczin.mca.entity.ai.MoveState;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native MCA UI ownership changes and chores invalidate stale explicit orders at source. */
@Pseudo
@Mixin(targets="net.conczin.mca.entity.ai.brain.VillagerBrain",remap=false)
public abstract class McaFollowerBrainAuthorityMixin {
    @Shadow @Final private Mob entity;
    @Inject(method="setMoveState(Lnet/conczin/mca/entity/ai/MoveState;Lnet/minecraft/world/entity/player/Player;)V",at=@At("TAIL"),require=0,remap=false)
    private void tensuraHearthwright$nativeMoveChanged(MoveState state,Player leader,CallbackInfo ci){
        NativeFollowerOrders.nativeMoveChanged(entity,leader,state==MoveState.FOLLOW);
    }
    @Inject(method="assignJob(Lnet/conczin/mca/entity/ai/Chore;Lnet/minecraft/world/entity/player/Player;)V",at=@At("TAIL"),require=0,remap=false)
    private void tensuraHearthwright$nativeChoreChanged(CallbackInfo ci){
        NativeFollowerOrders.nativeMoveChanged(entity,null,false);
    }
}
