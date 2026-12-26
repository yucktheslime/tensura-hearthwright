package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.models.RaceTraitRenderer;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonArms;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookChoice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a dragon's human form, ours or an ascended Ice and Fire one, like an MCA villager: tinted skin, own eyes, MCA clothes, tinted MCA hair, dragon horns
 * and tail. Looks only. The entity, its save data, pact, bond and boss logic are untouched.
 */
final class DragonHumanForm {
    private final PlayerModel<LivingEntity> skin = body(0f, false);
    private final PlayerModel<LivingEntity> face = body(0.01f, false);
    private final PlayerModel<LivingEntity> clothes = body(0.0625f, true);
    private final PlayerModel<LivingEntity> hair = hairBody();
    private final Map<ResourceLocation, Boolean> found = new HashMap<>();
    private RaceTraitRenderer traits;

    private static PlayerModel<LivingEntity> body(float grow, boolean outer) {
        MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(grow), false);
        chest(mesh, grow);
        PlayerModel<LivingEntity> m = new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
        setOuter(m, outer);
        return m;
    }

    /** A chest that leans out of the front of the body and takes its picture from there, so every outfit fits it. */
    private static void chest(MeshDefinition mesh, float grow) {
        PartPose at = PartPose.offset(0f, 2f, -2f);
        mesh.getRoot().getChild("body").addOrReplaceChild(CHEST,
                CubeListBuilder.create().texOffs(18, 21).addBox(-4f, 0f, 0f, 8f, 4f, 2f, new CubeDeformation(grow)), at);
        mesh.getRoot().getChild("jacket").addOrReplaceChild(CHEST,
                CubeListBuilder.create().texOffs(18, 37).addBox(-4f, 0f, 0f, 8f, 4f, 2f, new CubeDeformation(grow + 0.25f)), at);
    }

    private static final String CHEST = "chest";

    private static void shape(PlayerModel<?> m, float chest) {
        for (var part : new net.minecraft.client.model.geom.ModelPart[] {m.body.getChild(CHEST), m.jacket.getChild(CHEST)}) {
            part.visible = chest > 0.02f;
            part.xRot = -(0.12f + 0.62f * chest);
            part.xScale = 0.985f; // its sides would flicker against the body's
        }
    }

    /** MCA hair sits a little off the head and its outer layer is thinner than a player's hat layer. */
    private static PlayerModel<LivingEntity> hairBody() {
        MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.125f), false);
        mesh.getRoot().addOrReplaceChild("hat",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, new CubeDeformation(0.425f)), PartPose.ZERO);
        chest(mesh, 0.125f);
        PlayerModel<LivingEntity> m = new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
        m.leftLeg.visible = m.rightLeg.visible = m.leftPants.visible = m.rightPants.visible = false;
        return m;
    }

    private static void setOuter(PlayerModel<?> m, boolean on) {
        m.hat.visible = m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = on;
    }

    /** False when MCA or one of the files is missing; the caller then keeps drawing the dragon. */
    boolean available(TrueDragonEntity entity) {
        return has(DragonHumanLook.of(entity.getSpecies()));
    }

    /** The same for any other dragon that can look human. */
    boolean available(DragonHumanLook k) { return has(k); }

    /** The look a player picked, or the dragon's own when nothing was picked or a file of it is missing. */
    private DragonHumanLook look(LivingEntity entity, DragonHumanLook own) {
        DragonLookChoice choice = DragonLookChoice.read(entity);
        DragonHumanLook picked = own.with(choice != null ? choice : born(entity));
        return picked == own || has(picked) ? picked : own;
    }

    /** What it looks like when nobody has changed it. Ice and Fire's dragons keep their own sex. */
    static DragonLookChoice born(LivingEntity e) {
        return DragonLookChoice.born(e.getUUID(), e instanceof TrueDragonEntity ? null : dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson.isWoman(e));
    }

    private boolean has(DragonHumanLook k) {
        return has(mca("skin/" + k.skin())) && has(mca("clothing/normal/" + k.clothes())) && has(mca("hair/" + k.hairStyle())) && has(eyes(k));
    }

    private boolean has(ResourceLocation id) {
        return found.computeIfAbsent(id, r -> Minecraft.getInstance().getResourceManager().getResource(r).isPresent());
    }

    private static ResourceLocation mca(String path) {
        return ResourceLocation.fromNamespaceAndPath("mca", "skins/" + path + ".png");
    }

    private static ResourceLocation eyes(DragonHumanLook k) {
        return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/dragon_human/eyes_" + k.eyes() + ".png");
    }

    void render(TrueDragonEntity e, float partial, float size, PoseStack pose, MultiBufferSource buffers, int light) {
        render(e, DragonHumanLook.of(e.getSpecies()), isCasting(e.getActiveClip()), partial, size, pose, buffers, light);
    }

    void render(LivingEntity e, DragonHumanLook own, boolean casting, float partial, float size, PoseStack pose, MultiBufferSource buffers, int light) {
        float speed = e.isAlive() ? Math.min(1f, e.walkAnimation.speed(partial)) : 0f;
        render(e, own, casting, partial, size, e.walkAnimation.position(partial), speed, pose, buffers, light);
    }

    void render(LivingEntity e, DragonHumanLook own, boolean casting, float partial, float size, float walk, float speed, PoseStack pose, MultiBufferSource buffers, int light) {
        DragonHumanLook k = look(e, own);
        float ticks = e.tickCount + partial;
        float bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - bodyYaw);
        float headPitch = Mth.lerp(partial, e.xRotO, e.getXRot());
        int overlay = OverlayTexture.pack(OverlayTexture.u(0f), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        if (e.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(90f * Math.min(1f, Mth.sqrt((e.deathTime + partial - 1f) / 20f * 1.6f))));
        float wide = size * k.height() * k.width(), chest = e.isBaby() ? 0f : k.chest();
        for (PlayerModel<?> m : java.util.List.of(skin, face, clothes, hair)) shape(m, m == face ? 0f : chest);
        pose.scale(-wide, -size * k.height(), wide);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0f, -1.501f, 0f);

        layer(skin, e, mca("skin/" + k.skin()), k.skinRgb(), walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(face, e, eyes(k), 0xFFFFFF, walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(clothes, e, mca("clothing/normal/" + k.clothes()), 0xFFFFFF, walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(hair, e, mca("hair/" + k.hairStyle()), k.hairRgb(), walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);

        if (e instanceof TrueDragonEntity dragon && dragon.isAggressive()) {
            ItemStack arms = DragonArms.of(dragon.getSpecies());
            weapon(dragon, arms, HumanoidArm.RIGHT, pose, buffers, light);
            if (DragonArms.both(dragon.getSpecies())) weapon(dragon, arms, HumanoidArm.LEFT, pose, buffers, light);
        }
        if (traits == null) traits = new RaceTraitRenderer();
        if (!k.horns().isEmpty()) traits.renderPart(k.horns(), skin.head, pose, buffers, light, overlay, k.hornRgb(), ticks);
        traits.renderPart("tail_dragon_scaled", skin.body, pose, buffers, light, overlay, k.scaleRgb(), ticks);
        pose.popPose();
    }

    /** In the hand, the way a player holds it. */
    private void weapon(LivingEntity e, ItemStack stack, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean left = arm == HumanoidArm.LEFT;
        pose.pushPose();
        skin.translateToHand(arm, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90f));
        pose.mulPose(Axis.YP.rotationDegrees(180f));
        pose.translate((left ? -1 : 1) / 16f, 0.125f, -0.625f);
        Minecraft.getInstance().getItemRenderer().renderStatic(e, stack, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left,
            pose, buffers, e.level(), light, OverlayTexture.NO_OVERLAY, e.getId());
        pose.popPose();
    }

    private static void layer(PlayerModel<LivingEntity> m, LivingEntity e, ResourceLocation texture, int rgb, float walk, float speed,
                              float ticks, float headYaw, float headPitch, boolean casting, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        m.young = false;
        m.attackTime = e.getAttackAnim(ticks - e.tickCount); // the punch
        m.riding = e.isPassenger();
        m.setupAnim(e, walk, speed, ticks, headYaw, headPitch);
        if (casting) {
            m.rightArm.xRot = m.leftArm.xRot = -1.45f + headPitch * Mth.DEG_TO_RAD;
            m.rightArm.yRot = -0.25f;
            m.leftArm.yRot = 0.25f;
            m.rightSleeve.copyFrom(m.rightArm);
            m.leftSleeve.copyFrom(m.leftArm);
        }
        m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay, 0xFF000000 | rgb);
    }

    /** In human form the breath and spells come from the hands, see DragonBreathAnchor. */
    static boolean isCasting(String clip) {
        return clip != null && (clip.startsWith("breath_") || clip.startsWith("magic_") || clip.startsWith("ultimate_"));
    }
}
