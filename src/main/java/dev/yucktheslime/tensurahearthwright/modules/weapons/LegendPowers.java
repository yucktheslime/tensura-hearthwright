package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Sixteen more major powers for awakened weapons. Like Genocide and the others in WeaponTraitHandler, a weapon gets one when it awakens and keeps
 * it. They only act for a direct hit with the weapon in the main hand, only against enemies (never players, villagers, allies or anyone you
 * named), and never change blocks. What they do to others is indirect magic, so one power can't set off another.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class LegendPowers {
    static final int TEMPO_MOST = 10, TEMPO_TICKS = 240, DAWN_REST = 12000;

    /** What a fighter has built up. Gone after a restart, which is fine for all of it. */
    private static final class Fighter {
        int hits, tempo;
        long tempoUntil, critTick = -1, waveReady;
        Entity crit;
    }

    private static final Map<LivingEntity, Fighter> FIGHTERS = new WeakHashMap<>();

    private LegendPowers() {}

    private static Fighter fighter(LivingEntity e) { return FIGHTERS.computeIfAbsent(e, k -> new Fighter()); }

    /** The traits of the awakened weapon in the main hand, or null. */
    private static WeaponTraitsComponent traits(LivingEntity holder) {
        if (!WeaponTraitHandler.majorEnabled()) return null;
        ItemStack weapon = holder.getMainHandItem();
        WeaponLegendComponent legend = weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        return legend != null && legend.awakened() && weapon.getCount() == 1 ? weapon.get(ModDataComponents.WEAPON_TRAITS.get()) : null;
    }

    // ---- hitting

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCritical(CriticalHitEvent event) {
        if (event.getEntity().level().isClientSide || !event.isCriticalHit()) return;
        WeaponTraitsComponent t = traits(event.getEntity());
        if (t == null || t.level("law_of_collapse") == 0) return;
        Fighter f = fighter(event.getEntity());
        f.critTick = event.getEntity().level().getGameTime();
        f.crit = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
    }

    /** Final Judgment: a hit that would leave an ordinary enemy under a fifth of its health ends it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getNewDamage() <= 0 || !(event.getSource().getEntity() instanceof LivingEntity holder)
            || !WeaponTraitHandler.isDirectMelee(event.getSource(), holder)) return;
        WeaponTraitsComponent t = traits(holder);
        if (t == null || t.level("final_judgment") == 0 || !WeaponTraitHandler.eligibleEnemy(holder, victim) || strong(victim)) return;
        float left = victim.getHealth() + victim.getAbsorptionAmount() - event.getNewDamage();
        if (left > 0 && left <= victim.getMaxHealth() * 0.2f) event.setNewDamage(victim.getHealth() + victim.getAbsorptionAmount() + 1);
    }

    @SubscribeEvent
    public static void afterDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        float dealt = event.getNewDamage();
        if (!(victim.level() instanceof ServerLevel level) || !(dealt > 0) || !(event.getSource().getEntity() instanceof LivingEntity holder)
            || !WeaponTraitHandler.isDirectMelee(event.getSource(), holder)) return;
        WeaponTraitsComponent t = traits(holder);
        if (t == null || !WeaponTraitHandler.eligibleEnemy(holder, victim)) return;
        Fighter f = fighter(holder);
        f.hits++;

        if (t.level("crimson_pact") > 0) holder.heal(Math.min(dealt * 0.15f, holder.getMaxHealth() * 0.1f));

        if (t.level("winters_grasp") > 0) {
            freeze(victim);
            burst(level, victim, ParticleTypes.SNOWFLAKE, 14);
        }

        if (t.level("plague_bearer") > 0) victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), holder);

        if (t.level("stormcaller") > 0) {
            LivingEntity from = victim;
            List<LivingEntity> struck = new ArrayList<>(List.of(victim));
            float power = dealt * 0.6f;
            for (int jump = 0; jump < 4; jump++) {
                LivingEntity at = from;
                LivingEntity next = enemies(level, holder, from, 8).stream().filter(e -> !struck.contains(e)).min(Comparator.comparingDouble(at::distanceToSqr)).orElse(null);
                if (next == null) break;
                line(level, from, next, ParticleTypes.ELECTRIC_SPARK);
                strike(holder, next, power);
                struck.add(next);
                from = next;
                power *= 0.8f;
            }
            if (struck.size() > 1) sound(level, victim, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.7f);
        }

        if (t.level("gravity_well") > 0 && f.hits % 5 == 0) {
            for (LivingEntity e : enemies(level, holder, victim, 10)) {
                if (strong(e)) continue;
                Vec3 to = victim.position().subtract(e.position());
                e.setDeltaMovement(to.multiply(1, 0, 1).scale(0.22).add(0, 0.25, 0));
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), holder);
            }
            burst(level, victim, ParticleTypes.REVERSE_PORTAL, 60);
            sound(level, victim, SoundEvents.BEACON_DEACTIVATE, 0.8f, 0.6f);
        }

        if (t.level("starfall") > 0 && f.hits % 8 == 0) {
            for (LivingEntity e : enemies(level, holder, victim, 6)) strike(holder, e, dealt * 1.5f);
            level.sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY() + 6, victim.getZ(), 80, 1.6, 4, 1.6, 0.02);
            sound(level, victim, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 0.7f);
        }

        long now = level.getGameTime();
        if (t.level("law_of_collapse") > 0 && f.critTick == now && f.crit == victim && now >= f.waveReady) {
            f.waveReady = now + 20;
            for (LivingEntity e : enemies(level, holder, victim, 6)) {
                strike(holder, e, dealt * 0.7f);
                e.stopUsingItem(); // shields drop
                if (!strong(e)) e.knockback(1.4, victim.getX() - e.getX(), victim.getZ() - e.getZ());
            }
            level.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY() + 1, victim.getZ(), 4, 1.5, 0.5, 1.5, 0);
            sound(level, victim, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.4f);
        }
    }

    // ---- killing

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.isCanceled() || WeaponTraitHandler.chaining() || !(victim.level() instanceof ServerLevel level) || !(event.getSource().getEntity() instanceof LivingEntity holder)
            || !WeaponTraitHandler.isDirectMelee(event.getSource(), holder)) return;
        WeaponTraitsComponent t = traits(holder);
        if (t == null || !WeaponTraitHandler.eligibleEnemy(holder, victim)) return;
        float blast = blast(victim.getMaxHealth());

        if (t.level("winters_grasp") > 0) {
            for (LivingEntity e : enemies(level, holder, victim, 5)) { strike(holder, e, blast); freeze(e); }
            burst(level, victim, ParticleTypes.ITEM_SNOWBALL, 50);
            sound(level, victim, SoundEvents.GLASS_BREAK, 1f, 0.8f);
        }
        if (t.level("ashen_wake") > 0) {
            for (LivingEntity e : enemies(level, holder, victim, 5)) { strike(holder, e, blast); e.igniteForSeconds(6); }
            burst(level, victim, ParticleTypes.FLAME, 70);
            sound(level, victim, SoundEvents.FIRECHARGE_USE, 1f, 0.7f);
        }
        if (t.level("plague_bearer") > 0) {
            enemies(level, holder, victim, 8).stream().sorted(Comparator.comparingDouble(victim::distanceToSqr)).limit(4).forEach(e -> {
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 2), holder);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1), holder);
                line(level, victim, e, ParticleTypes.SOUL);
            });
        }
        if (t.level("blood_tempo") > 0) {
            Fighter f = fighter(holder);
            long now = level.getGameTime();
            f.tempo = tempo(f.tempo, f.tempoUntil, now);
            f.tempoUntil = now + TEMPO_TICKS;
        }
        if (t.level("bulwark") > 0) {
            MobEffectInstance has = holder.getEffect(MobEffects.ABSORPTION);
            holder.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, Math.min(4, has == null ? 0 : has.getAmplifier() + 1)));
        }
        if (t.level("mirage") > 0) {
            holder.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0));
            holder.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 2));
            for (LivingEntity e : enemies(level, holder, holder, 16)) if (e instanceof Mob mob && mob.getTarget() == holder && !strong(e)) mob.setTarget(null);
            burst(level, holder, ParticleTypes.LARGE_SMOKE, 25);
        }
    }

    /** Second Dawn: dying with the weapon in hand, you stand up again. Once every ten minutes. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOwnDeath(LivingDeathEvent event) {
        LivingEntity holder = event.getEntity();
        if (!(holder.level() instanceof ServerLevel level) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        WeaponTraitsComponent t = traits(holder);
        if (t == null || t.level("second_dawn") == 0) return;
        long now = level.getServer().overworld().getGameTime(), ready = holder.getPersistentData().getLong("hearthwright_second_dawn");
        if (now < ready && ready - now <= DAWN_REST) return;
        holder.getPersistentData().putLong("hearthwright_second_dawn", now + DAWN_REST);
        event.setCanceled(true);
        holder.setHealth(holder.getMaxHealth() * 0.5f);
        holder.clearFire();
        holder.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 2));
        holder.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 3));
        for (LivingEntity e : enemies(level, holder, holder, 6)) if (!strong(e)) e.knockback(1.6, holder.getX() - e.getX(), holder.getZ() - e.getZ());
        burst(level, holder, ParticleTypes.TOTEM_OF_UNDYING, 90);
        sound(level, holder, SoundEvents.TOTEM_USE, 1f, 0.8f);
        if (holder instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("weapon_trait.tensura_hearthwright.second_dawn").withStyle(ChatFormatting.GOLD), true);
    }

    // ---- holding

    @SubscribeEvent
    public static void onHeld(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity holder) || holder.tickCount % 20 != 0 || !(holder.level() instanceof ServerLevel level) || !holder.isAlive()) return;
        WeaponTraitsComponent t = traits(holder);
        if (t == null) return;
        if (t.level("demon_lords_ambition") > 0) {
            for (LivingEntity e : enemies(level, holder, holder, 10)) {
                if (strong(e) || e.getMaxHealth() > holder.getMaxHealth() * 3) continue;
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 2), holder);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2), holder);
            }
        }
        if (t.level("all_seeing") > 0) {
            give(holder, MobEffects.NIGHT_VISION, 300, 0);
            for (LivingEntity e : enemies(level, holder, holder, 28)) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false), holder);
        }
        if (t.level("warlords_banner") > 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, holder.getBoundingBox().inflate(14), e -> e != holder && e.isAlive() && friend(holder, e))) {
                give(e, MobEffects.DAMAGE_BOOST, 50, 1);
                give(e, MobEffects.DAMAGE_RESISTANCE, 50, 0);
                give(e, MobEffects.REGENERATION, 50, 0);
            }
        }
        if (t.level("blood_tempo") > 0) {
            Fighter f = fighter(holder);
            if (f.tempo > 0 && level.getGameTime() < f.tempoUntil) {
                int step = (f.tempo - 1) / 3;
                give(holder, MobEffects.DAMAGE_BOOST, 30, step);
                give(holder, MobEffects.DIG_SPEED, 30, step + 1);
                give(holder, MobEffects.MOVEMENT_SPEED, 30, step);
            } else f.tempo = 0;
        }
    }

    // ---- helpers

    /** One more kill in a row, or the first of a new row. */
    static int tempo(int now, long until, long time) { return time >= until ? 1 : Math.min(TEMPO_MOST, now + 1); }

    /** What a burst does to the others, from how much life the victim had. */
    static float blast(float victimHealth) { return Math.min(60f, 6f + victimHealth * 0.25f); }

    /** Bosses and dragons aren't pushed, judged or cowed. */
    private static boolean strong(LivingEntity e) { return WeaponTraitHandler.boss(e) || WeaponTraitHandler.dragon(e); }

    private static boolean friend(LivingEntity holder, LivingEntity e) {
        return e instanceof Player p && !p.isSpectator() && (holder.getTeam() == null || holder.isAlliedTo(e)) || holder.isAlliedTo(e) || TensuraBridge.isNamedBy(e, holder.getUUID());
    }

    private static List<LivingEntity> enemies(ServerLevel level, LivingEntity holder, LivingEntity around, double reach) {
        return level.getEntitiesOfClass(LivingEntity.class, around.getBoundingBox().inflate(reach),
            e -> e != around && e != holder && e.isAlive() && e.distanceToSqr(around) <= (reach + 2) * (reach + 2) && WeaponTraitHandler.eligibleEnemy(holder, e));
    }

    private static void strike(LivingEntity holder, LivingEntity e, float damage) { e.hurt(holder.damageSources().indirectMagic(holder, holder), damage); }

    private static void freeze(LivingEntity e) {
        e.setTicksFrozen(Math.min(400, Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze()) + 80));
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
    }

    /** Never shortens or weakens what is already there. */
    private static void give(LivingEntity e, Holder<MobEffect> what, int ticks, int level) {
        MobEffectInstance has = e.getEffect(what);
        if (has == null || has.getAmplifier() < level || has.getAmplifier() == level && has.getDuration() < ticks && !has.isInfiniteDuration()) e.addEffect(new MobEffectInstance(what, ticks, level, false, false, true));
    }

    private static void burst(ServerLevel level, LivingEntity at, ParticleOptions what, int count) {
        level.sendParticles(what, at.getX(), at.getY() + at.getBbHeight() * 0.5, at.getZ(), count, at.getBbWidth() * 0.6 + 0.4, at.getBbHeight() * 0.35, at.getBbWidth() * 0.6 + 0.4, 0.12);
    }

    private static void line(ServerLevel level, LivingEntity from, LivingEntity to, ParticleOptions what) {
        Vec3 a = from.position().add(0, from.getBbHeight() * 0.6, 0), d = to.position().add(0, to.getBbHeight() * 0.6, 0).subtract(a);
        int steps = (int) Math.min(24, d.length() * 3) + 1;
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.add(d.scale(i / (double) steps));
            level.sendParticles(what, p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0);
        }
    }

    private static void sound(ServerLevel level, LivingEntity at, SoundEvent what, float volume, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), what, SoundSource.PLAYERS, volume, pitch);
    }
}
