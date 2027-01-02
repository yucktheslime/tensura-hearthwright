package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;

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

    private static final ResourceLocation WORDS = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/gui/shadow/words.png"), SPEECH = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/gui/shadow/speech.png"), GALAXY = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/gui/shadow/galaxy.png");
    /** How near one has to be to have the words of somebody else on the screen. */
    private static final double READS = 64;

    private static final class Running {
        final LegendVfxCue cue; final Strike strike; final ClientLevel level;
        /** Counted here and not read from the clock of the world, which the server may set back or forward: the words are heard in ticks, too. */
        int ticks;
        Running(LegendVfxCue cue, Strike strike, ClientLevel level) { this.cue = cue; this.strike = strike; this.level = level; }
        double age(float partial) { return ticks + partial; }
        boolean mine() { return Minecraft.getInstance().player != null && cue.holder() == Minecraft.getInstance().player.getId(); }
    }
    private static final List<Running> RUNNING = new ArrayList<>();

    /** The full release of this player, seen like in a film, how they looked at the world before, and whether they sneaked a moment ago. */
    private static Running film;
    private static CameraType before;
    private static boolean forcedThirdPerson;
    /** Whether the bars of the game and of other mods were hidden by this film, and not by the player. */
    private static boolean hidBars;
    /** The game leaves out land it thinks is hidden, and it thinks so from where the player stands. In a film it shall draw all of it. */
    private static boolean culled;
    private static boolean wordsDrawnInPre;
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
        Running r = new Running(cue, s, level);
        RUNNING.add(r);
        boolean mine = r.mine();
        int wait = Math.round(cue.height());
        Vec3 mouth = mine ? null : new Vec3(cue.fx(), cue.fy() + cue.holderHeight() * .85, cue.fz()), at = new Vec3(cue.tx(), cue.ty(), cue.tz());
        if (GlowScenes.speaks(cue)) {
            double voice = SuperPatchConfig.SHADOW_VOICE_VOLUME.get();
            if (s == Strike.WORLD) world(mouth, mine ? null : at, voice);
            else if (s == Strike.GALAXY) galaxy(mouth, mine ? null : at, voice);
            else if (ShadowRules.speaks(s)) {
                String mode = ShadowRules.allRange(s) ? "all_range" : s == Strike.RECOVERY ? "recovery" : "standard";
                // The user supplied these as separate original voice stems. Charge is not baked into them.
                Minecraft.getInstance().getSoundManager().play(new IncantationBed(r, mouth, mode));
                if (s == Strike.ATOMIC) {
                    // User's native joined recording, lengthened on the first syllable only.
                    play("voice_standard_i_am_smooth", mouth, voice, ShadowRules.I);
                } else if (s == Strike.RECOVERY) {
                    play("voice_recovery_i_am_longer", mouth, voice, ShadowRules.I);
                } else {
                    play("voice_" + mode + "_i", mouth, voice, ShadowRules.I);
                    play("voice_" + mode + "_am", mouth, voice, ShadowRules.am(s));
                }
                if (ShadowRules.range(s) >= 0) play(s == Strike.RECOVERY ? "voice_recovery_middle_longer" : "voice_" + mode + "_middle", mouth, voice, ShadowRules.range(s));
                play("atomic_compression_choo", mouth, SuperPatchConfig.SHADOW_RELEASE_VOLUME.get(), ShadowRules.compression(s));
                play(s == Strike.RECOVERY ? "voice_recovery_final_longer" : "voice_" + mode + "_final", mouth, voice, ShadowRules.whisper(s));
            } else play("whisper", mouth, .6 * voice, ShadowRules.whisper(s));
        }
        double far = Math.max(0, mc.player.position().distanceTo(at) - 20);
        int late = mine ? 0 : (int) Math.min(40, far / 17);
        play(switch (s) { case BOX -> "atomic_blast_controlled"; case BIOME -> "atomic_blast_full"; case WORLD, GALAXY -> "almighty_blast"; case RECOVERY -> "atomic_wave_recovery"; default -> "atomic_blast_standard"; },
            mine && s.grand() ? null : at, (s == Strike.QUIET ? .3 : 1) * SuperPatchConfig.SHADOW_BLAST_VOLUME.get(), wait + late);
        if (!mine || !s.grand() || !GlowScenes.speaks(cue) || !SuperPatchConfig.SHADOW_CINEMA.get() || mc.getCameraEntity() != mc.player) return;
        cut();
        film = r;
        hidBars = !mc.options.hideGui;
        culled = mc.smartCull;
        mc.smartCull = false;
        mc.options.hideGui = true; // the words are drawn all the same, see onHud
        before = mc.options.getCameraType();
        // Existing cinematic option authorizes the temporary detached view. Keep an already
        // chosen third-person perspective (front or back), and restore only our own change.
        forcedThirdPerson = before == CameraType.FIRST_PERSON;
        if (forcedThirdPerson) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        sneaked = true;
        lift = lifted = 0;
    }

    /**
     * The world buster has sounds of its own, made by tools/shadow/make_almighty.py. The three lines are only written, with a low tone under each; "I", "AM",
     * "the" and the last word are the recordings the user supplied for his other Atomics.
     */
    private static void world(Vec3 mouth, Vec3 at, double voice) {
        double charge = SuperPatchConfig.SHADOW_CHARGE_VOLUME.get(), release = SuperPatchConfig.SHADOW_RELEASE_VOLUME.get();
        play("almighty_strings", mouth, charge, 0);
        play("almighty_space", mouth, charge, ShadowRules.WORLD_SPACE - 4);
        for (int line : ShadowRules.WORLD_LINES) play("almighty_line", mouth, .8 * voice, line);
        play("voice_all_range_i", mouth, voice, ShadowRules.WORLD_I);
        play("voice_all_range_am", mouth, voice, ShadowRules.WORLD_AM);
        play("voice_all_range_the", mouth, voice, ShadowRules.WORLD_NAME - 8);
        play("almighty_name", mouth, release, ShadowRules.WORLD_NAME);
        play("atomic_compression_choo", mouth, release, ShadowRules.WORLD_HUSH);
        play("voice_all_range_final", mouth, voice, ShadowRules.WORLD_WHISPER);
        play("almighty_fall", at, release, ShadowRules.WORLD_DROP);
    }

    /**
     * The galaxy has sounds of its own, made by tools/shadow/make_almighty.py. What he says is the user's own
     * speech. He made the recording sounds/shadow/voice_almighty.ogg himself; it begins at GALAXY_VOICE, and the ticks of every line stand in ShadowRules.
     */
    private static void galaxy(Vec3 mouth, Vec3 at, double voice) {
        double charge = SuperPatchConfig.SHADOW_CHARGE_VOLUME.get(), release = SuperPatchConfig.SHADOW_RELEASE_VOLUME.get();
        play("almighty_strings", mouth, charge, 0);
        play("almighty_space", mouth, .4 * charge, ShadowRules.GALAXY_SPACE - 4);
        play("almighty_space", mouth, .4 * charge, ShadowRules.GALAXY_SPACE + 180);
        play("almighty_space_on", mouth, .45 * charge, ShadowRules.GALAXY_HUSH - 144);
        play("voice_almighty", mouth, voice, ShadowRules.GALAXY_VOICE); // the whole speech as one recording, made by the user
        for (int named : ShadowRules.GALAXY_NAMED) play("almighty_named", mouth, .45 * release, named);
        play("almighty_line", mouth, .7 * release, ShadowRules.GALAXY_I);
        play("almighty_line", mouth, .7 * release, ShadowRules.GALAXY_AM);
        play("atomic_compression_choo", mouth, release, ShadowRules.GALAXY_HUSH);
        play("almighty_name", mouth, .3 * release, ShadowRules.GALAXY_BURST + 2);
        play("almighty_burst", mouth, .4 * release, ShadowRules.GALAXY_BURST);
    }

    /** Where a film of one of the two big ones is seen from now, or null. */
    private static AlmightyCamera.Shot shot(Running r, double age) {
        double wait = r.cue.height(), radius = r.cue.radius(), yaw = r.cue.yaw();
        return r.strike == Strike.WORLD ? AlmightyCamera.at(age, wait, radius, yaw) : r.strike == Strike.GALAXY ? GalaxyCamera.at(age, wait, radius, yaw) : null;
    }
    private static boolean space(Running r, double age) { return r.strike == Strike.GALAXY ? GalaxyCamera.space(age, r.cue.height()) : AlmightyCamera.space(age, r.cue.height()); }

    /** How somebody holds the arms while the world buster goes on, or null. See {@link AlmightyCamera#pose}. */
    static double[] almighty(net.minecraft.world.entity.player.Player p, float partial) {
        if (RUNNING.isEmpty()) return null;
        for (Running r : RUNNING) if ((r.strike == Strike.WORLD || r.strike == Strike.GALAXY) && r.level == p.level() && r.cue.holder() == p.getId()) return r.strike == Strike.WORLD ? AlmightyCamera.pose(r.age(partial), r.cue.height()) : GalaxyCamera.pose(r.age(partial), r.cue.height());
        return null;
    }

    /** Whether this is the film the viewer is in. */
    static boolean watches(LegendVfxCue cue) { return film != null && film.cue == cue; }
    /** Whether it was, and was seen to its end: the last white is still on the screen. */
    static boolean watched(LegendVfxCue cue) { return back == cue; }
    private static LegendVfxCue back;

    /** A separate, non-looping, mode-length original energy bed, with real-time voice ducking. */
    private static final class IncantationBed extends AbstractTickableSoundInstance {
        private final Running run;
        private double gain;
        IncantationBed(Running run, Vec3 at, String mode) {
            super(SoundEvent.createVariableRangeEvent(sound(mode.equals("standard") ? "atomic_charge_standard_smooth" : mode.equals("recovery") ? "atomic_charge_recovery_longer" : "atomic_charge_" + mode)), SoundSource.PLAYERS, RandomSource.create());
            this.run=run; gain=ShadowRules.bedGain(run.strike,0);
            volume=(float)(gain*SuperPatchConfig.SHADOW_CHARGE_VOLUME.get());
            pitch=1; looping=false; delay=0;
            relative=at==null; attenuation=relative?SoundInstance.Attenuation.NONE:SoundInstance.Attenuation.LINEAR;
            if(at!=null){x=at.x;y=at.y;z=at.z;}
        }
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){
            double age=run.age(0), target=ShadowRules.bedGain(run.strike,age);
            if(Minecraft.getInstance().level!=run.level||age<0||age>=run.cue.height()){stop();return;}
            gain+=(target-gain)*.65; volume=(float)(gain*SuperPatchConfig.SHADOW_CHARGE_VOLUME.get());
        }
    }

    private record HumKey(ClientLevel level,int holder,int seed) {}
    private static final java.util.Map<HumKey,Hum> HUMS=new java.util.HashMap<>();
    /** The same charge may reappear after a brief renderer/network gap: keep one hum per seed. */
    static void gather(ClientLevel level, LegendVfxCue cue) {
        HumKey key=new HumKey(level,cue.holder(),cue.seed());
        Hum old=HUMS.get(key);
        if(old!=null&&!old.isStopped())return;
        Hum hum=new Hum(level,cue);HUMS.put(key,hum);
        Minecraft.getInstance().getSoundManager().play(hum);
    }

    /** The hum goes on for as long as the light gathers, rises with it, steps back for the words, and is cut off for the quiet. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final ClientLevel level;
        private final int holder;
        private final double full, loud;
        private final boolean recoveryRamp;
        private final LegendVfxCue cue;

        Hum(ClientLevel level, LegendVfxCue cue) { this(level, cue, cue.radius() > 2 && cue.radius() < 3); }
        Hum(ClientLevel level, LegendVfxCue cue, boolean recoveryRamp) {
            super(SoundEvent.createVariableRangeEvent(sound(recoveryRamp ? "atomic_charge_recovery_pre" : "atomic_charge_loop")),  SoundSource.PLAYERS, RandomSource.create());
            this.level = level;
            this.cue = cue;
            this.recoveryRamp = recoveryRamp;
            this.holder = cue.holder();
            this.full = cue.radius() >= 3 ? 80 : cue.radius() > 2 ? 110 : cue.radius() >= 2 ? 60 : 50;
            this.loud = cue.radius() >= 3 ? 1 : .8;
            looping = !recoveryRamp;
            delay = 0;
            volume = 0;
            x = cue.fx();
            y = cue.fy() + 1;
            z = cue.fz();
        }

        @Override public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            double[] c = ShadowGlow.gathers(level, holder, cue.seed());
            if (c == null || Minecraft.getInstance().level != level) { stop(); return; }
            if (recoveryRamp && c[1] >= full) {
                Hum loop=new Hum(level,cue,false);
                HUMS.put(new HumKey(level,holder,cue.seed()),loop);
                Minecraft.getInstance().getSoundManager().play(loop);
                stop(); return;
            }
            double rise = Math.min(1, c[1] / full), k = c[0] * (.35 + .65 * rise) * loud;
            for (Running r : RUNNING) if (r.cue.holder() == holder && GlowScenes.speaks(r.cue)) {
                double age = r.age(0);
                // Cross-fade the hold loop into the single fixed-length incantation bed.
                if (ShadowRules.speaks(r.strike)) k *= 1 - Mth.clamp(age / 4, 0, 1);
            }
            volume = (float) (k * SuperPatchConfig.SHADOW_CHARGE_VOLUME.get());
            pitch = recoveryRamp ? 1 : (float) (.82 + .38 * rise);
            Entity e = level.getEntity(holder);
            if (e == null) return;
            x = e.getX();
            y = e.getY() + 1;
            z = e.getZ();
        }
    }

    // ---- what is written ----

    /** With the film on, nothing else is on the screen. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHud(RenderGuiEvent.Pre event) {
        wordsDrawnInPre = false;
        if (RUNNING.isEmpty()) return;
        // If a third-person/other HUD mod already cancels Pre, Post may never run.
        // We still render the invocation words once, without un-canceling another mod's GUI.
        if (film == null && !event.isCanceled()) return;
        if (film != null && !event.isCanceled()) event.setCanceled(true);
        wordsDrawnInPre = true;
        write(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) { if (!wordsDrawnInPre && film == null && !RUNNING.isEmpty()) write(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false)); }

    private static void write(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        try(var diagnostic=AnimationDiagnostics.begin("shadow-hud",mc.player,g.pose(),null)) {
        int w = g.guiWidth(), h = g.guiHeight();
        for (Running r : RUNNING) {
            boolean mine = r.mine();
            if (!GlowScenes.speaks(r.cue) || !mine && (mc.player == null || mc.player.distanceToSqr(r.cue.fx(), r.cue.fy(), r.cue.fz()) > READS * READS)) continue;
            double age = r.age(partial), wait = r.cue.height(), life = r.cue.life();
            if (mc.level != r.level || age < 0 || age >= life) continue;
            float bar = mine ? (float) (h * ShadowWords.bars(r.strike, age, wait, life)) : 0;
            if (bar > .1f) {
                g.pose().pushPose();
                try {
                    g.pose().translate(0, bar - h, 0);
                    g.fill(0, 0, w, h, 0xFF000000);
                    g.pose().translate(0, 2 * h - 2 * bar, 0);
                    g.fill(0, 0, w, h, 0xFF000000);
                } finally { g.pose().popPose(); }
            }
            if (r == film && age < 60 && bar > 12) g.drawCenteredString(mc.font, ShadowSlime.text("film.skip"), w / 2, h - Math.round(bar / 2) - 4, 0x8A7FA0);
            // Recovery has its own word, never the All-Range text.
            if(r.strike==Strike.RECOVERY&&age>=ShadowRules.range(r.strike)&&age<ShadowRules.silence(r.strike)){
                int alpha=(int)(255*Mth.clamp((float)(age-ShadowRules.range(r.strike))/5f,0,1));
                g.pose().pushPose();
                try {
                    g.pose().translate(w/2f,h*.61f,0);g.pose().scale(1.7f,1.7f,1f);
                    g.drawCenteredString(mc.font,ShadowSlime.text("recovery_word"),0,0,(alpha<<24)|0xe8efff);
                } finally { g.pose().popPose(); }
            }
            List<ShadowWords.Word> words = ShadowWords.at(r.strike, age, wait), speech = ShadowWords.speech(r.strike, age, wait);
            if (words.isEmpty() && speech.isEmpty()) continue;
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            try {
                for (int n = 0; n < words.size() + speech.size(); n++) {
                    boolean said = n >= words.size();
                    ShadowWords.Word q = said ? speech.get(n - words.size()) : words.get(n);
                    float k = (float) (q.size() * h / q.h());
                    g.pose().pushPose();
                    try {
                        g.pose().translate(w / 2f + q.x() * h, h / 2f + q.y() * h, 0);
                        g.pose().scale(k, k, 1);
                        g.pose().translate(-q.w() / 2f, -q.h() / 2f, 0);
                        g.setColor(1, 1, 1, (float) Mth.clamp(q.alpha(), 0, 1));
                        g.blit(said ? r.strike == Strike.GALAXY ? GALAXY : SPEECH : WORDS, 0, 0, q.w(), q.h(), q.u(), q.v(), q.w(), q.h(), ShadowWords.WIDE, said ? r.strike == Strike.GALAXY ? ShadowWords.GALAXY_HIGH : ShadowWords.SPEECH_HIGH : ShadowWords.HIGH);
                    } finally { g.pose().popPose(); }
                }
            } finally {
                g.setColor(1, 1, 1, 1);
                RenderSystem.defaultBlendFunc();
            }
        }
        diagnostic.complete();
        }
    }

    // ---- what is seen, for the one who lets everything go ----

    public static boolean filming() { return film != null; }

    private static void cut() {
        if (film == null) return;
        film = null;
        Minecraft mc = Minecraft.getInstance();
        if (forcedThirdPerson && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && before != null) mc.options.setCameraType(before);
        forcedThirdPerson = false;
        if (hidBars) mc.options.hideGui = false;
        hidBars = false;
        mc.smartCull = culled;
        mc.levelRenderer.needsUpdate();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        HUMS.entrySet().removeIf(e -> e.getKey().level()!=mc.level || e.getValue().isStopped());
        if (mc.level != null && !mc.isPaused() && mc.level.tickRateManager().runsNormally()) { ShadowGlow.keep(mc.level); for (Running r : RUNNING) r.ticks++; }
        if (RUNNING.isEmpty() && film == null) return;
        RUNNING.removeIf(r -> r.level != mc.level || r.age(0) > r.cue.life());
        boolean sneaks = mc.options.keyShift.isDown();
        if (film != null && (film.strike == Strike.WORLD || film.strike == Strike.GALAXY) && film.age(0) >= film.cue.height() + (film.strike == Strike.WORLD ? AlmightyCamera.BACK : GalaxyCamera.BACK)) { back = film.cue; cut(); }
        if (film != null && (!RUNNING.contains(film) || mc.player == null || !mc.player.isAlive() || mc.getCameraEntity() != mc.player || sneaks && !sneaked)) cut();
        sneaked = sneaks;
        // the land is changed far away from the player, who is not where the camera is: look again at what can be seen
        if (film != null && film.strike == Strike.WORLD && film.age(0) >= film.cue.height() && mc.level.getGameTime() % 4 == 0) mc.levelRenderer.needsUpdate();
    }

    /** Where the camera is now, or null when it is nobody's business. Asked by TalkCameraMixin. */
    public static TalkCamera.View view(float partial) {
        Running r = film;
        Minecraft mc = Minecraft.getInstance();
        if (r == null || mc.level != r.level || mc.player == null) return null;
        double age = r.age(partial), wait = r.cue.height();
        AlmightyCamera.Shot shot = shot(r, age);
        if (shot != null && (space(r, age) || age >= ShadowRules.WORLD_RISE && age < wait)) { // nothing stands in the way up there
            Vec3 from = new Vec3(r.cue.tx() + shot.x(), r.cue.ty() + shot.y(), r.cue.tz() + shot.z());
            if (!space(r, age)) from = new Vec3(from.x, Math.max(from.y, r.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(from.x), Mth.floor(from.z)) + 1.6), from.z);
            Vec3 d = new Vec3(r.cue.tx() + shot.lx(), r.cue.ty() + shot.ly(), r.cue.tz() + shot.lz()).subtract(from);
            lifted = age;
            return new TalkCamera.View(from, (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        }
        double[] c = shot != null ? new double[] {shot.x(), shot.y(), shot.z(), shot.lx(), shot.ly(), shot.lz()} : Cinema.at(age, wait, r.cue.radius(), r.cue.yaw());
        double reach = Math.max(48, mc.options.getEffectiveRenderDistance() * 16 - 20), out = Math.hypot(c[0], c[2]), k = out > reach ? reach / out : 1; // no further than there is a world to see
        if (shot != null && age >= wait) { double whole = Math.sqrt(out * out + c[1] * c[1]), near = reach * .98; k = whole > near ? near / whole : 1; c[1] *= k; } // from above as well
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
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (film == null) return;
        AlmightyCamera.Shot shot = shot(film, film.age((float) event.getPartialTick()));
        event.setFOV(shot != null ? shot.fov() : 56);
    }

    /** The picture of the world buster leans a little here and there. */
    @SubscribeEvent
    public static void onLean(ViewportEvent.ComputeCameraAngles event) {
        AlmightyCamera.Shot shot = film == null ? null : shot(film, film.age((float) event.getPartialTick()));
        if (shot != null) event.setRoll(event.getRoll() + (float) shot.roll());
    }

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
