package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.network.SyncBossVfxPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncSpellCirclePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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

import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Telegraphed Elemental Spell Circle & Skill Casting Controller.
 * - Broadcasts animated 8-element SyncSpellCirclePayload cues to nearby clients
 * - Executes rich native Minecraft 1.21.1 elemental attacks for all 8 affinities
 * - Soft-bridges into Iron's Spells when installed (zero hard static link)
 */
public final class BossSpellController {
    public static final int SPELL_CIRCLE_LEAD_TICKS = 20;
    private static final AtomicInteger NEXT_CUE_ID = new AtomicInteger(1);

    private BossSpellController() {}

    private static boolean isDelegatedBreath(BossAction action) {
        return action == BossAction.BREATH_SWEEP || action == BossAction.FEINT_BITE_TO_BREATH
            || action == BossAction.FOCUSED_BREATH_RAY || action == BossAction.STARDUST_NOVA_CAST;
    }

    public static BossCombatVfxData broadcastCombatVfx(ServerLevel level, LivingEntity caster,
                                                       BossCombatVfxData.EffectType effect,
                                                       ElementalAffinity element, String phaseId,
                                                       double x, double y, double z,
                                                       float scaleX, float scaleY, float scaleZ,
                                                       int durationTicks) {
        if (level == null || effect == null) return null;
        int casterId = caster != null ? caster.getId() : -1;
        long gameTick = level.getGameTime();
        if (!NativeVfxPaletteResolver.shouldEmitVisual(casterId, effect.id(), gameTick, NativeVfxPaletteResolver.DEFAULT_DEDUP_WINDOW_TICKS)) {
            return null;
        }
        float yaw = caster != null ? caster.getYHeadRot() : 0f;
        float pitch = caster != null ? caster.getXRot() : 0f;
        BossCombatVfxData vfx = new BossCombatVfxData(
            NEXT_CUE_ID.getAndIncrement(),
            effect.id(),
            element != null ? element.id() : "elemental",
            phaseId,
            casterId,
            x, y, z, yaw, pitch,
            scaleX, scaleY, scaleZ, durationTicks
        );
        boolean enabled = true;
        try { enabled = SuperPatchConfig.BOSS_COMBAT_VFX_ENABLED.get(); } catch (Throwable ignored) {}
        if (enabled) {
            SyncBossVfxPayload.broadcastNearby(level, vfx);
        }
        return vfx;
    }

    public static SpellCircleRenderData broadcastCircle(ServerLevel level, LivingEntity caster,
                                                        ElementalAffinity element, String anchorMode,
                                                        double x, double y, double z,
                                                        float radius, int chargeTicks, int activeTicks) {
        SpellCircleRenderData cue = new SpellCircleRenderData(
            NEXT_CUE_ID.getAndIncrement(),
            element.id(),
            anchorMode,
            caster != null ? caster.getId() : -1,
            x, y, z, radius, chargeTicks, activeTicks
        );
        if (SuperPatchConfig.DRAGON_SPELL_CIRCLES_ENABLED.get()) {
            SyncSpellCirclePayload.broadcastNearby(level, cue);
        }
        return cue;
    }

    /**
     * Phase 1 of telegraphed casting: broadcasts the synced 20-tick lead-time spell circle
     * and plays the audio telegraph before damage resolves.
     */
    public static SpellCircleRenderData beginTelegraph(ServerLevel level, LivingEntity boss, LivingEntity target,
                                                       BossAction action, ElementalAffinity element) {
        if (level == null || boss == null || action == null) return null;
        ElementalAffinity elem = element == null ? ElementalAffinity.ELEMENTAL : element;
        if(boss instanceof TrueDragonEntity td) elem=DragonCombatSpellPolicy.actionElement(action,td.getElementalAffinity(),elem);
        SpellCircleRenderData cue = null;
        if (action.spellCircleAnchor() != null && !isDelegatedBreath(action)) {
            float radius = action == BossAction.ULTIMATE_ROAR_CAST ? 9.5f :
                           action == BossAction.AIR_VORTEX_DOWNDRAFT ? 8.5f :
                           action == BossAction.MAGIC_CIRCLE_BARRAGE ? 6.5f :
                           action == BossAction.SEISMIC_SLAM ? 7.5f : 4.0f;
            Vec3 anchor = target != null && (action == BossAction.SEISMIC_SLAM || action == BossAction.AIR_VORTEX_DOWNDRAFT)
                ? target.position() : boss.position();
            cue = broadcastCircle(level, boss, elem, action.spellCircleAnchor(),
                anchor.x, anchor.y + 0.15, anchor.z, radius, SPELL_CIRCLE_LEAD_TICKS,
                Math.max(SPELL_CIRCLE_LEAD_TICKS, action.durationTicks()));
        }
        if (action == BossAction.BREATH_SWEEP || action == BossAction.FEINT_BITE_TO_BREATH
                || action == BossAction.FOCUSED_BREATH_RAY || action == BossAction.STARDUST_NOVA_CAST) {
            BreathAttackMode mode = BreathAttackMode.fromBossAction(action);
            boolean humanoid = boss instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td && td.isHumanoidForm();
            float scale = boss instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td ? td.getVisualScale() : 1.0f;
            DragonBreathController.beginBreathTelegraph(level, boss, mode, elem, humanoid, scale);
        }
        level.playSound(null, boss.blockPosition(),
            action == BossAction.ULTIMATE_ROAR_CAST ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.ENDER_DRAGON_FLAP,
            SoundSource.HOSTILE, 2.2f, elem == ElementalAffinity.CHAOS ? 0.65f : 0.9f);
        return cue;
    }

    /**
     * Executes a full tactical BossAction immediately (broadcasts telegraph + resolves payload).
     */
    public static void executeAction(ServerLevel level, LivingEntity boss, LivingEntity target,
                                     BossAction action, ElementalAffinity element, BossPhase phase) {
        if (level == null || boss == null || action == null) return;
        beginTelegraph(level, boss, target, action, element);
        resolveActionPayload(level, boss, target, action, element, phase);
    }

    /**
     * Phase 2 of telegraphed casting: resolves damage, knockback, anti-air downdraft, and elemental effects
     * after the 20-tick client spell-circle lead-time completes.
     */
    public static void resolveActionPayload(ServerLevel level, LivingEntity boss, LivingEntity target,
                                            BossAction action, ElementalAffinity element, BossPhase phase) {
        if (level == null || boss == null || action == null) return;
        ElementalAffinity elem = element == null ? ElementalAffinity.ELEMENTAL : element;
        if(boss instanceof TrueDragonEntity td) elem=DragonCombatSpellPolicy.actionElement(action,td.getElementalAffinity(),elem);
        if(boss instanceof TrueDragonEntity td){
            if(target==null||!DragonCombatSpellPolicy.mayTarget(td,target,true))return;
            if(SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)&&td.isHumanoidForm()){
                if(DragonCombatSpellPolicy.allowsTacticalAction(true,action))DragonCombatSpellPolicy.tryHumanSpell(td,target);
                return; // no simultaneous native elemental/breath payload or fake player cast
            }
        }
        double dmgScale = phase.damageMultiplier();
        BossCombatVfxData.EffectType vfxType = BossCombatVfxData.forBossAction(action, phase);
        Vec3 vfxOrigin = (target != null && (vfxType == BossCombatVfxData.EffectType.GROUND_FISSURE || vfxType == BossCombatVfxData.EffectType.ELEMENTAL_SPIRE))
            ? target.position() : boss.position();
        float vfxScale = action == BossAction.ULTIMATE_ROAR_CAST ? 3.2f : (action == BossAction.SEISMIC_SLAM ? 2.4f : 1.8f);
        // Delegated breath publishes its mode-specific beam after resource validation.
        // Physical melee and takeoff must not synthesize a generic roar ring.
        if (!isDelegatedBreath(action) && action != BossAction.BITE_LUNGE
                && action != BossAction.CLAW_SWIPE && action != BossAction.TAIL_WHIP_GUARD_BREAK
                && action != BossAction.TAKEOFF_REPOSITION) {
            broadcastCombatVfx(level, boss, vfxType, elem, "sustain",
                vfxOrigin.x, vfxOrigin.y + 0.1, vfxOrigin.z,
                vfxScale, vfxScale * 0.85f, vfxScale, Math.max(24, action.durationTicks()));
        }
        double baseDamage = (action == BossAction.ULTIMATE_ROAR_CAST ? 16.0 :
                             action == BossAction.MAGIC_CIRCLE_BARRAGE ? 12.0 :
                             action == BossAction.AIR_VORTEX_DOWNDRAFT ? 11.5 :
                             action == BossAction.BREATH_SWEEP ? 10.0 :
                             action == BossAction.SEISMIC_SLAM ? 11.0 : 8.0) * dmgScale;

        // Action-specific tactical effects
        boolean allowBlockBreak = !(boss instanceof TrueDragonEntity td && td.isPactBound()) && SuperPatchConfig.BOSS_ALLOW_DESTRUCTIVE_ANTI_CHEESE.get()
            && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);

        switch (action) {
            case TAIL_WHIP_GUARD_BREAK -> {
                // Breaks shields on blocking players within 7.5 blocks!
                for (LivingEntity victim : DragonMeleeReach.usesGiantReach(boss, action)
                        ? DragonMeleeReach.nearbyGiantTargets(level, boss, action).stream().filter(e -> !(boss instanceof TrueDragonEntity td && SpellLearningEvents.isProtected(td,e))).toList()
                        : nearbyTargets(level, boss, 7.5)) {
                    if (victim instanceof Player p && p.isBlocking()) {
                        p.disableShield();
                    }
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) baseDamage);
                    pushAway(boss.position(), victim, 1.45, 0.45);
                }
            }
            case WING_BUFFET -> {
                for (LivingEntity victim : DragonMeleeReach.usesGiantReach(boss, action)
                        ? DragonMeleeReach.nearbyGiantTargets(level, boss, action).stream().filter(e -> !(boss instanceof TrueDragonEntity td && SpellLearningEvents.isProtected(td,e))).toList()
                        : nearbyTargets(level, boss, 10.0)) {
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) (baseDamage * 0.85));
                    pushAway(boss.position(), victim, 2.1, 0.65);
                }
                spawnRingParticles(level, boss.position().add(0, 1.2, 0), 7.0, ParticleTypes.CLOUD, 36);
            }
            case AIR_VORTEX_DOWNDRAFT -> {
                // Anti-air verticality counter: slams airborne / pillar-camped targets downward out of flight!
                Vec3 center = target != null ? target.position() : boss.position().add(0, 8.0, 0);
                AABB airBox = new AABB(center.x - 16.0, boss.getY() - 2.0, center.z - 16.0,
                                       center.x + 16.0, center.y + 20.0, center.z + 16.0);
                List<LivingEntity> airVictims = level.getEntitiesOfClass(LivingEntity.class, airBox,
                    e -> e.isAlive() && e != boss && !boss.isAlliedTo(e) && !(boss instanceof TrueDragonEntity td && SpellLearningEvents.isProtected(td,e))
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
                for (LivingEntity victim : airVictims) {
                    if (victim instanceof Player p && p.isFallFlying()) {
                        p.stopFallFlying();
                    }
                    Vec3 pullTowardBoss = boss.position().subtract(victim.position());
                    Vec3 horizPull = new Vec3(pullTowardBoss.x, 0.0, pullTowardBoss.z);
                    Vec3 pullDir = horizPull.lengthSqr() > 0.01 ? horizPull.normalize().scale(0.55) : Vec3.ZERO;
                    victim.setDeltaMovement(pullDir.x, -1.65, pullDir.z);
                    victim.hurtMarked = true;
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) baseDamage);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1));
                }
                spawnRingParticles(level, center.add(0, 1.0, 0), 8.5, ParticleTypes.CLOUD, 44);
                spawnRingParticles(level, center.add(0, 0.3, 0), 6.5, ParticleTypes.SWEEP_ATTACK, 16);
            }
            case SEISMIC_SLAM -> {
                // Anti-pillar / bunker shockwave!
                Vec3 center = target != null ? target.position() : boss.position();
                for (LivingEntity victim : nearbyTargetsAround(level, boss, center, 9.0)) {
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) baseDamage);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    pushAway(center, victim, 1.3, 0.75);
                }
                if (boss instanceof TrueDragonEntity td) { dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand.wreck(level, td, center, 4); dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand.at(level, td, center, 4); }
                if (allowBlockBreak && target != null) {
                    // Safely shatter 1-block narrow pillar directly beneath cheesing player (never bedrock/obsidian)
                    BlockPos below = target.blockPosition().below();
                    var state = level.getBlockState(below);
                    if (!state.isAir() && state.getDestroySpeed(level, below) >= 0 && state.getDestroySpeed(level, below) < 10.0f) {
                        level.destroyBlock(below, true, boss);
                    }
                }
                spawnRingParticles(level, center.add(0, 0.2, 0), 8.0, ParticleTypes.EXPLOSION, 18);
            }
            case FEINT_BITE_TO_BREATH, BREATH_SWEEP, FOCUSED_BREATH_RAY, STARDUST_NOVA_CAST -> {
                BreathAttackMode mode = BreathAttackMode.fromBossAction(action);
                boolean humanoid = boss instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td && td.isHumanoidForm();
                float scale = boss instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td ? td.getVisualScale() : 1.0f;
                DragonBreathResource breathRes = boss instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity td
                    ? td.getBreathResource() : new DragonBreathResource(150.0, 0.35, elem);
                breathRes.setAffinity(elem);
                DragonBreathController.executeBreathDischarge(level, boss, breathRes, mode, phase, humanoid, scale);
                if (!(boss instanceof TrueDragonEntity) && phase.tier() >= 2 && ModCompat.isIronsSpellbooksLoaded() && target != null) {
                    trySoftIronsCast(boss, target, elem);
                }
            }
            case MAGIC_CIRCLE_BARRAGE, ULTIMATE_ROAR_CAST -> {
                double radius = action == BossAction.ULTIMATE_ROAR_CAST ? 14.0 : 10.5;
                Vec3 origin = target != null && action == BossAction.MAGIC_CIRCLE_BARRAGE ? target.position() : boss.position();
                if (dev.yucktheslime.tensurahearthwright.modules.dragon.attack.TrueDamage.action(boss, action, phase)) {
                    // hits first and for real; the element's own damage then falls into the same moment and only leaves its effects
                    for (LivingEntity victim : nearbyTargetsAround(level, boss, origin, radius))
                        dev.yucktheslime.tensurahearthwright.modules.dragon.attack.TrueDamage.hurt(boss, victim, baseDamage * 1.2);
                }
                applyElementalPayload(level, boss, origin, radius, baseDamage, elem);
                if (action == BossAction.ULTIMATE_ROAR_CAST && boss instanceof TrueDragonEntity td) {
                    dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand.wreck(level, td, origin, phase.tier() >= 3 ? 7 : 5);
                    dev.yucktheslime.tensurahearthwright.modules.dragon.attack.ScarredLand.at(level, td, origin, phase.tier() >= 3 ? 9 : 6);
                }
                // Optional Iron's Spells soft-bridge cast in Phase 2/3
                if (!(boss instanceof TrueDragonEntity) && phase.tier() >= 2 && ModCompat.isIronsSpellbooksLoaded() && target != null) {
                    trySoftIronsCast(boss, target, elem);
                }
            }
            case AERIAL_DIVE_SWOOP, BANKED_STRAFE -> {
                if (target != null) {
                    Vec3 dir = target.position().subtract(boss.position()).normalize();
                    boss.setDeltaMovement(dir.scale(1.45).add(0, 0.15, 0));
                    if (boss.distanceTo(target) < 8.0) {
                        applyElementalPayload(level, boss, target.position(), 6.5, baseDamage, elem);
                    }
                }
            }
            default -> {
                if (DragonMeleeReach.isPhysical(action)
                        ? DragonMeleeReach.canHit(boss, target, action, 6.5)
                        : target != null && boss.distanceTo(target) < 6.5) {
                    target.hurt(boss.damageSources().mobAttack(boss), (float) baseDamage);
                }
            }
        }
    }

    /**
     * Native Minecraft 1.21.1 elemental attack effects for all 8 affinities so boss casts
     * feel distinct and lethal even without optional spell mods.
     */
    public static void applyElementalPayload(ServerLevel level, LivingEntity boss, Vec3 origin,
                                             double radius, double baseDamage, ElementalAffinity elem) {
        List<LivingEntity> victims = nearbyTargetsAround(level, boss, origin, radius);
        ParticleOptions particle = switch (elem) {
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case SCORCH -> ParticleTypes.FLAME;
            case WIND, SKY -> ParticleTypes.CLOUD;
            case EARTH -> ParticleTypes.CRIT;
            case CHAOS -> ParticleTypes.DRAGON_BREATH;
            case ELEMENTAL -> ParticleTypes.ENCHANT;
        };
        spawnRingParticles(level, origin.add(0, 0.5, 0), Math.min(radius, 9.0), particle, 40);

        for (LivingEntity victim : victims) {
            switch (elem) {
                case STORM -> {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                    if (bolt != null) {
                        bolt.moveTo(victim.position());
                        bolt.setVisualOnly(boss instanceof TrueDragonEntity td && td.isPactBound());
                        level.addFreshEntity(bolt);
                    }
                    victim.hurt(boss.damageSources().lightningBolt(), (float) (baseDamage * 0.75));
                }
                case FROST -> {
                    victim.setTicksFrozen(Math.min(300, victim.getTicksFrozen() + 140));
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                    victim.hurt(boss.damageSources().freeze(), (float) baseDamage);
                }
                case SCORCH -> {
                    victim.igniteForSeconds(5);
                    victim.hurt(boss.damageSources().onFire(), (float) baseDamage);
                }
                case WIND, SKY -> {
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) (baseDamage * 0.9));
                    pushAway(origin, victim, 1.85, 0.85);
                    victim.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 1));
                }
                case EARTH -> {
                    victim.hurt(boss.damageSources().mobAttack(boss), (float) (baseDamage * 1.1));
                    victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 1));
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                }
                case CHAOS -> {
                    // Gravity pull inward + wither burst
                    Vec3 pull = origin.subtract(victim.position()).normalize().scale(0.9);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(pull.x, 0.25, pull.z));
                    victim.hurtMarked = true;
                    victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                    victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                    victim.hurt(boss.damageSources().magic(), (float) (baseDamage * 1.15));
                }
                case ELEMENTAL -> {
                    victim.hurt(boss.damageSources().magic(), (float) baseDamage);
                    victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                }
            }
        }
    }

    private static void trySoftIronsCast(LivingEntity boss, LivingEntity target, ElementalAffinity elem) {
        try {
            // Soft reflection via IronsSpellsBridge — never statically links Iron's Spells
            String spellId = switch (elem) {
                case STORM -> "irons_spellbooks:lightning_lance";
                case FROST -> "irons_spellbooks:icicle";
                case SCORCH -> "irons_spellbooks:firebolt";
                case CHAOS -> "irons_spellbooks:magic_missile";
                case WIND, SKY, ELEMENTAL -> WindSpells.choose(boss, target, elem == ElementalAffinity.ELEMENTAL);
                default -> "irons_spellbooks:magic_arrow";
            };
            IronsSpellsBridge.tryCastAllowedSpell(boss, target, List.of(WaterSpells.orWater(boss, spellId)), 3);
        } catch (Throwable ignored) {
        }
    }

    private static List<LivingEntity> nearbyTargets(ServerLevel level, LivingEntity boss, double radius) {
        return nearbyTargetsAround(level, boss, boss.position(), radius);
    }

    private static List<LivingEntity> nearbyTargetsAround(ServerLevel level, LivingEntity boss, Vec3 center, double radius) {
        AABB box = new AABB(center.x - radius, center.y - 4.0, center.z - radius,
                            center.x + radius, center.y + 6.0, center.z + radius);
        return level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && e != boss && !boss.isAlliedTo(e) && !(boss instanceof TrueDragonEntity td && SpellLearningEvents.isProtected(td,e)) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
    }

    private static void pushAway(Vec3 origin, LivingEntity victim, double horiz, double vert) {
        Vec3 diff = victim.position().subtract(origin);
        Vec3 flat = new Vec3(diff.x, 0, diff.z);
        Vec3 dir = flat.lengthSqr() < 0.001 ? new Vec3(1, 0, 0) : flat.normalize();
        victim.setDeltaMovement(victim.getDeltaMovement().add(dir.x * horiz, vert, dir.z * horiz));
        victim.hurtMarked = true;
    }

    private static void spawnRingParticles(ServerLevel level, Vec3 center, double radius, ParticleOptions type, int count) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double px = center.x + Math.cos(angle) * radius;
            double pz = center.z + Math.sin(angle) * radius;
            level.sendParticles(type, px, center.y, pz, 1, 0.08, 0.12, 0.08, 0.02);
        }
    }
}
