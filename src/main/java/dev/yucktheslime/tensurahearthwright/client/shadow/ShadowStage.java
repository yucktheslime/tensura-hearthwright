package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.story.TalkCamera;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * What belongs to an Atomic besides its light: the hum while it gathers, the words, heard and written, the quiet before the last one, the blast, which
 * needs its time to reach whoever is far away, and for the one who lets everything go, the camera. Everything counts from the moment the key was let go.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, value = Dist.CLIENT)
public final class ShadowStage {
    private ShadowStage() {}

    private static final ResourceLocation WORDS = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/gui/shadow/words.png");
    /** How near one has to be to have the words of somebody else on the screen. */
    private static final double READS = 64;

    private record Running(LegendVfxCue cue, Strike strike, ClientLevel level, long start) {
        double age(float partial) { return level.getGameTime() - start + partial; }
        boolean mine() { return Minecraft.getInstance().player != null && cue.holder() == Minecraft.getInstance().player.getId(); }
    }
    private static final List<Running> RUNNING = new ArrayList<>();

    /** The full release of this player, seen like in a film, how they looked at the world before, and whether they sneaked a moment ago. */
    private static Running film;
    private static CameraType before;
    private static boolean sneaked;
    private static double lift, lifted;

    // ---- what is heard ----

    private static ResourceLocation sound(String name) { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow." + name); }

    /** at null: right in the ears. */
    private static void play(String name, Vec3 at, double loud, int delay) {
        var s = new SimpleSoundInstance(sound(name), SoundSource.PLAYERS, (float) loud, 1, RandomSource.create(), false, 0, at == null ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR,
            at == null ? 0 : at.x, at == null ? 0 : at.y, at == null ? 0 : at.z, at == null);
        var sounds = Minecraft.getInstance().getSoundManager();
        if (delay > 0) sounds.playDelayed(s, delay);
        else sounds.play(s);
    }

    /** One of the Atomics was let go. */
    static void begin(ClientLevel level, LegendVfxCue cue) {
        Strike s = GlowScenes.strike(cue);
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.player == null) return;
        Running r = new Running(cue, s, level, level.getGameTime());
        RUNNING.add(r);
        boolean mine = r.mine();
        int wait = Math.round(cue.height());
        Vec3 mouth = mine ? null : new Vec3(cue.fx(), cue.fy() + cue.holderHeight() * .85, cue.fz()), at = new Vec3(cue.tx(), cue.ty(), cue.tz());
        if (GlowScenes.speaks(cue)) {
            if (ShadowRules.speaks(s)) {
                play("voice_i", mouth, 1, ShadowRules.I);
                play("voice_am", mouth, 1, ShadowRules.AM);
                if (s.around()) play("voice_range", mouth, 1, ShadowRules.RANGE);
                play("pull", mouth, .55, ShadowRules.silence(s) - 19);
            }
            if (s != Strike.RECOVERY) play("whisper", mouth, s == Strike.QUIET ? .6 : 1, ShadowRules.whisper(s));
        }
        double far = Math.max(0, mc.player.position().distanceTo(at) - 20);
        int late = mine ? 0 : (int) Math.min(40, far / 17); // light is quicker than sound
        play(switch (s) { case BOX -> "box_blast"; case BIOME -> "release"; case RECOVERY -> "heal"; default -> "atomic"; }, mine && s == Strike.BIOME ? null : at, s == Strike.QUIET ? .3 : 1, wait + late);
        if (!mine || s != Strike.BIOME || !GlowScenes.speaks(cue) || !SuperPatchConfig.SHADOW_CINEMA.get() || mc.getCameraEntity() != mc.player) return;
        cut();
        film = r;
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        sneaked = true;
        lift = lifted = 0;
    }

    /** The light begins to gather around somebody. */
    static void gather(ClientLevel level, LegendVfxCue cue) { Minecraft.getInstance().getSoundManager().play(new Hum(level, cue)); }

    /** The hum goes on for as long as the light gathers, rises with it, steps back for the words, and is cut off for the quiet. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final ClientLevel level;
        private final int holder;
        private final double full, loud;

        Hum(ClientLevel level, LegendVfxCue cue) {
            super(SoundEvent.createVariableRangeEvent(sound("charge")), SoundSource.PLAYERS, RandomSource.create());
            this.level = level;
            this.holder = cue.holder();
            this.full = cue.radius() >= 3 ? 80 : cue.radius() >= 2 ? 60 : 50;
            this.loud = cue.radius() >= 3 ? 1 : .8;
            looping = true;
            delay = 0;
            volume = 0;
            x = cue.fx();
            y = cue.fy() + 1;
            z = cue.fz();
        }

        @Override public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            double[] c = ShadowGlow.gathers(level, holder);
            if (c == null || Minecraft.getInstance().level != level) { stop(); return; }
            double rise = Math.min(1, c[1] / full), k = c[0] * (.35 + .65 * rise) * loud;
            for (Running r : RUNNING) if (r.cue.holder() == holder && GlowScenes.speaks(r.cue)) {
                double age = r.age(0);
                if (ShadowRules.speaks(r.strike)) k *= age >= ShadowRules.silence(r.strike) - 1 ? 0 : 1 - .55 * Mth.clamp(age / 4, 0, 1);
            }
            volume = (float) k;
            pitch = (float) (.82 + .38 * rise);
            Entity e = level.getEntity(holder);
            if (e == null) return;
            x = e.getX();
            y = e.getY() + 1;
            z = e.getZ();
        }
    }

    // ---- what is written ----

    /** With the film on, nothing else is on the screen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Pre event) {
        if (film == null || event.isCanceled()) return;
        event.setCanceled(true);
        write(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) { if (film == null && !RUNNING.isEmpty()) write(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false)); }

    private static void write(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        for (Running r : RUNNING) {
            boolean mine = r.mine();
            if (!GlowScenes.speaks(r.cue) || !mine && (mc.player == null || mc.player.distanceToSqr(r.cue.fx(), r.cue.fy(), r.cue.fz()) > READS * READS)) continue;
            double age = r.age(partial), wait = r.cue.height(), life = r.cue.life();
            float bar = mine ? (float) (h * ShadowWords.bars(r.strike, age, wait, life)) : 0;
            if (bar > .1f) {
                g.pose().pushPose();
                g.pose().translate(0, bar - h, 0);
                g.fill(0, 0, w, h, 0xFF000000);
                g.pose().translate(0, 2 * h - 2 * bar, 0);
                g.fill(0, 0, w, h, 0xFF000000);
                g.pose().popPose();
            }
            if (r == film && age < 60 && bar > 12) g.drawCenteredString(mc.font, ShadowSlime.text("film.skip"), w / 2, h - Math.round(bar / 2) - 4, 0x8A7FA0);
            List<ShadowWords.Word> words = ShadowWords.at(r.strike, age, wait);
            if (words.isEmpty()) continue;
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            for (ShadowWords.Word q : words) {
                float k = (float) (q.size() * h / q.h());
                g.pose().pushPose();
                g.pose().translate(w / 2f + q.x() * h, h / 2f + q.y() * h, 0);
                g.pose().scale(k, k, 1);
                g.pose().translate(-q.w() / 2f, -q.h() / 2f, 0);
                g.setColor(1, 1, 1, (float) Mth.clamp(q.alpha(), 0, 1));
                g.blit(WORDS, 0, 0, q.w(), q.h(), q.u(), q.v(), q.w(), q.h(), ShadowWords.WIDE, ShadowWords.HIGH);
                g.pose().popPose();
            }
            g.setColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
        }
    }

    // ---- what is seen, for the one who lets everything go ----

    public static boolean filming() { return film != null; }

    private static void cut() {
        if (film == null) return;
        film = null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && before != null) mc.options.setCameraType(before);
        mc.levelRenderer.needsUpdate();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (RUNNING.isEmpty() && film == null) return;
        Minecraft mc = Minecraft.getInstance();
        RUNNING.removeIf(r -> r.level != mc.level || r.age(0) < 0 || r.age(0) > r.cue.life());
        boolean sneaks = mc.options.keyShift.isDown();
        if (film != null && (!RUNNING.contains(film) || mc.player == null || !mc.player.isAlive() || mc.getCameraEntity() != mc.player || sneaks && !sneaked)) cut();
        sneaked = sneaks;
    }

    /** Where the camera is now, or null when it is nobody's business. Asked by TalkCameraMixin. */
    public static TalkCamera.View view(float partial) {
        Running r = film;
        Minecraft mc = Minecraft.getInstance();
        if (r == null || mc.level != r.level || mc.player == null) return null;
        double age = r.age(partial), wait = r.cue.height();
        double[] c = Cinema.at(age, wait, r.cue.radius(), r.cue.yaw());
        double reach = Math.max(48, mc.options.getEffectiveRenderDistance() * 16 - 20), out = Math.hypot(c[0], c[2]), k = out > reach ? reach / out : 1; // no further than there is a world to see
        Vec3 mid = new Vec3(r.cue.tx(), r.cue.ty(), r.cue.tz()), at = mid.add(c[0] * k, c[1], c[2] * k), look = mid.add(c[3], c[4], c[5]);
        if (age < wait) {
            HitResult wall = r.level.clip(new ClipContext(look, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (wall.getType() != HitResult.Type.MISS) at = wall.getLocation().add(look.subtract(at).normalize().scale(.25));
        } else {
            double need = Math.max(0, r.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z)) + 2.5 - at.y), step = Mth.clamp(age - lifted, 0, 5); // over hills and trees, without a jolt
            lifted = age;
            lift += (need - lift) * (1 - Math.exp(-step * (need > lift ? .5 : .06)));
            at = at.add(0, lift, 0);
        }
        Vec3 d = look.subtract(at);
        double[] shake = ShadowGlow.shake(at, partial);
        return new TalkCamera.View(at, (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90 + shake[1]), (float) (-Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))) + shake[0]));
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) { if (film != null) event.setFOV(56); }

    /** From so far away the land would drown in fog. */
    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (film == null || Minecraft.getInstance().player == null || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        float far = (float) event.getCamera().getPosition().distanceTo(Minecraft.getInstance().player.position());
        event.setNearPlaneDistance(event.getNearPlaneDistance() + far);
        event.setFarPlaneDistance(event.getFarPlaneDistance() + far);
        event.setCanceled(true);
    }
}
