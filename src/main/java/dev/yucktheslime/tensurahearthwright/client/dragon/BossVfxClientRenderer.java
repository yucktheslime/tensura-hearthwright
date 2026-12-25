package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossCombatVfxData;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonBreathAnchor;
import dev.yucktheslime.tensurahearthwright.modules.boss.NativeVfxPaletteResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Strictly client-only renderer for the 5 Boss Combat VFX assets
 * (breath_beam, roar_shockwave, ground_fissure, elemental_spire, chaos_rift).
 *
 * v0.4.2 Volumetric Breath Beam Rebuild:
 * - Strict 3-layer inside-out closed 3D volumetric surface-of-revolution shells (ZERO crossed quads):
 *   1. Solid opaque Inner Core (NO_TRANSPARENCY, DEPTH_WRITE ON, CULL ON, FULL_BRIGHT) for solid anime density.
 *   2. Translucent Mid Plasma Shell (TRANSLUCENT_TRANSPARENCY, DEPTH_WRITE OFF, CULL ON, scrolling V streaks, Fresnel rim feathering).
 *   3. Additive Outer Halo Cone (ADDITIVE_TRANSPARENCY, DEPTH_WRITE OFF, CULL ON, CPU Fresnel pow(ndotv, 1.6)).
 * - Smooth hemispherical muzzle dome aligned right in front of the open dragon jaws rounding into a continuous half-cylinder/cone.
 * - Extended soft axial fade to alpha 0 over the final 40% of the beam (zero hard geometric far tip).
 * - Layered counter-rotating glowing arcane magic circle on the ground beneath the caster's feet.
 */
public final class BossVfxClientRenderer {
    private static final double MAX_RENDER_DIST_SQ = 128.0 * 128.0;
    private static final int RADIAL_SEGMENTS = 24;
    private static final float[] RADIAL_COS = new float[RADIAL_SEGMENTS + 1];
    private static final float[] RADIAL_SIN = new float[RADIAL_SEGMENTS + 1];
    static {
        for (int i = 0; i <= RADIAL_SEGMENTS; i++) {
            double angle = (i * 2.0 * Math.PI) / RADIAL_SEGMENTS;
            RADIAL_COS[i] = (float)Math.cos(angle);
            RADIAL_SIN[i] = (float)Math.sin(angle);
        }
    }
    private static final float MUZZLE_FORWARD_OFFSET = 0.40f;
    /** DragonBreathAnchor dragon-form forward distance (blocks per unit visual scale). */
    private static final double DRAGON_ANCHOR_FORWARD = DragonBreathAnchor.DRAGON_MOUTH_FORWARD;
    /** Gap between the snout tip and the muzzle dome start, in blocks per unit visual scale. */
    private static final double SNOUT_FRONT_GAP = 0.08;

    /**
     * Per-species snout geometry measured from the .geo.json models in the steady breath pose
     * (neck/head at idle rest, jaw open +40 deg JSON), in model blocks (pre visual scale):
     * [0] forward distance from the entity centre to the snout tip, [1] height of the open-mouth
     * centre (midway between the upper snout underside and the lowered jaw tip).
     */
    private static float[] snoutProfile(String species) {
        // v0.6.7 rigs share one skeleton, so every species has the same mouth position in breath_loop.
        return new float[] {(float) DragonBreathAnchor.DRAGON_MOUTH_FORWARD, (float) DragonBreathAnchor.DRAGON_MOUTH_HEIGHT};
    }

    private static final ResourceLocation PLASMA_STREAK_TEX = ResourceLocation.fromNamespaceAndPath(
        TensuraHearthwrightMod.MOD_ID, "textures/vfx/breath_plasma_streak.png"
    );
    private static final ResourceLocation RADIAL_GLOW_TEX = ResourceLocation.fromNamespaceAndPath(
        TensuraHearthwrightMod.MOD_ID, "textures/vfx/breath_radial_glow.png"
    );
    private static final ResourceLocation MAGIC_CIRCLE_TEX = ResourceLocation.fromNamespaceAndPath(
        TensuraHearthwrightMod.MOD_ID, "textures/vfx/magic_circle.png"
    );

    private static final RenderType SOLID_CORE_TYPE = RenderType.create(
        "hw_breath_solid_core",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(PLASMA_STREAK_TEX, true, false))
            .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private static final RenderType MID_PLASMA_TYPE = RenderType.create(
        "hw_breath_mid_plasma",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(PLASMA_STREAK_TEX, true, false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private static final RenderType OUTER_HALO_TYPE = RenderType.create(
        "hw_breath_outer_halo",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(PLASMA_STREAK_TEX, true, false))
            .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private static final RenderType MUZZLE_RADIAL_GLOW_TYPE = RenderType.create(
        "hw_breath_muzzle_glow",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        256,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(RADIAL_GLOW_TEX, true, false))
            .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private static final RenderType MAGIC_CIRCLE_TRANSLUCENT_TYPE = RenderType.create(
        "hw_magic_circle_base",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        512,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(MAGIC_CIRCLE_TEX, true, false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private static final RenderType MAGIC_CIRCLE_ADDITIVE_TYPE = RenderType.create(
        "hw_magic_circle_glow",
        DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        512,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
            .setTextureState(new RenderStateShard.TextureStateShard(MAGIC_CIRCLE_TEX, true, false))
            .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false)
    );

    private record ElementPalette(int coreRgb, int midRgb, int haloRgb, int circleRgb) {}

    private static ElementPalette paletteFor(String elementId) {
        String e = BossCombatVfxData.canonicalElement(elementId);
        return switch (e) {
            case "sky"       -> new ElementPalette(0xF4FBFF, 0x36C8FF, 0x0E72FF, 0x4DD2FF);
            case "storm"     -> new ElementPalette(0xF5F8FF, 0x63A4FF, 0x3B48FF, 0x7DB8FF);
            case "frost"     -> new ElementPalette(0xF5FEFF, 0x7CE8FF, 0x2698E6, 0x9CF2FF);
            case "scorch"    -> new ElementPalette(0xFFF9E8, 0xFF7A1A, 0xE02414, 0xFF9D2E);
            case "wind"      -> new ElementPalette(0xF2FFF8, 0x4CE8A0, 0x16A36B, 0x66F2B4);
            case "earth"     -> new ElementPalette(0xFFFBE8, 0xE5A93B, 0x9E5D1A, 0xF2C057);
            case "chaos"     -> new ElementPalette(0xFFF0FF, 0xC938FF, 0x6E12CC, 0xDF66FF);
            default          -> new ElementPalette(0xF8FAFF, 0x5CE1E6, 0x6D5DF6, 0x7AE6FF);
        };
    }

    private static final class ActiveVfx {
        final BossCombatVfxData data;
        final long startMs;

        ActiveVfx(BossCombatVfxData data, long startMs) {
            this.data = data;
            this.startMs = startMs;
        }
    }

    private static final Map<Integer, ActiveVfx> ACTIVE = new ConcurrentHashMap<>();

    private BossVfxClientRenderer() {}

    public static void acceptVfx(BossCombatVfxData data) {
        if (data == null || ACTIVE.containsKey(data.vfxId())) return;
        // Replace any prior BREATH_BEAM for the same caster so charge -> sustain -> release never double-overlap!
        if (BossCombatVfxData.EffectType.fromId(data.effectId()) == BossCombatVfxData.EffectType.BREATH_BEAM
                && data.casterEntityId() >= 0) {
            ACTIVE.entrySet().removeIf(entry -> {
                BossCombatVfxData prev = entry.getValue().data;
                return prev.casterEntityId() == data.casterEntityId()
                    && BossCombatVfxData.EffectType.fromId(prev.effectId()) == BossCombatVfxData.EffectType.BREATH_BEAM;
            });
        }
        if (ACTIVE.putIfAbsent(data.vfxId(), new ActiveVfx(data, System.currentTimeMillis())) != null) return;
        // The native particle bridge is not a second breath renderer.
        if (BossCombatVfxData.EffectType.fromId(data.effectId()) != BossCombatVfxData.EffectType.BREATH_BEAM) {
            NativeSpellVfxClientBridge.spawnCoordinatedVfx(data);
        }
    }

    public static int activeVfxCount() {
        return ACTIVE.size();
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (ACTIVE.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long now = System.currentTimeMillis();
        Vec3 cam = event.getCamera().getPosition();
        Quaternionf camRot = event.getCamera().rotation();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        Iterator<Map.Entry<Integer, ActiveVfx>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveVfx active = it.next().getValue();
            BossCombatVfxData d = active.data;
            long totalMs = Math.max(250L, d.durationTicks() * 50L);
            long elapsed = now - active.startMs;
            if (elapsed >= totalMs) {
                it.remove();
                continue;
            }

            double wx = d.x();
            double wy = d.y();
            double wz = d.z();
            float yaw = d.yawDeg();
            float pitch = d.pitchDeg();
            BossCombatVfxData.EffectType type = BossCombatVfxData.EffectType.fromId(d.effectId());

            double groundX = wx;
            double groundY = wy - 2.0;
            double groundZ = wz;
            boolean humanoid = false;
            float visualScale = 1.0f;
            boolean hasCasterGround = false;

            if (type == BossCombatVfxData.EffectType.BREATH_BEAM && d.casterEntityId() >= 0) {
                Entity caster = mc.level.getEntity(d.casterEntityId());
                if (caster != null && caster.isAlive()) {
                    humanoid = caster instanceof TrueDragonEntity td && td.isHumanoidForm();
                    visualScale = caster instanceof TrueDragonEntity td ? td.getVisualScale() : 1.0f;
                    var pose = DragonBreathAnchor.computeAnchor(
                        caster.position(), caster.getEyeHeight(), caster instanceof TrueDragonEntity td && !humanoid ? td.yBodyRot : caster.getYHeadRot(),
                        caster.getXRot(), humanoid, visualScale, caster instanceof TrueDragonEntity
                    );
                    wx = pose.origin().x;
                    wz = pose.origin().z;
                    if (humanoid) {
                        wy = pose.origin().y;
                    } else if (caster instanceof TrueDragonEntity tds) {
                        // TH-48: the breath pose now holds the head/neck steady at the idle rest pose with the
                        // jaw wide open, so place the volumetric muzzle (beam-local z = MUZZLE_FORWARD_OFFSET)
                        // just in front of this species' snout tip, centred on the open mouth gap.
                        float sc = Math.max(0.3f, visualScale);
                        float[] snout = snoutProfile(tds.getSpecies());
                        double desiredStartFwd = snout[0] * sc + SNOUT_FRONT_GAP * sc;
                        double extraFwd = desiredStartFwd - DRAGON_ANCHOR_FORWARD * sc - MUZZLE_FORWARD_OFFSET;
                        Vec3 dir = pose.direction();
                        wx += dir.x * extraFwd;
                        wz += dir.z * extraFwd;
                        wy = caster.getY() + snout[1] * sc + dir.y * extraFwd;
                    } else {
                        wy = pose.origin().y;
                    }
                    yaw = pose.yawDeg();
                    pitch = pose.pitchDeg();
                    groundX = caster.getX();
                    groundY = caster.getY() + 0.06;
                    groundZ = caster.getZ();
                    hasCasterGround = true;
                }
            }

            double distSq = cam.distanceToSqr(wx, wy, wz);
            if (distSq > MAX_RENDER_DIST_SQ) continue;

            float progress = Math.min(1.0f, Math.max(0.0f, (float) elapsed / (float) totalMs));
            float timeSec = (now % 600_000L) * 0.001f;

            float env;
            if (progress < 0.18f) {
                float u = progress / 0.18f;
                env = u * u * (3.0f - 2.0f * u);
            } else if (progress > 0.78f) {
                float u = (1.0f - progress) / 0.22f;
                env = u * u * (3.0f - 2.0f * u);
            } else {
                env = 1.0f;
            }
            float alpha = Math.max(0.05f, Math.min(0.95f, env * 0.9f));

            if (type == BossCombatVfxData.EffectType.BREATH_BEAM) {
                ElementPalette pal = paletteFor(d.elementId());
                String ph = d.phaseId() != null ? d.phaseId() : "sustain";
                boolean isCharge = ph.contains("charge");
                boolean isRelease = ph.contains("release");
                boolean isFocused = ph.contains("focused");
                boolean isStardust = ph.contains("stardust");

                // 1. Glowing layered arcane magic circle on the ground beneath the caster's feet
                if (hasCasterGround && isCharge && SuperPatchConfig.DRAGON_SPELL_CIRCLES_ENABLED.get()) {
                    float circleRadius = humanoid
                        ? (2.0f * Math.max(0.85f, visualScale))
                        : ((isStardust ? 5.2f : 4.4f) * Math.max(0.85f, visualScale));
                    drawGroundMagicCircle(poseStack, buffers, cam, groundX, groundY, groundZ,
                        circleRadius, pal, timeSec, progress, isCharge, isRelease);
                }

                // 2. True 3D volumetric cone + hemispherical-to-half-cylinder muzzle volume
                float lenBase = isStardust ? 21.0f : (isFocused ? 18.0f : 16.0f);
                float fullLen = Math.max(7.5f, lenBase * (0.72f + 0.28f * d.scaleZ()));
                float coreRadiusBase = isFocused ? 0.44f : (isStardust ? 0.80f : 0.66f);
                float fullCoreR = Math.max(0.30f, coreRadiusBase * Math.min(1.5f, 0.55f + 0.45f * d.scaleX()));

                Vector3f camLocal = worldToBeamLocal(cam.x - wx, cam.y - wy, cam.z - wz, yaw, pitch);

                poseStack.pushPose();
                poseStack.translate(wx - cam.x, wy - cam.y, wz - cam.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

                drawVolumetricBreathBeam(poseStack, buffers, pal, camLocal, camRot, yaw, pitch,
                    fullLen, fullCoreR, timeSec, progress, isCharge, isRelease, isFocused, isStardust);

                poseStack.popPose();
                continue;
            }

            ResourceLocation baseTex = ResourceLocation.fromNamespaceAndPath(
                TensuraHearthwrightMod.MOD_ID, NativeVfxPaletteResolver.baseTexturePath(d.effectId(), d.elementId())
            );
            ResourceLocation glowTex = ResourceLocation.fromNamespaceAndPath(
                TensuraHearthwrightMod.MOD_ID, NativeVfxPaletteResolver.glowTexturePath(d.effectId(), d.elementId())
            );

            poseStack.pushPose();
            poseStack.translate(wx - cam.x, wy - cam.y, wz - cam.z);

            switch (type) {
                case ROAR_SHOCKWAVE -> {
                    float radius = Math.max(2.0f, d.scaleX() * 2.4f) * (0.2f + 0.95f * progress);
                    float h = Math.max(1.2f, d.scaleY() * 1.4f) * env;
                    poseStack.mulPose(Axis.YP.rotationDegrees(progress * 180.0f));
                    drawRingAndDome(poseStack, buffers, baseTex, glowTex, radius, h, alpha);
                }
                case GROUND_FISSURE -> {
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                    float w = Math.max(1.8f, d.scaleX() * 1.6f) * env;
                    float l = Math.max(4.0f, d.scaleZ() * 2.5f) * (0.3f + 0.7f * env);
                    drawGroundPlane(poseStack, buffers, baseTex, glowTex, w, l, alpha);
                }
                case ELEMENTAL_SPIRE -> {
                    float h = Math.max(3.2f, d.scaleY() * 2.8f) * env;
                    float r = Math.max(0.9f, d.scaleX() * 0.9f) * (0.5f + 0.5f * env);
                    poseStack.mulPose(Axis.YP.rotationDegrees(progress * 270.0f));
                    drawVerticalSpire(poseStack, buffers, baseTex, glowTex, r, h, alpha);
                }
                case CHAOS_RIFT -> {
                    float r = Math.max(2.2f, d.scaleX() * 1.8f) * env;
                    poseStack.translate(0.0, 1.8, 0.0);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + progress * 240.0f));
                    drawRiftDiscs(poseStack, buffers, baseTex, glowTex, r, alpha);
                }
                default -> {}
            }

            poseStack.popPose();
        }
        buffers.endBatch();
    }

    private static Vector3f worldToBeamLocal(double dx, double dy, double dz, float yawDeg, float pitchDeg) {
        Vector3f v = new Vector3f((float) dx, (float) dy, (float) dz);
        v.rotateY((float) Math.toRadians(yawDeg));
        v.rotateX((float) Math.toRadians(-pitchDeg));
        return v;
    }

    private static void drawGroundMagicCircle(PoseStack ps, MultiBufferSource.BufferSource buffers,
                                              Vec3 cam, double gx, double gy, double gz,
                                              float baseRadius, ElementPalette pal,
                                              float timeSec, float progress,
                                              boolean isCharge, boolean isRelease) {
        float scaleAnim;
        float alphaAnim;
        if (isCharge) {
            float u = smoothstep(Math.min(1.0f, progress * 1.25f));
            scaleAnim = 0.40f + 0.60f * u;
            alphaAnim = 0.30f + 0.65f * u;
        } else if (isRelease) {
            float u = 1.0f - smoothstep(progress);
            scaleAnim = 1.0f + 0.06f * progress;
            alphaAnim = Math.max(0.0f, u * 0.90f);
        } else {
            scaleAnim = 1.0f + 0.02f * (float) Math.sin(timeSec * 6.5f);
            alphaAnim = 0.92f;
        }
        if (alphaAnim <= 0.01f) return;

        float rOuter = baseRadius * scaleAnim;
        float rInner = rOuter * 0.72f;
        float spinOuter = (timeSec * 28.0f) % 360.0f;
        float spinInner = (-timeSec * 48.0f) % 360.0f;

        int cr = (pal.circleRgb >> 16) & 0xFF;
        int cg = (pal.circleRgb >> 8) & 0xFF;
        int cb = pal.circleRgb & 0xFF;

        int hr = (pal.haloRgb >> 16) & 0xFF;
        int hg = (pal.haloRgb >> 8) & 0xFF;
        int hb = pal.haloRgb & 0xFF;

        ps.pushPose();
        ps.translate(gx - cam.x, gy - cam.y, gz - cam.z);

        // Layer A: Crisp outer translucent arcane rune ring
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(spinOuter));
        VertexConsumer baseVc = buffers.getBuffer(MAGIC_CIRCLE_TRANSLUCENT_TYPE);
        addHorizontalCircleQuad(baseVc, ps.last().pose(), rOuter, 0.0f, cr, cg, cb, clampByte(alphaAnim * 0.88f));
        ps.popPose();
        buffers.endBatch(MAGIC_CIRCLE_TRANSLUCENT_TYPE);

        // Layer B: Counter-rotating additive inner rune sigil (richly tinted so runes stay razor-sharp, never washed out)
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(spinInner));
        VertexConsumer glowVc = buffers.getBuffer(MAGIC_CIRCLE_ADDITIVE_TYPE);
        addHorizontalCircleQuad(glowVc, ps.last().pose(), rOuter * 1.03f, 0.015f, hr, hg, hb, clampByte(alphaAnim * 0.42f));
        addHorizontalCircleQuad(glowVc, ps.last().pose(), rInner, 0.03f, cr, cg, cb, clampByte(alphaAnim * 0.52f));
        ps.popPose();
        buffers.endBatch(MAGIC_CIRCLE_ADDITIVE_TYPE);

        ps.popPose();
    }

    private static void addHorizontalCircleQuad(VertexConsumer vc, Matrix4f m, float r, float y,
                                                int cr, int cg, int cb, int a) {
        vc.addVertex(m, -r, y, -r).setColor(cr, cg, cb, a).setUv(0f, 0f).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, -r, y,  r).setColor(cr, cg, cb, a).setUv(0f, 1f).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m,  r, y,  r).setColor(cr, cg, cb, a).setUv(1f, 1f).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m,  r, y, -r).setColor(cr, cg, cb, a).setUv(1f, 0f).setLight(LightTexture.FULL_BRIGHT);
    }

    private static void drawVolumetricBreathBeam(PoseStack ps, MultiBufferSource.BufferSource buffers,
                                                 ElementPalette pal, Vector3f camLocal,
                                                 Quaternionf camRot, float yawDeg, float pitchDeg,
                                                 float fullLen, float fullCoreR,
                                                 float timeSec, float progress,
                                                 boolean isCharge, boolean isRelease,
                                                 boolean isFocused, boolean isStardust) {
        float beamLen;
        float coreScale;
        float plasmaScale;
        float haloScale;
        float plasmaAlpha;
        float haloAlpha;
        float muzzleGlowAlpha;

        if (isCharge) {
            float u = smoothstep(progress);
            float pulse = 1.0f + 0.08f * (float) Math.sin(timeSec * 22.0f);
            beamLen = Math.max(1.5f, fullLen * (0.10f + 0.18f * u));
            coreScale = (0.35f + 0.35f * u) * pulse;
            plasmaScale = (0.45f + 0.35f * u) * pulse;
            haloScale = (0.55f + 0.38f * u) * pulse;
            plasmaAlpha = 0.35f + 0.35f * u;
            haloAlpha = 0.22f + 0.16f * u;
            muzzleGlowAlpha = 0.28f + 0.30f * u;
        } else if (isRelease) {
            float u = 1.0f - smoothstep(progress);
            beamLen = Math.max(2.2f, fullLen * (0.60f + 0.40f * u));
            coreScale = (float) Math.pow(Math.max(0.0f, u), 1.40);
            plasmaScale = 0.72f + 0.35f * (1.0f - u);
            haloScale = 0.90f + 0.38f * (1.0f - u);
            plasmaAlpha = Math.max(0.0f, 0.70f * u);
            haloAlpha = Math.max(0.0f, 0.34f * u);
            muzzleGlowAlpha = Math.max(0.0f, 0.46f * u);
        } else {
            float ignite = progress < 0.10f ? smoothstep(progress / 0.10f) : 1.0f;
            float pulse = 1.0f + 0.03f * (float) Math.sin(timeSec * 24.0f);
            beamLen = fullLen * (0.38f + 0.62f * ignite);
            coreScale = (0.68f + 0.32f * ignite) * pulse;
            plasmaScale = (0.76f + 0.24f * ignite) * pulse;
            haloScale = (0.82f + 0.18f * ignite) * pulse;
            plasmaAlpha = 0.74f;
            haloAlpha = 0.36f;
            muzzleGlowAlpha = 0.48f;
        }

        float flareRatio = isFocused ? 1.35f : (isStardust ? 2.40f : 2.10f);
        float zStart = MUZZLE_FORWARD_OFFSET;

        // Layer 1: SOLID OPAQUE INNER CORE (NO_TRANSPARENCY, DEPTH_WRITE ON, CULL ON, FULL_BRIGHT)
        if (coreScale > 0.06f) {
            float rMuzzleCore = fullCoreR * 0.50f * coreScale;
            float rBodyEndCore = fullCoreR * (0.70f * flareRatio) * coreScale;
            float coreLen = beamLen * 0.76f; // tapers cleanly to needle point well inside soft plasma tip
            VertexConsumer coreVc = buffers.getBuffer(SOLID_CORE_TYPE);
            drawVolumetricShell(
                coreVc, ps.last().pose(), camLocal,
                zStart, coreLen, rMuzzleCore, rBodyEndCore,
                pal.coreRgb, 1.0f,
                -timeSec * 5.0f, 2.5f,
                true,
                0.0f,
                0.0f
            );
            buffers.endBatch(SOLID_CORE_TYPE);
        }

        // Layer 2: TRANSLUCENT MID PLASMA SHELL (~1.48x core, DEPTH_WRITE OFF, CULL ON, Fresnel rim feathering)
        if (plasmaAlpha > 0.015f) {
            float rMuzzleMid = fullCoreR * 0.74f * plasmaScale;
            float rBodyEndMid = fullCoreR * (1.02f * flareRatio) * plasmaScale;
            VertexConsumer midVc = buffers.getBuffer(MID_PLASMA_TYPE);
            drawVolumetricShell(
                midVc, ps.last().pose(), camLocal,
                zStart - 0.04f, beamLen, rMuzzleMid, rBodyEndMid,
                pal.midRgb, plasmaAlpha,
                -timeSec * 3.8f, 3.2f,
                false,
                1.10f, // silky Fresnel edge falloff -> ZERO hard cylinder silhouette!
                0.0f
            );
            buffers.endBatch(MID_PLASMA_TYPE);
        }

        // Layer 3: ADDITIVE OUTER HALO / GLOW AURA (~2.35x core, DEPTH_WRITE OFF, CULL ON, CPU Fresnel pow(ndotv, 1.6))
        if (haloAlpha > 0.015f) {
            float rMuzzleHalo = fullCoreR * 1.15f * haloScale;
            float rBodyEndHalo = fullCoreR * (1.62f * flareRatio) * haloScale;
            VertexConsumer haloVc = buffers.getBuffer(OUTER_HALO_TYPE);
            drawVolumetricShell(
                haloVc, ps.last().pose(), camLocal,
                zStart - 0.08f, beamLen * 1.10f, rMuzzleHalo, rBodyEndHalo,
                pal.haloRgb, haloAlpha,
                -timeSec * 2.4f, 2.2f,
                false,
                1.60f, // ultra-smooth radial bloom fade to 0 at grazing edge
                0.0f
            );
            buffers.endBatch(OUTER_HALO_TYPE);
        }

        // Layer 4: Compact soft camera-facing additive radial glow right at the jaw tip
        if (muzzleGlowAlpha > 0.02f) {
            float glowR = Math.max(0.42f, fullCoreR * 1.05f * Math.max(0.45f, plasmaScale));
            ps.pushPose();
            ps.translate(0.0, 0.0, zStart + 0.12);
            ps.mulPose(Axis.XP.rotationDegrees(-pitchDeg));
            ps.mulPose(Axis.YP.rotationDegrees(yawDeg));
            ps.mulPose(camRot);
            Matrix4f bm = ps.last().pose();
            int mr = (pal.circleRgb >> 16) & 0xFF;
            int mg = (pal.circleRgb >> 8) & 0xFF;
            int mb = pal.circleRgb & 0xFF;
            int ma = clampByte(muzzleGlowAlpha);
            VertexConsumer glowVc = buffers.getBuffer(MUZZLE_RADIAL_GLOW_TYPE);
            glowVc.addVertex(bm, -glowR, -glowR, 0f).setColor(mr, mg, mb, ma).setUv(0f, 0f).setLight(LightTexture.FULL_BRIGHT);
            glowVc.addVertex(bm,  glowR, -glowR, 0f).setColor(mr, mg, mb, ma).setUv(1f, 0f).setLight(LightTexture.FULL_BRIGHT);
            glowVc.addVertex(bm,  glowR,  glowR, 0f).setColor(mr, mg, mb, ma).setUv(1f, 1f).setLight(LightTexture.FULL_BRIGHT);
            glowVc.addVertex(bm, -glowR,  glowR, 0f).setColor(mr, mg, mb, ma).setUv(0f, 1f).setLight(LightTexture.FULL_BRIGHT);
            buffers.endBatch(MUZZLE_RADIAL_GLOW_TYPE);
            ps.popPose();
        }
    }

    private static void drawVolumetricShell(VertexConsumer vc, Matrix4f pose, Vector3f camLocal,
                                            float zStart, float len,
                                            float rMuzzle, float rFar,
                                            int rgb, float baseAlpha,
                                            float vScroll, float vRepeat,
                                            boolean solidCoreTipTaper,
                                            float fresnelPower, float fresnelFloor) {
        final int domeRings = 6;
        final int bodyRings = 8;
        final int tipRings = 8;
        final int totalRings = domeRings + bodyRings + tipRings; // 22 axial segments -> 23 rings

        float[] zArr = new float[totalRings + 1];
        float[] rArr = new float[totalRings + 1];
        float[] aArr = new float[totalRings + 1];
        float[] vArr = new float[totalRings + 1];
        float[] slopeArr = new float[totalRings + 1];

        float domeLen = Math.min(len * 0.14f, Math.max(0.35f, rMuzzle * 1.10f));
        float tipLen = solidCoreTipTaper
            ? Math.min(len * 0.34f, Math.max(1.8f, len * 0.32f))
            : Math.min(len * 0.44f, Math.max(2.6f, len * 0.40f));
        float bodyLen = Math.max(0.25f, len - domeLen - tipLen);

        int idx = 0;
        // Zone 1: Hemispherical muzzle dome smoothly rounding into half-cylinder/cone
        for (int i = 0; i <= domeRings; i++) {
            float u = (float) i / domeRings;
            double phi = u * (Math.PI * 0.5);
            zArr[idx] = zStart + domeLen * (1.0f - (float) Math.cos(phi));
            rArr[idx] = Math.max(0.002f, rMuzzle * (float) Math.sin(phi));
            aArr[idx] = solidCoreTipTaper ? 1.0f : (0.50f + 0.50f * (float) Math.sin(phi));
            vArr[idx] = vScroll + ((zArr[idx] - zStart) / Math.max(1.0f, len)) * vRepeat;
            idx++;
        }

        // Zone 2: Rounded half-cylinder flaring smoothly into volumetric cone
        float zBodyStart = zStart + domeLen;
        for (int i = 1; i <= bodyRings; i++) {
            float u = (float) i / bodyRings;
            float flare = (float) Math.pow(u, 0.85);
            zArr[idx] = zBodyStart + bodyLen * u;
            rArr[idx] = rMuzzle + (rFar - rMuzzle) * flare;
            aArr[idx] = 1.0f;
            vArr[idx] = vScroll + ((zArr[idx] - zStart) / Math.max(1.0f, len)) * vRepeat;
            idx++;
        }

        // Zone 3: Extended softened far tip (ZERO hard geometric edge!)
        float zTipStart = zBodyStart + bodyLen;
        for (int i = 1; i <= tipRings; i++) {
            float u = (float) i / tipRings;
            zArr[idx] = zTipStart + tipLen * u;
            if (solidCoreTipTaper) {
                // Opaque core tapers smoothly to a needle point inside the translucent plasma
                float taper = (float) Math.cos(u * Math.PI * 0.5);
                rArr[idx] = Math.max(0.002f, rFar * taper * taper);
                aArr[idx] = 1.0f;
            } else {
                // Translucent plasma & additive halo softly expand and dissolve completely to alpha 0
                rArr[idx] = rFar * (1.0f + 0.16f * u);
                float fade = 1.0f - smoothstep(u);
                aArr[idx] = (float) Math.pow(Math.max(0.0f, fade), 2.2);
            }
            vArr[idx] = vScroll + ((zArr[idx] - zStart) / Math.max(1.0f, len)) * vRepeat;
            idx++;
        }

        for (int i = 0; i <= totalRings; i++) {
            int i0 = Math.max(0, i - 1);
            int i1 = Math.min(totalRings, i + 1);
            float dz = Math.max(1e-4f, zArr[i1] - zArr[i0]);
            slopeArr[i] = (rArr[i1] - rArr[i0]) / dz;
        }

        int cr = (rgb >> 16) & 0xFF;
        int cg = (rgb >> 8) & 0xFF;
        int cb = rgb & 0xFF;

        // Adjacent quads share ring vertices. Evaluate the same Fresnel alpha once
        // per vertex, rather than four times, without changing mesh or blending.
        int stride = RADIAL_SEGMENTS + 1;
        int[] alpha = new int[(totalRings + 1) * stride];
        for (int i = 0; i <= totalRings; i++) {
            for (int s = 0; s <= RADIAL_SEGMENTS; s++) {
                float c = RADIAL_COS[s], sine = RADIAL_SIN[s];
                alpha[i * stride + s] = computeVertexAlpha(aArr[i] * baseAlpha,
                    rArr[i] * c, rArr[i] * sine, zArr[i], c, sine, -slopeArr[i],
                    camLocal, fresnelPower, fresnelFloor);
            }
        }

        for (int i = 0; i < totalRings; i++) {
            float z0 = zArr[i], z1 = zArr[i + 1];
            float r0 = rArr[i], r1 = rArr[i + 1];
            float v0 = vArr[i], v1 = vArr[i + 1];

            for (int s = 0; s < RADIAL_SEGMENTS; s++) {
                float u0 = (float) s / RADIAL_SEGMENTS;
                float u1 = (float) (s + 1) / RADIAL_SEGMENTS;

                float c0 = RADIAL_COS[s], s0 = RADIAL_SIN[s];
                float c1 = RADIAL_COS[s + 1], s1 = RADIAL_SIN[s + 1];

                float x00 = r0 * c0, y00 = r0 * s0;
                float x01 = r0 * c1, y01 = r0 * s1;
                float x11 = r1 * c1, y11 = r1 * s1;
                float x10 = r1 * c0, y10 = r1 * s0;

                int a00 = alpha[i * stride + s], a01 = alpha[i * stride + s + 1];
                int a11 = alpha[(i + 1) * stride + s + 1], a10 = alpha[(i + 1) * stride + s];

                vc.addVertex(pose, x00, y00, z0).setColor(cr, cg, cb, a00).setUv(u0, v0).setLight(LightTexture.FULL_BRIGHT);
                vc.addVertex(pose, x01, y01, z0).setColor(cr, cg, cb, a01).setUv(u1, v0).setLight(LightTexture.FULL_BRIGHT);
                vc.addVertex(pose, x11, y11, z1).setColor(cr, cg, cb, a11).setUv(u1, v1).setLight(LightTexture.FULL_BRIGHT);
                vc.addVertex(pose, x10, y10, z1).setColor(cr, cg, cb, a10).setUv(u0, v1).setLight(LightTexture.FULL_BRIGHT);
            }
        }
    }

    private static int computeVertexAlpha(float axialAlpha,
                                          float px, float py, float pz,
                                          float nx, float ny, float nz,
                                          Vector3f camLocal,
                                          float fresnelPower, float fresnelFloor) {
        if (fresnelPower <= 0.0f) {
            return clampByte(axialAlpha);
        }
        float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1e-5f) return clampByte(axialAlpha);
        float invN = 1.0f / nLen;
        float vx = camLocal.x - px;
        float vy = camLocal.y - py;
        float vz = camLocal.z - pz;
        float vLen = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vLen < 1e-5f) return clampByte(axialAlpha);
        float invV = 1.0f / vLen;
        float ndotv = Math.abs((nx * invN) * (vx * invV) + (ny * invN) * (vy * invV) + (nz * invN) * (vz * invV));
        ndotv = Math.max(0.0f, Math.min(1.0f, ndotv));
        float fresnel = fresnelFloor + (1.0f - fresnelFloor) * (float) Math.pow(ndotv, fresnelPower);
        return clampByte(axialAlpha * fresnel);
    }

    private static float smoothstep(float x) {
        float t = Math.max(0.0f, Math.min(1.0f, x));
        return t * t * (3.0f - 2.0f * t);
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, (int) (v * 255.0f)));
    }

    private static void drawRingAndDome(PoseStack ps, MultiBufferSource buffers, ResourceLocation baseTex, ResourceLocation glowTex,
                                        float r, float h, float alpha) {
        // Draw a true annular shockwave, not two opaque square quads across the dragon.
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(pass == 0 ? baseTex : glowTex));
            Matrix4f m = ps.last().pose();
            int a = clampByte(alpha * (pass == 0 ? 1f : 0.8f));
            drawShockwaveBand(vc, m, r * 0.68f, r, 0.12f, 0.12f, 0.12f, a);
            drawShockwaveBand(vc, m, r * 0.64f, r * 0.96f, h, h * 0.65f, 0.18f, a);
        }
    }

    private static void drawShockwaveBand(VertexConsumer vc, Matrix4f m, float inner, float outer,
                                          float y0, float yMid, float y1, int alpha) {
        float mid = (inner + outer) * 0.5f;
        for (int i = 0; i < RADIAL_SEGMENTS; i++) {
            float u0 = (float)i / RADIAL_SEGMENTS, u1 = (float)(i + 1) / RADIAL_SEGMENTS;
            double t0 = u0 * Math.PI * 2.0, t1 = u1 * Math.PI * 2.0;
            float x0 = (float)Math.cos(t0), z0 = (float)Math.sin(t0);
            float x1 = (float)Math.cos(t1), z1 = (float)Math.sin(t1);
            shockVertex(vc,m,inner*x0,y0,inner*z0,u0,0f,0);
            shockVertex(vc,m,inner*x1,y0,inner*z1,u1,0f,0);
            shockVertex(vc,m,mid*x1,yMid,mid*z1,u1,0.5f,alpha);
            shockVertex(vc,m,mid*x0,yMid,mid*z0,u0,0.5f,alpha);
            shockVertex(vc,m,mid*x0,yMid,mid*z0,u0,0.5f,alpha);
            shockVertex(vc,m,mid*x1,yMid,mid*z1,u1,0.5f,alpha);
            shockVertex(vc,m,outer*x1,y1,outer*z1,u1,1f,0);
            shockVertex(vc,m,outer*x0,y1,outer*z0,u0,1f,0);
        }
    }

    private static void shockVertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int alpha) {
        vc.addVertex(m,x,y,z).setColor(255,255,255,alpha).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }

    private static void drawGroundPlane(PoseStack ps, MultiBufferSource buffers, ResourceLocation baseTex, ResourceLocation glowTex,
                                        float w, float l, float alpha) {
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buffers.getBuffer(pass == 0 ? RenderType.entityTranslucent(baseTex) : RenderType.eyes(glowTex));
            int a = (int) (Math.max(0.05f, Math.min(1.0f, pass == 0 ? alpha : alpha * 0.95f)) * 255);
            Matrix4f m = ps.last().pose();
            float y = pass == 0 ? 0.08f : 0.11f;
            addQuad(vc, m, -w, y, -l * 0.5f, w, y, -l * 0.5f, w, y, l * 0.5f, -w, y, l * 0.5f, a);
        }
    }

    private static void drawVerticalSpire(PoseStack ps, MultiBufferSource buffers, ResourceLocation baseTex, ResourceLocation glowTex,
                                          float r, float h, float alpha) {
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buffers.getBuffer(pass == 0 ? RenderType.entityTranslucent(baseTex) : RenderType.eyes(glowTex));
            int a = (int) (Math.max(0.05f, Math.min(1.0f, pass == 0 ? alpha : alpha * 0.9f)) * 255);
            Matrix4f m = ps.last().pose();
            addQuad(vc, m, -r, 0, 0, r, 0, 0, r * 0.25f, h, 0, -r * 0.25f, h, 0, a);
            addQuad(vc, m, 0, 0, -r, 0, 0, r, 0, h, r * 0.25f, 0, h, -r * 0.25f, a);
        }
    }

    private static void drawRiftDiscs(PoseStack ps, MultiBufferSource buffers, ResourceLocation baseTex, ResourceLocation glowTex,
                                      float r, float alpha) {
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buffers.getBuffer(pass == 0 ? RenderType.entityTranslucent(baseTex) : RenderType.eyes(glowTex));
            int a = (int) (Math.max(0.05f, Math.min(1.0f, pass == 0 ? alpha : alpha * 0.95f)) * 255);
            Matrix4f m = ps.last().pose();
            addQuad(vc, m, -r, -r, 0, r, -r, 0, r, r, 0, -r, r, 0, a);
            addQuad(vc, m, 0, -r, -r, 0, -r, r, 0, r, r, 0, r, -r, a);
        }
    }

    private static void addQuad(VertexConsumer vc, Matrix4f m,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                int alpha) {
        addQuadUv(vc, m, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, 0f, 0f, 1f, 1f, alpha);
    }

    private static void addQuadUv(VertexConsumer vc, Matrix4f m,
                                  float x0, float y0, float z0,
                                  float x1, float y1, float z1,
                                  float x2, float y2, float z2,
                                  float x3, float y3, float z3,
                                  float u0, float v0, float u1, float v1,
                                  int alpha) {
        vc.addVertex(m, x0, y0, z0).setColor(255, 255, 255, alpha).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(255, 255, 255, alpha).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(255, 255, 255, alpha).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(255, 255, 255, alpha).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
