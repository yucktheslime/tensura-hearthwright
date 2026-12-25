package dev.yucktheslime.tensurahearthwright.modules.weapons;
import net.neoforged.neoforge.common.ModConfigSpec;
public final class WeaponTraitConfig {
    private WeaponTraitConfig(){}
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED,PROGRESSION,INFUSION,APOTHEOSIS,L2,MAJOR_POWERS;
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP, AFFIX_CAP, TRANSFER, GENOCIDE_RADIUS;
    static {
        var b=new ModConfigSpec.Builder();
        ENABLED=b.comment("Enable independent Hearthwright legendary weapon traits. Never removes enchantments or affixes.").define("enabled",true);
        PROGRESSION=b.define("automaticTraitProgression",true);
        MAJOR_POWERS=b.comment("Grant a distinctive major power at awakening in addition to progressive ordinary traits. Existing major powers remain saved when disabled.")
            .define("majorLegendaryPowers",true);
        GENOCIDE_RADIUS=b.comment("Critical killing blow effect: instant death of nearby loaded enemies of the exact type/variant; no cooldown or damage cap.")
            .defineInRange("genocideRadius",32d,1d,96d);
        INFUSION=b.comment("Sneak + right-click air with awakened elemental-edge weapon and empty offhand to transfer your existing native magicules.").define("nativeMagiculeInfusion",true);
        APOTHEOSIS=b.comment("If a real Apotheosis affix component is present, limit only Hearthwright's extra multiplier.").define("apotheosisCoexistence",true);
        L2=b.comment("Read existing L2 Hostility elite level to influence trait choice; never modify native mob difficulty/traits.").define("l2HostilityCoexistence",true);
        DAMAGE_CAP=b.defineInRange("maxExtraDamageFraction",.65,0,1);
        AFFIX_CAP=b.defineInRange("maxExtraDamageWithAffixes",.35,0,1);
        TRANSFER=b.defineInRange("magiculesPerInfusion",500d,1d,100000d);
        SPEC=b.build();
    }
    static boolean get(ModConfigSpec.BooleanValue v){try{return v.get();}catch(RuntimeException ignored){return false;}}
}
