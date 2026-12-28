package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Phase 4 Module H: clean makeshift default 3D visuals for the race trait & slime form hooks.
 *
 * STRICTLY CLIENT-ONLY. Lives in the client package and is only wired from
 * RaceVisualHooks#registerClientModBusListeners / #registerClientListeners, which
 * TensuraHearthwrightMod.ClientInit calls behind FMLEnvironment.dist.isClient().
 *
 * Geometry, colors and animation follow docs/ANIME_VISUAL_REFERENCES.md (Gemini Agent anime
 * Minecraft-scale reference specs). Model space is in pixels (1/16 block), +Y points down,
 * feet at y = 24, head top at y = -8, +Z is the player's back.
 *
 * Rendered as a RenderLayer on both PlayerRenderer skins (default + slim), so every piece is
 * anchored to the live head/body ModelPart pose (yaw & pitch). Rendered only while
 * RaceVisualHooks#isMakeshiftDefaultActive() is true; RaceVisualHooks.registerRendererHook(...)
 * replaces it with Astra's final models in one call.
 */
public final class MakeshiftRaceVisualRenderer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>
        implements RaceVisualHooks.RaceVisualRendererHook {

    private static final ResourceLocation SLIME_TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/slime/slime.png");
    private static final ResourceLocation SOLID_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    // Slime palette (Rimuru)
    private static final int SLIME_OUTER = 0xAD69B8F7; // #69B8F7 @ 68% alpha
    private static final int SLIME_CORE = 0xE6A6DCFF;  // #A6DCFF @ 90% alpha
    // Elf ears
    private static final int ELF_SKIN = 0xFFF6D7C3;    // #F6D7C3
    // Beastfolk tail (golden lion default palette)
    private static final int TAIL_BASE = 0xFFE5B84B;   // #E5B84B
    private static final int TAIL_TIP = 0xFF9E6E21;    // #9E6E21
    // Daemon horns
    private static final int HORN_OBSIDIAN = 0xFF1B1821; // #1B1821
    private static final int HORN_CRIMSON = 0xFF9E1B32;  // #9E1B32

    private static final float LAND_SQUASH_TICKS = 6.0f;

    private final ModelPart slimeOuterBase;
    private final ModelPart slimeOuterCap;
    private final ModelPart slimeCore;
    private final ModelPart leftEar;
    private final ModelPart rightEar;
    private final ModelPart tailRoot;
    private final ModelPart leftHorn;
    private final ModelPart rightHorn;

    private static final Map<UUID, LandingTracker> LANDINGS = new ConcurrentHashMap<>();

    private static final class LandingTracker {
        boolean wasOnGround = true;
        float landedAtAge = Float.NEGATIVE_INFINITY;
    }

    public MakeshiftRaceVisualRenderer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
        slimeOuterBase = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, 18.0f, -5.0f, 10.0f, 6.0f, 10.0f), 64, 32);
        slimeOuterCap = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, 16.0f, -4.0f, 8.0f, 2.0f, 8.0f), 64, 32);
        slimeCore = bake(CubeListBuilder.create().texOffs(0, 0).addBox(-3.0f, 18.0f, -3.0f, 6.0f, 4.0f, 6.0f), 64, 32);

        // Elf ears: base 2x2x1 + tip 3x1x1, stepping outward from the side of the head.
        leftEar = bake(CubeListBuilder.create().texOffs(0, 0)
            .addBox(0.0f, -1.0f, -0.5f, 2.0f, 2.0f, 1.0f)
            .addBox(2.0f, -1.5f, -0.5f, 3.0f, 1.0f, 1.0f), 16, 16);
        rightEar = bake(CubeListBuilder.create().texOffs(0, 0)
            .addBox(-2.0f, -1.0f, -0.5f, 2.0f, 2.0f, 1.0f)
            .addBox(-5.0f, -1.5f, -0.5f, 3.0f, 1.0f, 1.0f), 16, 16);

        // Beast tail: three chained segments (2x2x4, 2x2x4, 1.5x1.5x4 tip) extending backward (+Z).
        MeshDefinition tailMesh = new MeshDefinition();
        var seg0 = tailMesh.getRoot().addOrReplaceChild("seg0",
            CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 4.0f), PartPose.ZERO);
        var seg1 = seg0.addOrReplaceChild("seg1",
            CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 4.0f), PartPose.offset(0.0f, 0.0f, 4.0f));
        seg1.addOrReplaceChild("seg2",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.75f, -0.75f, 0.0f, 1.5f, 1.5f, 4.0f), PartPose.offset(0.0f, 0.0f, 4.0f));
        tailRoot = LayerDefinition.create(tailMesh, 16, 16).bakeRoot().getChild("seg0");

        // Daemon horns: root 2x2x2, mid 1.5x2x1.5, tip 1x2x1, stepping upward (-Y).
        leftHorn = bakeHorn(false);
        rightHorn = bakeHorn(true);
    }

    private static ModelPart bakeHorn(boolean right) {
        float s = right ? -1.0f : 1.0f; // outward direction
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot().addOrReplaceChild("root",
            CubeListBuilder.create().texOffs(0, 0).addBox(-1.0f, -2.0f, -1.0f, 2.0f, 2.0f, 2.0f), PartPose.ZERO);
        var mid = root.addOrReplaceChild("mid",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.75f, -2.0f, -0.75f, 1.5f, 2.0f, 1.5f),
            PartPose.offsetAndRotation(s * 0.25f, -2.0f, 0.0f, -0.35f, 0.0f, s * 0.25f));
        mid.addOrReplaceChild("tip",
            CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, -2.0f, -0.5f, 1.0f, 2.0f, 1.0f),
            PartPose.offsetAndRotation(s * 0.25f, -2.0f, 0.0f, -0.75f, 0.0f, s * 0.1f));
        return LayerDefinition.create(mesh, 16, 16).bakeRoot().getChild("root");
    }

    private static ModelPart bake(CubeListBuilder cubes, int w, int h) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("part", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, w, h).bakeRoot().getChild("part");
    }

    /** Adds the makeshift layer to both vanilla player skins (default + slim). Mod bus only. */
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new MakeshiftRaceVisualRenderer(renderer));
            }
        }
    }

    public static void clearTracking() {
        LANDINGS.clear();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (!RaceVisualHooks.isMakeshiftDefaultActive()) return;
        if (!RaceVisualHooks.isVisualsEnabled()) return;
        if (player.isInvisible() || player.isSpectator() || !McaPlayerAppearanceGate.villagerMode(player)) return;

        RaceVisualState state = RaceVisualState.resolveForPlayer(player);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        int overlay = OverlayTexture.NO_OVERLAY;

        if (state.isSlimeBlobForm()) {
            renderSlimeShell(pose, buffers, packedLight, overlay, player, partialTick, ageInTicks, state);
        }

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(SOLID_TEXTURE));

        if (state.hasElvenEars()) {
            // yRot = -/+0.35 rad (~20 deg swept back), zRot = -/+0.12 rad (~7 deg upward tilt)
            renderHeadPiece(pose, model.head, solid, packedLight, overlay, leftEar, 4.0f, -4.0f, -0.5f, 0.0f, -0.35f, -0.12f, ELF_SKIN);
            renderHeadPiece(pose, model.head, solid, packedLight, overlay, rightEar, -4.0f, -4.0f, -0.5f, 0.0f, 0.35f, 0.12f, ELF_SKIN);
        }

        if (state.hasDaemonHorns()) {
            renderHorn(pose, model.head, solid, packedLight, overlay, leftHorn, 2.4f);
            renderHorn(pose, model.head, solid, packedLight, overlay, rightHorn, -2.4f);
        }

        if (state.hasBeastTail()) {
            renderTail(pose, model.body, solid, packedLight, overlay, ageInTicks);
        }
    }

    private void renderSlimeShell(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                  AbstractClientPlayer player, float partialTick, float ageInTicks, RaceVisualState state) {
        float t = ageInTicks;
        float sx = 1.0f + 0.04f * (float) Math.sin(t);
        float sy = 1.0f - 0.05f * (float) Math.sin(t);
        float sz = sx;

        LandingTracker tracker = LANDINGS.computeIfAbsent(player.getUUID(), k -> new LandingTracker());
        boolean onGround = player.onGround();
        if (!tracker.wasOnGround && onGround) {
            tracker.landedAtAge = t;
        }
        tracker.wasOnGround = onGround;

        if (!onGround) {
            // airborne stretch
            sx *= 0.86f; sy *= 1.20f; sz *= 0.86f;
        } else {
            float sinceLand = t - tracker.landedAtAge;
            if (sinceLand >= 0.0f && sinceLand < LAND_SQUASH_TICKS) {
                float k = 1.0f - (sinceLand / LAND_SQUASH_TICKS); // decays back to idle
                sx *= 1.0f + 0.18f * k;
                sy *= 1.0f - 0.22f * k;
                sz *= 1.0f + 0.18f * k;
            }
        }

        // Outer translucency scales with RaceVisualState#slimeTranslucency (0.72 default for slime).
        float alphaScale = Math.max(0.0f, Math.min(1.0f, state.slimeTranslucency() / 0.72f));
        int outer = withAlphaScale(SLIME_OUTER, alphaScale);
        int core = SLIME_CORE;

        // v0.2.0 shader draw-order fix: draw the opaque inner core FIRST with a cutout (depth-writing)
        // RenderType, then the translucent outer gel. Iris/Sodium shaders keep submission order for
        // translucent geometry, so drawing the gel first (rc5) could invert depth sorting.
        VertexConsumer coreSolid = buffers.getBuffer(RenderType.entityCutoutNoCull(SLIME_TEXTURE));
        pose.pushPose();
        // Anchor squash-and-stretch at the feet (y = 24 px = 1.5 blocks down in model space).
        pose.translate(0.0f, 1.5f, 0.0f);
        pose.scale(sx, sy, sz);
        pose.translate(0.0f, -1.5f, 0.0f);
        slimeCore.render(pose, coreSolid, light, overlay, core | 0xFF000000);
        VertexConsumer gel = buffers.getBuffer(RenderType.entityTranslucent(SLIME_TEXTURE));
        slimeOuterBase.render(pose, gel, light, overlay, outer);
        slimeOuterCap.render(pose, gel, light, overlay, outer);
        pose.popPose();

        if (LANDINGS.size() > 256) LANDINGS.clear();
    }

    private static void renderHeadPiece(PoseStack pose, ModelPart head, VertexConsumer vc, int light, int overlay,
                                        ModelPart piece, float x, float y, float z,
                                        float xRot, float yRot, float zRot, int color) {
        pose.pushPose();
        head.translateAndRotate(pose);
        pose.translate(x / 16.0f, y / 16.0f, z / 16.0f);
        piece.setRotation(xRot, yRot, zRot);
        piece.render(pose, vc, light, overlay, color);
        pose.popPose();
    }

    private void renderHorn(PoseStack pose, ModelPart head, VertexConsumer vc, int light, int overlay, ModelPart horn, float x) {
        pose.pushPose();
        head.translateAndRotate(pose);
        pose.translate(x / 16.0f, -7.2f / 16.0f, -2.8f / 16.0f);
        horn.resetPose();
        // Obsidian root + mid, crimson tip accent.
        ModelPart mid = horn.getChild("mid");
        ModelPart tip = mid.getChild("tip");
        tip.visible = false;
        horn.render(pose, vc, light, overlay, HORN_OBSIDIAN);
        tip.visible = true;
        pose.pushPose();
        horn.translateAndRotate(pose);
        mid.translateAndRotate(pose);
        tip.render(pose, vc, light, overlay, HORN_CRIMSON);
        pose.popPose();
        pose.popPose();
    }

    private void renderTail(PoseStack pose, ModelPart body, VertexConsumer vc, int light, int overlay, float ageInTicks) {
        ModelPart seg0 = tailRoot;
        ModelPart seg1 = seg0.getChild("seg1");
        ModelPart seg2 = seg1.getChild("seg2");
        float t = ageInTicks;
        seg0.setRotation(-0.35f, 0.22f * (float) Math.sin(t * 0.08f + 0 * 0.65f), 0.0f);
        seg1.setRotation(0.10f, 0.22f * (float) Math.sin(t * 0.08f + 1 * 0.65f), 0.0f);
        seg2.setRotation(0.10f, 0.22f * (float) Math.sin(t * 0.08f + 2 * 0.65f), 0.0f);

        pose.pushPose();
        body.translateAndRotate(pose);
        pose.translate(0.0f, 11.0f / 16.0f, 2.0f / 16.0f);
        seg2.visible = false;
        seg0.render(pose, vc, light, overlay, TAIL_BASE);
        seg2.visible = true;
        pose.pushPose();
        seg0.translateAndRotate(pose);
        seg1.translateAndRotate(pose);
        seg2.render(pose, vc, light, overlay, TAIL_TIP);
        pose.popPose();
        pose.popPose();
    }

    private static int withAlphaScale(int argb, float scale) {
        int a = Math.round(((argb >>> 24) & 0xFF) * scale);
        return (a << 24) | (argb & 0x00FFFFFF);
    }
}
