package dev.yucktheslime.tensurahearthwright.client.shadow;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The boxes of the shadow suit. Written by tools/shadow/make_suit.py, change them there. */
final class ShadowSuitModel {
    private ShadowSuitModel() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (String part : new String[] {"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("body").addOrReplaceChild("shirt", CubeListBuilder.create().texOffs(0, 0).addBox(-4f, 0f, -2f, 8, 12, 4, new CubeDeformation(0.32f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("right_arm").addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(24, 0).addBox(-3f, -2f, -2f, 4, 12, 4, new CubeDeformation(0.3f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("left_arm").addOrReplaceChild("sleeve", CubeListBuilder.create().mirror().texOffs(24, 0).addBox(-1f, -2f, -2f, 4, 12, 4, new CubeDeformation(0.3f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("right_leg").addOrReplaceChild("trousers", CubeListBuilder.create().texOffs(40, 0).addBox(-2f, 0f, -2f, 4, 12, 4, new CubeDeformation(0.28f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("left_leg").addOrReplaceChild("trousers", CubeListBuilder.create().mirror().texOffs(40, 0).addBox(-2f, 0f, -2f, 4, 12, 4, new CubeDeformation(0.28f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("collar", CubeListBuilder.create().texOffs(56, 0).addBox(-5f, -2.6f, -3f, 10, 4, 6, new CubeDeformation(0f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("hood", CubeListBuilder.create().texOffs(90, 0).addBox(-4f, -1.4f, 0f, 8, 5, 3, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 2.4f, 0.22f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("chest", CubeListBuilder.create().texOffs(58, 16).addBox(-4f, 0.6f, -3.1f, 8, 6, 1, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("gem", CubeListBuilder.create().texOffs(76, 16).addBox(-1f, 1.9f, -3.8f, 2, 3, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("belt", CubeListBuilder.create().texOffs(84, 16).addBox(-4.5f, 9.4f, -2.5f, 9, 2, 5, new CubeDeformation(0.15f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("right_arm").addOrReplaceChild("shoulder", CubeListBuilder.create().texOffs(0, 18).addBox(-4.3f, -3.4f, -3f, 6, 4, 6, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, -0.16f));
        root.getChild("right_arm").addOrReplaceChild("shoulder_low", CubeListBuilder.create().texOffs(26, 18).addBox(-3.8f, 0.4f, -2.5f, 5, 3, 5, new CubeDeformation(0.12f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, -0.08f));
        root.getChild("right_arm").addOrReplaceChild("gauntlet", CubeListBuilder.create().texOffs(0, 30).addBox(-3.5f, 4.6f, -2.5f, 5, 4, 5, new CubeDeformation(0.08f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("left_arm").addOrReplaceChild("shoulder", CubeListBuilder.create().mirror().texOffs(0, 18).addBox(-1.7f, -3.4f, -3f, 6, 4, 6, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0.16f));
        root.getChild("left_arm").addOrReplaceChild("shoulder_low", CubeListBuilder.create().mirror().texOffs(26, 18).addBox(-1.2f, 0.4f, -2.5f, 5, 3, 5, new CubeDeformation(0.12f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0.08f));
        root.getChild("left_arm").addOrReplaceChild("gauntlet", CubeListBuilder.create().mirror().texOffs(0, 30).addBox(-1.5f, 4.6f, -2.5f, 5, 4, 5, new CubeDeformation(0.08f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("right_leg").addOrReplaceChild("knee", CubeListBuilder.create().texOffs(22, 30).addBox(-1.5f, 3.4f, -3f, 3, 4, 1, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("right_leg").addOrReplaceChild("boot", CubeListBuilder.create().texOffs(32, 30).addBox(-2.5f, 8.2f, -2.6f, 5, 4, 5, new CubeDeformation(0f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("left_leg").addOrReplaceChild("knee", CubeListBuilder.create().mirror().texOffs(22, 30).addBox(-1.5f, 3.4f, -3f, 3, 4, 1, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("left_leg").addOrReplaceChild("boot", CubeListBuilder.create().mirror().texOffs(32, 30).addBox(-2.5f, 8.2f, -2.6f, 5, 4, 5, new CubeDeformation(0f)), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("coat0", CubeListBuilder.create().texOffs(54, 30).addBox(-2.0f, 0f, -0.5f, 4, 14, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(-2.1f, 10.6f, 2.6f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("coat1", CubeListBuilder.create().mirror().texOffs(54, 30).addBox(-2.0f, 0f, -0.5f, 4, 14, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(2.1f, 10.6f, 2.6f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("coat2", CubeListBuilder.create().texOffs(66, 30).addBox(-2.0f, 0f, -0.5f, 4, 13, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(-4.5f, 10.6f, 0.8f, 0f, -1.5708f, 0f));
        root.getChild("body").addOrReplaceChild("coat3", CubeListBuilder.create().mirror().texOffs(66, 30).addBox(-2.0f, 0f, -0.5f, 4, 13, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(4.5f, 10.6f, 0.8f, 0f, 1.5708f, 0f));
        root.getChild("body").addOrReplaceChild("coat4", CubeListBuilder.create().texOffs(78, 30).addBox(-1.5f, 0f, -0.5f, 3, 12, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(-3.6f, 10.6f, -2.7f, 0f, 0f, 0f));
        root.getChild("body").addOrReplaceChild("coat5", CubeListBuilder.create().mirror().texOffs(78, 30).addBox(-1.5f, 0f, -0.5f, 3, 12, 1, new CubeDeformation(0f)), PartPose.offsetAndRotation(3.6f, 10.6f, -2.7f, 0f, 0f, 0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
