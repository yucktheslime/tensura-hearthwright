package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/** Who a dragon attack may hit, and the small helpers every attack shares. */
public final class DragonHits {
    private DragonHits() {}

    /** Never the dragon, its allies, its bonded player, that player's pets, creative players, or another dragon it isn't fighting. */
    public static boolean canHit(LivingEntity caster, LivingEntity e) {
        if (e == null || e == caster || !e.isAlive() || e.isSpectator() || (e instanceof Player p && p.isCreative())) return false;
        if (caster == null) return true;
        if (caster.isAlliedTo(e)) return false;
        boolean dragon = e instanceof SecondaryDragonEntity || e instanceof TrueDragonEntity;
        if (dragon && !(caster instanceof Mob m && m.getTarget() == e)) return false;
        UUID friend = DragonHumanizationService.owner(caster);
        if (friend == null) return true;
        if (friend.equals(e.getUUID())) return false;
        return !(e instanceof net.minecraft.world.entity.OwnableEntity pet && friend.equals(pet.getOwnerUUID()));
    }

    public static DamageSource source(Entity from, LivingEntity caster) {
        return caster != null && caster.isAlive() ? from.damageSources().mobAttack(caster) : from.damageSources().magic();
    }

    public static List<LivingEntity> around(ServerLevel level, LivingEntity caster, Vec3 at, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
            e -> canHit(caster, e) && e.getBoundingBox().getCenter().distanceTo(at) <= radius + 0.8);
    }

    public static void push(LivingEntity e, Vec3 from, double out, double up) {
        Vec3 d = new Vec3(e.getX() - from.x, 0, e.getZ() - from.z);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(out);
        e.push(d.x, up, d.z);
        e.hurtMarked = true;
    }

    /** The ground near this spot, or null over a drop or inside solid rock. */
    public static Vec3 ground(Level level, Vec3 at, Entity asker) {
        HitResult hit = level.clip(new ClipContext(at.add(0, 5, 0), at.add(0, -10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, asker));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** A colored circle on the ground, the warning players can read and dodge. */
    public static void warn(ServerLevel level, Vec3 at, double radius, int rgb) {
        var dust = new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 1.4f);
        int points = (int) Math.max(10, radius * 9);
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            level.sendParticles(dust, at.x + Math.cos(a) * radius, at.y + 0.15, at.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : f.normalize();
    }

    static Vec3 turn(Vec3 flat, double degrees) {
        double r = Math.toRadians(degrees), c = Math.cos(r), s = Math.sin(r);
        return new Vec3(flat.x * c - flat.z * s, 0, flat.x * s + flat.z * c);
    }
}
