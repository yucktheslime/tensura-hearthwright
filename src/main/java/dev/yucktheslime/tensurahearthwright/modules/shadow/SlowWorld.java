package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A mind so quick that the world around it seems to crawl: enemies and what they shoot live only every fourth moment while the shadow slime moves
 * and strikes faster than before. Whoever is stronger than the slime still gets every second moment. The same way chained enemies get none at all.
 * Friends, villagers, pets and other players never notice.
 */
public final class SlowWorld {
    private SlowWorld() {}

    public static final double RADIUS = 24;
    private static final ResourceLocation QUICK = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", "slowed_world");

    private static final class Zone {
        final ServerPlayer by;
        final ServerLevel level;
        final long until;
        /** Every how many ticks somebody still lives, asked once per entity. */
        final Map<Integer, Integer> pace = new HashMap<>();

        Zone(ServerPlayer by, long until) {
            this.by = by;
            this.level = by.serverLevel();
            this.until = until;
        }
    }

    private static final List<Zone> ZONES = new ArrayList<>();
    /** Who is held completely, and until when. */
    private static final Map<UUID, Long> HELD = new HashMap<>();

    /** How long it lasts, in ticks: longer the further the slime has come. */
    public static int lasts(ShadowState s) { return s.path() == ShadowState.Path.FULL || s.whole() ? 240 : 120 + 20 * s.growth(); }

    static void begin(ServerPlayer p) {
        end(p);
        ZONES.add(new Zone(p, p.level().getGameTime() + lasts(ShadowSlime.of(p))));
        SlimeForm.put(p.getAttribute(Attributes.MOVEMENT_SPEED), QUICK, 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_SPEED), QUICK, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    static void end(ServerPlayer p) {
        ZONES.removeIf(z -> z.by == p || z.by.getUUID().equals(p.getUUID()));
        SlimeForm.put(p.getAttribute(Attributes.MOVEMENT_SPEED), QUICK, 0, AttributeModifier.Operation.ADD_VALUE);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_SPEED), QUICK, 0, AttributeModifier.Operation.ADD_VALUE);
    }

    public static boolean quick(ServerPlayer p) { return ZONES.stream().anyMatch(z -> z.by == p); }

    /** Called now and then for every slime player. */
    static void check(ServerPlayer p) {
        for (Zone z : ZONES) if (z.by == p) {
            if (p.level().getGameTime() >= z.until || z.level != p.level() || !p.isAlive()) { end(p); return; }
            return;
        }
        if (p.getAttribute(Attributes.ATTACK_SPEED) != null && p.getAttribute(Attributes.ATTACK_SPEED).getModifier(QUICK) != null) end(p);
    }

    static void hold(LivingEntity e, int ticks) {
        // A short Atomic hush must never shorten a longer chain already holding this target.
        HELD.merge(e.getUUID(), e.level().getGameTime() + ticks, Math::max);
        stopMotion(e);
    }

    static void stopMotion(Entity e) {
        if (e.getDeltaMovement().lengthSqr() > 0) {
            e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            e.hurtMarked = true;
        }
    }
    public static boolean held(Entity e) { return HELD.containsKey(e.getUUID()) && e.level().getGameTime() < HELD.get(e.getUUID()); }

    private static int pace(ServerPlayer by, Entity e) {
        if (e instanceof LivingEntity l) return !ShadowSlime.enemy(by, l) ? 1 : ShadowSlime.power(l) > ShadowSlime.power(by) ? 2 : 4;
        if (e instanceof Projectile || e instanceof PrimedTnt) {
            Entity owner = ((TraceableEntity) e).getOwner();
            return owner == by || owner instanceof Player || owner instanceof LivingEntity l && !ShadowSlime.enemy(by, l) ? 1 : 5;
        }
        return 1;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityTick(EntityTickEvent.Pre event) {
        Entity e = event.getEntity();
        if (e.level().isClientSide || ZONES.isEmpty() && HELD.isEmpty() || e instanceof Player || e instanceof LivingEntity l && l.isDeadOrDying()) return;
        long now = e.level().getGameTime();
        Long until = HELD.isEmpty() ? null : HELD.get(e.getUUID());
        if (until != null) {
            if (now < until) { stopMotion(e); skip(event, e); return; }
            HELD.remove(e.getUUID());
        }
        for (Zone z : ZONES) {
            if (z.level != e.level() || now >= z.until || e.distanceToSqr(z.by) > RADIUS * RADIUS) continue;
            int pace = z.pace.computeIfAbsent(e.getId(), id -> pace(z.by, e));
            if (pace > 1 && (now + e.getId()) % pace != 0) skip(event, e);
            return;
        }
    }

    /** The moment passes without them. They can still be hurt in it. */
    private static void skip(EntityTickEvent.Pre event, Entity e) {
        event.setCanceled(true);
        if (e.invulnerableTime > 0) e.invulnerableTime--;
        if (e instanceof LivingEntity l && l.hurtTime > 0) l.hurtTime--;
    }

    /** Somebody new under an old number. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) { if (!event.getLevel().isClientSide()) for (Zone z : ZONES) z.pace.remove(event.getEntity().getId()); }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        ZONES.clear();
        HELD.clear();
    }
}
