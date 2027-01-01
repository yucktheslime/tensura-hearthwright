package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.EarthItemScenes;
import dev.yucktheslime.tensurahearthwright.client.shadow.GlowMesh;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem;
import dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Brings {@link EarthItemScenes} into the world. What has been let go lives on by itself, so that his next move does not cut it off. */
final class EarthItemRenderer {
    private EarthItemRenderer() {}
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/glow.png");
    private static final GlowMesh MESH = new GlowMesh();
    private static final EarthItemScenes SCENE = new EarthItemScenes(MESH);
    /** floor: the ground below the target. scar: where the laser touches the land. Both are looked up once. */
    private record Live(HerSummonCastPayload cast, long start, Level level, double floor, double[][] scar, int healed) { double age() { return (System.nanoTime() - start) / 50_000_000d; } }
    private static final List<Live> LIVE = new ArrayList<>();

    private static final class Types extends RenderStateShard {
        private Types() { super("hearthwright_earth_items", () -> {}, () -> {}); }
        static final RenderType SOLID = RenderType.entityTranslucentEmissive(GLOW), LIGHT = make("light", true), DARK = make("dark", false);
        private static RenderType make(String name, boolean light) {
            return RenderType.create("hearthwright_earth_items_" + name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 65536, false, false, RenderType.CompositeState.builder()
                .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader)).setTextureState(new TextureStateShard(GLOW, true, false))
                .setTransparencyState(light ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY).setDepthTestState(light ? LEQUAL_DEPTH_TEST : NO_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
        }
    }

    static boolean draws(HerSummonCastPayload p) {
        return switch (p.kind()) { case LASER_POINTER, SPRAY -> true; case LIGHTER, BANDAGE, PHARMACY_KIT -> p.phase() == 1; default -> false; };
    }
    static void accept(HerSummonCastPayload p) {
        Level level = Minecraft.getInstance().level;
        if (level == null || p.phase() != 1 || !draws(p)) return;
        if (LIVE.size() > 23) LIVE.remove(0);
        LIVE.add(new Live(p, System.nanoTime(), level, floor(level, p.to()), p.kind() == EarthItem.LASER_POINTER ? scar(level, p.from(), p.to()) : null, p.kind() == EarthItem.BANDAGE || p.kind() == EarthItem.PHARMACY_KIT ? healed(level, p.to()) : -1));
    }
    /** Whoever stands where the healing goes, player or villager. */
    private static int healed(Level level, Vec3 eyes) {
        int id = -1; double best = 4; for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(eyes, eyes).inflate(2.5))) { double d = e.getEyePosition().distanceToSqr(eyes); if (d < best) { best = d; id = e.getId(); } } return id;
    }
    private static double floor(Level level, Vec3 at) {
        HitResult hit = level.clip(new ClipContext(at, at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at.y - 1.6 : hit.getLocation().y;
    }
    /** A stroke across whatever is behind the target: a mountain, a wall, or the plain far away. */
    private static double[][] scar(Level level, Vec3 from, Vec3 to) {
        Vec3 dir = to.subtract(from).normalize(), flat = dir.multiply(1, 0, 1); flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize(); double[][] scar = new double[25][];
        for (int i = 0; i < scar.length; i++) {
            double g = (i / 24.0 - .5) * 1.05, c = Math.cos(g), s = Math.sin(g), fall = Math.max(-.6, Math.min(.5, dir.y)) - .030 + .016 * Math.sin(i * .5);
            Vec3 d = new Vec3(flat.x * c - flat.z * s, fall, flat.z * c + flat.x * s).normalize(), end = from.add(d.scale(150));
            HitResult hit = level.clip(new ClipContext(from.add(d.scale(1.2)), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            Vec3 p = hit.getType() == HitResult.Type.MISS ? from.add(d.scale(95)) : hit.getLocation().subtract(d.scale(.15));
            scar[i] = new double[] {p.x, p.y, p.z};
        }
        return scar;
    }

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance(); LIVE.removeIf(l -> l.level != mc.level || l.age() >= l.cast.length());
        Vec3 cam = event.getCamera().getPosition(); var left = event.getCamera().getLeftVector(); var up = event.getCamera().getUpVector();
        SCENE.camX = cam.x; SCENE.camY = cam.y; SCENE.camZ = cam.z; SCENE.rx = -left.x(); SCENE.ry = -left.y(); SCENE.rz = -left.z(); SCENE.ux = up.x(); SCENE.uy = up.y(); SCENE.uz = up.z();
        SCENE.quality = switch (mc.options.particles().get()) { case ALL -> 1; case DECREASED -> .65; default -> .35; }; SCENE.calm = mc.options.hideLightningFlash().get();
        Matrix4f pose = event.getPoseStack().last().pose();
        for (Live l : LIVE) {
            HerSummonCastPayload d = l.cast; if (cam.distanceToSqr(d.from()) > 160 * 160) continue; SCENE.dims = cam.distanceToSqr(d.from()) < 48 * 48; MESH.clear();
            double[] hand = {d.from().x, d.from().y, d.from().z}, to = {d.to().x, d.to().y, d.to().z}, feet = {to[0], l.floor, to[2]}; if (l.healed >= 0) { var who = mc.level.getEntity(l.healed); if (who != null) { Vec3 at = who.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)); feet = new double[] {at.x, at.y, at.z}; } } double age = l.age(); int seed = d.actor() * 31 + d.kind().ordinal();
            switch (d.kind()) { case LASER_POINTER -> SCENE.laser(age, hand, to, l.scar, seed); case SPRAY -> SCENE.spray(age, hand, to, l.floor, seed); case LIGHTER -> SCENE.lighter(age, hand, to, l.floor, seed); case BANDAGE -> SCENE.bandage(age, hand, feet, seed); case PHARMACY_KIT -> SCENE.pharmacy(age, feet, seed); default -> {} }
            submit(mc, pose);
        }
    }
    /** While he gets ready, at his hand. */
    static void ready(Minecraft mc, RenderLevelStageEvent event, HerSummonCastPayload d, double q) {
        var who = mc.level.getEntity(d.actor()); Vec3 hand = who == null ? d.from() : who.position().add(0, who.getBbHeight() * .68, 0).add(who.getLookAngle().scale(.45)), dir = d.to().subtract(hand); MESH.clear();
        SCENE.dims = event.getCamera().getPosition().distanceToSqr(d.from()) < 48 * 48; double[] h = {hand.x, hand.y, hand.z}, v = {dir.x, dir.y, dir.z};
        if (d.kind() == EarthItem.LASER_POINTER) SCENE.laserReady(q, h, v, d.actor()); else SCENE.sprayReady(q, h, v, d.actor()); submit(mc, event.getPoseStack().last().pose());
    }
    private static void submit(Minecraft mc, Matrix4f pose) {
        var buffers = mc.renderBuffers().bufferSource();
        for (int list = 0; list < GlowMesh.LISTS; list++) {
            if (MESH.quads[list] == 0) continue;
            RenderType type = list == GlowMesh.DARK ? Types.DARK : list == GlowMesh.SOLID ? Types.SOLID : Types.LIGHT; VertexConsumer out = buffers.getBuffer(type); float[] p = MESH.at[list]; int[] argb = MESH.argb[list];
            for (int v = 0, i = 0; v < MESH.quads[list] * 4; v++, i += 5) {
                int c = argb[v], a = c >>> 24; if (SCENE.calm) a = (int) (a * .6);
                if (list == GlowMesh.LIGHT) out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setUv(p[i + 3], p[i + 4]).setColor((c >> 16 & 255) * a / 255, (c >> 8 & 255) * a / 255, (c & 255) * a / 255, 255);
                else if (list == GlowMesh.DARK) out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setUv(p[i + 3], p[i + 4]).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, a);
                else out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, a).setUv(p[i + 3], p[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            }
            buffers.endBatch(type);
        }
    }
}
