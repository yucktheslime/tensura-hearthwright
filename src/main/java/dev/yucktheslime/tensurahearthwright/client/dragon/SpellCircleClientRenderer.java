package dev.yucktheslime.tensurahearthwright.client.dragon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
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

            Entity caster = d.entityId() >= 0 ? mc.level.getEntity(d.entityId()) : null;
            String element = element(caster, d.element());
            ResourceLocation baseTex = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/circle_" + element + ".png");
            ResourceLocation glowTex = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/circle_" + element + "_glow.png");

            float radius = Math.max(0.5f, d.radius() * scaleAnim);
            int alpha = Math.max(10, Math.min(255, (int) (fade * 235)));

            poseStack.pushPose();
            if (SpellCircleRenderData.ANCHOR_SPELL_FRONT.equals(d.anchorMode()) && caster instanceof LivingEntity who) {
                Vec3 at = front(who, partialTick);
                poseStack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, who.yBodyRotO, who.yBodyRot)));
                float pitch = who instanceof TrueDragonEntity dragon && !dragon.isHumanoidForm() ? dragon.tilt().pitch(partialTick) : 0f;
                poseStack.mulPose(Axis.XP.rotationDegrees(90f + pitch));
                seal(poseStack, buffers, baseTex, glowTex, radius, alpha, elapsed);
                poseStack.translate(0, radius * 0.45, 0); // a smaller one further out, turning the other way
                seal(poseStack, buffers, baseTex, glowTex, radius * 0.6f, alpha, -elapsed);
            } else {
                poseStack.translate(ax - cam.x, ay - cam.y, az - cam.z);
                seal(poseStack, buffers, baseTex, glowTex, radius, alpha, elapsed);
            }
            poseStack.popPose();
        }
        buffers.endBatch();
    }

    /** Which of the circles belongs to it. Our elemental dragons have their own. */
    private static String element(Entity caster, String sent) {
        if (!(caster instanceof TrueDragonEntity dragon)) return sent;
        String kind = dragon.getSpecies();
        return kind.startsWith("elemental_") ? kind.substring("elemental_".length()) : sent;
    }

    private static Vec3 front(LivingEntity who, float partial) {
        double yaw = Math.toRadians(who.yBodyRot);
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), moved = who.getPosition(partial).subtract(who.position());
        if (who instanceof TrueDragonEntity dragon && !dragon.isHumanoidForm()) return dragon.mouth().add(moved).add(ahead.scale(0.9 * dragon.getVisualScale()));
        return who.position().add(moved).add(ahead.scale(0.95)).add(0, who.getBbHeight() * 0.68, 0);
    }

    /**
     * The four pieces of a circle picture lie next to each other: the ring with the runes, the inner star, the sign of the element and the broken
     * outer ring. They belong inside each other, each turning its own way; the sign stands still.
     */
    private static void seal(PoseStack pose, MultiBufferSource.BufferSource buffers, ResourceLocation base, ResourceLocation glow, float radius, int alpha, long time) {
        float[] spin = {time * 0.05f, -time * 0.09f, 0f, -time * 0.03f};
        for (int layer = 0; layer < 2; layer++) {
            VertexConsumer vc = buffers.getBuffer(layer == 0 ? RenderType.entityTranslucentEmissive(base) : RenderType.eyes(glow));
            for (int piece = 0; piece < 4; piece++) {
                pose.pushPose();
                pose.translate(0, layer * 0.03 + piece * 0.012, 0);
                pose.mulPose(Axis.YP.rotationDegrees(spin[piece] % 360f));
                drawPiece(pose, vc, radius, alpha, (piece % 2) * 0.5f, (piece / 2) * 0.5f);
                pose.popPose();
            }
        }
    }

    /** One quarter of the picture, seen from both sides. */
    private static void drawPiece(PoseStack poseStack, VertexConsumer vc, float r, int alpha, float u, float v) {
        Matrix4f m = poseStack.last().pose();
        float[][] c = {{-r, -r, u, v}, {-r, r, u, v + 0.5f}, {r, r, u + 0.5f, v + 0.5f}, {r, -r, u + 0.5f, v}};
        for (int side = 0; side < 2; side++) for (int i = 0; i < 4; i++) {
            float[] p = c[side == 0 ? i : 3 - i];
            vc.addVertex(m, p[0], 0f, p[1]).setColor(255, 255, 255, alpha).setUv(p[2], p[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, side == 0 ? 1f : -1f, 0f);
        }
    }
}
