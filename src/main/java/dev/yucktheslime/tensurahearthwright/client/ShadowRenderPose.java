package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;

/** Private transform for a replacement or secondary render, never the world/dispatcher stack. */
public final class ShadowRenderPose {
    private ShadowRenderPose() {}

    public static PoseStack copy(PoseStack source) {
        PoseStack local = new PoseStack();
        // Non-uniform scale marks normal transforms as needing normalization. The matrices are
        // then replaced by exact copies, so no scale/position change is introduced and arbitrary
        // source normal transforms remain safe even if the source used non-uniform scaling.
        local.scale(2f,1f,1f);
        var from = source.last();
        var to = local.last();
        to.pose().set(from.pose());
        to.normal().set(from.normal());
        return local;
    }
}
