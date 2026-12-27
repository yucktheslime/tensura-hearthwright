package dev.yucktheslime.tensurahearthwright.client.weapon;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.texture.AnimatableTexture;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws the legendary power effects in the world, the way Tensura draws its own: flat colors at full brightness, hard pixels, and real depth, so that
 * shapes hide each other properly. Our pictures come from one sheet; Tensura's pictures and effect models are read from the installed mod and only when
 * an effect on screen uses them. Follows Minecraft's own Particles setting and its "Hide Lightning Flashes" setting.
 */
public final class LegendVfxRenderer {
    private LegendVfxRenderer() {}

    private static final int MOST = 48;
    /** Quads for all effects together, by Minecraft's Particles setting: all, decreased, minimal. */
    private static final int[] BUDGET = {12000, 7000, 3500};
    private static final class Active {
        LegendVfxCue cue; ClientLevel level;
        /** When it began, and by how many ticks its age was held back since, because it was set off again. */
        long start; float held;
        /** When it was last set off, how far the followed entity has moved, and the way from the last place to this one. */
        double sx, sy, sz, jx, jy, jz; long hit;
        /** Where it is this frame, how old, and how soon it gets its share of the budget: small numbers first. */
        double x, y, z, far, turn; float age, running;
        float left(float now) { return Math.max(0f, 1f - (now - hit) / 6f); }
    }
    private static final List<Active> ACTIVE = new ArrayList<>(), SHOWN = new ArrayList<>();
    private static final LegendVfxMesh MESH = new LegendVfxMesh();
    private static final LegendVfxScenes SCENES = new LegendVfxScenes(MESH);
    private static final ResourceLocation[] ART = new ResourceLocation[LegendVfxMesh.LISTS - LegendVfxMesh.OWN];
    private static final RenderType[] TYPES = new RenderType[LegendVfxMesh.LISTS];
    private static long nextLook;
    private static boolean modelsAsked;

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
        if (modelsAsked) return;
        modelsAsked = true;
        ResourceManager files = mc.getResourceManager();
        Util.backgroundExecutor().execute(() -> { // small files, but there is no reason to make a frame wait for them
            LegendVfxModel[] found = new LegendVfxModel[MESH.models.length];
            int missing = 0;
            for (int i = 0; i < found.length; i++) {
                String name = LegendVfxModel.name(i);
                try {
                    Object geo = json(files, LegendVfxModel.geo(name));
                    if (geo != null) found[i] = LegendVfxModel.read(geo, json(files, LegendVfxModel.animation(name))); else missing++;
                } catch (Exception | StackOverflowError e) {
                    missing++;
                    TensuraHearthwrightMod.LOGGER.warn("[Tensura Hearthwright] Tensura's effect model {} could not be read, our own drawing is used instead: {}", name, e.toString());
                }
            }
            int n = missing;
            mc.execute(() -> { System.arraycopy(found, 0, MESH.models, 0, found.length); if (n > 0) TensuraHearthwrightMod.LOGGER.info("[Tensura Hearthwright] {} of {} Tensura effect models are not available", n, found.length); });
        });
    }
    /** path as it is inside a jar: assets/namespace/rest. */
    private static Object json(ResourceManager files, String path) throws java.io.IOException {
        String[] p = path.split("/", 3);
        var file = files.getResource(ResourceLocation.fromNamespaceAndPath(p[1], p[2]));
        if (file.isEmpty()) return null;
        try (Reader r = file.get().openAsReader()) { return new Gson().fromJson(r, Object.class); }
    }

    private static RenderType type(int list) {
        ResourceLocation sheet = list >= LegendVfxMesh.OWN ? ART[list - LegendVfxMesh.OWN] : ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/legend_pixels.png");
        return RenderType.create("hw_legend_vfx_" + list, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(sheet, false, false))
                .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                .setCullState(RenderStateShard.NO_CULL)
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .createCompositeState(false));
    }

    public static void accept(LegendVfxCue cue) {
        ClientLevel level = Minecraft.getInstance().level;
        if (cue == null || level == null || cue.power().isEmpty()) return;
        if (LegendVfxCue.SHADOW.contains(cue.power())) { dev.yucktheslime.tensurahearthwright.client.shadow.ShadowGlow.accept(level, cue); return; }
        long now = level.getGameTime();
        LegendVfxNative.spawn(level, cue);
        int again = LegendVfxCue.again(cue.power(), cue.phase());
        if (again > 0) for (Active a : ACTIVE) {
            float running = now - a.start, age = running - a.held;
            if (a.level != level || !same(a, cue) || age < 0 || age >= cue.life()) continue;
            float left = a.left(now);
            a.jx = a.cue.tx() + a.sx + a.jx * left - cue.tx(); a.jy = a.cue.ty() + a.sy + a.jy * left - cue.ty(); a.jz = a.cue.tz() + a.sz + a.jz * left - cue.tz();
            a.hit = now; a.sx = a.sy = a.sz = 0; a.cue = cue.withSeed(a.cue.seed());
            if (age > again) a.held = running - again;
            return;
        }
        if (ACTIVE.size() >= MOST) ACTIVE.remove(0);
        Active a = new Active();
        a.cue = cue; a.level = level; a.start = now; a.hit = now;
        ACTIVE.add(a);
    }
    private static boolean same(Active a, LegendVfxCue c) {
        LegendVfxCue o = a.cue;
        if (o.phase() != c.phase() || !o.power().equals(c.power()) || o.follow() != c.follow()) return false;
        if (o.follow() >= 0) return true;
        double dx = o.tx() - c.tx(), dy = o.ty() - c.ty(), dz = o.tz() - c.tz(), reach = 1.6 + c.width();
        return dx * dx + dy * dy + dz * dz < reach * reach;
    }

    /** The space an effect may fill, generously: what lies outside the picture need not be built at all. */
    private static AABB room(Active a) {
        LegendVfxCue c = a.cue;
        double r = Math.max(5, Math.min(16, c.radius())) + c.width(), x0 = Math.min(c.fx(), c.tx()), y0 = Math.min(c.fy(), c.ty()), z0 = Math.min(c.fz(), c.tz()), x1 = Math.max(c.fx(), c.tx()), y1 = Math.max(c.fy(), c.ty()), z1 = Math.max(c.fz(), c.tz());
        for (int i = 0; i + 2 < c.points().length; i += 3) {
            x0 = Math.min(x0, c.points()[i]); y0 = Math.min(y0, c.points()[i + 1]); z0 = Math.min(z0, c.points()[i + 2]);
            x1 = Math.max(x1, c.points()[i]); y1 = Math.max(y1, c.points()[i + 1]); z1 = Math.max(z1, c.points()[i + 2]);
        }
        return new AABB(x0 - r, y0 - r, z0 - r, x1 + r, y1 + r + 10, z1 + r).move(a.x, a.y, a.z);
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
        MESH.limit = BUDGET[Math.max(0, Math.min(BUDGET.length - 1, particles))];
        boolean calm = mc.options.hideLightningFlash().get();
        int me = mc.player == null ? -1 : mc.player.getId(), eyes = me >= 0 && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson() ? me : -1;

        lookForArt(mc);
        MESH.clear();
        MESH.rx = -left.x(); MESH.ry = -left.y(); MESH.rz = -left.z();
        MESH.ux = up.x(); MESH.uy = up.y(); MESH.uz = up.z();
        SCENES.camera(cam.x, cam.y, cam.z);
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Active a = ACTIVE.get(i);
            LegendVfxCue c = a.cue;
            float running = (now - a.start) + partial, age = running - a.held;
            if (a.level != mc.level || running < 0 || age >= c.life()) { ACTIVE.remove(i); continue; }
            if (c.follow() >= 0) {
                Entity e = mc.level.getEntity(c.follow());
                if (e != null) {
                    boolean onTarget = LegendVfxCue.onTarget(c.power(), c.phase());
                    Vec3 at = e.getPosition(partial);
                    a.sx = at.x - (onTarget ? c.tx() : c.fx()); a.sy = at.y - (onTarget ? c.ty() : c.fy()); a.sz = at.z - (onTarget ? c.tz() : c.fz());
                }
            }
            float jump = c.follow() >= 0 ? 0f : a.left(now + partial);
            a.x = a.sx + a.jx * jump; a.y = a.sy + a.jy * jump; a.z = a.sz + a.jz * jump; a.age = Math.max(0f, age); a.running = running;
            a.far = cam.distanceToSqr(c.tx() + a.x, c.ty() + a.y, c.tz() + a.z);
            if (a.far > 88 * 88 || !event.getFrustum().isVisible(room(a))) continue;
            a.turn = me >= 0 && (c.holder() == me || c.follow() == me) ? -1 : a.far; // your own first, then the nearest
            SHOWN.add(a);
        }
        SHOWN.sort(Comparator.comparingDouble(a -> a.turn));
        for (Active a : SHOWN) {
            float share = MESH.used();
            if (share >= 1f) break;
            float q = a.far > 32 * 32 || share > .75f ? detail * .4f : share > .5f ? detail * .7f : detail;
            SCENES.detail(q, calm, eyes >= 0 && eyes == a.cue.holder());
            SCENES.draw(a.cue, a.age, a.running, now - a.hit + partial, a.x, a.y, a.z);
        }
        SHOWN.clear();
        if (MESH.total() == 0) return;

        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (int n = 1; n <= LegendVfxMesh.LISTS; n++) { // Tensura's circles and models first, our own sheet last
            int list = n % LegendVfxMesh.LISTS, count = MESH.quads[list];
            if (count == 0) continue;
            if (list >= LegendVfxMesh.OWN) AnimatableTexture.setAndUpdate(ART[list - LegendVfxMesh.OWN]); // many of Tensura's pictures move
            VertexConsumer vc = buffers.getBuffer(TYPES[list]);
            float[] p = MESH.xyzuv[list];
            int[] c = MESH.argb[list];
            long[] order = MESH.farToNear(list);
            for (int k = 0; k < count; k++) {
                int q = (int) order[k];
                for (int v = q * 4, i = q * 20; v < q * 4 + 4; v++, i += 5)
                    vc.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(c[v] >> 16 & 255, c[v] >> 8 & 255, c[v] & 255, c[v] >>> 24)
                        .setUv(p[i + 3], p[i + 4]).setLight(LightTexture.FULL_BRIGHT);
            }
            buffers.endBatch(TYPES[list]);
        }
    }
}
