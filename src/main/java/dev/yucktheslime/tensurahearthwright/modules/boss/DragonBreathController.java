package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightPlan;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.TrueDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Authoritative v0.4.2 True Dragon Breath Controller.
 *
 * Guarantees:
 * - Single authoritative server-side damage event & cooldown per cast (zero duplicate damage from VFX).
 * - Synchronized emitter anchor (dragon mouth in dragon form, converged hands in humanoid form).
 * - Distinct FOCUSED_DISCHARGE vs. WIDE_SUSTAINED_BREATH + rare lineage-gated STARDUST_NOVA.
 * - Distinct 8-element Hearthwright profiles + Stardust counterplay interruption during telegraph.
 * - Config-gated terrain griefing (default false; also respects mobGriefing game rule).
 * - Safe runtime Tensura / Iron's Spells particle resolution with vanilla fallback (zero static links).
 */
public final class DragonBreathController {
    private static final AtomicInteger NEXT_CAST_ID = new AtomicInteger(1);

    /** Per-caster cooldown expiry game tick. */
    private static final Map<Integer, Long> COOLDOWN_UNTIL_TICK = new ConcurrentHashMap<>();
    /** Tracks entities already damaged by a given castId so each cast deals ONE authoritative damage event per target. */
    private static final Map<Integer, Set<UUID>> CAST_DAMAGED_TARGETS = new ConcurrentHashMap<>();
    /** Active interruptible Stardust Nova telegraphs by casterEntityId -> accumulated stagger damage. */
    private static final Map<Integer, Double> ACTIVE_STARDUST_STAGGER = new ConcurrentHashMap<>();

    public record CastReceipt(
        int castId,
        BreathAttackMode mode,
        DragonBreathProfile profile,
        DragonBreathAnchor.AnchorPose anchor,
        int targetsHit,
        double authoritativeDamagePerTarget,
        boolean terrainGriefApplied,
        boolean interrupted
    ) {}

    private DragonBreathController() {}

    public static void clearRuntimeStateForTests() {
        COOLDOWN_UNTIL_TICK.clear();
        CAST_DAMAGED_TARGETS.clear();
        ACTIVE_STARDUST_STAGGER.clear();
    }

    /**
     * Pure cooldown check (server-tick authoritative).
     */
    public static boolean isOnCooldown(int casterId, long currentGameTick) {
        Long until = COOLDOWN_UNTIL_TICK.get(casterId);
        return until != null && currentGameTick < until;
    }

    /**
     * Registers a single authoritative damage application for (castId, victimId).
     * Returns true ONLY on the first hit for that victim during this cast (prevents duplicate damage).
     */
    public static boolean tryClaimAuthoritativeHit(int castId, UUID victimId) {
        if (victimId == null) return false;
        Set<UUID> hitSet = CAST_DAMAGED_TARGETS.computeIfAbsent(castId, k -> Collections.synchronizedSet(new HashSet<>()));
        return hitSet.add(victimId);
    }

    /**
     * Pure terrain griefing gate: requires BOTH mod config toggle AND mobGriefing game rule.
     */
    public static boolean isTerrainGriefingAllowed(boolean configToggle, boolean mobGriefingRule) {
        return configToggle && mobGriefingRule;
    }

    /**
     * Registers an active Stardust Nova telegraph window so players can counterplay by staggering
     * the caster during its 44-tick charge.
     */
    public static void beginStardustTelegraphWindow(int casterId) {
        ACTIVE_STARDUST_STAGGER.put(casterId, 0.0);
    }

    /**
     * Records damage dealt to a caster during Stardust Nova charge.
     * Returns true if the telegraph was interrupted by counterplay damage!
     */
    public static boolean recordTelegraphCounterplayDamage(int casterId, double damage, double interruptThreshold) {
        if (!ACTIVE_STARDUST_STAGGER.containsKey(casterId) || damage <= 0.0) return false;
        double total = ACTIVE_STARDUST_STAGGER.merge(casterId, damage, Double::sum);
        if (total >= Math.max(1.0, interruptThreshold)) {
            ACTIVE_STARDUST_STAGGER.remove(casterId);
            return true;
        }
        return false;
    }

    public static boolean isStardustTelegraphActive(int casterId) {
        return ACTIVE_STARDUST_STAGGER.containsKey(casterId);
    }

    public static void endStardustTelegraphWindow(int casterId) {
        ACTIVE_STARDUST_STAGGER.remove(casterId);
    }

    /**
     * Phase 1: Broadcasts the synchronized charge telegraph (beam charge VFX + converging anchor circle).
     */
    public static DragonBreathAnchor.AnchorPose beginBreathTelegraph(
            ServerLevel level, LivingEntity caster, BreathAttackMode mode,
            ElementalAffinity element, boolean humanoidForm, float visualScale) {
        if (level == null || caster == null || mode == null) return null;
        ElementalAffinity elem = element == null ? ElementalAffinity.ELEMENTAL : element;
        DragonBreathAnchor.AnchorPose anchor = DragonBreathAnchor.computeAnchor(
            caster.position(), caster.getEyeHeight(),
            caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td && !humanoidForm
                ? td.yBodyRot : caster.getYHeadRot(), caster.getXRot(),
            humanoidForm, visualScale,
            caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity
        );
        if (mode == BreathAttackMode.STARDUST_NOVA) {
            beginStardustTelegraphWindow(caster.getId());
        }
        int chargeTicks = caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity
            ? Math.max(22, mode.telegraphTicks()) : mode.telegraphTicks();
        String circleAnchor = humanoidForm ? "HUMANOID_HANDS" : "MOUTH_BREATH";
        float circleRadius = mode == BreathAttackMode.STARDUST_NOVA ? 5.5f
                           : (mode == BreathAttackMode.WIDE_SUSTAINED_BREATH ? 3.8f : 2.6f);
        // One owner of charge VFX; ordinary synced circle is the mesh-disabled fallback.
        if (!SuperPatchConfig.BOSS_COMBAT_VFX_ENABLED.get()) {
            BossSpellController.broadcastCircle(level, caster, elem, circleAnchor,
                anchor.origin().x, anchor.origin().y, anchor.origin().z, circleRadius, chargeTicks, 0);
        }
        BossSpellController.broadcastCombatVfx(level, caster, BossCombatVfxData.EffectType.BREATH_BEAM,
            elem, mode.vfxPhaseId("charge"),
            anchor.origin().x, anchor.origin().y, anchor.origin().z,
            mode.vfxScaleX(), mode.vfxScaleY(), mode.vfxScaleZ(),
            chargeTicks);
        level.playSound(null, caster.blockPosition(),
            mode == BreathAttackMode.STARDUST_NOVA ? SoundEvents.BEACON_ACTIVATE : SoundEvents.ENDER_DRAGON_GROWL,
            SoundSource.HOSTILE, 2.2f, mode == BreathAttackMode.STARDUST_NOVA ? 1.35f : 0.85f);
        return anchor;
    }

    /**
     * Phase 2: Authoritatively resolves the breath discharge from the live mouth/hand anchor.
     * Enforces single authoritative damage per target per cast, cooldown, elemental profile,
     * optional Stardust Nova lineage & counterplay check, and config-gated terrain griefing.
     */
    public static CastReceipt executeBreathDischarge(
            ServerLevel level, LivingEntity caster, DragonBreathResource resource,
            BreathAttackMode mode, BossPhase phase, boolean humanoidForm, float visualScale) {
        if (level == null || caster == null || mode == null) return null;
        DragonBreathResource res = resource != null ? resource : new DragonBreathResource();
        ElementalAffinity elem = res.getAffinity();
        DragonBreathProfile profile = DragonBreathProfile.resolve(elem, mode);
        DragonBreathAnchor.AnchorPose anchor = DragonBreathAnchor.computeAnchor(
            caster.position(), caster.getEyeHeight(),
            caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td && !humanoidForm
                ? td.yBodyRot : caster.getYHeadRot(), caster.getXRot(),
            humanoidForm, visualScale,
            caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity
        );

        long now = level.getGameTime();
        if (isOnCooldown(caster.getId(), now)) {
            return new CastReceipt(0, mode, profile, anchor, 0, 0.0, false, false);
        }

        // If Stardust Nova was interrupted during telegraph, abort cleanly with recoil exhaustion
        if (mode == BreathAttackMode.STARDUST_NOVA && !isStardustTelegraphActive(caster.getId())) {
            res.setExhaustionTicks(Math.max(res.getExhaustionTicks(), 30));
            return new CastReceipt(0, mode, profile, anchor, 0, 0.0, false, true);
        }
        endStardustTelegraphWindow(caster.getId());

        boolean stardustCfg = true;
        try { stardustCfg = SuperPatchConfig.DRAGON_BREATH_STARDUST_NOVA_ENABLED.get(); } catch (Throwable ignored) {}
        if (!res.consumeForCast(mode, stardustCfg)) {
            return new CastReceipt(0, mode, profile, anchor, 0, 0.0, false, false);
        }

        int castId = NEXT_CAST_ID.getAndIncrement();
        COOLDOWN_UNTIL_TICK.put(caster.getId(), now + mode.cooldownTicks());

        // Broadcast sustain beam VFX anchored directly to live mouth / hand origin
        BossSpellController.broadcastCombatVfx(level, caster, BossCombatVfxData.EffectType.BREATH_BEAM,
            elem, mode.vfxPhaseId("sustain"),
            anchor.origin().x, anchor.origin().y, anchor.origin().z,
            mode.vfxScaleX(), mode.vfxScaleY(), mode.vfxScaleZ(),
            mode.sustainTicks());

        // A dragon's breath is as big as the dragon.
        boolean big = caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity && !humanoidForm;
        double range = res.effectiveBeamRange(mode) * (big ? FlightPlan.breathLength(visualScale) : 1);
        double halfWidth = res.effectiveBeamHalfWidth(mode) * (big ? FlightPlan.breathWidth(visualScale) : 1);
        double coherence = res.effectiveCoherence(mode);
        double phaseMult = phase != null ? phase.damageMultiplier() : 1.0;
        double authDamage = mode.baseDamage() * phaseMult * res.effectiveDamageMultiplier() * (0.85 + 0.15 * coherence);

        // Safe runtime particle trail along authoritative anchor ray (visual only — zero damage!)
        if (!SuperPatchConfig.BOSS_COMBAT_VFX_ENABLED.get()) {
            emitAuthoritativeBreathParticles(level, anchor, elem, mode, range);
        }

        // Single authoritative server-side hit scan matching exact anchor + aim vector
        AABB scanBox = new AABB(
            anchor.origin().x - range, anchor.origin().y - range * 0.9, anchor.origin().z - range,
            anchor.origin().x + range, anchor.origin().y + range * 0.9, anchor.origin().z + range
        );
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, scanBox,
            e -> e.isAlive() && e != caster && !caster.isAlliedTo(e)
                && !(caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td
                    && dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents.isProtected(td,e))
                && !dev.yucktheslime.tensurahearthwright.modules.dragon.IafTrueDragonBreath.isProtectedTarget(caster, e)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));

        int hitCount = 0;
        for (LivingEntity victim : candidates) {
            Vec3 victimCenter = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
            if (!DragonBreathAnchor.isPointInBreathVolume(anchor, mode, victimCenter, range, halfWidth)) {
                continue;
            }
            if (!tryClaimAuthoritativeHit(castId, victim.getUUID())) {
                continue; // Single authoritative damage event guarantee
            }
            applyAuthoritativeProfileHit(level, caster, victim, anchor, profile, authDamage, coherence, TrueDamage.breath(caster, mode));
            hitCount++;
        }

        // Config-gated terrain griefing (default false; always respects mobGriefing)
        boolean cfgGrief = false;
        try { cfgGrief = SuperPatchConfig.DRAGON_BREATH_ALLOW_TERRAIN_GRIEFING.get(); } catch (Throwable ignored) {}
        boolean mobGrief = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        boolean griefApplied = false;
        if (isTerrainGriefingAllowed(cfgGrief, mobGrief)) {
            griefApplied = applyOptionalTerrainEffect(level, anchor, elem, mode, range);
        }

        if (caster instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td && !humanoidForm) {
            // where the breath meets the ground, or its far end
            Vec3 end = level.clip(new net.minecraft.world.level.ClipContext(anchor.origin(), anchor.origin().add(anchor.direction().scale(range)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, caster)).getLocation();
            ScarredLand.wreck(level, td, end, mode == BreathAttackMode.WIDE_SUSTAINED_BREATH ? 5 : 3);
            ScarredLand.at(level, td, end, mode == BreathAttackMode.WIDE_SUSTAINED_BREATH ? 5 : 3);
        }

        // Clean up cast hit set to avoid unbounded growth
        CAST_DAMAGED_TARGETS.remove(castId);

        level.playSound(null, caster.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 2.4f,
            mode == BreathAttackMode.FOCUSED_DISCHARGE ? 1.25f : 0.8f);

        return new CastReceipt(castId, mode, profile, anchor, hitCount, authDamage, griefApplied, false);
    }

    private static void applyAuthoritativeProfileHit(ServerLevel level, LivingEntity caster, LivingEntity victim,
                                                     DragonBreathAnchor.AnchorPose anchor,
                                                     DragonBreathProfile profile, double baseDamage, double coherence, boolean trueDamage) {
        // Compute effective damage with armor/resistance-piercing component for focused/scorch/stardust
        double effectiveDmg = baseDamage * (1.0 + profile.armorPierceFraction() * 0.35 * Math.min(1.3, coherence));
        if (trueDamage) {
            TrueDamage.hurt(caster, victim, effectiveDmg);
        } else if (profile.bypassesStandardElementalResist()) {
            victim.hurt(level.damageSources().magic(), (float) effectiveDmg);
        } else {
            victim.hurt(level.damageSources().mobAttack(caster), (float) effectiveDmg);
        }

        // Apply distinct elemental profile secondary effects (never a second damage call)
        if (profile.burnSeconds() > 0) {
            victim.igniteForSeconds(profile.burnSeconds());
        }
        if (profile.freezeTicks() > 0) {
            victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + profile.freezeTicks(), 300));
        }
        if (profile.slownessTicks() > 0) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                profile.slownessTicks(), profile.slownessAmplifier()));
        }
        if (profile.appliesSpatialPull()) {
            // Chaos spatial distortion: tug toward beam centerline + brief wither disruption
            victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0));
            Vec3 toOrigin = anchor.origin().subtract(victim.position());
            Vec3 flat = new Vec3(toOrigin.x, 0.0, toOrigin.z);
            if (flat.lengthSqr() > 0.01) {
                Vec3 dir = flat.normalize();
                victim.setDeltaMovement(victim.getDeltaMovement().add(dir.x * 0.45, profile.verticalImpulse(), dir.z * 0.45));
                victim.hurtMarked = true;
            }
        } else if (Math.abs(profile.horizontalImpulse()) > 0.01 || Math.abs(profile.verticalImpulse()) > 0.01) {
            Vec3 push = new Vec3(anchor.direction().x, 0.0, anchor.direction().z);
            if (push.lengthSqr() > 0.001) push = push.normalize();
            victim.setDeltaMovement(victim.getDeltaMovement().add(
                push.x * profile.horizontalImpulse(),
                profile.verticalImpulse(),
                push.z * profile.horizontalImpulse()
            ));
            victim.hurtMarked = true;
        }
        if (profile.triggersLightningPulse()) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(victim.getX(), victim.getY(), victim.getZ());
                bolt.setVisualOnly(true); // Visual lightning pulse only — keeps single authoritative damage!
                level.addFreshEntity(bolt);
            }
        }
        if (profile.adaptiveElemental()) {
            // Elemental adaptive profile: applies chill if target is burning, or weakness if armored
            if (victim.isOnFire()) {
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1));
            } else {
                victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
            }
        }
    }

    private static void emitAuthoritativeBreathParticles(ServerLevel level, DragonBreathAnchor.AnchorPose anchor,
                                                         ElementalAffinity elem, BreathAttackMode mode, double range) {
        int budget = 32;
        try { budget = Math.min(48, Math.max(0, SuperPatchConfig.MAX_VFX_PARTICLES_PER_CAST.get())); } catch (Throwable ignored) {}
        if (budget <= 0) return;
        ParticleOptions particle = resolveSafeParticle(elem, mode);
        int perStep = mode == BreathAttackMode.STARDUST_NOVA ? 2 : 1;
        int steps = Math.max(1, Math.min(20, budget / perStep));
        for (int i = 1; i <= steps && budget > 0; i++) {
            double dist = (range * i) / steps;
            Vec3 p = anchor.origin().add(anchor.direction().scale(dist));
            double spread = mode == BreathAttackMode.FOCUSED_DISCHARGE ? 0.18 : (0.30 + 0.12 * i);
            level.sendParticles(particle, p.x, p.y, p.z, 1, spread, spread * 0.7, spread, 0.04);
            budget--;
            if (mode == BreathAttackMode.STARDUST_NOVA && budget > 0) {
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, spread * 0.9, spread * 0.9, spread * 0.9, 0.06);
                budget--;
            }
        }
    }

    /**
     * Resolves a native Tensura / Iron's Spells particle via safe runtime BuiltInRegistries lookup
     * with guaranteed vanilla fallback. Zero static mod links.
     */
    private static ParticleOptions resolveSafeParticle(ElementalAffinity elem, BreathAttackMode mode) {
        if (mode == BreathAttackMode.STARDUST_NOVA) {
            return ParticleTypes.FIREWORK;
        }
        try {
            boolean tensuraOk = ModCompat.isTensuraLoaded() && SuperPatchConfig.NATIVE_TENSURA_VFX_BLEND_ENABLED.get();
            boolean ironsOk = ModCompat.isIronsSpellbooksLoaded() && SuperPatchConfig.NATIVE_IRONS_SPELLS_VFX_BLEND_ENABLED.get();
            List<String> candidates = NativeVfxPaletteResolver.candidateParticleIds(elem.id(), tensuraOk, ironsOk);
            for (String id : candidates) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null && BuiltInRegistries.PARTICLE_TYPE.containsKey(rl)) {
                    var pt = BuiltInRegistries.PARTICLE_TYPE.get(rl);
                    if (pt instanceof ParticleOptions po) {
                        return po;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return switch (elem) {
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case SCORCH -> ParticleTypes.FLAME;
            case WIND, SKY -> ParticleTypes.CLOUD;
            case EARTH -> ParticleTypes.CRIT;
            case CHAOS -> ParticleTypes.DRAGON_BREATH;
            default -> ParticleTypes.ENCHANTED_HIT;
        };
    }

    private static boolean applyOptionalTerrainEffect(ServerLevel level, DragonBreathAnchor.AnchorPose anchor,
                                                      ElementalAffinity elem, BreathAttackMode mode, double range) {
        Vec3 impact = anchor.origin().add(anchor.direction().scale(Math.min(range, 12.0)));
        BlockPos center = BlockPos.containing(impact.x, impact.y - 1.0, impact.z);
        if (elem == ElementalAffinity.SCORCH && level.getBlockState(center.above()).isAir()
            && !level.getBlockState(center).isAir()) {
            level.setBlockAndUpdate(center.above(), Blocks.FIRE.defaultBlockState());
            return true;
        }
        if (elem == ElementalAffinity.FROST && level.getBlockState(center).is(Blocks.WATER)) {
            level.setBlockAndUpdate(center, Blocks.FROSTED_ICE.defaultBlockState());
            return true;
        }
        return false;
    }
}
