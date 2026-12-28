package dev.yucktheslime.tensurahearthwright.modules.dragon.water;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;

/** The Water True Dragon breathes and swims underwater, and hunts Ice and Fire's sea serpents. Wild and bonded ones both do. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class WaterDragon {
    public static final String SPECIES = "elemental_water";
    static final double SIGHT = 64;
    static final int LOOK_EVERY = 40;

    private static final class Hunt {
        LivingEntity prey;
        HuntPlan plan;
        double surface;
        Vec3 cruise;
        int cruiseTime;
    }

    private static final Map<TrueDragonEntity, Hunt> HUNTS = new WeakHashMap<>();

    private WaterDragon() {}

    public static boolean is(TrueDragonEntity dragon) { return SPECIES.equals(dragon.getSpecies()); }

    /** Water has no affinity of its own, so its breath and aura use the Elemental one. */
    public static String affinity(String species) { return SPECIES.equals(species) ? "elemental" : species; }

    /** Plays the swimming animation. Works on both sides. */
    public static boolean swims(TrueDragonEntity dragon) {
        return is(dragon) && !dragon.isHumanoidForm() && dragon.isInWater() && dragon.getFluidHeight(FluidTags.WATER) > dragon.getBbHeight() * 0.4;
    }

    /** While this is true the boss brain must not pick other moves or land the dragon. Resting between dives, it fights as usual. */
    public static boolean busy(TrueDragonEntity dragon) {
        if (!is(dragon) || dragon.level().isClientSide) return false;
        Hunt h = HUNTS.get(dragon);
        return h != null && h.plan != null && h.plan.phase != HuntPlan.Phase.REST;
    }

    /** Ice and Fire is only named by ID, so it isn't needed to run. */
    static boolean isSerpent(Entity e) { return isSerpent(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())); }

    static boolean isSerpent(ResourceLocation id) { return id != null && id.getNamespace().equals("iceandfire") && id.getPath().contains("sea_serpent"); }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof TrueDragonEntity dragon) || !is(dragon)) return;
        dragon.setNoGravity(false); // in case the server stopped in the middle of a dive
        dragon.setPathfindingMalus(PathType.WATER, 0f);
        dragon.setPathfindingMalus(PathType.WATER_BORDER, 0f);
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TrueDragonEntity dragon) || !(dragon.level() instanceof ServerLevel level) || !is(dragon)) return;
        dragon.setAirSupply(dragon.getMaxAirSupply()); // breathes underwater, in both forms
        if(OceanGuardian.managed(dragon)){Hunt old=HUNTS.remove(dragon);if(old!=null)old.plan=null;return;}
        Hunt h = HUNTS.computeIfAbsent(dragon, d -> new Hunt());
        if (!mayHunt(level, dragon)) { stop(dragon, h); return; }
        if (h.plan != null && !stillThere(dragon, h.prey)) stop(dragon, h);
        if (h.plan == null) {
            if ((dragon.tickCount + dragon.getId()) % LOOK_EVERY == 0) look(level, dragon, h);
            if (h.plan == null) { swim(level, dragon, h); return; }
        }
        hunt(level, dragon, h);
    }

    static boolean mayHunt(ServerLevel level, TrueDragonEntity dragon) {
        if (!SuperPatchConfig.BOSS_AI_ENABLED.get() || !dragon.isAlive() || dragon.isHumanoidForm() || dragon.isVehicle() || dragon.isLeashed()) return false;
        if (dragon.getLastHurtByMob() instanceof Player && dragon.tickCount - dragon.getLastHurtByMobTimestamp() < 200) return false; // defends itself first
        return level.hasNearbyAlivePlayer(dragon.getX(), dragon.getY(), dragon.getZ(), 128);
    }

    private static boolean stillThere(TrueDragonEntity dragon, LivingEntity prey) {
        return prey != null && prey.isAlive() && prey.level() == dragon.level() && dragon.distanceTo(prey) < SIGHT * 1.6;
    }

    private static void look(ServerLevel level, TrueDragonEntity dragon, Hunt h) {
        level.getEntitiesOfClass(LivingEntity.class, dragon.getBoundingBox().inflate(SIGHT), e -> e.isAlive() && isSerpent(e) && !dragon.isAlliedTo(e))
            .stream().min(Comparator.comparingDouble(dragon::distanceToSqr)).ifPresent(prey -> {
                h.prey = prey;
                h.plan = new HuntPlan();
                dragon.setTarget(null);
                dragon.getNavigation().stop();
                sound(level, dragon.position(), SoundEvents.ENDER_DRAGON_FLAP, 4f, 0.8f);
            });
    }

    private static void stop(TrueDragonEntity dragon, Hunt h) {
        if (h.plan == null) return;
        boolean flying = busy(dragon);
        if (dragon.getTarget() == h.prey) dragon.setTarget(null);
        h.plan = null;
        h.prey = null;
        dragon.setNoGravity(false);
        if (flying) dragon.setActiveClip("flight_hover", 10); // the normal flight code lands it from here
    }

    private static void hunt(ServerLevel level, TrueDragonEntity dragon, Hunt h) {
        LivingEntity prey = h.prey;
        HuntPlan plan = h.plan;
        HuntPlan.Phase before = plan.phase;
        if (!plan.holding() && plan.time % 10 == 0) h.surface = surface(level, prey);
        // the feet come down onto its back; the hold point below is the same distance
        Vec3 grab = prey.position().add(0, prey.getBbHeight() * 0.6, 0);
        Vec3 spot = before == HuntPlan.Phase.CARRY ? below(level, dragon, prey) : null;
        boolean blocked = dragon.horizontalCollision || dragon.verticalCollision;
        double reach = 2.5 + dragon.getBbWidth() * 0.5 + prey.getBbWidth() * 0.5;
        HuntPlan.Event what = plan.step(dragon.position(), grab, h.surface, reach, blocked, dragon.isInWater(), spot);

        if (plan.phase == HuntPlan.Phase.REST) {
            if (before != HuntPlan.Phase.REST) {
                dragon.setNoGravity(false);
                dragon.setDeltaMovement(plan.velocity);
                dragon.setTarget(prey); // spells, breath and claws until the next dive
            }
            if (dragon.isInWater()) chase(dragon, prey);
        } else {
            if (dragon.getTarget() != null) dragon.setTarget(null);
            boolean under = plan.phase == HuntPlan.Phase.CHASE;
            dragon.setNoGravity(true);
            dragon.setAirborne(!under);
            dragon.fallDistance = 0;
            dragon.setDeltaMovement(plan.velocity);
            dragon.hasImpulse = true;
            face(dragon, plan.phase == HuntPlan.Phase.HOVER ? grab.subtract(dragon.position()) : plan.velocity);
            if (plan.phase != before || plan.time % 5 == 0) dragon.setActiveClip(clip(plan.phase), 12);
            if (plan.phase == HuntPlan.Phase.STOOP && plan.time % 2 == 0) level.sendParticles(ParticleTypes.CLOUD, dragon.getX(), dragon.getY() + 2, dragon.getZ(), 4, 1.5, 0.6, 1.5, 0.01);
        }

        float power = (float) dragon.getTacticalBrain().currentPhase().damageMultiplier();
        switch (what) {
            case SCREAM -> sound(level, dragon.position(), SoundEvents.ENDER_DRAGON_GROWL, 5f, 1.3f);
            case GRAB -> {
                splash(level, new Vec3(prey.getX(), h.surface, prey.getZ()), prey.getBbWidth());
                bite(level, dragon, prey, 14 * power);
            }
            case BITE -> bite(level, dragon, prey, 9 * power);
            case SLAMMED -> impact(level, dragon, prey, plan.slam, power);
            default -> { }
        }
        if (plan.holding() && prey.isAlive()) hold(dragon, prey, plan.velocity);
    }

    static String clip(HuntPlan.Phase phase) {
        return switch (phase) {
            case CLIMB -> "flight";
            case HOVER, REST -> "flight_hover";
            case STOOP, SLAM -> "stoop";
            case CHASE -> "swim";
            case CARRY -> "carry";
        };
    }

    /** Hangs under the claws and moves with the dragon. */
    private static void hold(TrueDragonEntity dragon, LivingEntity prey, Vec3 velocity) {
        prey.setPos(dragon.getX() + velocity.x, dragon.getY() + velocity.y - prey.getBbHeight() * 0.6, dragon.getZ() + velocity.z);
        prey.setDeltaMovement(Vec3.ZERO);
        prey.fallDistance = 0;
        prey.hasImpulse = true;
    }

    private static void bite(ServerLevel level, TrueDragonEntity dragon, LivingEntity prey, float damage) {
        prey.hurt(DragonHits.source(dragon, dragon), damage);
        sound(level, prey.position(), SoundEvents.EVOKER_FANGS_ATTACK, 3f, 0.6f);
        level.sendParticles(ParticleTypes.CRIT, prey.getX(), prey.getY() + prey.getBbHeight() * 0.7, prey.getZ(), 20, 0.6, 0.4, 0.6, 0.3);
    }

    private static void impact(ServerLevel level, TrueDragonEntity dragon, LivingEntity prey, Vec3 at, float power) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (ground.getFluidState().is(FluidTags.WATER)) splash(level, at, 3);
        else if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.3, at.z, 160, 2.6, 0.4, 2.6, 0.3);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 5, 1.6, 0.3, 1.6, 0);
        sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 3f, 0.7f);
        prey.setPos(at.x, at.y, at.z);
        prey.hurt(DragonHits.source(dragon, dragon), 26 * power);
    }

    private static void splash(ServerLevel level, Vec3 at, double wide) {
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 200, 1 + wide * 0.5, 0.8, 1 + wide * 0.5, 0.4);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 30, 1 + wide * 0.4, 0.8, 1 + wide * 0.4, 0.08);
        sound(level, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 4f, 0.5f);
    }

    /** The top of the water over the prey, or the prey itself when it is not in water. */
    private static double surface(ServerLevel level, LivingEntity prey) {
        BlockPos.MutableBlockPos p = prey.blockPosition().mutable();
        double top = prey.getY();
        for (int i = 0; i < 48 && level.getFluidState(p).is(FluidTags.WATER); i++, p.move(0, 1, 0)) top = p.getY() + 1;
        return top;
    }

    /** Dry land close by if there is some, else whatever is straight below. */
    private static Vec3 below(ServerLevel level, TrueDragonEntity dragon, LivingEntity prey) {
        Vec3 water = null;
        for (int i = 0; i <= 16; i++) {
            double a = i * Math.PI / 4, r = i == 0 ? 0 : i <= 8 ? 10 : 20;
            Vec3 from = dragon.position().add(Math.cos(a) * r, -1, Math.sin(a) * r);
            if (!level.isLoaded(BlockPos.containing(from))) continue;
            HitResult hit = level.clip(new ClipContext(from, from.add(0, -64, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, dragon));
            if (hit.getType() == HitResult.Type.MISS) continue;
            Vec3 at = hit.getLocation();
            if (!level.getFluidState(BlockPos.containing(at.x, at.y - 0.3, at.z)).isEmpty()) { if (water == null) water = at; continue; }
            return at;
        }
        return water;
    }

    /** In the water with nothing to hunt: swims after whatever it is fighting, or cruises around for a while. */
    private static void swim(ServerLevel level, TrueDragonEntity dragon, Hunt h) {
        if (!swims(dragon) || dragon.isAirborne()) { h.cruise = null; return; }
        LivingEntity target = dragon.getTarget();
        if (target != null) { if (target.isInWater()) chase(dragon, target); return; }
        if (dragon.isPactBound() || (dragon.tickCount / 600) % 2 == 1) { h.cruise = null; return; } // leaves time to come ashore
        if (h.cruise == null || --h.cruiseTime <= 0 || h.cruise.distanceTo(dragon.position()) < 3) {
            h.cruise = null;
            var r = dragon.getRandom();
            Vec3 to = dragon.position().add(r.nextDouble() * 40 - 20, r.nextDouble() * 12 - 7, r.nextDouble() * 40 - 20);
            if (!level.isLoaded(BlockPos.containing(to)) || !level.getFluidState(BlockPos.containing(to)).is(FluidTags.WATER)) return;
            h.cruise = to;
            h.cruiseTime = 160;
        }
        push(dragon, h.cruise.subtract(dragon.position()), 0.32);
    }

    private static void chase(TrueDragonEntity dragon, LivingEntity target) {
        Vec3 to = target.position().subtract(dragon.position());
        String clip = dragon.getActiveClip();
        if (to.length() > 3 + dragon.getBbWidth() * 0.5 && (clip == null || clip.isEmpty() || clip.equals("idle"))) push(dragon, to, 0.7);
    }

    private static void push(TrueDragonEntity dragon, Vec3 to, double speed) {
        Vec3 v = dragon.getDeltaMovement().scale(0.85).add(to.normalize().scale(speed * 0.15));
        dragon.setDeltaMovement(v);
        dragon.hasImpulse = true;
        face(dragon, v);
    }

    private static void face(TrueDragonEntity dragon, Vec3 way) {
        if (way.x * way.x + way.z * way.z < 1e-3) return;
        float want = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90f, now = dragon.getYRot();
        float turn = (float) Math.IEEEremainder(want - now, 360);
        float yaw = now + Math.max(-14f, Math.min(14f, turn));
        dragon.setYRot(yaw);
        dragon.setYBodyRot(yaw);
        dragon.setYHeadRot(yaw);
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
