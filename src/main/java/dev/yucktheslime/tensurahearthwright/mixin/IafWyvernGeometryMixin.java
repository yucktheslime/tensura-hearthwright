package dev.yucktheslime.tensurahearthwright.mixin;
import dev.yucktheslime.tensurahearthwright.modules.dragon.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Target class name is a string; plugin must gate when iceandfire is absent. */
@Pseudo
@Mixin(targets="com.iafenvoy.iceandfire.entity.DragonBaseEntity",remap=false)
public abstract class IafWyvernGeometryMixin implements WyvernGeometryAccess {
    @Unique private boolean hearthwright$renderHook,hearthwright$ageHook,hearthwright$refreshHook;
    @Unique private float hearthwright$lastRendered=-1;
    @Override public boolean hearthwright$geometryReady(){
        return hearthwright$renderHook&&hearthwright$ageHook&&hearthwright$refreshHook;
    }
    @Inject(method="getRenderSize()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void hearthwright$renderSize(CallbackInfoReturnable<Float> cir){
        hearthwright$renderHook=true;
        cir.setReturnValue(IafWyvernAscension.adjustRenderSize((LivingEntity)(Object)this,cir.getReturnValue()));
    }
    @Inject(method="getAgeScale()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void hearthwright$ageScale(CallbackInfoReturnable<Float> cir){
        hearthwright$ageHook=true;
        cir.setReturnValue(IafWyvernAscension.adjustBodyScale((LivingEntity)(Object)this,cir.getReturnValue()));
    }
    @Inject(method="refreshDimensions()V",at=@At("RETURN"),require=0,remap=false)
    private void hearthwright$parts(CallbackInfo ci){
        hearthwright$refreshHook=true;
        LivingEntity e=(LivingEntity)(Object)this;
        if(!IafWyvernAscension.isIafWyvern(e))return;
        boolean ascended=IafWyvernAscension.visual(e).ascended();
        if(!ascended&&hearthwright$lastRendered<=0)return;
        float size=IafSoftAccess.renderSize(e);
        if(Float.isFinite(size)&&Math.abs(size-hearthwright$lastRendered)>0.001f){
            // CE caps its native lastScale at 7. Rebuild existing multipart sizes even if both sizes exceed the cap.
            hearthwright$lastRendered=ascended?size:-1;
            IafSoftAccess.updateMultipart(e,size/3f);
        }
    }
}
