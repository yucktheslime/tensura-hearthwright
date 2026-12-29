package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HerSummonConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue TRAIT_CHANCE;
    static {
        var builder=new ModConfigSpec.Builder();
        TRAIT_CHANCE=builder.comment("One roll per eligible adult MCA woman; does not relax the permanent world-wide contract.")
            .defineInRange("traitChance",0.01,0.0,1.0);
        SPEC=builder.build();
    }
    private HerSummonConfig(){}
}
