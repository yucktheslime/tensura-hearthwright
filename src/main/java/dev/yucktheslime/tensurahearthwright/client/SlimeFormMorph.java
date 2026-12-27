package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.client.models.RaceTraitRenderer;
import dev.yucktheslime.tensurahearthwright.client.shadow.TensuraSlimeLook;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Slime MCA villagers change into the existing slime blob model and back at random times: they sink into a puddle, shoot up to person height
 * and pop into the other shape.
 *
 * Looks only. The villager stays the same MCA entity with the same hitbox, job, family and saved data. No packets are
 * sent: the random roll uses game time and the UUID, so everyone on the server sees the same form.
 *
 * Slime players change the same way, only faster and when they want to, into Tensura's own slime. The cocoon of an awakening black slime is drawn here too.
 */
public final class SlimeFormMorph {
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    /** Living goo, almost black. */
    private static final int COCOON = 0x1B1424;
    private static final boolean TENSURA = ModCompat.isTensuraLoaded();
    private static RaceTraitRenderer blobRenderer;
    private static boolean redrawing;

    private static final class State {
        int ticks = -1, humanUntil; // ticks into the change that is running, or -1
        boolean known, isSlime, toPerson, slime, alwaysBlob, player, cocoon;
        int length = SlimeMorphTiming.MORPH_TICKS;
        int fallbackHair = 0x8FD3FF, color;
    }

    private SlimeFormMorph() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || !e.level().isClientSide) return;
        boolean player = e instanceof Player;
        State s = STATES.get(e);
        if (s == null) {
            if (player ? ShadowSlime.of(e).color() < 0 : !McaModularAppearanceBridge.isVillagerLike(e)) return;
            STATES.put(e, s = new State());
            s.player = player;
            if (player) s.length = SlimeForm.CHANGE;
            readRace(e, s);
        } else if (player || e.tickCount % 20 == 0) {
            readRace(e, s);
        }
        if (!s.slime && !s.isSlime && s.ticks < 0) return;
        if (player && s.color >= 0 && TENSURA) TensuraSlimeLook.tick(e, s.color);

        if (e.hurtTime > 0) s.humanUntil = e.tickCount + 200;
        boolean target = s.player ? s.slime : s.slime && RaceVisualHooks.isVisualsEnabled() && !mustStayHuman(e, s)
                && (s.alwaysBlob || SlimeMorphTiming.wantsSlime(seed(e), e.level().getGameTime()));
        if (!s.known) { // first sight: no transformation
            s.known = true;
            s.isSlime = target;
        }
        if (s.ticks < 0) {
            if (target == s.isSlime) return;
            s.ticks = 0;
            s.toPerson = s.isSlime;
        } else if (++s.ticks >= s.length) { // a change always finishes before the next one starts
            s.ticks = -1;
            s.isSlime = !s.toPerson;
            return;
        }
        if (e.isInvisible()) return;
        if (s.ticks == at(s, s.toPerson ? SlimeMorphTiming.SPLASH_FROM_SLIME : SlimeMorphTiming.SPLASH_FROM_PERSON)) splash(e, s, 18, 0.1, 0.22, 0.9f);
        if (s.ticks == at(s, SlimeMorphTiming.SHOOTS_UP)) splash(e, s, 10, 0.05, 0.32, 1.2f);
        if (s.ticks == at(s, SlimeMorphTiming.POP)) pop(e, s);
    }

    private static int at(State s, float part) { return Math.round(part * s.length); }

    private static int rgb(LivingEntity e, State s, float partial) { return s.player ? s.fallbackHair : McaHairColor.rgb(e, partial, s.fallbackHair); }

    private static void readRace(LivingEntity e, State s) {
        if (s.player) {
            ShadowState mine = ShadowSlime.of(e);
            s.slime = mine.slime() && mine.color() >= 0;
            s.cocoon = mine.choosing();
            s.color = mine.color();
            if (mine.color() >= 0) s.fallbackHair = RaceColorLock.tensuraSlime(mine.color());
            return;
        }
        s.slime = false;
        if (!e.hasData(ModAttachments.DESCENDANT_TENSURA.get())) return;
        RaceVisualState race = RaceVisualState.resolveForDescendant(e, e.getData(ModAttachments.DESCENDANT_TENSURA.get()));
        s.slime = race.slimeForm();
        s.alwaysBlob = race.isSlimeBlobForm();
        s.fallbackHair = race.appearance().hairColorRgb();
    }

    /** Never melt while hurt, dying, asleep, riding or carried, a baby, or while this player is talking to them. */
    private static boolean mustStayHuman(LivingEntity e, State s) {
        if (e.tickCount < s.humanUntil || !e.isAlive() || e.isSleeping() || e.isPassenger() || e.getBbHeight() < 0.8f) return true;
        Minecraft mc = Minecraft.getInstance();
        return mc.screen != null && mc.crosshairPickEntity == e;
    }

    private static DustParticleOptions dust(LivingEntity e, State s, float size) {
        int rgb = rgb(e, s, 0f);
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
    }

    /** A crown of drops around the puddle. */
    private static void splash(LivingEntity e, State s, int drops, double out, double up, float pitch) {
        var dust = dust(e, s, 1.3f);
        for (int i = 0; i < drops; i++) {
            double a = i * Math.PI * 2 / drops, c = Math.cos(a), n = Math.sin(a);
            e.level().addParticle(dust, e.getX() + c * 0.7, e.getY() + 0.1, e.getZ() + n * 0.7, c * out, up, n * out);
            e.level().addParticle(ParticleTypes.SPLASH, e.getX() + c * 0.8, e.getY() + 0.1, e.getZ() + n * 0.8, c * out * 2, up, n * out * 2);
        }
        e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.6f, pitch, false);
    }

    /** Drops in every direction, a ring along the ground and one soft puff. */
    private static void pop(LivingEntity e, State s) {
        var dust = dust(e, s, 1.6f);
        var random = e.getRandom();
        for (int i = 0; i < 40; i++) {
            double a = i * 2.39996, y = (i + 0.5) / 40 * 1.9, c = Math.cos(a), n = Math.sin(a), v = 0.1 + random.nextDouble() * 0.25;
            e.level().addParticle(dust, e.getX() + c * 0.35, e.getY() + y, e.getZ() + n * 0.35, c * v, 0.05 + random.nextDouble() * 0.2, n * v);
        }
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            e.level().addParticle(ParticleTypes.CLOUD, e.getX() + Math.cos(a) * 0.4, e.getY() + 0.1, e.getZ() + Math.sin(a) * 0.4, Math.cos(a) * 0.22, 0.01, Math.sin(a) * 0.22);
        }
        e.level().addParticle(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 0, 0.02, 0);
        e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.NEUTRAL, 0.9f, 1.5f, false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        if (redrawing) return;
        LivingEntity e = event.getEntity();
        State s = STATES.get(e);
        if (s == null || !s.known || (s.ticks < 0 && !s.isSlime && !s.cocoon) || e.isInvisible()) return;
        float partial = event.getPartialTick();
        event.setCanceled(true);
        if (s.cocoon) {
            float beat = Mth.sin((e.tickCount + partial) * 0.09f);
            drawBlob(event, e, s, 1f, 2.1f + 0.07f * beat, 5f - 0.12f * beat, 0.35f, partial, COCOON);
            return;
        }
        int rgb = rgb(e, s, partial);
        float size = s.player ? 1.05f : Mth.clamp(e.getBbHeight() / 1.8f, 0.5f, 1.3f);
        if (s.ticks < 0) {
            drawBlob(event, e, s, size, 1f, 1f, 0f, partial, rgb);
            return;
        }
        var f = SlimeMorphTiming.frame((s.ticks + partial) / s.length, s.toPerson);
        if (f.body()) drawBody(event, e, s, f, partial);
        if (f.slime()) drawBlob(event, e, s, size, f.width(), f.height(), f.pull(), partial, rgb);
    }

    /** Draws the villager once more, by its own renderer, with every point and color passed through the melt. */
    private static <T extends LivingEntity, M extends EntityModel<T>> void drawBody(RenderLivingEvent.Pre<T, M> event, LivingEntity e, State s, SlimeMorphTiming.Frame f, float partial) {
        float tall = Math.max(0.5f, e.getBbHeight() * 1.1f), melt = f.melt(), time = (e.tickCount + partial) / 20f;
        float line = f.gel() * tall * 1.15f, sag = SlimeMorphTiming.meltHeight(melt), wobble = (float) Math.sin(Math.PI * melt) * 0.04f;
        ShapedBuffers.Shape shape = p -> {
            float part = Mth.clamp(p[1] / tall, 0f, 1f), w = SlimeMorphTiming.meltWidth(melt, part), sway = Mth.sin(part * 10f + time * 8f) * wobble * part;
            p[0] = p[0] * w * f.bodyWidth() + sway;
            p[1] = p[1] * sag * f.bodyHeight();
            p[2] = p[2] * w * f.bodyWidth() + sway * 0.6f;
        };
        ShapedBuffers.Gel gel = f.gel() <= 0f ? y -> 0f : y -> Mth.clamp((line - y) / 0.12f, 0f, 1f);
        var buffers = new ShapedBuffers(event.getMultiBufferSource(), event.getPoseStack(), shape, gel, rgb(e, s, partial));
        redrawing = true;
        try {
            @SuppressWarnings("unchecked") T villager = (T) e;
            event.getRenderer().render(villager, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, event.getPoseStack(), buffers, event.getPackedLight());
        } finally {
            redrawing = false;
        }
    }

    private static void drawBlob(RenderLivingEvent.Pre<?, ?> event, LivingEntity e, State s, float size, float width, float height, float pull, float partial, int rgb) {
        if (blobRenderer == null) blobRenderer = new RaceTraitRenderer();
        float ticks = e.tickCount + partial, w = size * width, h = size * height;
        float hop = s.ticks < 0 && !s.cocoon && e.onGround() ? Math.abs(Mth.sin(e.walkAnimation.position(partial) * 0.5f)) * 0.25f * Math.min(1f, e.walkAnimation.speed(partial)) : 0f;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        if (pull > 0f) {
            float top = 0.5f * h, sway = 0.035f * pull * size;
            buffers = new ShapedBuffers(buffers, pose, p -> {
                float part = Mth.clamp(p[1] / top, 0f, 1f), k = SlimeMorphTiming.pullWidth(pull, part), x = Mth.sin(part * 7f + ticks * 0.75f) * sway * part;
                p[0] = p[0] * k + x;
                p[2] = p[2] * k + x * 0.7f;
            }, y -> 0f, rgb);
        }
        if (s.player && !s.cocoon && TENSURA) {
            pose.pushPose();
            pose.scale(width, height, width);
            boolean drawn = TensuraSlimeLook.draw(e, s.color, ShadowSlime.of(e).awake(), partial, pose, buffers, event.getPackedLight());
            pose.popPose();
            if (drawn) return;
        }
        pose.pushPose();
        pose.translate(0f, hop * size, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)));
        pose.scale(-w, -h, w);
        pose.translate(0f, -1.501f, 0f);
        if (s.cocoon) CocoonDrop.draw(pose, buffers, event.getPackedLight(), LivingEntityRenderer.getOverlayCoords(e, 0f), rgb, ticks);
        else blobRenderer.renderSlimeBlob(pose, buffers, event.getPackedLight(), LivingEntityRenderer.getOverlayCoords(e, 0f), rgb, ticks);
        pose.popPose();
    }

    private static long seed(LivingEntity e) {
        return e.getUUID().getMostSignificantBits() ^ e.getUUID().getLeastSignificantBits();
    }
}
