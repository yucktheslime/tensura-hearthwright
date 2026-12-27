package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;

/** The moves between the big ones: what the slime makes of its own body, and what its mind can do. */
public final class ShadowMoves {
    private ShadowMoves() {}

    private static final ResourceLocation FLY = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "slime_wings");
    private static final double SIGHT = 24;
    private static final int AFTERIMAGE_LASTS = 200, VANISH_LASTS = 300;

    /** Something that goes on for some ticks. It gets its age and says whether it goes on. */
    private static final class Job {
        final IntPredicate what;
        int age;

        Job(IntPredicate what) { this.what = what; }
    }
    private static final List<Job> JOBS = new ArrayList<>();

    /** Blows that will only meet an image, and until when. */
    private record Images(int left, long until) {}
    private static final Map<UUID, Images> IMAGES = new HashMap<>();
    /** Nobody notices them until then; the first blow out of it counts double. */
    private static final Map<UUID, Long> VANISHED = new HashMap<>();

    static void tick() { if (!JOBS.isEmpty()) for (Job j : List.copyOf(JOBS)) if (!j.what.test(j.age++)) JOBS.remove(j); }

    static void clear() {
        JOBS.clear();
        IMAGES.clear();
        VANISHED.clear();
    }

    private static void say(ServerPlayer p, String key, Object... with) { p.displayClientMessage(ShadowSlime.text(key, with).withStyle(ChatFormatting.LIGHT_PURPLE), true); }

    private static double blade(ServerPlayer p) { return ShadowRules.blade(ShadowSlime.power(p), ShadowSlime.of(p).whole()) + p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) + 8 * ShadowSlime.of(p).share(); }

    private static boolean cut(ServerPlayer p, LivingEntity e, DamageSource source, double damage) {
        e.invulnerableTime = 0;
        return e.hurt(source, (float) damage);
    }

    private static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e.getBoundingBox().distanceToSqr(at) <= r * r && ShadowSlime.enemy(p, e));
    }

    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }

    /** What pressing the key would do now, or null, with a word to the player, when it can't be done. It runs after it was paid. */
    public static Runnable plan(ServerPlayer p, Move move) {
        ShadowState s = ShadowSlime.of(p);
        if (s.slime() && move != Move.FORM && move != Move.SENSE && move != Move.SLOW && move != Move.VANISH && move != Move.AFTERIMAGE) {
            say(p, "no_hands");
            return null;
        }
        return switch (move) {
            case WHIRL -> () -> whirl(p);
            case CHAINS -> {
                List<LivingEntity> all = near(p, 5, 6);
                yield all.isEmpty() ? nobody(p) : () -> chains(p, all);
            }
            case THREADS -> {
                List<LivingEntity> all = near(p, 5, 24);
                yield all.isEmpty() ? nobody(p) : () -> threads(p, all.get(0));
            }
            case DRAGONS -> {
                List<LivingEntity> all = near(p, 7, 9);
                yield all.isEmpty() ? nobody(p) : () -> dragons(p, all);
            }
            case SLOW -> () -> {
                SlowWorld.begin(p);
                ShadowSlime.show(p, "shadow_slow", true, p.position(), SlowWorld.lasts(ShadowSlime.of(p)));
                ShadowSlime.sound(p, SoundEvents.BEACON_DEACTIVATE, 1.4f, 0.5f);
                say(p, "slow");
            };
            case AFTERIMAGE -> () -> {
                IMAGES.put(p.getUUID(), new Images(s.whole() || s.path() == ShadowState.Path.FULL ? 5 : 3, p.level().getGameTime() + AFTERIMAGE_LASTS));
                ShadowSlime.show(p, "shadow_afterimage", false, p.position(), 1);
                ShadowSlime.sound(p, SoundEvents.PHANTOM_FLAP, 1, 1.6f);
                say(p, "afterimage");
            };
            case VANISH -> () -> vanish(p);
            case SENSE -> () -> sense(p);
            default -> null;
        };
    }

    private static Runnable nobody(ServerPlayer p) {
        say(p, "nobody");
        return null;
    }

    /** The enemy one looks at and those around it; else those nearest to the place one looks at. */
    private static List<LivingEntity> near(ServerPlayer p, double around, int most) {
        LivingEntity first = Atomic.foe(p, p.getEyePosition().add(p.getLookAngle().scale(SIGHT)));
        Vec3 at = first != null ? first.position() : Atomic.aim(p, SIGHT);
        List<LivingEntity> all = new ArrayList<>(foes(p, at, around));
        all.sort(Comparator.comparingDouble(e -> e == first ? -1 : e.distanceToSqr(at)));
        return all.size() > most ? all.subList(0, most) : all;
    }

    /** The blade grows many times longer and cuts everything around, three times. */
    private static void whirl(ServerPlayer p) {
        double damage = blade(p) * 1.2;
        ShadowSlime.show(p, "shadow_whirl", true, p.position(), 7.5);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        JOBS.add(new Job(age -> {
            if (!p.isAlive() || p.isRemoved()) return false;
            if (age % 5 == 2) {
                ShadowSlime.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.6f + age * 0.03f);
                for (LivingEntity e : foes(p, middle(p), 7.5)) if (cut(p, e, p.damageSources().playerAttack(p), damage)) e.knockback(0.25, p.getX() - e.getX(), p.getZ() - e.getZ());
            }
            return age < 13;
        }));
    }

    /** One bullet of slime, faster than an arrow, through up to three enemies. Every fourth tick while the key is held. */
    public static void bullet(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle().add((p.getRandom().nextDouble() - 0.5) * 0.03, (p.getRandom().nextDouble() - 0.5) * 0.03, (p.getRandom().nextDouble() - 0.5) * 0.03).normalize();
        HitResult wall = p.level().clip(new ClipContext(eye, eye.add(look.scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 far = wall.getType() == HitResult.Type.MISS ? eye.add(look.scale(48)) : wall.getLocation(), end = far;
        List<LivingEntity> all = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, far).inflate(1), e -> e.getBoundingBox().inflate(0.25).clip(eye, far).isPresent() && ShadowSlime.enemy(p, e));
        all.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        double damage = blade(p) * 0.45;
        for (int i = 0; i < all.size() && i < 3; i++) {
            cut(p, all.get(i), p.damageSources().playerAttack(p), damage * (1 - 0.25 * i));
            if (i == 2) end = middle(all.get(i));
        }
        ShadowSlime.show(p, "shadow_bullet", false, end, 1);
        ShadowSlime.sound(p, SoundEvents.SLIME_ATTACK, 0.7f, 1.7f);
    }

    /** Slime that lay in the ground becomes chains. Nobody in them moves or strikes; the strong tear loose sooner. */
    private static void chains(ServerPlayer p, List<LivingEntity> all) {
        for (boolean strong : new boolean[] {false, true}) {
            List<Vec3> places = new ArrayList<>(); // for each of them the middle, and the middle moved by its width and height
            int lasts = strong ? 50 : 100;
            for (LivingEntity e : all) {
                if (strong != (ShadowSlime.power(e) > ShadowSlime.power(p))) continue;
                SlowWorld.hold(e, lasts);
                e.setDeltaMovement(Vec3.ZERO);
                places.add(middle(e));
                places.add(middle(e).add(e.getBbWidth(), e.getBbHeight(), 0));
                cut(p, e, p.damageSources().playerAttack(p), blade(p) * 0.5);
            }
            if (!places.isEmpty()) ShadowSlime.show(p, "shadow_chains", places.get(0), lasts, places);
        }
        Atomic.loud(p.serverLevel(), all.get(0).position(), SoundEvents.CHAIN_PLACE, 2, 0.5f);
        Atomic.loud(p.serverLevel(), all.get(0).position(), SoundEvents.SLIME_BLOCK_PLACE, 1.5f, 0.5f);
    }

    /** Threads close around an enemy in a ball that gets smaller and smaller. */
    private static void threads(ServerPlayer p, LivingEntity first) {
        ServerLevel level = p.serverLevel();
        Vec3 mid = middle(first);
        double wide = 6.5, small = Math.max(1.4, first.getBbWidth() * 0.9);
        LightBox ball = new LightBox(p, mid, wide, 0, true, 80);
        LightBox.ALL.add(ball);
        ball.tick();
        double damage = blade(p) * 0.7;
        ShadowSlime.show(p, "shadow_threads", mid, wide, List.of(new Vec3(small, 0, 0).add(mid)));
        Atomic.loud(level, mid, SoundEvents.CROSSBOW_LOADING_END.value(), 1.6f, 0.5f);
        JOBS.add(new Job(age -> {
            if (p.isRemoved() || p.level() != level) return false;
            ball.half = wide + (small - wide) * Math.min(1, age / 56.0);
            if (age % 8 == 7) {
                Atomic.loud(level, mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.5f);
                for (LivingEntity e : foes(p, mid, ball.half + 1)) cut(p, e, p.damageSources().playerAttack(p), damage * (1 + age / 56.0));
            }
            if (age < 60) return true;
            for (LivingEntity e : foes(p, mid, ball.half + 1.5)) cut(p, e, p.damageSources().playerAttack(p), damage * 4); // and shut
            Atomic.loud(level, mid, SoundEvents.TRIDENT_HIT, 1.5f, 0.6f);
            ball.until = 0;
            return false;
        }));
    }

    /** The blade splits into nine that each find their own way. */
    private static void dragons(ServerPlayer p, List<LivingEntity> all) {
        List<LivingEntity> marks = new ArrayList<>(all);
        List<Vec3> places = new ArrayList<>();
        for (int i = 0; i < 9; i++) places.add(middle(marks.get(i % marks.size())));
        double damage = blade(p) * 1.6 + ShadowRules.damage(ShadowRules.Strike.ATOMIC, ShadowSlime.power(p), 1, true) * 0.06;
        ShadowSlime.show(p, "shadow_dragons", all.get(0).position(), 7, places);
        ShadowSlime.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 1, 1.6f);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        JOBS.add(new Job(age -> {
            if (p.isRemoved()) return false;
            int n = age - 8;
            if (n >= 0 && n % 2 == 0 && n / 2 < 9) {
                LivingEntity e = marks.get(n / 2 % marks.size());
                if (!e.isAlive()) e = marks.stream().filter(LivingEntity::isAlive).findFirst().orElse(null);
                if (e != null && e.level() == p.level()) {
                    cut(p, e, Atomic.source(p), damage);
                    Atomic.loud(p.serverLevel(), e.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f + n * 0.03f);
                }
            }
            return n < 18;
        }));
    }

    private static void vanish(ServerPlayer p) {
        long until = p.level().getGameTime() + VANISH_LASTS;
        VANISHED.put(p.getUUID(), until);
        ShadowSlime.unseen(p, VANISH_LASTS);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, VANISH_LASTS, 0, false, false));
        ShadowSlime.show(p, "shadow_hush", true, p.position(), 3);
        ShadowSlime.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 0.5f);
        say(p, "vanish");
    }

    static boolean vanished(Entity e) {
        Long t = VANISHED.get(e.getUUID());
        return t != null && e.level().getGameTime() < t;
    }

    /** The first blow gives them away. How much more it does. */
    static double outOfNowhere(ServerPlayer p) {
        if (!vanished(p)) return 1;
        appear(p);
        ShadowSlime.show(p, "shadow_latent", true, p.position(), 2);
        return 2;
    }

    static void appear(ServerPlayer p) {
        if (VANISHED.remove(p.getUUID()) == null) return;
        ShadowSlime.unseen(p, 0);
        p.removeEffect(MobEffects.INVISIBILITY);
    }

    /** Fine magic runs out in a circle and tells where everybody is, through walls too. */
    private static void sense(ServerPlayer p) {
        List<LivingEntity> all = foes(p, p.position(), 48);
        for (LivingEntity e : all) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, false));
        ShadowSlime.show(p, "shadow_sense", true, p.position(), 48);
        ShadowSlime.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.7f);
        LivingEntity most = all.stream().max(Comparator.comparingDouble(ShadowSlime::power)).orElse(null);
        if (most == null) say(p, "sense.none");
        else say(p, ShadowSlime.power(most) > ShadowSlime.power(p) ? "sense.stronger" : "sense", all.size(), most.getDisplayName());
    }

    /** True when the blow only went through an image: the slime already stands behind whoever struck. */
    static boolean dodge(ServerPlayer p, LivingEntity by) {
        Images i = IMAGES.get(p.getUUID());
        if (i == null) return false;
        if (p.level().getGameTime() >= i.until() || i.left() <= 0) {
            IMAGES.remove(p.getUUID());
            return false;
        }
        IMAGES.put(p.getUUID(), new Images(i.left() - 1, i.until()));
        ShadowSlime.show(p, "shadow_afterimage", false, p.position(), 1);
        ShadowSlime.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.8f);
        if (by.distanceTo(p) < 24) {
            Vec3 look = by.getLookAngle().multiply(1, 0, 1);
            if (look.lengthSqr() < 1.0E-4) look = by.position().subtract(p.position()).multiply(1, 0, 1);
            Vec3 to = by.position().subtract(look.normalize().scale(by.getBbWidth() / 2 + 1.4));
            for (double up : new double[] {0, 1, -1, 2}) {
                Vec3 t = to.add(0, up, 0);
                if (!p.level().noCollision(p, p.getBoundingBox().move(t.subtract(p.position())))) continue;
                float yaw = (float) Math.toDegrees(Math.atan2(-(by.getX() - t.x), by.getZ() - t.z));
                p.connection.teleport(t.x, t.y, t.z, yaw, p.getXRot());
                break;
            }
        }
        say(p, "afterimage.hit", Math.max(0, i.left() - 1));
        return true;
    }

    // ---- wings ----

    public static void wings(ServerPlayer p, boolean open) {
        ShadowState s = ShadowSlime.of(p);
        if (s.wings() == open) return;
        ShadowSlime.set(p, s.withWings(open));
        SlimeForm.put(p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT), FLY, open ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        ShadowSlime.sound(p, SoundEvents.ENDER_DRAGON_FLAP, 1, open ? 1.3f : 0.9f);
        if (open) {
            ShadowSlime.show(p, "shadow_arms", true, p.position(), 1.6);
            if (!p.getAbilities().flying && !p.isCreative()) {
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
                p.hurtMarked = true;
            }
        } else if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
        }
    }

    /** Every second while they are open. */
    static void flap(ServerPlayer p) {
        SlimeForm.put(p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT), FLY, 1, AttributeModifier.Operation.ADD_VALUE);
        if (p.isCreative() || !p.getAbilities().flying || TensuraBridge.spendMagicules(p, ShadowSlime.power(p) * 0.002)) return;
        wings(p, false);
        say(p, "spent");
    }

    /** Everything that is on at the moment ends. */
    static void stop(ServerPlayer p) {
        wings(p, false);
        SlimeForm.put(p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT), FLY, 0, AttributeModifier.Operation.ADD_VALUE);
        SlowWorld.end(p);
        IMAGES.remove(p.getUUID());
        appear(p);
    }
}
