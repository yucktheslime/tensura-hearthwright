package dev.yucktheslime.tensurahearthwright.client.weapon;

import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;

/**
 * Sprinkles the particles of Tensura and Iron's Spells into the effects, looked up by name while the game runs.
 * No link to either mod: a particle that is not there is skipped.
 */
final class LegendVfxNative {
    private LegendVfxNative() {}

    static List<String> particles(String power) {
        return switch (power) {
            case "absolute_severance", "void_rift", "abyssal_feast" -> List.of("tensura:purple_lightning_spark", "irons_spellbooks:unstable_ender");
            case "predators_gluttony", "shadow_step" -> List.of("tensura:dark_purple_lightning_spark", "tensura:black_fire");
            case "stormcaller" -> List.of("tensura:black_lightning_spark", "irons_spellbooks:electricity");
            case "thunder_chain" -> List.of("tensura:yellow_lightning_spark", "irons_spellbooks:electricity");
            case "storm_vortex", "skyfall" -> List.of("tensura:lightning_spark", "irons_spellbooks:electricity");
            case "genocide", "demon_lords_ambition", "blood_tempo", "death_sentence" -> List.of("tensura:dark_red_lightning_spark", "irons_spellbooks:blood");
            case "life_reaver", "crimson_pact" -> List.of("irons_spellbooks:blood", "tensura:dark_red_lightning_spark");
            case "inferno_eruption" -> List.of("tensura:red_fire", "irons_spellbooks:embers");
            case "ashen_wake", "world_eaters_echo", "law_of_collapse" -> List.of("tensura:heat_effect", "irons_spellbooks:embers");
            case "glacial_prison", "winters_grasp" -> List.of("tensura:snowflake", "irons_spellbooks:snowflake");
            case "final_judgment", "second_dawn", "starfall" -> List.of("tensura:solar_flash", "irons_spellbooks:wisp");
            case "plague_bearer" -> List.of("irons_spellbooks:acid_bubble", "tensura:falling_acid");
            case "mirage" -> List.of("tensura:illusion_fire", "irons_spellbooks:wisp");
            case "spirit_bane", "death_ward" -> List.of("tensura:soul", "irons_spellbooks:wisp");
            case "magicule_feedback" -> List.of("tensura:plasma_fire", "irons_spellbooks:wisp");
            case "eternal_oath" -> List.of("tensura:blossom", "irons_spellbooks:cleanse");
            default -> List.of();
        };
    }

    /** Once, when the effect starts. Held effects stay quiet. */
    static void spawn(ClientLevel level, LegendVfxCue c) {
        if (c.phase() == LegendVfxCue.HELD) return;
        for (String name : particles(c.power())) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            var type = id == null ? null : BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null);
            if (!(type instanceof ParticleOptions plain)) continue; // types that need extra settings are not for us
            RandomSource r = level.random;
            double h = Math.min(4, Math.max(.6, c.height())), w = Math.min(3, Math.max(.5, c.width())) * .6 + .3;
            for (int i = 0; i < 9; i++)
                level.addParticle(plain, c.tx() + (r.nextDouble() - .5) * 2 * w, c.ty() + r.nextDouble() * h, c.tz() + (r.nextDouble() - .5) * 2 * w,
                    (r.nextDouble() - .5) * .12, r.nextDouble() * .08, (r.nextDouble() - .5) * .12);
            for (int i = 0, n = Math.min(8, c.points().length / 3); i < n; i++)
                level.addParticle(plain, c.points()[i * 3], c.points()[i * 3 + 1], c.points()[i * 3 + 2], 0, .03, 0);
            return; // the first one that exists is enough
        }
    }
}
