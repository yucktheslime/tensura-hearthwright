package dev.yucktheslime.tensurahearthwright.compat.learned;
import net.neoforged.neoforge.common.ModConfigSpec;
public final class SpellLearningConfig {
    private SpellLearningConfig(){}
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED, NPC_DISCOVERY, NPC_TEACHING, DRAGON_TEACHING, DRAGON_COMBAT;
    static {
        var b=new ModConfigSpec.Builder();
        ENABLED=b.define("enabled",true);
        NPC_DISCOVERY=b.comment("Adult MCA or verified native social-adapter students learn from unclaimed pickup-ready physical scrolls.").define("npcDiscovery",true);
        NPC_TEACHING=b.comment("Adult magically named MCA or verified social-adapter students learn from scrolls given by their master or witnessed casts.").define("npcTeaching",true);
        DRAGON_TEACHING=b.comment("Pact/owner-linked eligible dragons learn witnessed casts.").define("dragonTeaching",true);
        DRAGON_COMBAT=b.comment("Dragon combat form and strict elemental spell policy.").define("dragonCombat",true);
        SPEC=b.build();
    }
    public static boolean get(ModConfigSpec.BooleanValue v){try{return v.get();}catch(RuntimeException e){return false;}}
    public static boolean enabled(ModConfigSpec.BooleanValue v){return get(ENABLED)&&get(v);}
}
