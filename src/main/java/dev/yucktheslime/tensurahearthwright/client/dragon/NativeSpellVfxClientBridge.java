package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossCombatVfxData;
import dev.yucktheslime.tensurahearthwright.modules.boss.NativeVfxPaletteResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Strictly client-only runtime bridge blending our original Boss Combat VFX with
 * native Tensura: Reincarnated and/or Iron's Spells 'n Spellbooks particles via
 * BuiltInRegistries.PARTICLE_TYPE lookups (zero copied assets, zero optional-mod static links).
 */
public final class NativeSpellVfxClientBridge {
    private static final AtomicReference<String> LAST_RESOLVED_PARTICLE = new AtomicReference<>("none");
    private static final AtomicInteger TOTAL_SPAWNED = new AtomicInteger(0);

    private NativeSpellVfxClientBridge() {}

    public static String lastResolvedParticleId() {
        return LAST_RESOLVED_PARTICLE.get();
    }

    public static int totalParticlesSpawned() {
        return TOTAL_SPAWNED.get();
    }

    public static void resetCounters() {
        LAST_RESOLVED_PARTICLE.set("none");
        TOTAL_SPAWNED.set(0);
    }

    public static ParticleOptions resolveParticle(String elementId) {
        boolean tensuraOk = ModCompat.isTensuraLoaded() && safeBool(SuperPatchConfig.NATIVE_TENSURA_VFX_BLEND_ENABLED, true);
        boolean ironsOk = ModCompat.isIronsSpellbooksLoaded() && safeBool(SuperPatchConfig.NATIVE_IRONS_SPELLS_VFX_BLEND_ENABLED, true);

        List<String> candidates = NativeVfxPaletteResolver.candidateParticleIds(elementId, tensuraOk, ironsOk);
        for (String id : candidates) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) continue;
            Optional<ParticleType<?>> opt = BuiltInRegistries.PARTICLE_TYPE.getOptional(rl);
            if (opt.isPresent() && opt.get() instanceof ParticleOptions po) {
                LAST_RESOLVED_PARTICLE.set(id);
                return po;
            }
        }
        LAST_RESOLVED_PARTICLE.set("minecraft:enchant");
        return ParticleTypes.ENCHANT;
    }

    public static int spawnCoordinatedVfx(BossCombatVfxData data) {
        if (data == null) return 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return 0;

        int maxBudget = safeInt(SuperPatchConfig.MAX_VFX_PARTICLES_PER_CAST, NativeVfxPaletteResolver.DEFAULT_PARTICLES_PER_CAST);
        int requested = switch (BossCombatVfxData.EffectType.fromId(data.effectId())) {
            case BREATH_BEAM -> 24;
            case ROAR_SHOCKWAVE -> 32;
            case GROUND_FISSURE -> 28;
            case ELEMENTAL_SPIRE -> 26;
            case CHAOS_RIFT -> 36;
        };
        int count = NativeVfxPaletteResolver.clampParticleBudget(requested, maxBudget);
        if (count <= 0) return 0;

        ParticleOptions particle = resolveParticle(data.elementId());
        double cx = data.x();
        double cy = data.y();
        double cz = data.z();
        BossCombatVfxData.EffectType type = BossCombatVfxData.EffectType.fromId(data.effectId());

        switch (type) {
            case BREATH_BEAM -> {
                double yawRad = Math.toRadians(data.yawDeg());
                double dx = -Math.sin(yawRad);
                double dz = Math.cos(yawRad);
                double len = Math.max(4.0, data.scaleZ() * 2.25);
                for (int i = 0; i < count; i++) {
                    double frac = (double) i / Math.max(1, count);
                    double dist = frac * len;
                    double spread = 0.25 + frac * 1.4;
                    double angle = i * 1.618;
                    double px = cx + dx * dist + Math.cos(angle) * spread * 0.4;
                    double py = cy + Math.sin(angle) * spread * 0.35;
                    double pz = cz + dz * dist + Math.sin(angle) * spread * 0.4;
                    level.addParticle(particle, px, py, pz, dx * 0.22, 0.02, dz * 0.22);
                }
            }
            case ROAR_SHOCKWAVE -> {
                double radius = Math.max(2.5, data.scaleX() * 1.8);
                for (int i = 0; i < count; i++) {
                    double angle = (Math.PI * 2.0 * i) / count;
                    double vx = Math.cos(angle) * 0.32;
                    double vz = Math.sin(angle) * 0.32;
                    level.addParticle(particle, cx + Math.cos(angle) * radius * 0.5, cy + 0.35, cz + Math.sin(angle) * radius * 0.5, vx, 0.08, vz);
                }
            }
            case GROUND_FISSURE -> {
                double span = Math.max(3.0, data.scaleZ() * 1.6);
                for (int i = 0; i < count; i++) {
                    double t = ((double) i / Math.max(1, count) - 0.5) * 2.0;
                    double px = cx + t * span;
                    double pz = cz + Math.sin(t * 4.0) * 0.7;
                    level.addParticle(particle, px, cy + 0.15, pz, 0.0, 0.18 + (i % 3) * 0.06, 0.0);
                }
            }
            case ELEMENTAL_SPIRE -> {
                double height = Math.max(3.5, data.scaleY() * 2.6);
                for (int i = 0; i < count; i++) {
                    double frac = (double) i / Math.max(1, count);
                    double angle = frac * Math.PI * 6.0;
                    double r = 0.85 * (1.0 - frac * 0.45);
                    level.addParticle(particle, cx + Math.cos(angle) * r, cy + frac * height, cz + Math.sin(angle) * r, 0.0, 0.14, 0.0);
                }
            }
            case CHAOS_RIFT -> {
                double r = Math.max(2.0, data.scaleX() * 1.4);
                for (int i = 0; i < count; i++) {
                    double angle = (Math.PI * 2.0 * i) / count;
                    double py = cy + 1.2 + Math.sin(angle * 2.0) * 1.1;
                    level.addParticle(particle, cx + Math.cos(angle) * r, py, cz + Math.sin(angle) * r, -Math.sin(angle) * 0.15, 0.04, Math.cos(angle) * 0.15);
                }
            }
        }

        TOTAL_SPAWNED.addAndGet(count);
        return count;
    }

    private static boolean safeBool(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue val, boolean def) {
        try {
            return val.get();
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static int safeInt(net.neoforged.neoforge.common.ModConfigSpec.IntValue val, int def) {
        try {
            return val.get();
        } catch (Throwable ignored) {
            return def;
        }
    }
}
