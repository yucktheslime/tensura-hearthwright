package dev.yucktheslime.tensurahearthwright.modules.boss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure common/testable resolver for blending our original 8-element Boss Combat VFX
 * with native Tensura: Reincarnated and Iron's Spells 'n Spellbooks particles via
 * runtime registry lookups (zero copied assets, zero optional-mod static links).
 *
 * Also enforces per-cast particle budgets and anti-duplicate visual cooldown windows.
 */
public final class NativeVfxPaletteResolver {
    public static final int HARD_MAX_PARTICLES_PER_CAST = 120;
    public static final int DEFAULT_PARTICLES_PER_CAST = 36;
    public static final int DEFAULT_DEDUP_WINDOW_TICKS = 6;

    public record ElementalVfxSpec(
        String elementId,
        int primaryArgb,
        int glowArgb,
        List<String> tensuraParticleIds,
        List<String> ironsSpellsParticleIds,
        String vanillaFallbackParticleId
    ) {}

    public static final List<String> ALL_ELEMENTS = List.of(
        "storm", "frost", "scorch", "wind", "sky", "earth", "elemental", "chaos"
    );

    public static final List<String> ALL_EFFECTS = List.of(
        "breath_beam", "roar_shockwave", "ground_fissure", "elemental_spire", "chaos_rift"
    );

    private static final Map<String, ElementalVfxSpec> SPECS = Map.of(
        "storm", new ElementalVfxSpec(
            "storm", 0xFF38BDF8, 0xFF7DD3FC,
            List.of("tensura:lightning_spark", "tensura:lightning_effect"),
            List.of("irons_spellbooks:electricity", "irons_spellbooks:zap"),
            "minecraft:electric_spark"
        ),
        "frost", new ElementalVfxSpec(
            "frost", 0xFF93C5FD, 0xFFE0F2FE,
            List.of("tensura:snowflake", "tensura:snowflake_effect"),
            List.of("irons_spellbooks:snowflake", "irons_spellbooks:snow_dust"),
            "minecraft:snowflake"
        ),
        "scorch", new ElementalVfxSpec(
            "scorch", 0xFFF97316, 0xFFFDE047,
            List.of("tensura:red_fire", "tensura:heat_effect"),
            List.of("irons_spellbooks:embers", "irons_spellbooks:fire"),
            "minecraft:flame"
        ),
        "wind", new ElementalVfxSpec(
            "wind", 0xFF34D399, 0xFFA7F3D0,
            List.of("tensura:weather_manipulation", "tensura:blossom"),
            List.of("irons_spellbooks:wisp", "irons_spellbooks:blastwave"),
            "minecraft:cloud"
        ),
        "sky", new ElementalVfxSpec(
            "sky", 0xFF60A5FA, 0xFFFEF08A,
            List.of("tensura:solar_flash", "tensura:lightning_spark"),
            List.of("irons_spellbooks:electricity", "irons_spellbooks:wisp"),
            "minecraft:end_rod"
        ),
        "earth", new ElementalVfxSpec(
            "earth", 0xFFD97706, 0xFFFDE68A,
            List.of("tensura:heat_effect", "tensura:soul"),
            List.of("irons_spellbooks:acid", "irons_spellbooks:embers"),
            "minecraft:campfire_cosy_smoke"
        ),
        "elemental", new ElementalVfxSpec(
            "elemental", 0xFF2DD4BF, 0xFFF0FDF4,
            List.of("tensura:plasma_fire", "tensura:solar_flash"),
            List.of("irons_spellbooks:wisp", "irons_spellbooks:embers"),
            "minecraft:enchant"
        ),
        "chaos", new ElementalVfxSpec(
            "chaos", 0xFFA855F7, 0xFFF43F5E,
            List.of("tensura:black_fire", "tensura:dark_purple_lightning_spark", "tensura:black_lightning_spark"),
            List.of("irons_spellbooks:unstable_ender", "irons_spellbooks:blood"),
            "minecraft:portal"
        )
    );

    private static final Map<String, Long> LAST_EMIT_TICK = new ConcurrentHashMap<>();

    private NativeVfxPaletteResolver() {}

    public static ElementalVfxSpec specFor(String rawElement) {
        String elem = BossCombatVfxData.canonicalElement(rawElement);
        return SPECS.getOrDefault(elem, SPECS.get("elemental"));
    }

    /**
     * Returns the ordered list of candidate particle registry IDs to try at runtime,
     * preferring enabled installed optional mods and always ending with a vanilla fallback.
     */
    public static List<String> candidateParticleIds(String rawElement,
                                                    boolean tensuraAvailableAndEnabled,
                                                    boolean ironsAvailableAndEnabled) {
        ElementalVfxSpec spec = specFor(rawElement);
        List<String> out = new ArrayList<>();
        if (tensuraAvailableAndEnabled) {
            out.addAll(spec.tensuraParticleIds());
        }
        if (ironsAvailableAndEnabled) {
            out.addAll(spec.ironsSpellsParticleIds());
        }
        out.add(spec.vanillaFallbackParticleId());
        return Collections.unmodifiableList(out);
    }

    public static int clampParticleBudget(int requested, int configMax) {
        int cappedMax = Math.max(0, Math.min(HARD_MAX_PARTICLES_PER_CAST, configMax));
        return Math.max(0, Math.min(cappedMax, requested));
    }

    /**
     * Anti-duplicate cast visual guard: prevents overlapping duplicate VFX bursts for the same
     * (casterEntityId, effectId) within minGapTicks.
     */
    public static boolean shouldEmitVisual(int casterEntityId, String effectId, long gameTick, int minGapTicks) {
        String key = casterEntityId + ":" + BossCombatVfxData.EffectType.fromId(effectId).id();
        int gap = Math.max(1, minGapTicks);
        Long prev = LAST_EMIT_TICK.get(key);
        if (prev != null && gameTick >= prev && (gameTick - prev) < gap) {
            return false;
        }
        LAST_EMIT_TICK.put(key, gameTick);
        if (LAST_EMIT_TICK.size() > 512) {
            LAST_EMIT_TICK.clear();
        }
        return true;
    }

    public static void clearDedupCache() {
        LAST_EMIT_TICK.clear();
    }

    public static String baseTexturePath(String effectId, String rawElement) {
        String eff = BossCombatVfxData.EffectType.fromId(effectId).id();
        String elem = BossCombatVfxData.canonicalElement(rawElement);
        return "textures/vfx/boss_combat/" + eff + "_" + elem + ".png";
    }

    public static String glowTexturePath(String effectId, String rawElement) {
        String eff = BossCombatVfxData.EffectType.fromId(effectId).id();
        String elem = BossCombatVfxData.canonicalElement(rawElement);
        return "textures/vfx/boss_combat/" + eff + "_" + elem + "_glow.png";
    }
}
