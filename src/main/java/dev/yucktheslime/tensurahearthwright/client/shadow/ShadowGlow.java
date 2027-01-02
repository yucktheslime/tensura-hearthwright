package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.client.ShadowRenderPose;
import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Circuit;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Brings {@link GlowScenes} into the world: soft light that adds up, hidden by what stands in front of it, with its lines lying on the real ground.
 * Also what stays on every awakened black slime, their wings, the images they leave behind, and the ground shaking under the big ones.
 */
public final class ShadowGlow {
    private ShadowGlow() {}

    private static final int MOST = 32;
    /** So far the clock may be set back without anything being over. */
    private static final int JUMP = 100;

    private static final class Active {
        LegendVfxCue cue; ClientLevel level; Circuit floor;
        /** Who hangs on his strings. */
        List<net.minecraft.world.entity.LivingEntity> caught = List.of();
        long start, renewal, finish = Long.MAX_VALUE;
        float held; long image; Vec3 last = Vec3.ZERO;
        int progress, flourishDirection;
        /** Ticks it has really been there. The clock of the world is set by the server and may jump; what is seen and heard may not. */
        long ticks;
        boolean charge() { return cue.power().equals("shadow_charge"); }
        double age(double now) { return Math.max(0, now - start) - (charge() ? 0 : held); }
        double life() { return charge() ? Math.min(renewal - start + LegendVfxCue.life("shadow_charge",LegendVfxCue.HIT), finish == Long.MAX_VALUE ? Double.POSITIVE_INFINITY : finish - start) : cue.life(); }
        boolean expired(ClientLevel current, double now) { return level != current || now < start - JUMP || age(now) >= life(); }
        int priority(int local) {
            int p = GlowScenes.strike(cue) != null ? 1 : 0;
            return cue.holder() == local && local >= 0 && (charge() || p > 0) ? 2 + p : p;
        }
    }
    /** A shape of light where somebody just was. */
    private record Image(Player who, Vec3 at, float yaw, long start, int life, float strong) {}

    private static final List<Active> ACTIVE = new ArrayList<>();
    private record CueKey(ClientLevel level,int holder,int seed,String power) {}
    // Completed-session tombstones and exact release packet dedupe, bounded independently.
    private static final java.util.LinkedHashMap<CueKey,Long> COMPLETED=new java.util.LinkedHashMap<>();
    private static void remember(CueKey key,long deadline){
        COMPLETED.put(key,deadline);
        while(COMPLETED.size()>128)COMPLETED.remove(COMPLETED.keySet().iterator().next());
    }
    private static CueKey key(ClientLevel level,LegendVfxCue c){return new CueKey(level,c.holder(),c.seed(),c.power());}
    private static final List<Image> IMAGES = new ArrayList<>();
    /** How far the wings of a player are open, and when that was looked at. */
    private static final Map<Player, float[]> WINGS = new WeakHashMap<>();
    private static final GlowMesh MESH = new GlowMesh();
    private static final GlowScenes SCENES = new GlowScenes(MESH);
    private static final AlmightyScenes ALMIGHTY = new AlmightyScenes(MESH);
    private static final GalaxyScenes GALAXY = new GalaxyScenes(MESH);

    /** Only to reach the game's own building blocks for render states. */
    private static final class Types extends RenderStateShard {
        private Types() { super("hearthwright", () -> {}, () -> {}); }

        private static RenderType make(String name, boolean light, boolean hidden) {
            return RenderType.create("hw_shadow_" + name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 65536, false, false, RenderType.CompositeState.builder()
                .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/vfx/glow.png"), true, false))
                .setTransparencyState(light ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(hidden ? LEQUAL_DEPTH_TEST : NO_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL)
                .createCompositeState(false));
        }

        static final RenderType[] ALL = {make("veil", false, false), make("slime", false, true), make("light", true, true)};
    }

    /** Once in every tick of the game: when the server has set the clock, everything that runs moves with it. */
    static void keep(ClientLevel level) {
        long now = level.getGameTime();
        for (Active a : ACTIVE) {
            if (a.level != level) continue;
            long by = now - ++a.ticks - a.start;
            if (by == 0) continue;
            a.start += by; a.renewal += by;
            if (a.finish != Long.MAX_VALUE) a.finish += by;
        }
    }

    public static void accept(ClientLevel level, LegendVfxCue cue) {
        long now = level.getGameTime();
        ACTIVE.removeIf(a -> a.expired(level, now));
        COMPLETED.entrySet().removeIf(e -> e.getKey().level()!=level || e.getValue()<=now);
        boolean charge = cue.power().equals("shadow_charge");
        CueKey key=key(level,cue);
        if(COMPLETED.containsKey(key))return;
        if (charge) {
            boolean explicit=cue.phase()==LegendVfxCue.HELD;
            if(cue.phase()==LegendVfxCue.SECOND){
                remember(key,now+600);
                for(Active a:ACTIVE)if(a.charge()&&a.cue.holder()==cue.holder()&&a.cue.seed()==cue.seed())a.finish=Math.min(a.finish,now+8);
                return; // never start visual or sound from an end packet
            }
            for (Active a : ACTIVE) {
                if (!a.charge() || a.cue.holder() != cue.holder() || a.finish != Long.MAX_VALUE) continue;
                // New protocol identifies the held session; retain old-client HIT renewal semantics.
                if (explicit ? a.cue.seed()==cue.seed() : Math.abs(a.cue.radius()-cue.radius())<.01f) {
                    if(explicit){
                        int progress=Math.max(0,Math.round(cue.height()));
                        if(progress<a.progress)return; // stale out-of-order update
                        a.progress=progress;
                    }
                    a.renewal=now;return;
                }
                a.finish=Math.min(a.finish,now+8);
                if(a.cue.phase()==LegendVfxCue.HELD)remember(key(level,a.cue),now+600);
            }
        } else if (GlowScenes.strike(cue) != null) {
            // Deduplicate exact release cues for this animation lifetime, including audio.
            remember(key,now+cue.life()+100);
            for (Active a : ACTIVE) if (a.charge() && a.cue.holder() == cue.holder()) {
                a.finish=Math.min(a.finish,now+8);
                if(a.cue.phase()==LegendVfxCue.HELD)remember(key(level,a.cue),now+600);
            }
        }
        int again = charge ? 0 : LegendVfxCue.again(cue.power(), cue.phase());
        if (again > 0) for (Active a : ACTIVE) { // other persistent effects keep their existing middle-phase behavior
            float running = now - a.start, age = running - a.held;
            if (!a.cue.power().equals(cue.power()) || a.cue.holder() != cue.holder() || age >= a.cue.life()) continue;
            if (age > again) a.held = running - again;
            return;
        }
        if (cue.power().equals("shadow_box_blast")) ACTIVE.removeIf(a -> a.cue.holder() == cue.holder() && a.cue.power().equals("shadow_box")); // it brings its own
        if (cue.power().equals("shadow_afterimage") && level.getEntity(cue.holder()) instanceof Player p) IMAGES.add(new Image(p, new Vec3(cue.tx(), cue.ty(), cue.tz()), p.yBodyRot, now, 24, 1));
        Active a = new Active();
        a.cue = cue; a.level = level; a.start = a.renewal = now;
        if(charge){
            if(cue.phase()==LegendVfxCue.HELD){a.progress=Math.max(0,Math.round(cue.height()));a.start=now-a.progress;}
            // Capture held blade side once: a late tracking observer skips completed flourish.
            if(level.getEntity(cue.holder()) instanceof Player p){
                var arm=ShadowChargePose.bladeArm(p);
                if(arm!=null)a.flourishDirection=arm==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
            }
        }
        // Bounded queue: unrelated spam cannot evict this player's active Atomic or held charge.
        if (ACTIVE.size() >= MOST) {
            int local = Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getId();
            int index = 0, lowest = ACTIVE.get(0).priority(local);
            for (int i = 1; i < ACTIVE.size(); i++) {
                int rank = ACTIVE.get(i).priority(local);
                if (rank < lowest) { lowest = rank; index = i; }
            }
            if (a.priority(local) < lowest) return;
            ACTIVE.remove(index);
        }
        double r = GlowScenes.floorRadius(cue);
        boolean there = GlowScenes.atTarget(cue.power()), wide = r > 40;
        if (r > 0) a.floor = new Circuit(there ? cue.tx() : cue.fx(), there ? cue.ty() : cue.fy(), there ? cue.tz() : cue.fz(), r, GlowScenes.trunks(cue), cue.seed(), (x, y, z) -> wide ? land(level, x, y, z) : ground(level, x, y, z));
        if (cue.power().equals("shadow_galaxy")) a.caught = caught(level, cue);
        a.ticks = now - a.start;
        ACTIVE.add(a);
        if (cue.power().equals("shadow_charge")) ShadowStage.gather(level, cue);
        else ShadowStage.begin(level, cue);
    }

    /** Shared actual held-session clock for the weapon pose and its progressive circle. */
    static double flourishAge(Player p,float partial){
        if(!(p.level() instanceof ClientLevel level))return -1;
        for(int i=ACTIVE.size()-1;i>=0;i--){
            Active a=ACTIVE.get(i);double now=level.getGameTime()+partial;
            if(a.charge()&&a.cue.holder()==p.getId()&&a.flourishDirection!=0&&!a.expired(level,now))
                return a.age(now);
        }
        return -1;
    }

    /** The light somebody gathers right now: how much of it is there, and for how many ticks it goes on already. Null when there is none. */
    static double[] gathers(ClientLevel level, int holder, int seed) {
        for (Active a : ACTIVE) {
            if (a.level != level || a.cue.holder() != holder || a.cue.seed() != seed || !a.charge()) continue;
            double running = level.getGameTime() - a.start, age = a.age(level.getGameTime()), life = a.life();
            if (running >= 0 && age < life) return new double[] {Mth.clamp(Math.min((age + 1) / 7, (life - age) / 8), 0, 1), running};
        }
        return null;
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

    /** Over hills and trees, for the one that is as big as a biome. */
    private static double land(ClientLevel level, double x, double y, double z) {
        double high = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return high <= level.getMinBuildHeight() || Math.abs(high - y) > 24 ? ground(level, x, y, z) : high;
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) { almighty(event); return; }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        AnimationDiagnostics.frameBoundary();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ACTIVE.clear(); IMAGES.clear(); COMPLETED.clear(); return; }
        try(var diagnostic=AnimationDiagnostics.begin("shadow-world-vfx",mc.player,event.getPoseStack(),null)) {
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
        SCENES.recoveryRingColor = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.SHADOW_RECOVERY_RING_COLOR.get();
        SCENES.cosmeticDebris = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.SHADOW_DEBRIS.get();
        double full = particles == 0 ? 1 : particles == 1 ? .65 : .4;
        boolean eyes = !event.getCamera().isDetached();
        SCENES.hush = 0;
        for (Active a : ACTIVE) if (a.level == mc.level && a.cue.radius() + 64 > cam.distanceTo(new Vec3(a.cue.fx(), a.cue.fy(), a.cue.fz()))) SCENES.hush = Math.max(SCENES.hush, GlowScenes.quiet(a.cue, now - a.start + partial));
        ACTIVE.removeIf(a -> a.expired(mc.level, now + partial));
        int local = mc.player == null ? -1 : mc.player.getId();
        for (int pass = 0; pass < 2; pass++) {
          if (pass == 1) for (Player p : mc.level.players()) stays(p, event.getCamera().getEntity() == p && eyes, partial, now, cam, full);
          for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Active a = ACTIVE.get(i);
            if ((a.priority(local) >= 2) != (pass == 0) || big(a.cue)) continue; // those two are drawn after the clouds
            float running = now - a.start + partial;
            double age = a.age(now + partial);
            Vec3 moved = Vec3.ZERO;
            Entity e = a.cue.follow() >= 0 ? mc.level.getEntity(a.cue.follow()) : null;
            if (e != null) moved = e.getPosition(partial).subtract(a.cue.fx(), a.cue.fy(), a.cue.fz());
            boolean land = a.cue.power().equals("shadow_biome"), slow = a.cue.power().equals("shadow_slow");
            double far = cam.distanceTo(new Vec3(a.cue.tx(), a.cue.ty(), a.cue.tz()).add(moved)) - (slow ? 24 : a.cue.radius());
            if (far > (land ? 700 : 160)) continue;
            if (slow && e instanceof Player p && !(eyes && p == event.getCamera().getEntity()) && now - a.image >= 2 && p.position().distanceToSqr(a.last) > .12) { // so quick that one sees them twice
                a.image = now;
                a.last = p.position();
                IMAGES.add(new Image(p, a.last, p.yBodyRot, now, 9, .5f));
            }
            SCENES.quality = full * (far > 70 && !land ? .5 : 1);
            SCENES.mine = mc.player != null && a.cue.holder() == mc.player.getId();
            SCENES.chargeDirection = a.flourishDirection;
            SCENES.draw(a.cue, a.floor, age, running, moved.x, moved.y, moved.z, a.life());
          }
        }
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        images(mc, pose, buffers, partial, now, cam);
        Matrix4f m = pose.last().pose();
        for (int list = 0; list < GlowMesh.LISTS; list++) flush(buffers, m, list);
        diagnostic.complete();
        }
    }

    private static void flush(MultiBufferSource.BufferSource buffers, Matrix4f m, int list) {
        int count = MESH.quads[list] * 4;
        if (count == 0) return;
        VertexConsumer out = buffers.getBuffer(Types.ALL[list]);
        float[] p = MESH.at[list];
        int[] c = MESH.argb[list];
        for (int v = 0, i = 0; v < count; v++, i += 5) {
            int a = c[v] >>> 24, k = list == GlowMesh.LIGHT ? a : 255; // light gets weaker by getting darker, see make_glow.py
            out.addVertex(m, p[i], p[i + 1], p[i + 2]).setUv(p[i + 3], p[i + 4]).setColor((c[v] >> 16 & 255) * k / 255, (c[v] >> 8 & 255) * k / 255, (c[v] & 255) * k / 255, list == GlowMesh.LIGHT ? 255 : a);
        }
        buffers.endBatch(Types.ALL[list]);
    }

    private static boolean big(LegendVfxCue cue) { return cue.power().equals("shadow_world") || cue.power().equals("shadow_galaxy"); }

    /** The server says where everybody it caught stood; whoever is there on this side is the one. */
    private static List<net.minecraft.world.entity.LivingEntity> caught(ClientLevel level, LegendVfxCue cue) {
        List<net.minecraft.world.entity.LivingEntity> out = new ArrayList<>();
        double[] q = cue.points();
        for (int i = 0; i + 2 < q.length; i += 3) {
            Vec3 at = new Vec3(q[i], q[i + 1], q[i + 2]);
            net.minecraft.world.entity.LivingEntity best = null;
            double near = 9;
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(3), e -> e.isAlive() && e.getId() != cue.holder() && !out.contains(e))) {
                double d = e.getBoundingBox().getCenter().distanceToSqr(at);
                if (d < near) { near = d; best = e; }
            }
            if (best != null) out.add(best);
        }
        return out;
    }

    /** The world buster comes after the clouds, or they would lie over its stars. Out there he himself is drawn a second time, between the black and the light. */
    private static void almighty(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ACTIVE.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long now = mc.level.getGameTime();
        Vec3 cam = event.getCamera().getPosition();
        for (Active a : List.copyOf(ACTIVE)) {
            if (!big(a.cue) || a.expired(mc.level, now + partial)) continue;
            double age = a.age(now + partial);
            boolean galaxy = a.cue.power().equals("shadow_galaxy"), film = ShadowStage.watches(a.cue), space = film && (galaxy ? GalaxyCamera.space(age, a.cue.height()) : AlmightyCamera.space(age, a.cue.height()));
            if (!film && cam.distanceTo(new Vec3(a.cue.tx(), a.cue.ty(), a.cue.tz())) - a.cue.radius() > 700) continue;
            Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
            int particles = mc.options.particles().get().getId();
            MESH.clear();
            List<net.minecraft.world.entity.LivingEntity> held = List.of();
            if (!galaxy) {
            ALMIGHTY.camX = cam.x; ALMIGHTY.camY = cam.y; ALMIGHTY.camZ = cam.z;
            ALMIGHTY.rx = -left.x(); ALMIGHTY.ry = -left.y(); ALMIGHTY.rz = -left.z();
            ALMIGHTY.ux = up.x(); ALMIGHTY.uy = up.y(); ALMIGHTY.uz = up.z();
            ALMIGHTY.calm = mc.options.hideLightningFlash().get();
            ALMIGHTY.cosmeticDebris = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.SHADOW_DEBRIS.get();
            ALMIGHTY.quality = particles == 0 ? 1 : particles == 1 ? .65 : .4;
            ALMIGHTY.film = film || ShadowStage.watched(a.cue); ALMIGHTY.space = space;
            ALMIGHTY.draw(a.cue, a.floor, age);
            } else {
            GALAXY.camX = cam.x; GALAXY.camY = cam.y; GALAXY.camZ = cam.z;
            GALAXY.rx = -left.x(); GALAXY.ry = -left.y(); GALAXY.rz = -left.z();
            GALAXY.ux = up.x(); GALAXY.uy = up.y(); GALAXY.uz = up.z();
            GALAXY.calm = mc.options.hideLightningFlash().get();
            GALAXY.cosmeticDebris = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.SHADOW_DEBRIS.get();
            GALAXY.quality = particles == 0 ? 1 : particles == 1 ? .65 : .4;
            GALAXY.film = film || ShadowStage.watched(a.cue); GALAXY.space = space;
            held = a.caught.stream().filter(e -> !e.isRemoved() && e.isAlive()).toList();
            GALAXY.caught = held.stream().map(e -> { Vec3 at = e.getPosition(partial); return new double[] {at.x, at.y + e.getBbHeight() / 2, at.z, e.getBbWidth(), e.getBbHeight()}; }).toArray(double[][]::new);
            GALAXY.draw(a.cue, a.floor, age);
            }
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            Matrix4f m = event.getPoseStack().last().pose();
            flush(buffers, m, GlowMesh.DARK);
            flush(buffers, m, GlowMesh.SOLID);
            if (space && !(galaxy && GalaxyCamera.away(age, a.cue.height())) && mc.level.getEntity(a.cue.holder()) instanceof Player p) {
                himself(mc, event.getPoseStack(), buffers, p, a.cue, cam, partial);
                if (age < ShadowRules.GALAXY_BURST) for (int i = 0; i < held.size(); i++) hangs(mc, event.getPoseStack(), buffers, held.get(i), GalaxyCamera.hung(i, held.size(), age, a.cue.yaw()), a.cue, cam, partial);
            }
            flush(buffers, m, GlowMesh.LIGHT);
        }
    }

    /** One of his enemies, out there on the strings. The real one hangs over the ground meanwhile. */
    private static void hangs(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers, net.minecraft.world.entity.LivingEntity e, double[] at, LegendVfxCue cue, Vec3 cam, float partial) {
        PoseStack local = ShadowRenderPose.copy(pose);
        local.translate(cue.tx() + at[0] - cam.x, cue.ty() + GalaxyCamera.HIGH + at[1] - cam.y, cue.tz() + at[2] - cam.z);
        float size = Math.min(1, 3.4f / Math.max(.1f, e.getBbHeight()));
        local.scale(size, size, size);
        local.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) at[3]));
        local.translate(0, e.getBbHeight() / 2, 0);
        local.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) (14 * Math.sin(at[3] * .05))));
        local.translate(0, -e.getBbHeight() / 2, 0);
        @SuppressWarnings("unchecked") EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) (EntityRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(e);
        try (var diagnostic = AnimationDiagnostics.begin("shadow-almighty-caught", e, local, renderer)) {
            renderer.render(e, e.getYRot(), partial, local, buffers, LightTexture.FULL_BRIGHT);
            diagnostic.complete();
        } finally { buffers.endBatch(); }
    }

    private static void himself(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers, Player p, LegendVfxCue cue, Vec3 cam, float partial) {
        PoseStack local = ShadowRenderPose.copy(pose);
        local.translate(cue.tx() - cam.x, cue.ty() + AlmightyCamera.HIGH - cam.y, cue.tz() - cam.z); // the same height in both films
        @SuppressWarnings("unchecked") EntityRenderer<Player> renderer = (EntityRenderer<Player>) mc.getEntityRenderDispatcher().getRenderer(p);
        float yaw = cue.yaw() - 90, body = p.yBodyRot, bodyOld = p.yBodyRotO, head = p.yHeadRot, headOld = p.yHeadRotO, look = p.getXRot(), lookOld = p.xRotO;
        p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = yaw;
        p.setXRot(0);
        p.xRotO = 0;
        try (var diagnostic = AnimationDiagnostics.begin("shadow-almighty", p, local, renderer)) {
            renderer.render(p, yaw, partial, local, buffers, LightTexture.FULL_BRIGHT);
            buffers.endBatch();
            diagnostic.complete();
        } finally {
            p.yBodyRot = body; p.yBodyRotO = bodyOld; p.yHeadRot = head; p.yHeadRotO = headOld;
            p.setXRot(look);
            p.xRotO = lookOld;
        }
    }

    /** The effect that lies on an awakened black slime, in both of its bodies, and its wings. */
    private static void stays(Player p, boolean eyes, float partial, long now, Vec3 cam, double full) {
        ShadowState s = ShadowSlime.of(p);
        float[] open = WINGS.get(p);
        if (!s.awake() && open == null || p.isInvisible() || p.isSpectator() || !p.isAlive()) return;
        Vec3 at = p.getPosition(partial);
        double far = cam.distanceTo(at);
        if (far > 72) return;
        SCENES.quality = full * (far > 28 ? .6 : 1);
        ClientLevel level = (ClientLevel) p.level();
        boolean slime = s.slime() && p.getBbHeight() < 1;
        SCENES.aura(at.x, at.y, at.z, slime ? .84 : .6, slime ? .58 : p.getBbHeight(), s.share(), slime, eyes, now + partial, p.getId(), p.onGround() ? (x, y, z) -> ground(level, x, y, z) : null);
        if (open == null) {
            if (!s.wings()) return;
            WINGS.put(p, open = new float[] {0, now + partial});
        }
        float time = now + partial, step = Math.max(0, Math.min(5, time - open[1])) / 9f;
        open[1] = time;
        open[0] = Mth.clamp(open[0] + (s.wings() ? step : -step), 0, 1);
        if (open[0] <= 0 && !s.wings()) { WINGS.remove(p); return; }
        if (eyes) return;
        boolean flies = p.getAbilities().flying || !p.onGround();
        double beat = flies ? Math.sin(time * (p.getDeltaMovement().y > .05 ? .55 : .24)) : .15 * Math.sin(time * .06), spread = open[0] * open[0] * (3 - 2 * open[0]) * (flies ? 1 : .55);
        SCENES.wings(at.x, at.y - (p.isCrouching() ? .2 : 0), at.z, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), spread, beat, time, 1);
    }

    /** Where they were a moment ago, only light is left of them. */
    private static void images(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers, float partial, long now, Vec3 cam) {
        IMAGES.removeIf(i -> i.who.isRemoved() || i.who.level() != mc.level || now < i.start || now - i.start >= i.life);
        if (IMAGES.isEmpty()) return;
        for (Image i : IMAGES) {
            float left = 1 - (now - i.start + partial) / i.life;
            if (left <= 0 || cam.distanceToSqr(i.at) > 96 * 96) continue;
            int k = Mth.clamp((int) (255 * left * left * i.strong), 0, 255);
            PoseStack local = ShadowRenderPose.copy(pose);
            local.translate(i.at.x - cam.x, i.at.y - cam.y, i.at.z - cam.z);
            @SuppressWarnings("unchecked") EntityRenderer<Player> renderer = (EntityRenderer<Player>) mc.getEntityRenderDispatcher().getRenderer(i.who);
            VertexConsumer light = new Light(buffers.getBuffer(Types.ALL[GlowMesh.LIGHT]), 0x8A * k / 255, 0x3C * k / 255, k), nothing = new Light(null, 0, 0, 0);
            float was = i.who.yBodyRot, wasOld = i.who.yBodyRotO;
            i.who.yBodyRot = i.who.yBodyRotO = i.yaw;
            try(var diagnostic=AnimationDiagnostics.begin("shadow-afterimage",i.who,local,renderer)) {
                renderer.render(i.who, i.yaw, partial, local, type -> type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS ? light : nothing, LightTexture.FULL_BRIGHT);
                diagnostic.complete();
            } finally {
                i.who.yBodyRot = was;
                i.who.yBodyRotO = wasOld;
            }
        }
        buffers.endBatch(Types.ALL[GlowMesh.LIGHT]);
    }

    /** Takes only the shape of what is drawn and fills it with one color of light. */
    private record Light(VertexConsumer out, int r, int g, int b) implements VertexConsumer {
        private static final float U = 64 / 512f, V = 192 / 512f;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (out != null) out.addVertex(x, y, z).setUv(U, V).setColor(r, g, b, 255);
            return this;
        }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    /** The ground shakes, as much as the distortion setting of the player allows. Pitch, yaw and roll. */
    static double[] shake(Vec3 cam, double partial) {
        Minecraft mc = Minecraft.getInstance();
        double allowed = mc.options.screenEffectScale().get(), shake = 0;
        if (ACTIVE.isEmpty() || mc.level == null || allowed <= 0 || mc.isPaused()) return new double[3];
        double time = mc.level.getGameTime() + partial;
        for (Active a : ACTIVE) {
            double t = a.age(time), far = cam.distanceTo(new Vec3(a.cue.tx(), a.cue.ty(), a.cue.tz())), r = Math.max(8, a.cue.radius()), e = t - a.cue.height(); // e: since it opened
            if (a.expired(mc.level, time) || t < 0) continue;
            double s = switch (a.cue.power()) {
                case "shadow_biome" -> {
                    double k = e < 0 ? .3 * Mth.clamp(1 + e / 26, 0, 1) : 0;
                    for (double at : ShadowRules.SURGE) { double q = e - at * ShadowRules.spread(ShadowRules.Strike.BIOME); if (q >= 0) k = Math.max(k, (1.7 + 1.2 * at) * Math.exp(-q / 30)); }
                    yield k * Mth.clamp(1.15 - far / (r * 4), 0, 1);
                }
                case "shadow_world" -> ShadowStage.watches(a.cue) && AlmightyCamera.space(t, a.cue.height()) ? 0 : (e < 0 ? .25 * Mth.clamp((t - ShadowRules.WORLD_PULL) / 20, 0, 1) * Mth.clamp((ShadowRules.WORLD_HUSH - t) / 8, 0, 1) : 1.9 * Math.exp(-e / 46)) * Mth.clamp(1.15 - far / (r * 4), 0, 1);
                case "shadow_galaxy" -> ShadowStage.watches(a.cue) ? e >= 0 && e < 30 ? .5 * Math.exp(-e / 12) : 0 : e < 0 ? .2 * Mth.clamp((t - ShadowRules.GALAXY_PULL) / 20, 0, 1) * Mth.clamp((ShadowRules.GALAXY_HUSH - t) / 8, 0, 1) : .8 * Math.exp(-e / 20);
                case "shadow_box_blast" -> (e < 0 ? 0 : 1.3 * Math.exp(-e / 18)) * Mth.clamp(1.2 - far / (r * 3), 0, 1);
                case "shadow_atomic" -> (e < 0 ? 0 : 1.1 * Math.exp(-e / 9)) * Mth.clamp(1.2 - far / (r * 4), 0, 1);
                case "shadow_charge" -> a.cue.radius() >= 3 ? .35 * Mth.clamp((time - a.start) / 130, 0, 1) * (1 - SCENES.hush) * Mth.clamp(1.2 - far / 40, 0, 1) : 0;
                default -> 0;
            };
            shake = Math.max(shake, s);
        }
        shake *= allowed;
        return new double[] {shake * (Math.sin(time * 2.9) * .6 + Math.sin(time * 4.7 + 1) * .4), shake * (Math.sin(time * 3.3 + 2) * .6 + Math.sin(time * 5.3) * .4) * .7, shake * Math.sin(time * 2.3 + .7) * .6};
    }

    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (ACTIVE.isEmpty()) return;
        double[] s = shake(event.getCamera().getPosition(), event.getPartialTick());
        event.setPitch((float) (event.getPitch() + s[0]));
        event.setYaw((float) (event.getYaw() + s[1]));
        event.setRoll((float) (event.getRoll() + s[2]));
    }
}
