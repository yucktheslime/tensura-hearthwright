package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Walls of light that let nobody out: the box of the controlled All-Range Atomic, and the ball of threads that draws itself tight. Every enemy who is
 * inside when it closes stays inside until it opens, however they try, by foot, by wing or by teleport. Friends walk through it.
 */
public final class LightBox {
    static final List<LightBox> ALL = new ArrayList<>();

    final ServerPlayer by;
    final ServerLevel level;
    final Vec3 mid;
    /** Half its width, and its height; a ball has only the first. */
    double half;
    final double high;
    final boolean ball;
    /** Game time at which it opens, unless somebody keeps it closed. */
    long until;
    final Set<UUID> in = new HashSet<>();

    LightBox(ServerPlayer by, Vec3 mid, double half, double high, boolean ball, int ticks) {
        this.by = by;
        this.level = by.serverLevel();
        this.mid = mid;
        this.half = half;
        this.high = high;
        this.ball = ball;
        this.until = level.getGameTime() + ticks;
    }

    /** The one of this player that is still closed. */
    static LightBox of(ServerPlayer p) {
        for (LightBox b : ALL) if (b.by == p && !b.ball) return b;
        return null;
    }

    AABB room() { return ball ? new AABB(mid, mid).inflate(half) : new AABB(mid.x - half, mid.y - 1.5, mid.z - half, mid.x + half, mid.y + high, mid.z + half); }

    private boolean inside(Entity e) {
        if (ball) return e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(mid) <= half;
        return room().contains(e.position());
    }

    /** False when it is open again. */
    boolean tick() {
        if (level.getGameTime() >= until || by.isRemoved() || by.level() != level) return false;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, room().inflate(12), e -> in.contains(e.getUUID()) || ShadowSlime.enemy(by, e))) {
            if (inside(e)) { in.add(e.getUUID()); continue; }
            if (in.contains(e.getUUID())) back(e);
        }
        return true;
    }

    private void back(LivingEntity e) {
        Vec3 at = e.position(), to;
        double edge = Math.min(half * 0.8, e.getBbWidth() / 2 + 0.3);
        if (ball) {
            Vec3 body = at.add(0, e.getBbHeight() / 2, 0), out = body.subtract(mid).normalize();
            to = mid.add(out.scale(Math.max(0, half - 0.25))).subtract(0, e.getBbHeight() / 2, 0);
        } else to = new Vec3(Math.max(mid.x - half + edge, Math.min(mid.x + half - edge, at.x)), Math.max(mid.y - 1.4, Math.min(mid.y + Math.max(0, high - e.getBbHeight() - 0.2), at.y)), Math.max(mid.z - half + edge, Math.min(mid.z + half - edge, at.z)));
        if (!level.noCollision(e, e.getBoundingBox().move(to.subtract(at)).deflate(1.0E-6))) to = new Vec3(e.xo, e.yo, e.zo).distanceToSqr(mid) < at.distanceToSqr(mid) ? new Vec3(e.xo, e.yo, e.zo) : to;
        e.teleportTo(to.x, to.y, to.z);
        Vec3 home = mid.subtract(to);
        e.setDeltaMovement(home.lengthSqr() < 1.0E-4 ? Vec3.ZERO : home.normalize().scale(0.25));
        e.hurtMarked = true;
    }

    private static boolean caught(Entity e) {
        if (e.level().isClientSide) return false;
        for (LightBox b : ALL) if (b.level == e.level() && b.in.contains(e.getUUID())) return true;
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTeleport(EntityTeleportEvent event) { if (!ALL.isEmpty() && caught(event.getEntity())) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTravel(EntityTravelToDimensionEvent event) { if (!ALL.isEmpty() && caught(event.getEntity())) event.setCanceled(true); }
}
