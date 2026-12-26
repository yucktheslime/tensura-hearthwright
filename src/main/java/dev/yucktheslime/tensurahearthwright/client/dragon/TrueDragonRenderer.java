package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

import java.util.Map;
import java.util.WeakHashMap;

public final class TrueDragonRenderer extends OptimizedDragonRenderer<TrueDragonEntity> {
    private final DragonHumanForm human = new DragonHumanForm();
    private final Map<TrueDragonEntity, Shift> shifts = new WeakHashMap<>();

    /** Client-only progress of the form change, 0 = dragon, 1 = person. */
    private static final class Shift {
        float progress, lastTime;
    }

    private float formProgress(TrueDragonEntity entity, float partialTick) {
        float target = entity.isHumanoidForm() && human.available(entity) ? 1f : 0f, now = entity.tickCount + partialTick;
        Shift s = shifts.get(entity);
        if (s == null) {
            shifts.put(entity, s = new Shift());
            s.progress = target; // already in this form when first seen
        } else {
            float step = Math.max(0f, Math.min(5f, now - s.lastTime)) / DragonFormTiming.TICKS;
            s.progress = target > s.progress ? Math.min(target, s.progress + step) : Math.max(target, s.progress - step);
        }
        s.lastTime = now;
        return s.progress;
    }

    public TrueDragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new TrueDragonModel());
        this.shadowRadius = 2.4f;
        this.addRenderLayer(new DragonGlowLayer<>(this, TrueDragonModel::glowTexture));
    }

    @Override
    public void render(TrueDragonEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        float form = formProgress(entity, partialTick);
        if (DragonFormTiming.showsHuman(form)) {
            this.shadowRadius = 0.5f;
            if (!entity.isInvisible()) human.render(entity, partialTick, DragonFormTiming.humanScale(form), poseStack, bufferSource, packedLight);
            if (this.shouldShowName(entity) && !dev.yucktheslime.tensurahearthwright.client.story.TalkCamera.window()) this.renderNameTag(entity, entity.getDisplayName(), poseStack, bufferSource, packedLight, partialTick);
            return;
        }
        this.shadowRadius = 2.4f * DragonFormTiming.dragonScale(form);
        float scale = DragonFormTiming.dragonScale(form) * Math.max(0.3f, Math.min(3.5f, entity.getVisualScale()));
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        if (!entity.tilt().level()) {
            float turn = 180f - net.minecraft.util.Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            poseStack.translate(0, TrueDragonPart.MIDDLE, 0);
            poseStack.mulPose(Axis.YP.rotationDegrees(turn));
            poseStack.mulPose(Axis.XP.rotationDegrees(-entity.tilt().pitch(partialTick)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-entity.tilt().roll(partialTick)));
            poseStack.mulPose(Axis.YP.rotationDegrees(-turn));
            poseStack.translate(0, -TrueDragonPart.MIDDLE, 0);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
