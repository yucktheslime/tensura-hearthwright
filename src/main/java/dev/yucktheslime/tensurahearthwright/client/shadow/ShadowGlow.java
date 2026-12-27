package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Brings {@link GlowScenes} into the world: soft light that adds up, hidden by what stands in front of it, with its lines lying on the real ground. */
public final class ShadowGlow {
    private ShadowGlow() {}

    private static final int MOST = 24;

    private static final class Active { LegendVfxCue cue; ClientLevel level; Circuit floor; long start; float held; }

    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final GlowMesh MESH = new GlowMesh();
    private static final GlowScenes SCENES = new GlowScenes(MESH);

    /** Only to reach the game's own building blocks for render states. */
    private static final class Types extends RenderStateShard {
        private Types() { super("hearthwright", () -> {}, () -> {}); }

        private static RenderType make(String name, boolean light) {
            return RenderType.create("hw_shadow_" + name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 65536, false, false, RenderType.CompositeState.builder()
                .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/glow.png"), true, false))
                .setTransparencyState(light ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(light ? LEQUAL_DEPTH_TEST : NO_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL)
                .createCompositeState(false));
        }

        static final RenderType[] ALL = {make("veil", false), make("light", true)};
    }

    public static void accept(ClientLevel level, LegendVfxCue cue) {
        long now = level.getGameTime();
        int again = LegendVfxCue.again(cue.power(), cue.phase());
        if (again > 0) for (Active a : ACTIVE) { // a charge or a cocoon that goes on: it stays in its middle, its clock runs on
            float running = now - a.start, age = running - a.held;
            if (a.level != level || !a.cue.power().equals(cue.power()) || a.cue.holder() != cue.holder() || age >= a.cue.life()) continue;
            if (age > again) a.held = running - again;
            return;
        }
        if (ACTIVE.size() >= MOST) ACTIVE.remove(0);
        Active a = new Active();
        a.cue = cue; a.level = level; a.start = now;
        double r = GlowScenes.floorRadius(cue);
        boolean there = GlowScenes.atTarget(cue.power());
        if (r > 0) a.floor = new Circuit(there ? cue.tx() : cue.fx(), there ? cue.ty() : cue.fy(), there ? cue.tz() : cue.fz(), r, GlowScenes.trunks(cue), cue.seed(), (x, y, z) -> ground(level, x, y, z));
        ACTIVE.add(a);
    }

    private static double ground(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int by = Mth.floor(y + 2.1); by >= Mth.floor(y) - 5; by--) {
            at.set(Mth.floor(x), by, Mth.floor(z));
            var shape = level.getBlockState(at).getCollisionShape(level, at);
            if (!shape.isEmpty()) return by + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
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
        MESH.clear();
        SCENES.camX = cam.x; SCENES.camY = cam.y; SCENES.camZ = cam.z;
        SCENES.rx = -left.x(); SCENES.ry = -left.y(); SCENES.rz = -left.z();
        SCENES.ux = up.x(); SCENES.uy = up.y(); SCENES.uz = up.z();
        SCENES.calm = mc.options.hideLightningFlash().get();
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Active a = ACTIVE.get(i);
            float running = now - a.start + partial, age = running - a.held;
            if (a.level != mc.level || running < 0 || age >= a.cue.life()) { ACTIVE.remove(i); continue; }
            Vec3 moved = Vec3.ZERO;
            Entity e = a.cue.follow() >= 0 ? mc.level.getEntity(a.cue.follow()) : null;
            if (e != null) moved = e.getPosition(partial).subtract(a.cue.fx(), a.cue.fy(), a.cue.fz());
            double far = cam.distanceTo(new Vec3(a.cue.tx(), a.cue.ty(), a.cue.tz()).add(moved)) - a.cue.radius();
            if (far > 160) continue;
            SCENES.quality = (particles == 0 ? 1 : particles == 1 ? .65 : .4) * (far > 70 ? .5 : 1);
            SCENES.draw(a.cue, a.floor, age, running, moved.x, moved.y, moved.z);
        }
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (int list = 0; list < 2; list++) {
            int count = MESH.quads[list] * 4;
            if (count == 0) continue;
            VertexConsumer out = buffers.getBuffer(Types.ALL[list]);
            float[] p = MESH.at[list];
            int[] c = MESH.argb[list];
            for (int v = 0, i = 0; v < count; v++, i += 5) {
                int a = c[v] >>> 24, k = list == GlowMesh.LIGHT ? a : 255; // light gets weaker by getting darker, see make_glow.py
                out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setUv(p[i + 3], p[i + 4]).setColor((c[v] >> 16 & 255) * k / 255, (c[v] >> 8 & 255) * k / 255, (c[v] & 255) * k / 255, list == GlowMesh.LIGHT ? 255 : a);
            }
            buffers.endBatch(Types.ALL[list]);
        }
    }
}
