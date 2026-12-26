package dev.yucktheslime.tensurahearthwright.modules.dragon.flight;

import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand;
import dev.yucktheslime.tensurahearthwright.modules.dragon.water.WaterDragon;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Moves a True Dragon. The boss brain picks attacks, this walks, takes off, circles, dives, lands, wanders, and keeps the head on whoever it is
 * breathing at. Server only, once a tick, after the dragon's own tick.
 */
public final class DragonPilot {
    private enum Mode { GROUND, CIRCLE, ROAM, LAND }

    /** Longest time in the air before it comes down, and how long it stays down, in ticks. */
    static final int AIR_TIME = 320, GROUND_TIME = 160, ROAM_TIME = 500;

    private final TrueDragonEntity dragon;
    private Mode mode = Mode.GROUND;
    private int time, rest, closing, side = 1, climb, roamWait = 300;
    private boolean diveHit;
    private Vec3 spot, last = Vec3.ZERO;
    private UUID aim;
    private int aimTime;
    private float aimYaw, aimPitch;
    private Vec3 lure;
    private boolean locked;

    public DragonPilot(TrueDragonEntity dragon) { this.dragon = dragon; }

    /** Holds the body, head and snout on this target for a whole breath. */
    public void aimAt(LivingEntity target, int ticks) {
        aim = target.getUUID();
        aimTime = ticks;
        aimYaw = dragon.getYRot();
        aimPitch = 0;
    }

    public void stopAiming() { aimTime = 0; aim = null; }

    /** Claws locked with another dragon: no spells and no breath until they let go. */
    public boolean grappling() { return locked; }

    /** Walks closer for a while before it uses another ranged attack from the ground. */
    public void closeIn(int ticks) { closing = ticks; }

    public boolean closingIn(LivingEntity target) { return !dragon.isAirborne() && closing > 0 && flat(target) > reach() * 0.8; }

    /** How far the breath would travel to this target, infinity when it can't be aimed there. */
    public double breathDistance(LivingEntity target) {
        if (dragon.isHumanoidForm()) return dragon.distanceTo(target);
        return FlightPlan.breathDistance(flat(target), middle(target) - dragon.getY(), dragon.getVisualScale());
    }

    /** Only under the open sky, with room above its head. In caves and under roofs it stays on foot. */
    public boolean canFly() {
        if (!(dragon.level() instanceof ServerLevel level) || dragon.isInWater()) return false;
        BlockPos at = dragon.blockPosition();
        return dragon.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) - 3
            && level.noCollision(dragon, dragon.getBoundingBox().move(0, 5, 0).inflate(1, 0, 1));
    }

    /** Gives gravity back. Called whenever someone else decides how the dragon moves. */
    private void letGo() {
        if (mode != Mode.GROUND || dragon.isNoGravity()) dragon.setNoGravity(false);
        mode = Mode.GROUND;
        time = 0;
    }

    public void tick(ServerLevel level, LivingEntity target, boolean acting) {
        if (WaterDragon.busy(dragon)) { mode = Mode.GROUND; stopAiming(); return; } // the hunt steers, and handles gravity itself
        if (!dragon.isAlive() || dragon.isHumanoidForm() || dragon.isChangingForm() || dragon.isVehicle() || dragon.isPassenger() || dragon.isLeashed()) {
            stopAiming();
            letGo();
            if (dragon.isAirborne() && dragon.onGround()) dragon.setAirborne(false);
            return;
        }
        if (closing > 0 && !acting) closing--;
        locked = false;
        TrueDragonEntity rival = rival(target);
        if (rival == null) lure = null;
        else if (dragon.tickCount % 40 == 0) // Chaos doesn't care where it fights. The others take it away from villages.
            lure = ScarredLand.isChaos(dragon) ? null : ScarredLand.awayFromVillage(level, dragon.position().add(rival.position()).scale(0.5));
        if (dragon.isAirborne()) air(level, target, acting); else ground(level, target, acting);
        aim(level, target);
        last = dragon.position();
    }

    // ---- on foot

    private void ground(ServerLevel level, LivingEntity target, boolean acting) {
        if (mode != Mode.GROUND) letGo();
        rest++;
        if (target == null) {
            if (!acting && !dragon.isPactBound() && !WaterDragon.is(dragon) && rest > roamWait && canFly()) wander(level);
            return;
        }
        if (acting || aimTime > 0) { // attacks are done standing, facing the target
            dragon.getNavigation().stop();
            if (aimTime <= 0) face(yawTo(target.position()), 4f);
            return;
        }
        double far = flat(target);
        boolean above = target.getY() - dragon.getY() > 6 * dragon.getVisualScale();
        if (rest > 40 && rival(target) != null && canFly()) { takeOff(); return; } // dragons settle it in the air
        if (rest > 60 && (far > reach() * 2.2 || above || rest > GROUND_TIME + dragon.getId() % 80) && canFly()) { takeOff(); return; }
        if (far <= reach() * 0.7) {
            dragon.getNavigation().stop();
            face(yawTo(target.position()), 5f);
            return;
        }
        if (dragon.tickCount % 10 == 0) dragon.getNavigation().moveTo(target, 1.25);
        // Paths are often not found for something this big, so it also just walks there.
        if (dragon.getNavigation().isDone() || dragon.position().distanceToSqr(last) < 0.0009) {
            Vec3 to = target.position().subtract(dragon.position()).multiply(1, 0, 1).normalize();
            Vec3 v = dragon.getDeltaMovement();
            boolean step = dragon.horizontalCollision && dragon.onGround();
            dragon.setDeltaMovement(v.x + (to.x * 0.34 - v.x) * 0.4, step ? 0.55 : v.y, v.z + (to.z * 0.34 - v.z) * 0.4);
            dragon.hasImpulse = true;
            face(yawTo(target.position()), 6f);
        }
    }

    // ---- in the air

    public void takeOff() {
        dragon.getNavigation().stop();
        dragon.setAirborne(true);
        dragon.setActiveClip("takeoff", 28);
        Vec3 v = dragon.getDeltaMovement();
        dragon.setDeltaMovement(v.x, 0.85, v.z);
        dragon.hasImpulse = true;
    }

    private void wander(ServerLevel level) {
        double turn = dragon.getRandom().nextDouble() * Math.PI * 2, far = 40 + dragon.getRandom().nextDouble() * 40;
        Vec3 to = dragon.position().add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
        roamWait = 300 + dragon.getRandom().nextInt(500);
        rest = 0;
        if (!level.isLoaded(BlockPos.containing(to))) return;
        takeOff();
        mode = Mode.ROAM;
        time = 0;
        spot = to;
    }

    private void air(ServerLevel level, LivingEntity target, boolean acting) {
        if (mode == Mode.GROUND) { // the brain took off, or it was loaded in the air
            mode = target != null ? Mode.CIRCLE : Mode.LAND;
            time = 0;
            spot = null;
            side = dragon.getRandom().nextBoolean() ? 1 : -1;
        }
        if (mode == Mode.ROAM && target != null) { mode = Mode.CIRCLE; time = 0; }
        if (mode == Mode.CIRCLE && target == null) { mode = Mode.LAND; time = 0; spot = null; }
        dragon.setNoGravity(true);
        dragon.fallDistance = 0;
        time++;
        String clip = dragon.getActiveClip();
        if (dragon.horizontalCollision) { climb = 25; side = -side; }
        if (climb > 0) climb--;

        Vec3 goal;
        double top = 0.75, grip = 0.10;
        boolean dive = target != null && (clip.equals("dive_swoop") || clip.startsWith("bank_"));
        if (!dive) diveHit = false;
        if (aimTime > 0) { // steady while it breathes
            goal = dragon.position();
        } else if (dive) {
            goal = target.position().add(0, clip.equals("dive_swoop") ? 0.5 : 4, 0);
            top = 1.35; grip = 0.22;
            swoop(level, target);
            if (diveHit) goal = dragon.position().add(dragon.getLookAngle().multiply(1, 0, 1).normalize().scale(16)).add(0, 12, 0);
        } else if (mode == Mode.CIRCLE && lure != null) {
            goal = new Vec3(lure.x, floor(level, lure.x, lure.z) + 26, lure.z);
            top = 1.05;
        } else if (mode == Mode.CIRCLE && rival(target) instanceof TrueDragonEntity rival && rival.isAirborne()) {
            double size = Math.max(dragon.getVisualScale(), rival.getVisualScale());
            FlightPlan.Duel part = FlightPlan.duel(level.getGameTime() + Math.min(dragon.getId(), rival.getId()) * 37L);
            if (part == FlightPlan.Duel.LOCK && dragon.distanceTo(rival) < 16 * size) { grapple(level, rival, size); return; }
            goal = duel(level, rival, part, size);
            top = part == FlightPlan.Duel.CLASH ? 1.35 : 0.95;
            grip = part == FlightPlan.Duel.CLASH ? 0.2 : 0.12;
            if (time > AIR_TIME * 4 && !acting) { mode = Mode.LAND; time = 0; spot = null; }
        } else if (mode == Mode.CIRCLE) {
            float s = dragon.getVisualScale();
            double r = FlightPlan.circleRadius(s);
            double[] next = FlightPlan.around(dragon.getX() - target.getX(), dragon.getZ() - target.getZ(), side, r);
            double x = target.getX() + next[0], z = target.getZ() + next[1];
            goal = new Vec3(x, Math.max(target.getY() + FlightPlan.circleHeight(s), floor(level, x, z) + 5), z);
            if (time > AIR_TIME && !acting) { mode = Mode.LAND; time = 0; spot = null; }
        } else if (mode == Mode.ROAM) {
            goal = new Vec3(spot.x, floor(level, spot.x, spot.z) + 16, spot.z);
            if (time > ROAM_TIME || flat(goal) < 8) { mode = Mode.LAND; time = 0; spot = null; }
        } else {
            goal = landing(level, target);
        }
        if (climb > 0) goal = goal.add(0, 14, 0);

        Vec3 v = dragon.getDeltaMovement(), d = goal.subtract(dragon.position());
        double[] n = FlightPlan.steer(v.x, v.y, v.z, d.x, d.y, d.z, top, grip);
        dragon.setDeltaMovement(n[0], n[1], n[2]);
        dragon.hasImpulse = true;
        if (aimTime <= 0) {
            boolean moving = n[0] * n[0] + n[2] * n[2] > 0.02;
            if (acting && !dive && target != null) face(yawTo(target.position()), 6f);
            else if (moving) face((float) Math.toDegrees(Math.atan2(-n[0], n[2])), 7f);
            if (!acting) dragon.loopClip(moving ? "flight" : "flight_hover");
        }
    }

    /** The other True Dragon, when both are out for each other. */
    private TrueDragonEntity rival(LivingEntity target) {
        return target instanceof TrueDragonEntity o && o.isAlive() && !o.isHumanoidForm() && o.getTarget() == dragon ? o : null;
    }

    /** Where to fly in a dogfight: both turn round the point between them, one high while the other is low, then dive at each other. */
    private Vec3 duel(ServerLevel level, TrueDragonEntity rival, FlightPlan.Duel part, double size) {
        Vec3 mid = dragon.position().add(rival.position()).scale(0.5);
        boolean lead = dragon.getId() < rival.getId();
        double base = floor(level, mid.x, mid.z) + 16 + 6 * size;
        if (part == FlightPlan.Duel.CLASH) return rival.position().add(0, lead ? 1 : -1, 0);
        double dx = dragon.getX() - mid.x, dz = dragon.getZ() - mid.z;
        double r = FlightPlan.circleRadius(size) * (part == FlightPlan.Duel.BREAK ? 1.4 : 0.85);
        double[] next = FlightPlan.around(dx, dz, 1, r); // the same way round for both, so they chase each other's tail
        double wave = Math.sin(level.getGameTime() / 22.0) * 7 * (lead ? 1 : -1);
        double x = mid.x + next[0], z = mid.z + next[1];
        return new Vec3(x, Math.max(base + wave, floor(level, x, z) + 8), z);
    }

    /** Claws locked, spinning round each other and falling, until the ground comes close. */
    private void grapple(ServerLevel level, TrueDragonEntity rival, double size) {
        locked = true;
        stopAiming();
        Vec3 mid = dragon.position().add(rival.position()).scale(0.5);
        double angle = Math.atan2(dragon.getZ() - mid.z, dragon.getX() - mid.x) + 0.12, r = 5.5 * size;
        double high = dragon.getY() - floor(level, dragon.getX(), dragon.getZ());
        Vec3 pull = new Vec3(mid.x + Math.cos(angle) * r - dragon.getX(), 0, mid.z + Math.sin(angle) * r - dragon.getZ());
        if (pull.length() > 1.5) pull = pull.normalize().scale(1.5);
        double level2 = (rival.getY() - dragon.getY()) * 0.15; // ends up face to face
        dragon.setDeltaMovement(pull.x, Math.max(-1.2, Math.min(1.2, (high > 9 ? -0.55 : 0.1) + level2)), pull.z);
        dragon.hasImpulse = true;
        face(yawTo(rival.position()), 14f);
        if (!dragon.getActiveClip().startsWith("claw_swipe")) dragon.setActiveClip(dragon.getRandom().nextBoolean() ? "claw_swipe_left" : "claw_swipe_right", 30);
        if ((level.getGameTime() + dragon.getId()) % 15 == 0 && DragonCombatSpellPolicy.mayTarget(dragon, rival, true))
            rival.hurt(dragon.damageSources().mobAttack(dragon), (float) (6 * dragon.getTacticalBrain().currentPhase().damageMultiplier()));
        if (high < 12 && dragon.getId() < rival.getId() && level.getGameTime() % 20 == 0) // they plough through whatever is below
            ScarredLand.wreck(level, dragon, new Vec3(mid.x, floor(level, mid.x, mid.z), mid.z), 5);
    }

    private Vec3 landing(ServerLevel level, LivingEntity target) {
        if (spot == null) {
            Vec3 at = dragon.position();
            if (target != null) { // comes down where it can bite
                Vec3 out = at.subtract(target.position()).multiply(1, 0, 1);
                at = target.position().add((out.lengthSqr() < 1 ? new Vec3(1, 0, 0) : out.normalize()).scale(reach() * 0.7));
            }
            spot = at;
            if (wet(level, at) && !WaterDragon.is(dragon)) { // looks for land instead
                for (int i = 0; i < 12 && wet(level, spot); i++) {
                    double t = i * Math.PI / 6 * 5;
                    spot = at.add(Math.cos(t) * (12 + i * 4), 0, Math.sin(t) * (12 + i * 4));
                }
                if (wet(level, spot)) spot = at;
            }
        }
        double ground = floor(level, spot.x, spot.z);
        boolean down = dragon.onGround() || dragon.getY() - floor(level, dragon.getX(), dragon.getZ()) < 1.2;
        if (time > 10 && down || time > 200) {
            dragon.setNoGravity(false);
            dragon.setAirborne(false);
            dragon.setActiveClip("landing", 24);
            mode = Mode.GROUND;
            time = 0;
            rest = 0;
            return dragon.position();
        }
        // level over the spot first, then straight down
        return new Vec3(spot.x, flat(spot) > 6 ? Math.max(ground + 8, dragon.getY() - 3) : ground - 2, spot.z);
    }

    /** A dive or a pass hits once, when the dragon really gets there. */
    private void swoop(ServerLevel level, LivingEntity target) {
        if (diveHit || !dragon.getBoundingBox().inflate(3.0 * dragon.getVisualScale(), 1.5, 3.0 * dragon.getVisualScale()).intersects(target.getBoundingBox())) return;
        diveHit = true;
        if (!DragonCombatSpellPolicy.mayTarget(dragon, target, true)) return;
        target.hurt(dragon.damageSources().mobAttack(dragon), (float) (14 * dragon.getTacticalBrain().currentPhase().damageMultiplier()));
        Vec3 push = dragon.getDeltaMovement().multiply(1, 0, 1);
        target.push(push.x * 0.9, 0.45, push.z * 0.9);
        target.hurtMarked = true;
    }

    // ---- aiming

    private void aim(ServerLevel level, LivingEntity target) {
        if (aimTime <= 0) return;
        aimTime--;
        Entity at = aim == null ? null : level.getEntity(aim);
        if (at instanceof LivingEntity who && who.isAlive()) {
            aimYaw = yawTo(who.position());
            double p = FlightPlan.aimPitch(flat(who), middle(who) - dragon.getY(), dragon.getVisualScale());
            if (!Double.isNaN(p)) aimPitch = (float) p;
        } // gone or too close: it finishes where it was pointing
        face(aimYaw, 5f);
        dragon.setXRot(FlightPlan.turn(dragon.xRotO, aimPitch, 4f));
        if (aimTime == 0) aim = null;
    }

    private void face(float yaw, float most) {
        float y = FlightPlan.turn(dragon.getYRot(), yaw, most);
        dragon.setYRot(y);
        dragon.setYBodyRot(y);
        dragon.setYHeadRot(y);
    }

    // ---- measuring

    private float yawTo(Vec3 at) { return (float) Math.toDegrees(Math.atan2(-(at.x - dragon.getX()), at.z - dragon.getZ())); }

    private static double middle(LivingEntity e) { return e.getY() + e.getBbHeight() * 0.5; }

    private double flat(LivingEntity e) { return flat(e.position()); }

    private double flat(Vec3 at) { return Math.hypot(at.x - dragon.getX(), at.z - dragon.getZ()); }

    /** How far its bite reaches. */
    private double reach() { return 11.5 * Math.max(0.5, dragon.getVisualScale()); }

    private double floor(ServerLevel level, double x, double z) {
        BlockPos at = BlockPos.containing(x, 0, z);
        return level.hasChunkAt(at) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : dragon.getY() - 8;
    }

    private boolean wet(ServerLevel level, Vec3 at) {
        BlockPos top = BlockPos.containing(at.x, floor(level, at.x, at.z) - 0.5, at.z);
        return !level.getFluidState(top).isEmpty();
    }
}
