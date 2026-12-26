package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.tensura.config.race.RaceConfig;
import io.github.manasmods.tensura.race.slime.SlimeRace;
import io.github.manasmods.tensura.registry.race.TensuraRaces;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

/**
 * The hidden evolution of the black slime. It stands well above a Metal Slime and far below a Demon Slime, which it can still become. No other race
 * names it as its next step, so nobody sees it before it happens. Its body is human sized; the slime form makes itself small.
 */
public final class ShadowSlimeRace extends SlimeRace {
    /** Tensura reads these while the race is built, so they must exist before. */
    private static final RaceConfig.Default NUMBERS = new RaceConfig.Default() {
        @Override public double getMinAura() { return 20000; }
        @Override public double getMaxAura() { return 20000; }
        @Override public double getMinMagicule() { return 40000; }
        @Override public double getMaxMagicule() { return 40000; }
        @Override public double getSize() { return 0; }
        @Override public double getMaxHealth() { return 140; }
        @Override public double getMaxSpiritualHealth() { return 700; }
        @Override public double getAttack() { return 1.5; }
        @Override public double getAttackSpeed() { return 0.3; }
        @Override public double getKnockbackResistance() { return 0.3; }
        @Override public double getMovementSpeed() { return 0.01; }
        @Override public double getSwimSpeed() { return 0.1; }
    };

    public ShadowSlimeRace() {
        super(Difficulty.EASY);
        applyDefaultAttributeModifiers();
        addAttributeModifier(Attributes.JUMP_STRENGTH, DEFAULT_RACE_ID, 0.1, AttributeModifier.Operation.ADD_VALUE);
        addAttributeModifier(Attributes.FALL_DAMAGE_MULTIPLIER, DEFAULT_RACE_ID, -0.6, AttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public RaceConfig.Default getDefaultConfig() { return NUMBERS; }

    @Override
    protected int getMaxJumpCharge() { return 50; }

    @Override
    public double getCustomWidth() { return 0; }

    @Override
    public ManasRace getDefaultEvolution(ManasRaceInstance race, LivingEntity e) { return TensuraRaces.DEMON_SLIME.get(); }

    @Override
    public List<ManasRace> getNextEvolutions(ManasRaceInstance race, LivingEntity e) { return List.of(TensuraRaces.DEMON_SLIME.get()); }

    @Override
    public List<ManasRace> getPreviousEvolutions(ManasRaceInstance race, LivingEntity e) { return List.of(TensuraRaces.SLIME.get(), TensuraRaces.METAL_SLIME.get()); }
}
