package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.models.RaceTraitRenderer;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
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

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a True Dragon's human form like an MCA villager: tinted skin, own eyes, MCA clothes, tinted MCA hair, dragon horns
 * and tail. Looks only. The entity, its save data, pact, bond and boss logic are untouched.
 */
final class DragonHumanForm {
    private final PlayerModel<TrueDragonEntity> skin = body(0f, false);
    private final PlayerModel<TrueDragonEntity> face = body(0.01f, false);
    private final PlayerModel<TrueDragonEntity> clothes = body(0.0625f, true);
    private final PlayerModel<TrueDragonEntity> hair = hairBody();
    private final Map<ResourceLocation, Boolean> found = new HashMap<>();
    private RaceTraitRenderer traits;

    private static PlayerModel<TrueDragonEntity> body(float grow, boolean outer) {
        PlayerModel<TrueDragonEntity> m = new PlayerModel<>(
                LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(grow), false), 64, 64).bakeRoot(), false);
        setOuter(m, outer);
        return m;
    }

    /** MCA hair sits a little off the head and its outer layer is thinner than a player's hat layer. */
    private static PlayerModel<TrueDragonEntity> hairBody() {
        MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.125f), false);
        mesh.getRoot().addOrReplaceChild("hat",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, new CubeDeformation(0.425f)), PartPose.ZERO);
        PlayerModel<TrueDragonEntity> m = new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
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

    /** The look a player picked, or the dragon's own when nothing was picked or a file of it is missing. */
    private DragonHumanLook look(TrueDragonEntity entity) {
        DragonHumanLook own = DragonHumanLook.of(entity.getSpecies()), picked = own.with(DragonLookChoice.read(entity));
        return picked == own || has(picked) ? picked : own;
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
        return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/dragon_human/eyes_" + k.key() + ".png");
    }

    void render(TrueDragonEntity e, float partial, float size, PoseStack pose, MultiBufferSource buffers, int light) {
        DragonHumanLook k = look(e);
        float ticks = e.tickCount + partial;
        float bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - bodyYaw);
        float headPitch = Mth.lerp(partial, e.xRotO, e.getXRot());
        float speed = e.isAlive() ? Math.min(1f, e.walkAnimation.speed(partial)) : 0f, walk = e.walkAnimation.position(partial);
        int overlay = OverlayTexture.pack(OverlayTexture.u(0f), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        if (e.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(90f * Math.min(1f, Mth.sqrt((e.deathTime + partial - 1f) / 20f * 1.6f))));
        pose.scale(-size, -size, size);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0f, -1.501f, 0f);

        boolean casting = isCasting(e.getActiveClip());
        layer(skin, e, mca("skin/" + k.skin()), k.skinRgb(), walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(face, e, eyes(k), 0xFFFFFF, walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(clothes, e, mca("clothing/normal/" + k.clothes()), 0xFFFFFF, walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);
        layer(hair, e, mca("hair/" + k.hairStyle()), k.hairRgb(), walk, speed, ticks, headYaw, headPitch, casting, pose, buffers, light, overlay);

        if (traits == null) traits = new RaceTraitRenderer();
        traits.renderPart("horns_dragon_swept", skin.head, pose, buffers, light, overlay, k.hornRgb(), ticks);
        traits.renderPart("tail_dragon_scaled", skin.body, pose, buffers, light, overlay, k.scaleRgb(), ticks);
        pose.popPose();
    }

    private static void layer(PlayerModel<TrueDragonEntity> m, TrueDragonEntity e, ResourceLocation texture, int rgb, float walk, float speed,
                              float ticks, float headYaw, float headPitch, boolean casting, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        m.young = false;
        m.attackTime = 0f;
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
