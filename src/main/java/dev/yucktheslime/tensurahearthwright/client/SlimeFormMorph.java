package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.client.models.RaceTraitRenderer;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.particles.DustParticleOptions;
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
 * Slime MCA villagers melt into the existing slime blob model and back at random times.
 *
 * Looks only. The villager stays the same MCA entity with the same hitbox, job, family and saved data. No packets are
 * sent: the random roll uses game time and the UUID, so everyone on the server sees the same form.
 */
public final class SlimeFormMorph {
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    private static RaceTraitRenderer blobRenderer;
    private static boolean pushed;

    private static final class State {
        int progress = -1, previous, humanUntil;
        boolean slime, alwaysBlob;
        int fallbackHair = 0x8FD3FF;
    }

    private SlimeFormMorph() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || !e.level().isClientSide || e instanceof Player) return;
        State s = STATES.get(e);
        if (s == null) {
            if (!McaModularAppearanceBridge.isVillagerLike(e)) return;
            STATES.put(e, s = new State());
            readRace(e, s);
        } else if (e.tickCount % 20 == 0) {
            readRace(e, s);
        }
        if (!s.slime && s.progress <= 0) return;

        if (e.hurtTime > 0) s.humanUntil = e.tickCount + 200;
        boolean target = s.slime && RaceVisualHooks.isVisualsEnabled() && !mustStayHuman(e, s)
                && (s.alwaysBlob || SlimeMorphTiming.wantsSlime(seed(e), e.level().getGameTime()));
        if (s.progress < 0) s.progress = target ? SlimeMorphTiming.MORPH_TICKS : 0; // first sight: no transformation
        s.previous = s.progress;
        s.progress = Mth.clamp(s.progress + (target ? 1 : -1), 0, SlimeMorphTiming.MORPH_TICKS);
        if (s.previous != s.progress && s.progress == SlimeMorphTiming.MORPH_TICKS / 2 && !e.isInvisible()) splash(e, s);
    }

    private static void readRace(LivingEntity e, State s) {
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

    private static void splash(LivingEntity e, State s) {
        int rgb = McaHairColor.rgb(e, 0f, s.fallbackHair);
        var dust = new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 1.0f);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            e.level().addParticle(dust, e.getX() + Math.cos(a) * 0.45, e.getY() + 0.2 + 0.3 * e.getRandom().nextDouble(),
                    e.getZ() + Math.sin(a) * 0.45, Math.cos(a) * 0.1, 0.1, Math.sin(a) * 0.1);
        }
        e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL,
                0.5f, 0.9f + 0.2f * e.getRandom().nextFloat(), false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        pushed = false;
        LivingEntity e = event.getEntity();
        State s = STATES.get(e);
        if (s == null || s.progress < 0 || (s.progress == 0 && s.previous == 0) || e.isInvisible()) return;
        float partial = event.getPartialTick();
        float p = Mth.lerp(partial, s.previous, s.progress) / SlimeMorphTiming.MORPH_TICKS;
        PoseStack pose = event.getPoseStack();
        if (SlimeMorphTiming.blobVisible(p)) drawBlob(event, e, s, p, partial);
        if (!SlimeMorphTiming.bodyVisible(p)) {
            event.setCanceled(true);
            return;
        }
        pose.pushPose();
        pushed = true;
        float w = SlimeMorphTiming.bodyWidth(p);
        pose.scale(w, SlimeMorphTiming.bodyHeight(p), w);
    }

    /** Pre runs last and Post runs first, so nothing else sees the squashed pose. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        if (!pushed) return;
        pushed = false;
        event.getPoseStack().popPose();
    }

    private static void drawBlob(RenderLivingEvent.Pre<?, ?> event, LivingEntity e, State s, float p, float partial) {
        if (blobRenderer == null) blobRenderer = new RaceTraitRenderer();
        float ticks = e.tickCount + partial;
        float size = Mth.clamp(e.getBbHeight() / 1.8f, 0.5f, 1.3f);
        float w = size * SlimeMorphTiming.blobWidth(p), h = size * SlimeMorphTiming.blobHeight(p);
        float hop = e.onGround() ? Math.abs(Mth.sin(e.walkAnimation.position(partial) * 0.5f)) * 0.25f * Math.min(1f, e.walkAnimation.speed(partial)) * p : 0f;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0f, hop * size, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)));
        pose.scale(-w, -h, w);
        pose.translate(0f, -1.501f, 0f);
        blobRenderer.renderSlimeBlob(pose, event.getMultiBufferSource(), event.getPackedLight(),
                LivingEntityRenderer.getOverlayCoords(e, 0f), McaHairColor.rgb(e, partial, s.fallbackHair), ticks);
        pose.popPose();
    }

    private static long seed(LivingEntity e) {
        return e.getUUID().getMostSignificantBits() ^ e.getUUID().getLeastSignificantBits();
    }
}
