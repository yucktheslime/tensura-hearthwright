package dev.yucktheslime.tensurahearthwright.modules.weapons;
import net.neoforged.neoforge.common.ModConfigSpec;
public final class WeaponTraitConfig {
    private WeaponTraitConfig(){}
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED,PROGRESSION,INFUSION,APOTHEOSIS,L2,MAJOR_POWERS,EXPANDED_POWERS,FORGE_ENABLED,LOST_ENEMY_ENABLED,TIERED_POWERS,VFX,HELD_VFX,VFX_SOUNDS;
    public static final ModConfigSpec.IntValue MYTHIC_KILLS,MYTHIC_BOSSES,GOD_KILLS,GOD_BOSSES;
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP, AFFIX_CAP, TRANSFER, GENOCIDE_RADIUS,BOSS_AWAKEN_CHANCE,FORGE_COST,FORGE_CHANCE,LOST_ENEMY_CHANCE;
    static {
        var b=new ModConfigSpec.Builder();
        ENABLED=b.comment("Enable independent Hearthwright legendary weapon traits. Never removes enchantments or affixes.").define("enabled",true);
        PROGRESSION=b.define("automaticTraitProgression",true);
        MAJOR_POWERS=b.comment("Grant a distinctive major power at awakening in addition to progressive ordinary traits. Existing major powers remain saved when disabled.")
            .define("majorLegendaryPowers",true);
        TIERED_POWERS=b.comment("One/two/three active major powers at real Awakened/Mythic/God milestones. Never evicts a saved trait.").define("tieredLegendaryPowers",true);
        MYTHIC_KILLS=b.defineInRange("mythicLegendKills",250,1,10000000);
        MYTHIC_BOSSES=b.defineInRange("mythicLegendBossKills",3,0,1000000);
        GOD_KILLS=b.defineInRange("godGradeLegendKills",1000,1,10000000);
        GOD_BOSSES=b.defineInRange("godGradeLegendBossKills",10,0,1000000);
        EXPANDED_POWERS=b.comment("Include original expanded signature powers in new weighted rolls. Does not remove saved powers.").define("expandedLegendaryPowers",true);
        BOSS_AWAKEN_CHANCE=b.comment("Rare immediate awakening after a direct killing blow against a qualifying hostile boss; normal kill progress still counts once.").defineInRange("bossAwakeningChance",0.05d,0d,1d);
        FORGE_ENABLED=b.comment("Enable explicit /hearthwright legend forge confirm native magicule sacrifice.").define("magiculeForgeEnabled",true);
        FORGE_COST=b.defineInRange("magiculeForgeCost",100000d,1d,1000000000d);
        FORGE_CHANCE=b.defineInRange("magiculeForgeChance",0.10d,0d,1d);
        LOST_ENEMY_ENABLED=b.comment("Rare natural hostile enemy can carry an existing strictly LOST registered legend.").define("lostLegendEnemyEnabled",true);
        LOST_ENEMY_CHANCE=b.defineInRange("lostLegendEnemyChance",0.001d,0d,1d);
        GENOCIDE_RADIUS=b.comment("Critical killing blow effect: instant death of nearby loaded enemies of the exact type/variant; no cooldown or damage cap.")
            .defineInRange("genocideRadius",32d,1d,96d);
        INFUSION=b.comment("Sneak + right-click air with awakened elemental-edge weapon and empty offhand to transfer your existing native magicules.").define("nativeMagiculeInfusion",true);
        APOTHEOSIS=b.comment("If a real Apotheosis affix component is present, limit only Hearthwright's extra multiplier.").define("apotheosisCoexistence",true);
        L2=b.comment("Read existing L2 Hostility elite level to influence trait choice; never modify native mob difficulty/traits.").define("l2HostilityCoexistence",true);
        DAMAGE_CAP=b.defineInRange("maxExtraDamageFraction",.65,0,1);
        AFFIX_CAP=b.defineInRange("maxExtraDamageWithAffixes",.35,0,1);
        TRANSFER=b.defineInRange("magiculesPerInfusion",500d,1d,100000d);
        VFX=b.comment("Show the custom effect of each legendary power to nearby players. Never changes what a power does.").define("legendaryPowerEffects",true);
        HELD_VFX=b.comment("Also show the quiet ground effect while a weapon with a constant power is held.").define("legendaryHeldEffects",true);
        VFX_SOUNDS=b.comment("Play Tensura's own ability sounds with the effects, when Tensura is installed.").define("legendaryPowerSounds",true);
        SPEC=b.build();
    }
    static boolean get(ModConfigSpec.BooleanValue v){try{return v.get();}catch(RuntimeException ignored){return false;}}
}
