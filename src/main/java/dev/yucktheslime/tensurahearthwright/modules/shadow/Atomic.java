package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The strike of the shadow slime. While the key is held, dark violet rings gather around the blade; let go, a line of light flies to the place the
 * player looks at and everything there is swallowed by a growing dome. All-Range does the same from the player outwards. Only enemies are hurt, and
 * no block changes, except by the unsealed one: a server has to allow it, the player has to want it, and even then it only tears natural land open.
 */
public final class Atomic {
    private Atomic() {}

    private static final ResourceKey<DamageType> KIND = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "atomic"));
    /** Ticks the light needs to get there, and ticks the front needs to its edge. */
    private static final int FLIGHT = 13, SPREAD = 13, SPREAD_AROUND = 22, MOST_HIT = 80;
    private static final double SIGHT = 28;

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final List<Crater> CRATERS = new ArrayList<>();

    /** Which strike a player's own strength allows. */
    public static boolean may(ServerPlayer p, Strike strike) {
        ShadowState s = ShadowSlime.of(p);
        return switch (strike) {
            case QUIET -> s.path() == ShadowState.Path.SUPPRESSED && s.growth() == ShadowRules.QUIET;
            case ATOMIC -> s.has(ShadowRules.ATOMIC);
            case ALL_RANGE -> s.has(ShadowRules.WHOLE);
            case UNSEALED -> s.has(ShadowRules.WHOLE) && s.unsealed() && SuperPatchConfig.SHADOW_UNSEALED.get();
        };
    }

    public static double radius(Strike strike) { return strike.around() ? SuperPatchConfig.SHADOW_RANGE.get() : strike.radius; }

    /** Every tick while the key is held. False ends it. */
    public static boolean charge(ServerPlayer p, Strike strike, int held) {
        if (!may(p, strike) || !p.isAlive() || ShadowSlime.of(p).slime()) return false;
        int full = strike.charge;
        if (held % 10 == 0) ShadowSlime.show(p, "shadow_charge", true, p.position(), 1.4 + 1.6 * Math.min(1, held / (double) full) + (strike.around() ? 1.2 : 0));
        if (strike != Strike.QUIET && held % 15 == 0 && held < full) ShadowSlime.sound(p, SoundEvents.BEACON_AMBIENT, 1.4f, 0.5f + 0.9f * held / full);
        if (held == full) {
            ShadowSlime.sound(p, SoundEvents.BELL_RESONATE, 1, 1.4f);
            p.displayClientMessage(ShadowSlime.text("ready").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        return true;
    }

    /** Where it will land: the enemy in sight, or the place. */
    private static Vec3 aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(SIGHT));
        HitResult wall = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? far : wall.getLocation();
        EntityHitResult foe = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1.5), e -> e instanceof LivingEntity l && ShadowSlime.enemy(p, l), 0.6f);
        if (foe != null) return foe.getEntity().position();
        HitResult floor = p.level().clip(new ClipContext(end, end.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return floor.getType() == HitResult.Type.MISS ? end : floor.getLocation();
    }

    /** charged: 0.5 to 1. The magicules are already paid. */
    public static void release(ServerPlayer p, Strike strike, double charged) {
        double radius = radius(strike);
        Vec3 at = strike.around() ? p.position() : aim(p);
        Blast b = new Blast(p, at, radius, ShadowRules.damage(strike, ShadowSlime.power(p), charged, ShadowSlime.of(p).wholeQuiet()), strike);
        BLASTS.add(b);
        ShadowSlime.show(p, strike == Strike.QUIET ? "shadow_quiet" : strike.around() ? "shadow_all_range" : "shadow_atomic", false, at, radius);
        if (strike == Strike.QUIET) ShadowSlime.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.5f);
        else {
            ShadowSlime.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 2, 0.6f);
            p.displayClientMessage(ShadowSlime.text(strike.around() ? "all_range" : "atomic").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
        }
    }

    private static final class Blast {
        final ServerPlayer by;
        final ServerLevel level;
        final Vec3 at;
        final double radius, damage;
        final Strike strike;
        final Set<UUID> hit = new HashSet<>();
        int age;

        Blast(ServerPlayer by, Vec3 at, double radius, double damage, Strike strike) {
            this.by = by;
            this.level = by.serverLevel();
            this.at = at;
            this.radius = radius;
            this.damage = damage;
            this.strike = strike;
            this.age = strike.around() ? -12 : -FLIGHT;
        }

        /** False when it is over. */
        boolean tick() {
            age++;
            if (by.isRemoved() || by.level() != level) return false;
            if (age < 0) return true;
            if (age == 0 && strike != Strike.QUIET) level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.PLAYERS, strike.around() ? 6 : 3, 0.5f);
            int spread = strike.around() ? SPREAD_AROUND : SPREAD;
            double t = 1 - Math.min(1, (age + 1.0) / spread), front = radius * (1 - t * t);
            DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(KIND), by, by);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(front + 2), e -> !hit.contains(e.getUUID()) && ShadowSlime.enemy(by, e))) {
                double far = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
                if (far > front || hit.size() >= MOST_HIT) continue;
                hit.add(e.getUUID());
                e.invulnerableTime = 0;
                if (!e.hurt(source, (float) (damage * (1 - 0.35 * far / radius))) || strike == Strike.QUIET) continue;
                Vec3 away = new Vec3(e.getX() - at.x, 0, e.getZ() - at.z).normalize();
                e.push(away.x * 0.9, 0.4, away.z * 0.9);
                e.hurtMarked = true;
            }
            if (age < spread) return true;
            if (strike == Strike.UNSEALED) CRATERS.add(new Crater(by, BlockPos.containing(at), (int) radius));
            return false;
        }
    }

    /** Opens the land from the middle outwards, a little every tick, so that the server never has to stop for it. */
    private static final class Crater {
        private static final int LOOKS = 2500, CHANGES = 350;
        final ServerPlayer by;
        final ServerLevel level;
        final BlockPos at;
        final int radius;
        final int[] order;
        int next;

        Crater(ServerPlayer by, BlockPos at, int radius) {
            this.by = by;
            this.level = by.serverLevel();
            this.at = at;
            this.radius = radius;
            int side = radius * 2 + 1;
            List<long[]> all = new ArrayList<>();
            for (int x = -radius; x <= radius; x++) for (int y = -radius / 2; y <= radius; y++) for (int z = -radius; z <= radius; z++) {
                int far = x * x + z * z + (y < 0 ? 4 * y * y : y * y);
                if (far <= radius * radius) all.add(new long[] {far, (long) (x + radius) * side * side + (long) (y + radius) * side + z + radius});
            }
            all.sort((a, b) -> Long.compare(a[0], b[0]));
            order = all.stream().mapToInt(a -> (int) a[1]).toArray();
        }

        boolean tick() {
            if (by.isRemoved() || by.level() != level || !EventHooks.canEntityGrief(level, by)) return false;
            int side = radius * 2 + 1, changed = 0;
            for (int i = 0; i < LOOKS && changed < CHANGES && next < order.length; i++) {
                int n = order[next++], dx = n / (side * side) - radius, dy = n / side % side - radius, dz = n % side - radius;
                BlockPos pos = at.offset(dx, dy, dz);
                if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !ScarredLand.wild(level, pos) || !level.mayInteract(by, pos)) continue;
                BlockState old = level.getBlockState(pos);
                if (!EventHooks.onEntityDestroyBlock(by, pos, old)) continue;
                boolean rim = (dx * dx + dz * dz + (dy < 0 ? 4 * dy * dy : dy * dy)) > (radius - 1.5) * (radius - 1.5);
                boolean floor = rim && dy < 0 && old.isCollisionShapeFullBlock(level, pos);
                level.setBlock(pos, floor ? (level.random.nextInt(9) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.BLACKSTONE).defaultBlockState() : Blocks.AIR.defaultBlockState(), rim ? 3 : 2);
                changed++;
            }
            return next < order.length;
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!BLASTS.isEmpty()) for (Blast b : List.copyOf(BLASTS)) if (!b.tick()) BLASTS.remove(b);
        if (!CRATERS.isEmpty() && !CRATERS.get(0).tick()) CRATERS.remove(0); // one after the other
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BLASTS.clear();
        CRATERS.clear();
    }
}
