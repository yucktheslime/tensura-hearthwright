package dev.yucktheslime.tensurahearthwright.modules.dragon.flight;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafSoftAccess;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Two dragons that are after each other in the air: ours, Ice and Fire's, or one of each. {@link DuelPath} has the moves, this puts them on the dragons. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonDuel {
    private static final class Fight {
        final LivingEntity a, b;
        final DuelPath path;
        final DuelPath.Flyer fa = new DuelPath.Flyer(), fb = new DuelPath.Flyer();
        long stepped = Long.MIN_VALUE, wrecked;

        Fight(LivingEntity a, LivingEntity b) {
            this.a = a;
            this.b = b;
            path = new DuelPath(a.getY() >= b.getY()); // whoever is higher hunts first
        }

        DuelPath.Flyer of(LivingEntity e) { return e == a ? fa : fb; }
    }

    /** Both dragons point to the same fight. */
    private static final Map<LivingEntity, Fight> FIGHTS = new WeakHashMap<>();

    private DragonDuel() {}

    public static boolean isIafDragon(Entity e) {
        if (!(e instanceof LivingEntity)) return false;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id.getNamespace().equals("iceandfire") && id.getPath().endsWith("_dragon");
    }

    /** A grown dragon in its own shape that nobody rides. */
    private static boolean fighter(LivingEntity e) {
        if (!e.isAlive() || e.isVehicle() || e.isPassenger() || e.isInWater()) return false;
        if (e instanceof TrueDragonEntity t) return !t.isHumanoidForm() && !t.isChangingForm();
        return isIafDragon(e) && !IafPerson.is(e) && IafSoftAccess.stage(e) >= 3 && IafSoftAccess.aliveDragon(e);
    }

    /** The dragon this one fights, when both want it. */
    public static LivingEntity partner(LivingEntity me) {
        if (!(me instanceof Mob m) || !(m.getTarget() instanceof Mob foe) || foe.getTarget() != me || foe.level() != me.level()) return null;
        return fighter(me) && fighter(foe) && me.distanceTo(foe) < 160 ? foe : null;
    }

    private static boolean flies(LivingEntity e) { return e instanceof TrueDragonEntity t ? t.isAirborne() : IafSoftAccess.flying(e); }

    /** Moves this dragon for one tick. False when there is no such fight, and it should fly as usual. */
    public static boolean fly(ServerLevel level, LivingEntity me) {
        LivingEntity foe = partner(me);
        if (foe == null || !flies(me) || !flies(foe)) { FIGHTS.remove(me); return false; }
        Fight f = FIGHTS.get(me);
        if (f == null || f.a != foe && f.b != foe) {
            f = FIGHTS.get(foe);
            if (f == null || f.a != me && f.b != me) {
                f = new Fight(me, foe);
                read(level, f.a, f.fa, true);
                read(level, f.b, f.fb, true);
                FIGHTS.put(foe, f);
            }
            FIGHTS.put(me, f);
        }
        long now = level.getGameTime();
        if (f.stepped != now) {
            f.stepped = now;
            read(level, f.a, f.fa, false);
            read(level, f.b, f.fb, false);
            if (now % 40 == 0) avoidVillages(level, f);
            f.path.step(f.fa, f.fb);
            strike(level, f);
        }
        apply(me, f.of(me));
        return true;
    }

    /** Claws locked, diving or on its back: no spells now. */
    public static boolean busy(LivingEntity me) {
        Fight f = FIGHTS.get(me);
        return f != null && me.level().getGameTime() - f.stepped < 3 && f.path.part != DuelPath.Part.CHASE;
    }

    public static boolean fighting(LivingEntity me) {
        Fight f = FIGHTS.get(me);
        return f != null && me.level().getGameTime() - f.stepped < 3;
    }

    private static void read(ServerLevel level, LivingEntity e, DuelPath.Flyer f, boolean first) {
        Vec3 before = new Vec3(f.x, f.y, f.z);
        f.x = e.getX(); f.y = e.getY(); f.z = e.getZ();
        f.yaw = e.getYRot();
        f.size = e instanceof TrueDragonEntity t ? Math.max(0.6, t.getVisualScale()) : Math.max(0.6, Math.min(1.8, IafSoftAccess.renderSize(e) / 17.0));
        if (Double.isNaN(f.size)) f.size = 1;
        f.rolls = e instanceof TrueDragonEntity;
        BlockPos at = e.blockPosition();
        f.floor = level.hasChunkAt(at) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : e.getY() - 20;
        if (first) {
            Vec3 v = e.getDeltaMovement();
            f.vx = v.x; f.vy = v.y; f.vz = v.z;
        } else if (e.horizontalCollision) { // a hill in the way: over it
            f.vx = (f.x - before.x) * 0.6; f.vz = (f.z - before.z) * 0.6;
            f.vy = Math.max(f.vy, 0.7);
        }
    }

    private static void apply(LivingEntity e, DuelPath.Flyer f) {
        e.setNoGravity(true);
        e.fallDistance = 0;
        e.setDeltaMovement(f.vx, f.vy, f.vz);
        e.hasImpulse = true;
        e.setYRot(f.yaw);
        e.setYBodyRot(f.yaw);
        e.setYHeadRot(f.yaw);
        if (e instanceof TrueDragonEntity t) t.duelPose(f.pose);
        else IafSoftAccess.steer(e, new Vec3(f.x + f.vx * 30, f.y + f.vy * 30, f.z + f.vz * 30),
            f.pose == DuelPath.Pose.LOCK ? -60f : (float) Math.max(-60, Math.min(40, -Math.toDegrees(Math.atan2(f.vy, Math.max(0.35, Math.hypot(f.vx, f.vz)))))));
    }

    private static void strike(ServerLevel level, Fight f) {
        if (f.fa.strikes) claw(f.a, f.b);
        if (f.fb.strikes) claw(f.b, f.a);
        if (f.path.part != DuelPath.Part.LOCK) return;
        double x = (f.a.getX() + f.b.getX()) / 2, z = (f.a.getZ() + f.b.getZ()) / 2, floor = Math.max(f.fa.floor, f.fb.floor);
        if (Math.min(f.a.getY(), f.b.getY()) - floor < 13 * Math.max(f.fa.size, f.fb.size) && level.getGameTime() - f.wrecked > 18) {
            f.wrecked = level.getGameTime();
            TrueDragonEntity by = f.a instanceof TrueDragonEntity t && (ScarredLand.isChaos(t) || !(f.b instanceof TrueDragonEntity)) ? t : f.b instanceof TrueDragonEntity t2 ? t2 : null;
            if (by != null) ScarredLand.wreck(level, by, new Vec3(x, floor, z), 5);
        }
    }

    private static void claw(LivingEntity from, LivingEntity to) {
        double hit = from instanceof TrueDragonEntity t ? 14 * t.getTacticalBrain().currentPhase().damageMultiplier()
            : Math.max(from.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 10 : from.getAttributeValue(Attributes.ATTACK_DAMAGE), to.getMaxHealth() * 0.01);
        to.hurt(from.damageSources().mobAttack(from), (float) hit);
    }

    /** Only two Chaos dragons don't care. Otherwise the place of the fight moves away from a village. */
    private static void avoidVillages(ServerLevel level, Fight f) {
        if (careless(f.a) && careless(f.b)) return;
        Vec3 better = ScarredLand.awayFromVillage(level, new Vec3(f.path.centerX(), f.a.getY(), f.path.centerZ()));
        if (better != null) f.path.around(better.x, better.z);
    }

    private static boolean careless(LivingEntity e) { return e instanceof TrueDragonEntity t && ScarredLand.isChaos(t); }

    /** Ours are moved by their pilot. Ice and Fire's have their own, so they are taken over here while such a fight lasts. */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob e) || e.getTarget() == null || !(e.level() instanceof ServerLevel level) || !isIafDragon(e)) return;
        LivingEntity foe = partner(e);
        if (foe == null) return;
        if (!IafSoftAccess.flying(e)) {
            if (e.tickCount % 20 == 0 && level.canSeeSky(e.blockPosition().above(4))) {
                IafSoftAccess.takeOff(e);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.7, 0));
            }
            return;
        }
        fly(level, e);
    }
}
