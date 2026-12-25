package dev.yucktheslime.tensurahearthwright.client.weapon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.texture.AnimatableTexture;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the legendary power effects in the world. Our own pictures come from two sheets (with a clean-edged copy for the dark layer); Tensura's
 * are drawn from the installed mod and only when an effect on screen uses them. Follows Minecraft's own Particles setting and its "Hide Lightning Flashes" setting.
 */
public final class LegendVfxRenderer {
    private LegendVfxRenderer() {}

    private static final int MOST = 48;
    private static final class Active { LegendVfxCue cue; ClientLevel level; long start; double sx, sy, sz; }
    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final LegendVfxMesh MESH = new LegendVfxMesh();
    private static final LegendVfxScenes SCENES = new LegendVfxScenes(MESH);
    private static final RenderType[] TYPES = new RenderType[LegendVfxMesh.LISTS];

    private static final ResourceLocation[] ART = new ResourceLocation[LegendVfxMesh.LISTS - LegendVfxMesh.OWN];
    private static long nextLook;

    static {
        for (int i = 0; i < ART.length; i++) ART[i] = ResourceLocation.fromNamespaceAndPath("tensura", "textures/entity/" + LegendVfxMesh.artFile(i) + ".png");
        for (int i = 0; i < TYPES.length; i++) TYPES[i] = type(i);
    }

    /** Asks the game which of Tensura's pictures exist right now. Repeated now and then, so a changed resource pack is noticed. */
    private static void lookForArt(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now < nextLook) return;
        nextLook = now + 15000;
        for (int i = 0; i < ART.length; i++) MESH.have[i] = mc.getResourceManager().getResource(ART[i]).isPresent();
    }

    private static RenderType type(int list) {
        boolean own = list < LegendVfxMesh.OWN, glow = own && (list >> 1 & 1) == LegendVfxMesh.GLOW;
        ResourceLocation sheet = !own ? ART[list - LegendVfxMesh.OWN] : ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,
            "textures/vfx/" + ((list & 1) == LegendVfxMesh.SHAPES ? "legend_shapes" : "legend_emblems") + (glow ? ".png" : "_ink.png"));
        return RenderType.create("hw_legend_vfx_" + list, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(sheet, own, false))
                .setTransparencyState(glow ? RenderStateShard.ADDITIVE_TRANSPARENCY : RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                .setCullState(RenderStateShard.NO_CULL)
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .createCompositeState(false));
    }

    public static void accept(LegendVfxCue cue) {
        ClientLevel level = Minecraft.getInstance().level;
        if (cue == null || level == null || cue.power().isEmpty()) return;
        if (ACTIVE.size() >= MOST) ACTIVE.remove(0);
        Active a = new Active();
        a.cue = cue; a.level = level; a.start = level.getGameTime();
        ACTIVE.add(a);
        LegendVfxNative.spawn(level, cue);
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ACTIVE.clear(); return; }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long now = mc.level.getGameTime();
        Vec3 cam = event.getCamera().getPosition();
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        int particles = mc.options.particles().get().getId(); // 0 all, 1 decreased, 2 minimal
        float detail = particles == 0 ? 1f : particles == 1 ? .6f : .3f;
        boolean calm = mc.options.hideLightningFlash().get();

        lookForArt(mc);
        MESH.clear();
        MESH.rx = -left.x(); MESH.ry = -left.y(); MESH.rz = -left.z();
        MESH.ux = up.x(); MESH.uy = up.y(); MESH.uz = up.z();
        SCENES.camera(cam.x, cam.y, cam.z);
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Active a = ACTIVE.get(i);
            LegendVfxCue c = a.cue;
            float age = (now - a.start) + partial;
            if (a.level != mc.level || age < 0 || age >= c.life()) { ACTIVE.remove(i); continue; }
            if (c.follow() >= 0) {
                Entity e = mc.level.getEntity(c.follow());
                if (e != null) {
                    boolean onTarget = "death_sentence".equals(c.power());
                    Vec3 at = e.getPosition(partial);
                    a.sx = at.x - (onTarget ? c.tx() : c.fx()); a.sy = at.y - (onTarget ? c.ty() : c.fy()); a.sz = at.z - (onTarget ? c.tz() : c.fz());
                }
            }
            double far = cam.distanceToSqr(c.tx() + a.sx, c.ty() + a.sy, c.tz() + a.sz);
            if (far > 88 * 88) continue;
            SCENES.detail(far > 32 * 32 ? detail * .5f : detail, calm);
            SCENES.draw(c, age, a.sx, a.sy, a.sz);
        }
        if (MESH.total() == 0) return;

        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (int list : LegendVfxMesh.ORDER) {
            int n = MESH.quads[list] * 4;
            if (n == 0) continue;
            if (list >= LegendVfxMesh.OWN) AnimatableTexture.setAndUpdate(ART[list - LegendVfxMesh.OWN]); // Tensura's circles are animated pictures
            VertexConsumer vc = buffers.getBuffer(TYPES[list]);
            float[] p = MESH.xyzuv[list];
            int[] c = MESH.argb[list];
            for (int v = 0, i = 0; v < n; v++, i += 5)
                vc.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(c[v] >> 16 & 255, c[v] >> 8 & 255, c[v] & 255, c[v] >>> 24)
                    .setUv(p[i + 3], p[i + 4]).setLight(LightTexture.FULL_BRIGHT);
            buffers.endBatch(TYPES[list]);
        }
    }
}
