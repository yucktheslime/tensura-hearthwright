package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.shadow.ShadowStage;
import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics;
import dev.yucktheslime.tensurahearthwright.client.story.TalkCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the camera to the face of whoever talks in our talking window, and around whoever lets the full release go. */
@Mixin(Camera.class)
public abstract class TalkCameraMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;

    @Shadow public abstract Vec3 getPosition();
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void hearthwright$talk(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo info) {
        TalkCamera.View v = ShadowStage.view(partial);
        if (v == null) v = TalkCamera.view(getPosition(), yRot, xRot, partial);
        if (v == null) v = CrossReverieCinematics.view(getPosition(), yRot, xRot, partial);
        if (v == null) return;
        setRotation(v.yaw(), v.pitch());
        setPosition(v.at().x, v.at().y, v.at().z);
    }
}

