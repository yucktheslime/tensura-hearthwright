package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.boss.SpellCircleRenderData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Strictly client-only renderer for the 8 Tensura-inspired elemental magic circles
 * (textures/vfx/circle_<element>.png + circle_<element>_glow.png), counter-rotating inner/outer layers
 * at MOUTH_BREATH, BODY_ULTIMATE, GROUND_TRANSFORM, and HAND_CAST anchors.
 */
public final class SpellCircleClientRenderer {
    private static final class ActiveCue {
        final SpellCircleRenderData data;
        final long startMs;
        final ClientLevel level;
        final long startTick;

        ActiveCue(SpellCircleRenderData data, long startMs, ClientLevel level) {
            this.data = data;
            this.startMs = startMs;
            this.level = level;
            this.startTick = level == null ? 0 : level.getGameTime();
        }
    }

    private static final Map<Integer, ActiveCue> ACTIVE_CUES = new ConcurrentHashMap<>();

    private SpellCircleClientRenderer() {}

    public static void acceptCue(SpellCircleRenderData cue) {
        if (cue == null) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        // One live transformation cue for each actual entity. Reverse requests replace the old
        // seal instead of stacking effects. Other combat and ground-transform uses are untouched.
        if (cue.isDragonTransformation() && cue.entityId() >= 0) {
            ACTIVE_CUES.entrySet().removeIf(entry -> entry.getValue().data.isDragonTransformation()
                && entry.getValue().data.entityId() == cue.entityId());
        }
        ACTIVE_CUES.put(cue.cueId(), new ActiveCue(cue, System.currentTimeMillis(), level));
    }

    public static int activeCueCount() {
        return ACTIVE_CUES.size();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (ACTIVE_CUES.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ACTIVE_CUES.clear(); return; }

        long now = System.currentTimeMillis();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int detailedTransforms = 0;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        Iterator<Map.Entry<Integer, ActiveCue>> it = ACTIVE_CUES.entrySet().iterator();
        while (it.hasNext()) {
            ActiveCue active = it.next().getValue();
            SpellCircleRenderData d = active.data;
            if (active.level != mc.level) { it.remove(); continue; }

            if (d.isDragonTransformation()) {
                // Game-tick clock continues across FPS changes and obeys pause. Coordinates follow
                // the same entity regardless of the actual human/dragon hitbox size.
                float age = (float)(mc.level.getGameTime() - active.startTick) + partialTick;
                if (age < 0 || age >= d.totalTicks()) { it.remove(); continue; }
                Entity ent = d.entityId() >= 0 ? mc.level.getEntity(d.entityId()) : null;
                if (ent == null || !ent.isAlive()) { it.remove(); continue; }
                Vec3 anchor = ent.getPosition(partialTick);
                double distance = anchor.distanceToSqr(cam);
                if (distance > 104 * 104) continue;
                boolean details = distance <= 48 * 48 && detailedTransforms < 8;
                if (details) detailedTransforms++;
                poseStack.pushPose();
                try {
                    poseStack.translate(anchor.x - cam.x, anchor.y - cam.y + .10, anchor.z - cam.z);
                    var frame = DragonTransformVfxTiming.sample(age * DragonTransformVfxTiming.TOTAL_TICKS / d.totalTicks(),
                        d.transformsToHumanoid());
                    DragonTransformSpellVfx.render(poseStack, buffers, event.getCamera(), DragonSigil.key(ent, d.element()), d.radius(), frame, details);
                } finally { poseStack.popPose(); }
                continue;
            }

            long totalMs = Math.max(250L, d.totalTicks() * 50L);
            long elapsed = now - active.startMs;
            if (elapsed >= totalMs) {
                it.remove();
                continue;
            }

            float progress = (float) elapsed / (float) totalMs;
            float fade = progress < 0.15f ? (progress / 0.15f)
                       : (progress > 0.85f ? ((1.0f - progress) / 0.15f) : 1.0f);
            float scaleAnim = Math.min(1.0f, progress * 3.5f);

            double ax = d.x();
            double ay = d.y();
            double az = d.z();
            if (d.entityId() >= 0) {
                Entity ent = mc.level.getEntity(d.entityId());
                if (ent != null) {
                    ax = ent.getX();
                    ay = ent.getY() + (SpellCircleRenderData.ANCHOR_MOUTH_BREATH.equals(d.anchorMode())
                        ? ent.getBbHeight() * 0.72
                        : (SpellCircleRenderData.ANCHOR_BODY_ULTIMATE.equals(d.anchorMode()) ? ent.getBbHeight() * 0.5 : 0.12));
                    az = ent.getZ();
                }
            }

            ResourceLocation baseTex = ResourceLocation.fromNamespaceAndPath(
                TensuraHearthwrightMod.MOD_ID, "textures/vfx/circle_" + d.element() + ".png"
            );
            ResourceLocation glowTex = ResourceLocation.fromNamespaceAndPath(
                TensuraHearthwrightMod.MOD_ID, "textures/vfx/circle_" + d.element() + "_glow.png"
            );

            float radius = Math.max(0.5f, d.radius() * scaleAnim);
            float spinOuter = (elapsed * 0.06f) % 360.0f;
            float spinInner = (-elapsed * 0.11f) % 360.0f;
            int alpha = Math.max(10, Math.min(255, (int) (fade * 235)));

            poseStack.pushPose();
            poseStack.translate(ax - cam.x, ay - cam.y, az - cam.z);

            // Outer rune ring
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(spinOuter));
            drawQuad(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(baseTex)), radius, alpha);
            poseStack.popPose();

            // Counter-rotating emissive inner sigil
            poseStack.pushPose();
            poseStack.translate(0.0, 0.03, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(spinInner));
            drawQuad(poseStack, buffers.getBuffer(RenderType.eyes(glowTex)), radius * 0.88f, alpha);
            poseStack.popPose();

            poseStack.popPose();
        }
        buffers.endBatch();
    }

    private static void drawQuad(PoseStack poseStack, VertexConsumer vc, float r, int alpha) {
        Matrix4f m = poseStack.last().pose();
        vc.addVertex(m, -r, 0f, -r).setColor(255, 255, 255, alpha).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m, -r, 0f,  r).setColor(255, 255, 255, alpha).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m,  r, 0f,  r).setColor(255, 255, 255, alpha).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(m,  r, 0f, -r).setColor(255, 255, 255, alpha).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}
