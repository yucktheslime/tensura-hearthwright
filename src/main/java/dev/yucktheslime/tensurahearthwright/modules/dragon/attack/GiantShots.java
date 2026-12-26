package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A True Dragon in its own shape casts Iron's Spells too, and what it throws is as big as a dragon's spell should be: drawn bigger, and it hits
 * whatever that bigger shot touches. Any projectile of any mod that such a dragon throws grows the same way.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class GiantShots {
    private static final int PAUSE = 70;
    private static final Map<Entity, Float> GROWN = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<TrueDragonEntity, Integer> NEXT = new WeakHashMap<>();
    /** Head already drawn back: the tick in which the shot leaves, and for whom. */
    private record Drawn(int tick, java.util.UUID aim) {}
    private static final Map<TrueDragonEntity, Drawn> DRAWN = new WeakHashMap<>();
    private static final int DRAW = 12;

    private GiantShots() {}

    /** How many times bigger this is than usual, 1 for everything else. Both sides know. */
    public static float size(Entity e) { return e instanceof Projectile ? GROWN.getOrDefault(e, 1f) : 1f; }

    /** A spell that is half a block wide becomes about two blocks, a big fireball about five. */
    static float grow(float width, float dragon) {
        if (width >= 3f) return 1f; // clouds and fields on the ground are big enough
        float w = Math.max(0.2f, width);
        return Mth.clamp(w * 3.6f, 1.8f, 5f) * Mth.clamp(dragon / 1.35f, 0.4f, 2f) / w;
    }

    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        float s = size(event.getEntity());
        if (s != 1f) event.setNewSize(event.getNewSize().scale(s));
    }

    /** Both sides: the client knows who threw it from the spawn packet. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Projectile shot) || GROWN.containsKey(shot) || !(shot.getOwner() instanceof TrueDragonEntity dragon) || dragon.isHumanoidForm()) return;
        GROWN.put(shot, Math.max(1f, grow(shot.getType().getDimensions().width(), dragon.getVisualScale())));
        shot.refreshDimensions();
        if (event.getLevel().isClientSide) return;
        // Spells start at the eyes, which for a dragon is inside its chest. They come out of the mouth and fly at the target.
        Vec3 v = shot.getDeltaMovement();
        LivingEntity target = dragon.getTarget();
        if (target == null || v.lengthSqr() < 1e-4 || shot.distanceToSqr(dragon) > 20 * 20) return;
        Vec3 mouth = dragon.mouth(), to = target.getBoundingBox().getCenter().subtract(mouth);
        if (to.lengthSqr() < 4) return;
        to = to.normalize();
        Vec3 from = mouth.add(to.scale(shot.getBbWidth() * 0.6));
        shot.setPos(from.x, from.y - shot.getBbHeight() * 0.5, from.z);
        shot.setDeltaMovement(to.scale(v.length()));
        shot.hurtMarked = true;
        shot.setYRot((float) Math.toDegrees(Math.atan2(to.x, to.z)));
        shot.setXRot((float) Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
        shot.yRotO = shot.getYRot();
        shot.xRotO = shot.getXRot();
    }

    /** Minecraft tests only the thin line a shot flies along. So when the big shot is about to touch somebody, that line is bent to them. */
    @SubscribeEvent
    public static void onShotTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level) || size(shot) == 1f || !(shot.getOwner() instanceof LivingEntity owner)) return;
        Vec3 v = shot.getDeltaMovement(), middle = shot.getBoundingBox().getCenter();
        if (v.lengthSqr() < 1e-4) return;
        AABB path = shot.getBoundingBox().expandTowards(v);
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (Entity e : level.getEntities(shot, path, x -> x.isPickable())) {
            Entity whole = e instanceof PartEntity<?> part ? part.getParent() : e;
            if (whole == owner || !(whole instanceof LivingEntity living) || !DragonHits.canHit(owner, living)) continue;
            AABB box = e.getBoundingBox();
            Vec3 near = new Vec3(Mth.clamp(middle.x, box.minX, box.maxX), Mth.clamp(middle.y, box.minY, box.maxY), Mth.clamp(middle.z, box.minZ, box.maxZ));
            double far = near.distanceToSqr(middle);
            if (far < least) { least = far; best = near.lerp(box.getCenter(), 0.5); }
        }
        if (best == null) return;
        Vec3 to = best.subtract(shot.position());
        if (to.lengthSqr() < 1e-4) return;
        shot.setDeltaMovement(to.normalize().scale(Math.max(v.length(), Math.min(4, to.length() + 0.5))));
    }

    // ---- when it casts

    /** The spells of its element that fly. Learned ones are left to its human form. */
    public static List<String> spells(TrueDragonEntity d) {
        String mod = "irons_spellbooks:";
        return switch (d.getSpecies()) {
            case "storm" -> List.of(mod + "lightning_lance", mod + "ball_lightning");
            case "frost" -> List.of(mod + "icicle");
            case "scorch" -> List.of(mod + "fireball", mod + "firebolt");
            case "chaos" -> List.of(mod + "magic_missile", mod + "fireball", mod + "lightning_lance");
            case "elemental_earth" -> List.of(mod + "magic_arrow");
            case "elemental_water" -> List.of("somakespells:water_spear", "somakespells:water_ball", "hazennstuff:water_bolt", mod + "icicle");
            case "elemental_wind" -> List.of("wind_spellbooks:wind_blade", mod + "magic_arrow");
            case "elemental_sky" -> List.of(mod + "lightning_lance", mod + "magic_arrow");
            default -> List.of(mod + "firebolt", mod + "icicle", mod + "lightning_lance", mod + "magic_arrow");
        };
    }

    /** One spell at this target, in dragon form. True when it was really cast. */
    public static boolean cast(TrueDragonEntity dragon, LivingEntity target) {
        if (!IronsSpellsBridge.isAvailable() || dragon.isHumanoidForm()) return false;
        return cast(dragon, target, spells(dragon));
    }

    /** The magic circle in front of it, for as long as the spell takes. */
    public static void circle(TrueDragonEntity dragon, int ticks) {
        if (!(dragon.level() instanceof ServerLevel level)) return;
        boolean person = dragon.isHumanoidForm();
        dev.yucktheslime.tensurahearthwright.modules.boss.BossSpellController.broadcastCircle(level, dragon, dragon.getElementalAffinity(),
            dev.yucktheslime.tensurahearthwright.modules.boss.SpellCircleRenderData.ANCHOR_SPELL_FRONT, dragon.getX(), dragon.getEyeY(), dragon.getZ(),
            person ? 1.1f : 2.6f * dragon.getVisualScale(), DRAW, Math.max(0, ticks - DRAW));
    }

    /** One of these, starting anywhere in the list. */
    public static boolean cast(TrueDragonEntity dragon, LivingEntity target, List<String> all) {
        int start = dragon.getRandom().nextInt(all.size()), level = 5;
        float yaw = dragon.getYRot(), head = dragon.getYHeadRot(), pitch = dragon.getXRot();
        try {
            for (int i = 0; i < all.size(); i++) if (IronsSpellsBridge.tryCastExactSpell(dragon, target, all.get((start + i) % all.size()), level)) return true;
            return false;
        } finally { // the cast turns the caster at once; a dragon in flight must not jerk round
            dragon.setYRot(yaw);
            dragon.setYHeadRot(head);
            dragon.setXRot(pitch);
        }
    }

    /** Its mouth points at least roughly there. Otherwise the shot would have to fly back through its own body. */
    private static boolean ahead(TrueDragonEntity dragon, LivingEntity target) {
        double to = Math.toDegrees(Math.atan2(-(target.getX() - dragon.getX()), target.getZ() - dragon.getZ()));
        return Math.abs(Mth.wrapDegrees(to - dragon.yBodyRot)) < 70;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDragonTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TrueDragonEntity dragon) || dragon.level().isClientSide || !SuperPatchConfig.DRAGON_FORM_SPELLS.get()) return;
        LivingEntity target = dragon.getTarget();
        if (target == null || !target.isAlive() || dragon.isHumanoidForm() || dragon.isChangingForm() || !dragon.isAlive()) return;
        Drawn drawn = DRAWN.get(dragon);
        if (drawn != null) {
            if (dragon.tickCount < drawn.tick) return;
            DRAWN.remove(dragon);
            if (dragon.getActiveClip().startsWith("spit_") && target.getUUID().equals(drawn.aim) && ahead(dragon, target) && DragonCombatSpellPolicy.mayTarget(dragon, target, true)) cast(dragon, target);
            return;
        }
        int next = NEXT.computeIfAbsent(dragon, d -> d.tickCount + 40);
        if (dragon.tickCount < next) return;
        String clip = dragon.getActiveClip();
        double far = dragon.distanceTo(target);
        if (clip.startsWith("breath") || clip.startsWith("duel_") || DragonDuel.busy(dragon) || SignatureAttacks.isCasting(dragon) || far > 72 || far < 9
            || !ahead(dragon, target) || !dragon.hasLineOfSight(target) || !DragonCombatSpellPolicy.mayTarget(dragon, target, true)) return;
        if (!SignatureAttacks.quiet(clip) && !clip.equals("walk")) return; // finishes what it is doing first
        NEXT.put(dragon, dragon.tickCount + PAUSE + dragon.getRandom().nextInt(40));
        DRAWN.put(dragon, new Drawn(dragon.tickCount + DRAW, target.getUUID()));
        boolean walks = !dragon.isAirborne() && dragon.getDeltaMovement().horizontalDistanceSqr() > 0.003;
        dragon.setActiveClip(dragon.isAirborne() ? "spit_air" : walks ? "spit_walk" : "spit_ground", 25);
        circle(dragon, DRAW + 14);
    }
}
